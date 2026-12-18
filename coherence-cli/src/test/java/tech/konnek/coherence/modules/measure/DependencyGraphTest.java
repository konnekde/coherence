package tech.konnek.coherence.modules.measure;

import tech.konnek.coherence.*;
import tech.konnek.coherence.modules.profile.Profile;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.time.Duration;
import java.util.*;
import java.util.stream.*;

import static org.junit.jupiter.api.Assertions.*;

class DependencyGraphTest {

    private final Coherence coherence = MeasureFactory.coherence();

    private ComponentMeasures component(OrdersTree tree, String name) {
        return coherence.measure(tree.tree(), Profiles.minimal()).components().stream()
                .filter(measured -> measured.name().endsWith(name)).findFirst().orElseThrow();
    }

    @Test
    void a_type_using_another_in_a_field_a_parameter_and_an_import_has_one_edge_to_it_and_its_fan_in_is_1() {
        final OrdersTree tree = new OrdersTree()
                .source("x", "A", """
                        import com.acme.shop.modules.billing.y.B;
                        public class A { B f; void m(B p) {} C c; }""")
                .source("x", "C", "public class C {}")
                .component("billing").source("y", "B", "public class B {}");

        final Degree orders = component(tree, "orders").degree();

        assertEquals(2, orders.fanOutMax());
        assertEquals(2, orders.fanOutP90());
        assertEquals(List.of(), orders.hubCandidates());
        assertEquals(1, component(tree, "billing").degree().fanInP90());
    }

    private Reach reachOf(String type, String... edges) {
        return reachOf(Profiles.minimal(), type, edges);
    }

    private Reach reachOf(Profile profile, String type, String... edges) {
        return coherence.measure(InMemorySourceTree.of(TypeGraph.files(edges)), profile).components()
                .stream().filter(measured -> measured.name().equals(TypeGraph.component(type))).findFirst()
                .orElseThrow().reach();
    }

    @Test
    void in_a_chain_of_five_types_the_first_reaches_the_next_three() {
        assertEquals(3, reachOf("A", "A->B", "B->C", "C->D", "D->E").p90());
    }

    @Test
    void the_reach_p90_of_a_component_follows_the_reach_of_its_types_and_is_divided_by_their_number() {
        final OrdersTree chain = new OrdersTree()
                .source("x", "A", "public class A { B b; }").source("x", "B", "public class B { C c; }")
                .source("x", "C", "public class C { D d; }").source("x", "D", "public class D { E e; }")
                .source("x", "E", "public class E {}");

        assertEquals(new Reach(3, 0.6), component(chain, "orders").reach());
    }

    private static String usingTargets(int count) {
        final StringBuilder source = new StringBuilder();
        final StringBuilder fields = new StringBuilder();
        for (int number = 1; number <= count; number++) {
            source.append("import com.acme.shop.modules.lib.y.T%d;\n".formatted(number));
            fields.append(" T%d f%d;".formatted(number, number));
        }
        return source + "public class U {" + fields + " }";
    }

    @Test
    void the_fan_out_p90_and_max_of_a_component_follow_the_fan_out_of_its_types() {
        final OrdersTree tree = new OrdersTree();
        for (final int count : new int[] {1, 2, 3, 4, 10}) {
            tree.source("x", "U" + count, usingTargets(count).replace("class U ", "class U" + count + " "));
        }
        tree.component("lib").types(10, "y", "T");

        final Degree orders = component(tree, "orders").degree();

        assertEquals(10, orders.fanOutP90());
        assertEquals(10, orders.fanOutMax());
    }

    private static final String A_PATH = "src/main/java/com/acme/shop/modules/orders/A.java";

    private record Scoping(String label, String code, List<String> others, List<String> used, boolean unresolved) {
    }

