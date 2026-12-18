package tech.konnek.coherence.modules.measure;

import tech.konnek.coherence.*;
import tech.konnek.coherence.modules.profile.*;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;

import java.util.*;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class ParadigmMixTest {

    private static final String JPA = "jakarta.persistence.Entity";

    private static final String JDBC = "java.sql.Connection";

    private final Coherence coherence = MeasureFactory.coherence();

    private MixRow onlyRow(OrdersTree orders) {
        final Measurement measurement = coherence.measure(orders.tree(), Profiles.database());
        assertEquals(1, measurement.components().size());
        assertEquals(1, measurement.components().get(0).paradigmMix().size());
        return measurement.components().get(0).paradigmMix().get(0);
    }

    static Stream<Arguments> matcherRows() {
        final Matcher jakarta = new ImportPrefix("jakarta.persistence");
        return Stream.of(
                Arguments.of("import prefix, import below it", jakarta,
                        "import jakarta.persistence.Entity;\npublic class T {}", true),
                Arguments.of("import prefix, jakarta.persistenceX is another segment", jakarta,
                        "import jakarta.persistenceX.Entity;\npublic class T {}", false),
                Arguments.of("import prefix, wildcard import", jakarta,
                        "import jakarta.persistence.*;\npublic class T {}", true),
                Arguments.of("annotation, carried by the type", new AnnotationName("Entity"),
                        "@Entity\npublic class T {}", true),
                Arguments.of("annotation, carried by a field", new AnnotationName("Column"),
                        "public class T { @jakarta.persistence.Column int id; }", true),
                Arguments.of("annotation, another name", new AnnotationName("Entity"),
                        "@Table\npublic class T {}", false),
                Arguments.of("path glob, the type lies in a folder db", new PathGlob("**/db/**"),
                        "public class T {}", true),
                Arguments.of("path glob, the type lies elsewhere", new PathGlob("**/web/**"),
                        "public class T {}", false),
                Arguments.of("method call, as written", new MethodCall("Thread.ofVirtual"),
                        "public class T { void f() { Thread.ofVirtual(); } }", true),
                Arguments.of("method call, through a local variable declared as Thread",
                        new MethodCall("Thread.ofVirtual"),
                        "public class T { void f() { Thread t = null; t.ofVirtual(); } }", true),
                Arguments.of("method call, through a parameter declared as Thread", new MethodCall("Thread.ofVirtual"),
                        "public class T { void f(Thread t) { t.ofVirtual(); } }", true),
                Arguments.of("method call, through a field declared as Thread", new MethodCall("Thread.ofVirtual"),
                        "public class T { Thread t; void f() { t.ofVirtual(); } }", true),
                Arguments.of("method call, another method of Thread", new MethodCall("Thread.ofVirtual"),
                        "public class T { void f() { Thread.ofPlatform(); } }", false));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("matcherRows")
    void each_matcher_kind_recognises_its_way_and_misses_what_it_should_miss(String row, Matcher matcher,
                                                                           String source, boolean uses) {
        final Measurement measurement = coherence.measure(new OrdersTree().source("db", "T", source).tree(),
                Profiles.jpaMatchedBy(matcher));

        final MixRow mix = measurement.components().get(0).paradigmMix().get(0);
        assertEquals(uses ? 1.0 : 0.0, mix.coverage(), row);
    }

    @Test
    void the_longest_matching_prefix_decides_which_way_a_type_uses() {
        final Profile profile = Profiles.database(Map.of(
                "jpa", Profiles.way(Set.of(), new ImportPrefix("jakarta.persistence")),
                "hibernate", Profiles.way(Set.of(), new ImportPrefix("jakarta.persistence.criteria"))));

        final Measurement measurement = coherence.measure(
                new OrdersTree().types(2, "db", "Query", "jakarta.persistence.criteria.Root").tree(), profile);

        assertEquals(Map.of("hibernate", 1.0), measurement.components().get(0).paradigmMix().get(0).shares());
    }

    @Test
    void a_type_that_uses_both_ways_is_a_mixing_point_and_counts_toward_both() {
        final MixRow row = onlyRow(new OrdersTree().types(7, "db", "Jpa", JPA).types(2, "db", "Jdbc", JDBC)
                .type("db", "Both", JPA, JDBC));

        // jpa is used by 7 + 1 types, jdbc by 2 + 1; the shares divide by 8 + 3
        assertEquals(8 / 11.0, row.shares().get("jpa"), 1e-9);
        assertEquals(3 / 11.0, row.shares().get("jdbc"), 1e-9);
        assertEquals(List.of("com.acme.shop.modules.orders.db.Both"), row.mixingPoints());
    }

    @ParameterizedTest(name = "{0} jpa, {1} jdbc: jdbc below the floor {2}")
    @CsvSource(delimiter = '|', nullValues = "null", textBlock = """
            40 | 1 | true  | null
            18 | 2 | false | 0.4690
            39 | 2 | true  | null
            38 | 2 | false | 0.2864
            """)
    void a_way_is_present_or_below_the_floor_by_how_many_types_use_it(int jpa, int jdbc, boolean belowFloor,
                                                                      Double normalizedEntropy) {
        final MixRow row = onlyRow(new OrdersTree().types(jpa, "db", "Jpa", JPA).types(jdbc, "db", "Jdbc", JDBC));

        assertEquals(belowFloor ? List.of("jdbc") : List.of(), row.belowFloor());
        if (normalizedEntropy == null) {
            assertNull(row.normalizedEntropy());
        } else {
            assertEquals(normalizedEntropy, row.normalizedEntropy(), 0.00005);
        }
    }

    @Test
    void a_way_used_outside_its_allowed_layers_is_reported_as_out_of_role_usage_and_not_mixed_in() {
        final OrdersTree orders = new OrdersTree().types(3, "db", "Dao", JDBC).type("http", "Controller", JDBC);

        final List<MixRow> rows = coherence.measure(orders.tree(), Profiles.database()).components().get(0)
                .paradigmMix();

        assertEquals(List.of("db", "http"), rows.stream().map(MixRow::role).toList());
        assertEquals(Map.of("jdbc", 1.0), rows.get(0).shares());
        assertEquals(List.of(), rows.get(0).outOfRoleUsage());
        assertEquals(Map.of(), rows.get(1).shares());
        assertEquals(List.of("jdbc"), rows.get(1).outOfRoleUsage());
    }

    @Test
    void a_layer_where_no_type_is_classified_has_no_ways_and_no_entropy() {
        final MixRow row = onlyRow(new OrdersTree().types(3, "db", "Plain"));

        assertEquals(Map.of(), row.shares());
        assertNull(row.entropyBits());
        assertNull(row.effectiveFamilies());
        assertNull(row.normalizedEntropy());
        assertEquals(0.0, row.coverage(), 0.0);
    }

    @Test
    void five_of_twenty_types_using_a_way_give_the_coverage_0_25() {
        final MixRow row = onlyRow(new OrdersTree().types(5, "db", "Jpa", JPA).types(15, "db", "Plain"));

        assertEquals(0.25, row.coverage(), 0.0);
    }

    @Test
    void an_intended_mix_is_reported_as_intentional() {
        final OrdersTree orders = new OrdersTree().types(8, "db", "Jpa", JPA).types(2, "db", "Jdbc", JDBC);
        final Intentional orMix = new Intentional("com.acme.shop.modules.orders", "database", List.of("jpa", "jdbc"));
        final Intentional elsewhere = new Intentional("com.acme.shop.modules.reports", "database",
                List.of("jpa", "jdbc"));

        final MixRow intended = coherence.measure(orders.tree(), Profiles.database(List.of(orMix))).components()
                .get(0).paradigmMix().get(0);
        final MixRow notIntended = coherence.measure(orders.tree(), Profiles.database(List.of(elsewhere)))
                .components().get(0).paradigmMix().get(0);

        assertTrue(intended.intentional());
        assertFalse(notIntended.intentional());
    }

    @Test
    void adding_a_second_way_to_a_layer_raises_its_entropy() {
        final MixRow before = onlyRow(new OrdersTree().types(10, "db", "Order", JPA));
        final MixRow after = onlyRow(new OrdersTree().types(7, "db", "Order", JPA).types(3, "db", "Both", JPA, JDBC));

        assertEquals(0.0, before.entropyBits(), 0.0);
        assertTrue(after.entropyBits() > 0.0, "entropy after: " + after.entropyBits());
    }

    @Test
    void eight_types_on_jpa_and_two_on_jdbc_give_the_shares_and_the_figures_of_the_formula() {
        final MixRow row = onlyRow(new OrdersTree().types(8, "db", "Jpa", JPA).types(2, "db", "Jdbc", JDBC));

        assertEquals("db", row.role());
        assertEquals("database", row.concern());
        assertEquals(Map.of("jpa", 0.8, "jdbc", 0.2), row.shares());
        // H = -(0.8 log2 0.8 + 0.2 log2 0.2) = 0.7219 bits; 2^H = 1.6494; log2 of 2 ways = 1
        assertEquals(0.7219, row.entropyBits(), 0.0005);
        assertEquals(1.6494, row.effectiveFamilies(), 0.0005);
        assertEquals(0.7219, row.normalizedEntropy(), 0.0005);
        assertEquals(1.0, row.coverage(), 0.0);
    }
}
