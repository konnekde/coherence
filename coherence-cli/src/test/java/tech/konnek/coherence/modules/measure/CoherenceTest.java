package tech.konnek.coherence.modules.measure;

import tech.konnek.coherence.*;
import tech.konnek.coherence.modules.snapshot.SkippedFile;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CoherenceTest {

    private static final Suppressions NONE = new Suppressions(0.0, java.util.Map.of());

    private static final Degree NO_USES = new Degree(0, 0, 0, List.of());

    private static final Reach NO_REACH = new Reach(0, 0.0);

    private final Coherence coherence = MeasureFactory.coherence();

    @Test
    void two_types_in_files_of_25_and_15_lines_make_one_component_of_2_types_and_40_lines() {
        final Measurement measurement = coherence.measure(
                InMemorySourceTree.of(SourceFixtures.ordersWithTwoTypes()), Profiles.minimal());

        assertEquals(1, measurement.components().size());
        final ComponentMeasures orders = measurement.components().get(0);
        assertEquals("com.acme.shop.modules.orders", orders.name());
        assertEquals(new Size(40, 2), orders.size());
    }

    @Test
    void the_measurement_names_the_commit_the_profile_and_counts_the_files() {
        final Measurement measurement = coherence.measure(
                InMemorySourceTree.of(SourceFixtures.ordersWithTwoTypes()), Profiles.minimal());

        assertEquals(new Provenance(InMemorySourceTree.REPOSITORY, InMemorySourceTree.SHA, "coherence.json",
                Profiles.HASH, List.of()), measurement.provenance());
        assertEquals(new DataQuality(2, List.of(), 0.0, 0.0), measurement.quality());
    }

    @Test
    void excluded_paths_and_modules_are_listed_in_the_provenance() {
        final Measurement measurement = coherence.measure(
                InMemorySourceTree.of(SourceFixtures.ordersWithTwoTypes()),
                Profiles.excluding(List.of("**/generated/**"), List.of("legacy")));

        assertEquals(List.of("**/generated/**", "module legacy"), measurement.provenance().excluded());
    }

    @Test
    void the_same_package_in_two_modules_gives_two_component_rows() {
        final InMemorySourceTree tree = new InMemorySourceTree()
                .with("m1/pom.xml", "<project/>").with("m2/pom.xml", "<project/>")
                .with("m1/src/main/java/c/A.java", "package c;\nclass A {}\n")
                .with("m2/src/main/java/c/B.java", "package c;\nclass B {}\nclass C {}\n");

        final Measurement measurement = coherence.measure(tree, Profiles.minimal());

        assertEquals(List.of(
                new ComponentMeasures("c", "m1", null, new Size(2, 1), List.of(), NONE, NO_USES, NO_REACH, null,
                        List.of()),
                new ComponentMeasures("c", "m2", null, new Size(3, 2), List.of(), NONE, NO_USES, NO_REACH, null,
                        List.of())),
                measurement.components());
    }

    @Test
    void each_component_carries_the_suppressions_of_its_own_files() {
        final InMemorySourceTree tree = new InMemorySourceTree().with("pom.xml", "<project/>")
                .with("src/main/java/com/acme/shop/modules/a/A.java", SourceFixtures.padded(
                        "package com.acme.shop.modules.a;\n" + SuppressionWords.ANNOTATION
                                + "(\"unchecked\")\nclass A {}\n", 1000))
                .with("src/main/java/com/acme/shop/modules/b/B.java", SourceFixtures.padded(
                        "package com.acme.shop.modules.b;\nclass B {}\n", 1000));

        final Measurement measurement = coherence.measure(tree, Profiles.minimal());

        assertEquals(List.of(new Suppressions(1.0, java.util.Map.of("suppress_warnings", 1)), NONE),
                measurement.components().stream().map(ComponentMeasures::suppressions).toList());
    }

    @Test
    void a_component_in_a_configured_group_carries_the_group_name() {
        final InMemorySourceTree tree = new InMemorySourceTree().with("pom.xml", "<project/>")
                .with("src/main/java/com/acme/shop/legacy/Old.java", "package com.acme.shop.legacy;\nclass Old {}\n")
                .with("src/main/java/com/acme/shop/orders/New.java", "package com.acme.shop.orders;\nclass New {}\n");

        final Measurement measurement = coherence.measure(tree,
                Profiles.grouped(java.util.Map.of("com.acme.shop.legacy", "LEGACY")));

        assertEquals(List.of("LEGACY", "none"), measurement.components().stream()
                .map(component -> java.util.Objects.toString(component.group(), "none")).toList());
    }

    @Test
    void every_type_is_a_node_of_the_type_map_in_its_package_and_a_class_is_told_from_an_interface() {
        final InMemorySourceTree tree = new InMemorySourceTree().with("pom.xml", "<project/>")
                .with("src/main/java/orders/OrderService.java", "package orders;\npublic class OrderService {}\n")
                .with("src/main/java/orders/OrderRepository.java",
                        "package orders;\npublic interface OrderRepository {}\n");

        final TypeMap map = coherence.measure(tree, Profiles.minimal()).typeMap();

        assertEquals(List.of(new TypeNode("orders.OrderRepository", "orders", true),
                new TypeNode("orders.OrderService", "orders", false)), map.types());
        assertEquals(List.of(), map.usages());
    }

    @Test
    void a_use_in_both_directions_is_two_usages_and_a_use_of_itself_or_of_an_external_type_is_none() {
        final InMemorySourceTree tree = new InMemorySourceTree().with("pom.xml", "<project/>")
                .with("src/main/java/p/A.java",
                        "package p;\nimport java.util.List;\nclass A { B b; A self; List<String> list; }\n")
                .with("src/main/java/p/B.java", "package p;\nclass B { A a; }\n");

        final TypeMap map = coherence.measure(tree, Profiles.minimal()).typeMap();

        assertEquals(List.of(new Usage("p.A", "p.B"), new Usage("p.B", "p.A")), map.usages());
    }

    @Test
    void a_file_that_cannot_be_parsed_is_skipped_counted_among_the_files_and_left_out_of_the_size() {
        final String broken = SourceFixtures.INVOICE;
        final InMemorySourceTree tree = InMemorySourceTree.of(SourceFixtures.ordersWithTwoTypes())
                .with(broken, "package com.acme.shop.modules.orders;\npublic class Invoice { void f( { }\n");

        final Measurement measurement = coherence.measure(tree, Profiles.minimal());

        assertEquals(new DataQuality(2, List.of(new SkippedFile(broken, "syntax error at line 2")), 0.0, 0.0),
                measurement.quality());
        assertEquals(new Size(25, 1), measurement.components().get(0).size());
    }
}