    static Stream<Scoping> scopingRows() {
        return Stream.of(
                new Scoping("a field, a parameter and an import of B, and C",
                        "import b.B;\nimport c.C;\npublic class A { B f; void m(B p) {} C g; }",
                        List.of("b.B", "c.C"), List.of("b", "c"), false),
                new Scoping("a wildcard import of the package of B",
                        "import x.y.*;\npublic class A { B b; }", List.of("x.y.B"), List.of("x.y"), false),
                new Scoping("a wildcard import of a JDK package",
                        "import java.util.*;\npublic class A { List<String> names; }", List.of(), List.of(), false),
                new Scoping("a name found in two wildcard-imported packages",
                        "import u1.*;\nimport u2.*;\npublic class A { Util u; }", List.of("u1.Util", "u2.Util"),
                        List.of(), true),
                new Scoping("a name found in the own package and in a wildcard-imported package",
                        "import u1.*;\npublic class A { Util u; }",
                        List.of("u1.Util", "com.acme.shop.modules.orders.Util"),
                        List.of("com.acme.shop.modules.orders"), false),
                new Scoping("a name in the own package", "public class A { B b; }",
                        List.of("com.acme.shop.modules.orders.B"), List.of("com.acme.shop.modules.orders"), false),
                new Scoping("a name of a wildcard-imported library package no source declares",
                        "import jakarta.persistence.*;\npublic class A { Entity e; }", List.of(), List.of(), false),
                new Scoping("a member type inherited from a JDK supertype",
                        "import java.util.Map;\npublic class A implements Map<String, String> { Entry e; }",
                        List.of(), List.of(), false),
                new Scoping("a name in neither the own package nor a wildcard-imported one",
                        "public class A { Missing m; }", List.of(), List.of(), false),
                new Scoping("an imported List and a List in the own package",
                        "import ext.List;\npublic class A { List l; }",
                        List.of("ext.List", "com.acme.shop.modules.orders.List"), List.of("ext"), false),
                new Scoping("a nested B and a B in the own package",
                        "public class A { class B {} B b; }", List.of("com.acme.shop.modules.orders.B"), List.of(),
                        false),
                new Scoping("B only in a comment and a string",
                        "import b.B;\n// B\npublic class A { String s = \"B\"; }", List.of("b.B"), List.of(), false),
                new Scoping("a static import of a member of Q", "import static p.Q.m;\npublic class A {}",
                        List.of("p.Q"), List.of("p"), false),
                new Scoping("itself in a field", "public class A { A a; }", List.of(), List.of(), false),
                new Scoping("B in a cast", "import b.B;\npublic class A { Object o; void f() { var b = (B) o; } }",
                        List.of("b.B"), List.of("b"), false),
                new Scoping("B as the supertype", "import b.B;\npublic class A extends B {}", List.of("b.B"),
                        List.of("b"), false),
                new Scoping("B created with new", "import b.B;\npublic class A { void f() { new B(); } }",
                        List.of("b.B"), List.of("b"), false),
                new Scoping("B as the return type", "import b.B;\npublic class A { B f() { return null; } }",
                        List.of("b.B"), List.of("b"), false),
                new Scoping("B in a local variable", "import b.B;\npublic class A { void f() { B b = null; } }",
                        List.of("b.B"), List.of("b"), false),
                new Scoping("B as an annotation", "import b.B;\n@B public class A {}", List.of("b.B"),
                        List.of("b"), false));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("scopingRows")
    void a_types_uses_become_edges_by_java_scoping_and_only_project_types_count(Scoping row) {
        final InMemorySourceTree tree = new InMemorySourceTree().with("pom.xml", "<project/>").with(A_PATH,
                "package com.acme.shop.modules.orders;\n" + row.code() + "\n");
        row.others().forEach(type -> tree.with("src/main/java/" + type.replace('.', '/') + ".java",
                "package %s;\npublic class %s {}\n".formatted(type.substring(0, type.lastIndexOf('.')),
                        type.substring(type.lastIndexOf('.') + 1))));

        assertUsed(coherence.measure(tree, Profiles.minimal()), row.used(), row.unresolved());
    }

    private static void assertUsed(Measurement measurement, List<String> used, boolean unresolved) {
        assertEquals(used.size(), measurement.components().stream()
                .filter(measured -> measured.name().equals("com.acme.shop.modules.orders")).findFirst()
                .orElseThrow().degree().fanOutMax());
        used.forEach(component -> assertEquals(1, measurement.components().stream()
                .filter(measured -> measured.name().equals(component)).findFirst().orElseThrow().degree()
                .fanInP90(), component));
        assertEquals(unresolved, measurement.quality().unresolvedReferences() > 0);
    }

    private record Nesting(String label, String code, Map<String, String> others, List<String> used,
                           boolean unresolved) {
    }

    static Stream<Nesting> nestingRows() {
        final String ordersComponent = "com.acme.shop.modules.orders";
        return Stream.of(
                new Nesting("a member type inherited from an implemented interface",
                        "import b.Base;\npublic class A implements Base { Owner o; }",
                        Map.of("b.Base", "public interface Base { class Owner {} }"), List.of("b"), false),
                new Nesting("a member type inherited by a nested type",
                        "import b.Base;\npublic class A { class N implements Base { Owner o; } }",
                        Map.of("b.Base", "public interface Base { class Owner {} }"), List.of("b"), false),
                new Nesting("a member type of a type imported on demand",
                        "import b.Outer.*;\npublic class A { Inner i; }",
                        Map.of("b.Outer", "public class Outer { static class Inner {} }"), List.of("b"), false),
                new Nesting("a member type of an explicitly imported type, imported itself",
                        "import b.Outer.Inner;\npublic class A { Inner i; }",
                        Map.of("b.Outer", "public class Outer { static class Inner {} }"), List.of("b"), false),
                new Nesting("a member type written with its owner, imported",
                        "import b.Outer;\npublic class A { Outer.Inner i; }",
                        Map.of("b.Outer", "public class Outer { static class Inner {} }"), List.of("b"), false),
                new Nesting("a member type written with its owner, of the own package",
                        "public class A { Outer.Inner i; }",
                        Map.of(ordersComponent + ".Outer", "public class Outer { static class Inner {} }"),
                        List.of(ordersComponent), false),
                new Nesting("a member type of a type that is neither a supertype nor imported",
                        "import b.*;\npublic class A { Inner i; }",
                        Map.of("b.Outer", "public class Outer { static class Inner {} }"), List.of(), false),
                new Nesting("a member type found in two types imported on demand",
                        "import b.One.*;\nimport b.Two.*;\npublic class A { Inner i; }",
                        Map.of("b.One", "public class One { static class Inner {} }",
                                "b.Two", "public class Two { static class Inner {} }"), List.of(), true));
    }

    @Test
    void a_member_type_inherited_through_two_supertypes_is_read_and_has_an_edge_to_its_owner() {
        final OrdersTree tree = new OrdersTree()
                .source("x", "A",
                        "import com.acme.shop.modules.billing.y.Mid;\npublic class A extends Mid { Owner o; }")
                .component("billing")
                .source("y", "Mid", "import com.acme.shop.modules.lib.z.Base;\npublic class Mid extends Base {}")
                .component("lib").source("z", "Base", "public class Base { public static class Owner {} }");

        assertEquals(2, component(tree, "orders").degree().fanOutMax());
        assertEquals(0.0, coherence.measure(tree.tree(), Profiles.minimal()).quality().unresolvedReferences());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("nestingRows")
    void a_member_type_is_read_through_the_supertypes_a_member_import_or_its_owner(Nesting row) {
        final InMemorySourceTree tree = new InMemorySourceTree().with("pom.xml", "<project/>").with(A_PATH,
                "package com.acme.shop.modules.orders;\n" + row.code() + "\n");
        row.others().forEach((type, declaration) -> tree.with("src/main/java/" + type.replace('.', '/') + ".java",
                "package %s;\n%s\n".formatted(type.substring(0, type.lastIndexOf('.')), declaration)));

        assertUsed(coherence.measure(tree, Profiles.minimal()), row.used(), row.unresolved());
    }

    @Test
    void a_component_has_its_own_unresolved_share_and_none_when_its_types_use_no_names() {
        final OrdersTree tree = new OrdersTree()
                .source("x", "A", """
                        import com.acme.shop.modules.billing.y.*;
                        import com.acme.shop.modules.lib.z.*;
                        public class A { X x; Y y; B b; }""")
                .source("x", "B", "public class B {}")
                .component("billing").source("y", "C", "public class C { D d; }").source("y", "D", "public class D {}")
                .source("y", "X", "public class X {}").source("y", "Y", "public class Y {}")
                .component("lib").source("z", "X", "public class X {}")
                .component("audit").source("w", "E", "public class E {}");

        assertEquals(1 / 3.0, component(tree, "orders").unresolvedReferences());
        assertEquals(0.0, component(tree, "billing").unresolvedReferences());
        assertNull(component(tree, "audit").unresolvedReferences());
        assertEquals(0.25, coherence.measure(tree.tree(), Profiles.minimal()).quality().unresolvedReferences());
    }

    private record Excluded(String label, String code, String path, String source) {
    }

    static Stream<Excluded> excludedRows() {
        return Stream.of(
                new Excluded("a type of an excluded folder in a wildcard-imported package",
                        "import x.*;\npublic class A { Gen g; }", "src/main/java/x/generated/Gen.java",
                        "package x;\npublic class Gen {}"),
                new Excluded("a type of an excluded folder, imported by name",
                        "import x.Gen;\npublic class A { Gen g; }", "src/main/java/x/generated/Gen.java",
                        "package x;\npublic class Gen {}"),
                new Excluded("a type of an excluded module in the own package",
                        "public class A { Client c; }", "api-client/" + A_PATH.replace("A.java", "Client.java"),
                        "package com.acme.shop.modules.orders;\npublic class Client {}"),
                new Excluded("a member type inherited from an excluded supertype",
                        "public class A implements Client { Owner o; }",
                        "api-client/" + A_PATH.replace("A.java", "Client.java"),
                        "package com.acme.shop.modules.orders;\npublic interface Client { class Owner {} }"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("excludedRows")
    void a_type_the_profile_excludes_is_known_by_name_but_makes_no_edge_and_is_not_measured(Excluded row) {
        final InMemorySourceTree tree = new InMemorySourceTree().with("pom.xml", "<project/>")
                .with("api-client/pom.xml", "<project/>")
                .with(A_PATH, "package com.acme.shop.modules.orders;\n" + row.code() + "\n")
                .with(row.path(), row.source())
                .with("src/main/java/x/generated/Broken.java", "package x;\npublic class Broken { void f( { }\n");

        final Measurement measurement = coherence.measure(tree,
                Profiles.excluding(List.of("**/generated/**"), List.of("api-client")));

        assertEquals(0.0, measurement.quality().unresolvedReferences());
        assertEquals(1, measurement.quality().files());
        assertEquals(List.of(), measurement.quality().skipped());
        assertEquals(List.of("com.acme.shop.modules.orders"),
                measurement.components().stream().map(ComponentMeasures::name).toList());
        assertEquals(List.of("com.acme.shop.modules.orders.A"),
                measurement.typeMap().types().stream().map(TypeNode::name).toList());
        assertEquals(List.of(), measurement.typeMap().usages());
    }

    @Test
    void a_type_counts_the_types_it_reaches_within_three_steps_once_each_and_never_itself() {
        final String[] diamond = {"A->B", "A->C", "B->D", "C->D", "D->E", "E->F"};
        final String[] cycle = {"B->C", "C->D", "D->B"};

        assertEquals(4, reachOf("A", diamond).p90());
        assertEquals(2, reachOf("D", diamond).p90());
        assertEquals(2, reachOf("B", cycle).p90());
    }

    @Test
    void a_declared_hub_counts_as_reached_but_the_walk_does_not_go_through_it() {
        final Profile hubbed = Profiles.withHubs(Profiles.minimal(), TypeGraph.component("H") + ".H");

        assertEquals(1, reachOf(hubbed, "A", "A->H", "H->X").p90());
        assertEquals(2, reachOf("A", "A->H", "H->X").p90());
    }

    @Test
    void a_new_dependency_on_a_type_outside_the_reach_makes_the_reach_grow() {
        assertEquals(3, reachOf("A", "A->B", "B->C", "C->D").p90());
        assertTrue(reachOf("A", "A->B", "B->C", "C->D", "A->Z").p90() >= 4);
    }

    @Test
    void a_project_of_1000_types_with_5_dependencies_each_is_walked_for_reach_within_10_seconds() {
        final String[] edges = IntStream.range(0, 1000).boxed()
                .flatMap(from -> IntStream.rangeClosed(1, 5).mapToObj(step -> "T%d->T%d".formatted(from,
                        (from + step * 37) % 1000)))
                .toArray(String[]::new);

        final Measurement measurement = assertTimeout(Duration.ofSeconds(10), () -> coherence
                .measure(InMemorySourceTree.of(TypeGraph.files(edges)), Profiles.minimal()));

        assertEquals(1000, measurement.components().size());
    }

    @Test
    void a_component_with_no_types_has_no_degree_and_no_reach() {
        final OrdersTree tree = new OrdersTree().component("empty").source("x", "Nothing", "");

        final ComponentMeasures empty = component(tree, "empty");

        assertEquals(new Degree(null, null, null, List.of()), empty.degree());
        assertEquals(new Reach(null, null), empty.reach());
    }

    private static OrdersTree projectOf120TypesWithUtilUsedBy30() {
        final OrdersTree tree = new OrdersTree().source("x", "Util", "public class Util { Base base; }")
                .source("x", "Base", "public class Base {}").component("lib");
        for (int number = 1; number <= 118; number++) {
            tree.source("y", "T" + number, number <= 30
                    ? "import com.acme.shop.modules.orders.x.Util;\npublic class T%d { Util util; }".formatted(number)
                    : "public class T%d {}".formatted(number));
        }
        return tree;
    }

    @Test
    void a_type_with_a_fan_in_above_the_99th_percentile_of_the_project_is_a_hub_candidate() {
        final OrdersTree project = projectOf120TypesWithUtilUsedBy30();

        assertEquals(List.of("com.acme.shop.modules.orders.x.Util"),
                component(project, "orders").degree().hubCandidates());
        assertEquals(List.of(), component(project, "lib").degree().hubCandidates());
    }

    @Test
    void listing_a_type_as_a_hub_candidate_changes_no_reach_or_degree_figure() {
        final ComponentMeasures lib = component(projectOf120TypesWithUtilUsedBy30(), "lib");

        assertEquals(new Reach(2, 2 / 118.0), lib.reach());
        assertEquals(new Degree(1, 1, 0, List.of()), lib.degree());
    }

    private double largestTangle(String... edges) {
        return coherence.measure(InMemorySourceTree.of(TypeGraph.files(edges)), Profiles.minimal()).quality()
                .largestSccShare();
    }

    @Test
    void the_largest_strongly_connected_set_is_a_share_of_all_the_types_of_the_project_and_a_lone_type_is_none() {
        assertEquals(0.6, largestTangle("A->B", "B->C", "C->D", "D->E", "E->F", "F->A", "G", "H", "I", "J"));
        assertEquals(0.0, largestTangle("A->B", "B->C", "C->D"));
    }
}
