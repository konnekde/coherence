package tech.konnek.coherence.modules.measure;

import tech.konnek.coherence.*;
import tech.konnek.coherence.modules.profile.*;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.*;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class CrossFamilyReachTest {

    private static final Map<String, String> IMPORT_OF = Map.of("jpa", "jakarta.persistence.Entity",
            "jdbc", "java.sql.Connection");

    private static final Profile JPA_AND_JDBC = Profiles.database(Map.of(
            "jpa", Profiles.way(Set.of(), new ImportPrefix("jakarta.persistence")),
            "jdbc", Profiles.way(Set.of(), new ImportPrefix("java.sql"))));

    private final Coherence coherence = MeasureFactory.coherence();

    /** The types of the shape, each in a component of its own, using these ways: {@code A=jpa}, {@code A=jpa,jdbc}. */
    private Map<String, CrossFamily> measure(Map<String, String> waysByType, String... edges) {
        final Map<String, List<String>> imports = new LinkedHashMap<>();
        waysByType.forEach((type, ways) -> imports.put(type,
                Arrays.stream(ways.split(",")).map(IMPORT_OF::get).toList()));
        final Map<String, CrossFamily> byType = new LinkedHashMap<>();
        coherence.measure(InMemorySourceTree.of(TypeGraph.files(imports, edges)), JPA_AND_JDBC).components()
                .forEach(component -> byType.put(component.name().substring(TypeGraph.MODULES.length()).toUpperCase(
                        Locale.ROOT), component.crossFamilyReach().get(0)));
        return byType;
    }

    private record Shape(String label, Map<String, String> ways, List<String> edges, boolean counts) {
    }

    static Stream<Shape> shapes() {
        return Stream.of(
                new Shape("A{jpa} -> N -> B{jdbc}, N unclassified", Map.of("A", "jpa", "B", "jdbc"),
                        List.of("A->N", "N->B"), true),
                new Shape("A{jpa} -> B{jpa} -> C -> D{jdbc}, D at depth 3 behind a classified type",
                        Map.of("A", "jpa", "B", "jpa", "D", "jdbc"), List.of("A->B", "B->C", "C->D"), true),
                new Shape("A{jpa} -> E -> F -> G -> H{jdbc}, H at depth 4", Map.of("A", "jpa", "H", "jdbc"),
                        List.of("A->E", "E->F", "F->G", "G->H"), false));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("shapes")
    void a_type_counts_as_reaching_two_ways_when_the_walk_of_three_steps_meets_both(Shape shape) {
        final Map<String, CrossFamily> measured = measure(shape.ways(), shape.edges().toArray(String[]::new));

        assertEquals(shape.counts() ? 1.0 : 0.0, measured.get("A").share());
    }

    /** Orders: A{jpa} uses B{jdbc} and C{jpa}; D{jpa} stands alone; and 6 types that use no way. */
    private static OrdersTree ordersOfFourClassifiedAndSixPlainTypes() {
        return new OrdersTree()
                .source("db", "A", "import " + IMPORT_OF.get("jpa") + ";\npublic class A { B b; C c; }")
                .type("db", "B", IMPORT_OF.get("jdbc")).type("db", "C", IMPORT_OF.get("jpa"))
                .type("db", "D", IMPORT_OF.get("jpa")).types(6, "db", "Plain");
    }

    private CrossFamily database(OrdersTree orders) {
        final List<ComponentMeasures> components = coherence.measure(orders.tree(), Profiles.database())
                .components();
        assertEquals(1, components.size());
        return components.get(0).crossFamilyReach().get(0);
    }

    @Test
    void the_share_is_taken_over_the_classified_types_of_the_component_only() {
        assertEquals(0.25, database(ordersOfFourClassifiedAndSixPlainTypes()).share());
    }

    private record Figures(String label, Map<String, String> ways, List<String> edges, String type,
                           CrossFamily expected) {
    }

    private static CrossFamily database(Double share, Double edgeShare) {
        return new CrossFamily("database", share, edgeShare);
    }

    static Stream<Figures> figures() {
        return Stream.of(
                new Figures("an edge to a type in no way is not eligible: 1 of 2 eligible edges cross",
                        Map.of("A", "jpa", "B", "jdbc", "C", "jpa"), List.of("A->B", "A->C", "A->D"), "A",
                        database(1.0, 0.5)),
                new Figures("an edge at a type that uses both ways crosses: 1 of 1",
                        Map.of("A", "jpa,jdbc", "B", "jpa"), List.of("A->B"), "A", database(1.0, 1.0)),
                new Figures("classified types and no eligible edge: share 0.0 and no edge share",
                        Map.of("A", "jpa", "B", "jdbc"), List.of(), "A", database(0.0, null)),
                new Figures("an edge counts for the component of its source type: the source", Map.of("A", "jpa",
                        "B", "jdbc"), List.of("A->B"), "A", database(1.0, 1.0)),
                new Figures("an edge counts for the component of its source type: the target", Map.of("A", "jpa",
                        "B", "jdbc"), List.of("A->B"), "B", database(0.0, null)),
                new Figures("nothing classified in the component: no figure at all", Map.of("A", "jpa"),
                        List.of("A", "U"), "U", database(null, null)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("figures")
    void the_edge_share_follows_the_eligible_edges_of_the_source_type_and_no_data_gives_null(Figures figures) {
        assertEquals(figures.expected(),
                measure(figures.ways(), figures.edges().toArray(String[]::new)).get(figures.type()));
    }
}
