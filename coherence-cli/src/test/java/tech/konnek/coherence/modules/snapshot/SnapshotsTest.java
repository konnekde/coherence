package tech.konnek.coherence.modules.snapshot;

import tech.konnek.coherence.*;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;

import java.util.*;
import java.util.stream.*;

import static org.junit.jupiter.api.Assertions.*;

class SnapshotsTest {

    private static final String UNDER_ORDERS = "src/main/java/com/acme/shop/modules/orders/";

    private static final String ORDERS_PACKAGE = "package com.acme.shop.modules.orders;\n";

    private final Snapshots snapshots = SnapshotsFactory.snapshots();

    private Snapshot take(Map<String, String> files) {
        return snapshots.take(InMemorySourceTree.of(files), Profiles.minimal());
    }

    @Test
    void top_level_types_and_physical_lines_are_counted_and_nested_types_are_not() {
        final Snapshot snapshot = take(SourceFixtures.ordersWithTwoTypes());

        assertEquals(List.of(25, 15), snapshot.files().stream().map(ParsedFile::lines).toList());
        assertEquals(List.of("com.acme.shop.modules.orders.Orders", "com.acme.shop.modules.orders.Invoice"),
                snapshot.files().stream().flatMap(file -> file.types().stream()).map(ParsedType::name).toList());
    }

    @Test
    void a_type_declared_over_12_lines_has_12_lines_with_the_comments_inside_and_not_the_file_around_it() {
        final Snapshot snapshot = take(Map.of("pom.xml", "<project/>", UNDER_ORDERS + "A.java", ORDERS_PACKAGE + """
                import java.util.List;

                /** The orders. */
                public class A {
                    // a comment inside
                    int a;
                    int b;
                    int c;
                    int d;
                    int e;
                    int f;
                    int g;
                    int h;
                    int i;
                }
                class B {}
                """));

        assertEquals(List.of(12, 1), snapshot.files().get(0).types().stream().map(ParsedType::lines).toList());
    }

