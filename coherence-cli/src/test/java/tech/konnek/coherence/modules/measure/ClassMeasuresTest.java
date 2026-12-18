package tech.konnek.coherence.modules.measure;

import tech.konnek.coherence.*;
import tech.konnek.coherence.modules.profile.*;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.*;

import static org.junit.jupiter.api.Assertions.*;

class ClassMeasuresTest {

    private static final String ORDERS = "com.acme.shop.modules.orders";

    private final Coherence coherence = MeasureFactory.coherence();

    private ClassMeasures measured(OrdersTree tree, String simpleName) {
        return measured(tree, Profiles.minimal(), simpleName);
    }

    private ClassMeasures measured(OrdersTree tree, Profile profile, String simpleName) {
        return coherence.measure(tree.tree(), profile).classes().stream()
                .filter(measured -> measured.name().endsWith("." + simpleName)).findFirst().orElseThrow();
    }

    private static String using(int count, String prefix) {
        return IntStream.rangeClosed(1, count).mapToObj(number -> "%s%d f%d;".formatted(prefix, number, number))
                .collect(Collectors.joining(" "));
    }

    @Test
    void a_class_using_10_project_types_has_a_fan_out_of_10_in_the_component_of_its_package() {
        final OrdersTree tree = new OrdersTree().types(10, "x", "T")
                .source("x", "Router", "public class Router { " + using(10, "T") + " }");

        final ClassMeasures router = measured(tree, "Router");

        assertEquals(ORDERS + ".x.Router", router.name());
        assertEquals(ORDERS, router.component());
        assertEquals(10, router.fanOut());
    }

    @Test
    void a_class_used_by_three_project_types_has_a_fan_in_of_3_and_a_use_of_a_java_util_type_of_its_name_adds_none() {
        final OrdersTree tree = new OrdersTree()
                .source("x", "Json", "public class Json {}")
                .source("x", "List", "public class List {}")
                .source("x", "A", "public class A { Json json; }")
                .source("x", "B", "public class B { Json json; }")
                .source("x", "C", "import java.util.List;\npublic class C { Json json; List<String> names; }");

        assertEquals(3, measured(tree, "Json").fanIn());
        assertEquals(0, measured(tree, "List").fanIn());
        assertEquals(0, measured(tree, "A").fanIn());
    }

    @Test
    void the_suppressions_of_a_class_are_counted_per_1000_of_its_own_lines_not_of_its_file() {
        final OrdersTree file = new OrdersTree().source("x", "Suppressed", SuppressionWords.ANNOTATION
                + "(\"unchecked\")\npublic class Suppressed {\n    int a;\n}\nclass Plain {}");

        assertEquals(4, measured(file, "Suppressed").lines());
        assertEquals(250.0, measured(file, "Suppressed").suppressionsPerKloc());
        assertEquals(0.0, measured(file, "Plain").suppressionsPerKloc());
    }

    @Test
    void the_reach_of_a_class_is_the_types_it_reaches_in_three_steps_over_the_types_of_its_component() {
        final OrdersTree chain = new OrdersTree()
                .source("x", "A", "public class A { B b; }").source("x", "B", "public class B { C c; }")
                .source("x", "C", "public class C { D d; }").source("x", "D", "public class D { E e; }")
                .source("x", "E", "public class E {}");

        assertEquals(0.6, measured(chain, "A").reachNormalized());
        assertEquals(0.4, measured(chain, "C").reachNormalized());
        assertEquals(0.0, measured(chain, "E").reachNormalized());
    }

    @Test
    void a_class_using_two_ways_of_one_job_mixes_ways_unless_the_profile_names_the_mix_as_intended() {
        final OrdersTree tree = new OrdersTree()
                .source("db", "Store", "import jakarta.persistence.Entity;\nimport java.sql.Connection;\n"
                        + "public class Store {}")
                .type("db", "Jpa", "jakarta.persistence.Entity");
        final Profile intended = Profiles.database(List.of(new Intentional(ORDERS, "database",
                List.of("jpa", "jdbc"))));

        assertTrue(measured(tree, Profiles.database(), "Store").mixesWays());
        assertFalse(measured(tree, Profiles.database(), "Jpa").mixesWays());
        assertFalse(measured(tree, intended, "Store").mixesWays());
    }

    private static final String JPA = "import jakarta.persistence.Entity;\n";

    private static final String JDBC = "import java.sql.Connection;\n";

    @Test
    void a_class_of_one_way_that_reaches_a_class_of_another_way_in_three_steps_crosses_ways() {
        final OrdersTree near = new OrdersTree()
                .source("db", "A", JPA + "public class A { P p; }").source("db", "P", "public class P { B b; }")
                .source("db", "B", JDBC + "public class B {}");
        final OrdersTree far = new OrdersTree()
                .source("db", "A", JPA + "public class A { P p; }").source("db", "P", "public class P { Q q; }")
                .source("db", "Q", "public class Q { R r; }").source("db", "R", "public class R { B b; }")
                .source("db", "B", JDBC + "public class B {}");

        assertTrue(measured(near, Profiles.database(), "A").crossesWays());
        assertFalse(measured(near, Profiles.database(), "P").crossesWays());
        assertFalse(measured(near, Profiles.database(), "B").crossesWays());
        assertFalse(measured(far, Profiles.database(), "A").crossesWays());
    }
}