    static Stream<Arguments> modernSyntax() {
        return Stream.of(
                Arguments.of("a record", "public record Order(int id) {}"),
                Arguments.of("a sealed interface",
                        "public sealed interface Order permits Order.Open { record Open() implements Order {} }"),
                Arguments.of("a pattern switch", """
                        public class Order {
                            String f(Object o) {
                                return switch (o) { case Integer i -> "integer"; default -> "other"; };
                            }
                        }"""),
                Arguments.of("a text block",
                        "public class Order {\n    String s = \"\"\"\n        hello\n        \"\"\";\n}"),
                Arguments.of("an unnamed pattern variable (Java 22)", """
                        public class Order {
                            String f(Object o) {
                                return switch (o) { case Integer _ -> "integer"; default -> "other"; };
                            }
                        }"""));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("modernSyntax")
    void modern_java_syntax_is_measured_and_not_skipped(String syntax, String declaration) {
        final Snapshot snapshot = take(Map.of("pom.xml", "<project/>",
                UNDER_ORDERS + "Order.java", ORDERS_PACKAGE + declaration + "\n"));

        assertEquals(List.of("com.acme.shop.modules.orders.Order"),
                snapshot.files().stream().flatMap(file -> file.types().stream()).map(ParsedType::name).toList(),
                syntax);
        assertEquals(List.of(), snapshot.skipped(), syntax);
    }

    static Stream<Arguments> usedTypeNames() {
        return Stream.of(
                Arguments.of("a field", "public class A { B b; }", Set.of("B")),
                Arguments.of("a parameter", "public class A { void f(B b) {} }", Set.of("B")),
                Arguments.of("a cast", "public class A { void f() { var b = (B) null; } }", Set.of("B")),
                Arguments.of("a supertype", "public class A extends B {}", Set.of("B")),
                Arguments.of("an object creation", "public class A { void f() { new B(); } }", Set.of("B")),
                Arguments.of("a return type", "public class A { B f() { return null; } }", Set.of("B")),
                Arguments.of("a local variable", "public class A { void f() { B b = null; } }", Set.of("B")),
                Arguments.of("an annotation", "@B public class A {}", Set.of("B")),
                Arguments.of("a qualified name", "public class A { x.y.B b; }", Set.of("x.y.B")),
                Arguments.of("a type argument", "public class A { java.util.List<B> b; }",
                        Set.of("java.util.List", "B")),
                Arguments.of("a method type parameter", "public class A { <T> T f(T t) { return t; } }", Set.of()),
                Arguments.of("a class type parameter", "public class A<T extends B> { T t; }", Set.of("B")),
                Arguments.of("a nested type and the type itself", "public class A { class B {} B b; A.B c; A d; }",
                        Set.of()),
                Arguments.of("a method reference on a variable",
                        "public class A { void f() { run(secrets::masked); } }", Set.of()),
                Arguments.of("a method reference on a field of a variable",
                        "public class A { void f() { run(secrets.inner::masked); } }", Set.of()),
                Arguments.of("a method reference on a type", "public class A { void f() { run(String::valueOf); } }",
                        Set.of("String")),
                Arguments.of("a constructor reference", "public class A { void f() { run(Orders::new); } }",
                        Set.of("Orders")),
                Arguments.of("a method reference on a qualified type",
                        "public class A { void f() { run(x.y.Orders::new); } }", Set.of("x.y.Orders")));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("usedTypeNames")
    void the_type_names_a_type_uses_are_listed_without_its_own_nested_types_and_type_parameters(String where,
            String declaration, Set<String> names) {
        final Snapshot snapshot = take(Map.of("pom.xml", "<project/>",
                UNDER_ORDERS + "A.java", ORDERS_PACKAGE + declaration + "\n"));

        assertEquals(names, snapshot.files().get(0).types().get(0).referencedNames(), where);
    }

    static Stream<Arguments> relatedTypes() {
        return Stream.of(
                Arguments.of("a class extending a type and implementing two",
                        "public class A extends B implements C, x.D {}", Set.of("B", "C", "x.D"), Set.of()),
                Arguments.of("an interface extending two", "public interface A extends B, C {}", Set.of("B", "C"),
                        Set.of()),
                Arguments.of("an enum implementing one", "public enum A implements B { ONE }", Set.of("B"), Set.of()),
                Arguments.of("a record implementing one", "public record A(int id) implements B {}", Set.of("B"),
                        Set.of()),
                Arguments.of("a supertype with a type argument", "public class A extends B<C> {}", Set.of("B"),
                        Set.of()),
                Arguments.of("a nested type extending one", "public class A { class N extends M {} }", Set.of("M"),
                        Set.of("N")),
                Arguments.of("the member types of every kind, one level down",
                        "public class A { class B { class C {} } interface D {} enum E { ONE } record F() {} }",
                        Set.of(), Set.of("B", "D", "E", "F")),
                Arguments.of("a local class and an anonymous class",
                        "public class A { void f() { class L {} new B() {}; } }", Set.of(), Set.of()));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("relatedTypes")
    void the_supertypes_of_a_type_and_its_nested_types_and_its_member_types_are_listed(String where,
            String declaration, Set<String> supertypes, Set<String> memberTypes) {
        final Snapshot snapshot = take(Map.of("pom.xml", "<project/>",
                UNDER_ORDERS + "A.java", ORDERS_PACKAGE + declaration + "\n"));

        final ParsedType type = snapshot.files().get(0).types().get(0);
        assertEquals(supertypes, type.supertypes(), where);
        assertEquals(memberTypes, type.memberTypes(), where);
    }

    static Stream<Arguments> kindsOfType() {
        return Stream.of(
                Arguments.of("an interface", "public interface A {}", true),
                Arguments.of("an annotation type", "public @interface A {}", true),
                Arguments.of("a class", "public class A {}", false),
                Arguments.of("an enum", "public enum A { ONE }", false),
                Arguments.of("a record", "public record A(int id) {}", false));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("kindsOfType")
    void an_interface_and_an_annotation_type_are_interfaces_and_the_other_kinds_are_classes(String kind,
            String declaration, boolean isInterface) {
        final Snapshot snapshot = take(Map.of("pom.xml", "<project/>",
                UNDER_ORDERS + "A.java", ORDERS_PACKAGE + declaration + "\n"));

        assertEquals(isInterface, snapshot.files().get(0).types().get(0).isInterface(), kind);
    }

    @Test
    void a_file_belongs_to_the_module_of_the_nearest_pom_above_it() {
        final Snapshot snapshot = take(Map.of("pom.xml", "<project/>", "lower/pom.xml", "<project/>",
                "lower/" + UNDER_ORDERS + "Lower.java", ORDERS_PACKAGE + "public class Lower {}\n",
                UNDER_ORDERS + "Root.java", ORDERS_PACKAGE + "public class Root {}\n"));

        assertEquals(Map.of("lower/" + UNDER_ORDERS + "Lower.java", "lower", UNDER_ORDERS + "Root.java", "."),
                snapshot.files().stream()
                        .collect(Collectors.toMap(ParsedFile::path, file -> file.location().module())));
    }

    @Test
    void exclusion_globs_and_excluded_modules_leave_out_exactly_the_named_files() {
        final InMemorySourceTree tree = InMemorySourceTree.of(Map.of("pom.xml", "<project/>",
                "api-client/pom.xml", "<project/>",
                UNDER_ORDERS + "Kept.java", ORDERS_PACKAGE + "class Kept {}\n",
                UNDER_ORDERS + "generated/Generated.java", ORDERS_PACKAGE + "class Generated {}\n",
                UNDER_ORDERS + "generated/Broken.java", ORDERS_PACKAGE + "class Broken { void f( { }\n",
                "api-client/" + UNDER_ORDERS + "Client.java", ORDERS_PACKAGE + "class Client {}\n"));

        final Snapshot snapshot = snapshots.take(tree, Profiles.excluding(List.of("**/generated/**"),
                List.of("api-client")));

        assertEquals(List.of(UNDER_ORDERS + "Kept.java"), snapshot.files().stream().map(ParsedFile::path).toList());
        assertEquals(List.of(), snapshot.skipped());
        assertEquals(Set.of("com.acme.shop.modules.orders.Generated", "com.acme.shop.modules.orders.Client"),
                snapshot.excluded().stream().map(ParsedType::name).collect(Collectors.toSet()));
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', textBlock = """
            com.acme.shop.modules.orders.db.internal | com.acme.shop.modules.orders | db
            com.acme.shop.modules.orders.web         | com.acme.shop.modules.orders | unmapped
            com.acme.shop.modules.orders             | com.acme.shop.modules.orders | unmapped
            com.acme.shop.modules                    | com.acme.shop.modules        | unmapped
            com.acme.other.db                        | com.acme.other.db            | unmapped
            """)
    void a_files_package_decides_its_component_and_its_layer(String packageName, String component, String layer) {
        final String path = "src/main/java/" + packageName.replace('.', '/') + "/Type.java";

        final Snapshot snapshot = take(Map.of("pom.xml", "<project/>",
                path, "package " + packageName + ";\nclass Type {}\n"));

        assertEquals(new Location(".", component, null, layer), snapshot.files().get(0).location());
    }

    @Test
    void a_component_under_a_configured_group_prefix_carries_the_group_and_others_carry_none() {
        final InMemorySourceTree tree = InMemorySourceTree.of(Map.of("pom.xml", "<project/>",
                "src/main/java/com/acme/shop/legacy/Old.java", "package com.acme.shop.legacy;\nclass Old {}\n",
                "src/main/java/com/acme/shop/legacy/db/Dao.java", "package com.acme.shop.legacy.db;\nclass Dao {}\n",
                "src/main/java/com/acme/shop/orders/New.java", "package com.acme.shop.orders;\nclass New {}\n"));

        final Snapshot snapshot = snapshots.take(tree, Profiles.grouped(Map.of("com.acme.shop.legacy", "LEGACY")));

        assertEquals(Map.of("com.acme.shop.legacy", "LEGACY", "com.acme.shop.orders", "none"),
                snapshot.files().stream().collect(java.util.stream.Collectors.toMap(
                        file -> file.location().component(), file -> Objects.toString(file.location().group(), "none"),
                        (first, second) -> first)));
    }

    @Test
    void a_second_take_on_an_unchanged_blob_does_not_parse_it_again() {
        final String path = UNDER_ORDERS + "Order.java";
        final String blob = "9f8e7d6c";
        final Snapshot first = snapshots.take(new InMemorySourceTree().with("pom.xml", "<project/>")
                .with(path, blob, ORDERS_PACKAGE + "class Order {}\n"), Profiles.minimal());

        // a blob sha names its content, so a second text under the same sha can only show up if it was parsed again
        final Snapshot second = snapshots.take(new InMemorySourceTree().with("pom.xml", "<project/>")
                .with(path, blob, ORDERS_PACKAGE + "class Order {}\nclass Other {}\n"), Profiles.minimal());

        assertEquals(first.files(), second.files());
    }

    @Test
    void a_file_with_no_pom_above_it_is_skipped_with_the_reason_no_module() {
        final Snapshot snapshot = take(Map.of("lower/pom.xml", "<project/>",
                UNDER_ORDERS + "Orphan.java", ORDERS_PACKAGE + "public class Orphan {}\n"));

        assertEquals(List.of(new SkippedFile(UNDER_ORDERS + "Orphan.java", "no module")), snapshot.skipped());
        assertEquals(List.of(), snapshot.files());
    }

    @Test
    void a_path_under_a_source_root_is_located_by_the_package_its_folders_spell_without_reading_the_file() {
        final PathLocator locator = SnapshotsFactory.pathLocator(Profiles.minimal(), List.of("pom.xml"));

        assertEquals(Optional.of(new Location(".", "com.acme.shop.modules.orders", null, "unmapped")),
                locator.locate(UNDER_ORDERS + "Order.java"));
    }

    @Test
    void a_path_in_a_module_below_the_root_is_located_in_that_module() {
        final PathLocator locator = SnapshotsFactory.pathLocator(Profiles.minimal(),
                List.of("pom.xml", "billing/pom.xml"));

        assertEquals(Optional.of(new Location("billing", "com.acme.shop.modules.billing", null, "unmapped")),
                locator.locate("billing/src/main/java/com/acme/shop/modules/billing/Invoice.java"));
    }

    @Test
    void a_path_that_is_not_a_java_file_is_left_out_of_the_locations() {
        final PathLocator locator = SnapshotsFactory.pathLocator(Profiles.minimal(), List.of("pom.xml"));

        assertEquals(Optional.empty(), locator.locate(UNDER_ORDERS + "notes.md"));
    }

    @Test
    void a_java_file_outside_every_source_root_is_left_out_of_the_locations() {
        final PathLocator locator = SnapshotsFactory.pathLocator(Profiles.minimal(), List.of("pom.xml"));

        assertEquals(Optional.empty(), locator.locate("src/test/java/com/acme/shop/modules/orders/OrderTest.java"));
    }

    @Test
    void a_path_under_the_second_of_two_source_roots_is_located_too() {
        final PathLocator locator = SnapshotsFactory.pathLocator(
                Profiles.withSourceRoots("src/main/java", "src/extra/java"), List.of("pom.xml"));

        assertEquals(Optional.of(new Location(".", "com.acme.shop.modules.orders", null, "unmapped")),
                locator.locate("src/extra/java/com/acme/shop/modules/orders/Order.java"));
    }

    @Test
    void a_folder_that_only_ends_like_a_source_root_is_no_source_root() {
        final PathLocator locator = SnapshotsFactory.pathLocator(Profiles.minimal(), List.of("pom.xml"));

        assertEquals(Optional.empty(), locator.locate("mysrc/main/java/com/acme/shop/modules/orders/Order.java"));
    }

    @Test
    void a_file_directly_below_the_source_root_sits_in_the_default_package() {
        final PathLocator locator = SnapshotsFactory.pathLocator(Profiles.minimal(), List.of("pom.xml"));

        assertEquals(Optional.of(new Location(".", "", null, "unmapped")), locator.locate("src/main/java/Main.java"));
    }

    @Test
    void a_path_matching_an_excluded_glob_is_left_out_of_the_locations() {
        final PathLocator locator = SnapshotsFactory.pathLocator(
                Profiles.excluding(List.of("**/generated/**"), List.of()), List.of("pom.xml"));

        assertEquals(Optional.empty(), locator.locate(UNDER_ORDERS + "generated/Generated.java"));
        assertTrue(locator.locate(UNDER_ORDERS + "Order.java").isPresent());
    }

    @Test
    void a_path_in_an_excluded_module_or_in_no_module_is_left_out_of_the_locations() {
        final PathLocator locator = SnapshotsFactory.pathLocator(Profiles.excluding(List.of(), List.of("api-client")),
                List.of("api-client/pom.xml", "billing/pom.xml"));

        assertEquals(Optional.empty(),
                locator.locate("api-client/src/main/java/com/acme/shop/modules/orders/Client.java"));
        assertEquals(Optional.empty(), locator.locate(UNDER_ORDERS + "Orphan.java"));
        assertTrue(locator.locate("billing/src/main/java/com/acme/shop/modules/billing/Invoice.java").isPresent());
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', nullValues = "none", textBlock = """
            a syntax error | public class Broken { void f( { }   | syntax error at line 2
            0 bytes        |                                     | empty file
            """)
    void a_file_that_cannot_be_parsed_is_skipped_with_its_reason_and_the_others_are_measured(String defect,
                                                                                         String source,
                                                                                         String reason) {
        final String broken = UNDER_ORDERS + "Broken.java";

        final Snapshot snapshot = take(Map.of("pom.xml", "<project/>",
                UNDER_ORDERS + "Order.java", ORDERS_PACKAGE + "public class Order {}\n",
                broken, Objects.toString(source, "").isBlank() ? "" : ORDERS_PACKAGE + source + "\n"));

        assertEquals(List.of(new SkippedFile(broken, reason)), snapshot.skipped(), defect);
        assertEquals(List.of(UNDER_ORDERS + "Order.java"), snapshot.files().stream().map(ParsedFile::path).toList(),
                defect);
    }
}
