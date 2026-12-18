package tech.konnek.coherence;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.*;
import com.tngtech.archunit.lang.*;

import java.util.*;
import java.util.function.BiPredicate;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.*;

@AnalyzeClasses(packages = "tech.konnek.coherence", importOptions = ImportOption.DoNotIncludeTests.class)
final class ModuleRulesTest {

    private static final String BASE = "tech.konnek.coherence";

    private static final String MODULES = BASE + ".modules.";

    private static final Set<String> RESERVED = Set.of("internal", "plugin");

    private ModuleRulesTest() {
    }

    @ArchTest
    static final ArchRule internal_is_named_only_from_inside_its_module =
            classes().that(areInInternal())
                    .should(beNamedOnly("from inside its module",
                            (from, to) -> modulePath(from).equals(modulePath(to))));

    @ArchTest
    static final ArchRule only_the_mojos_in_maven_internal_name_maven =
            noClasses().that().resideOutsideOfPackage(MODULES + "maven.internal")
                    .should().dependOnClassesThat().resideInAPackage("org.apache.maven..");

    @ArchTest
    static final ArchRule the_plugin_names_no_javaparser =
            noClasses().that().resideInAPackage(MODULES + "maven..")
                    .should().dependOnClassesThat().resideInAPackage("com.github.javaparser..");

    private static String modulePath(JavaClass javaClass) {
        final String name = javaClass.getPackageName() + ".";
        if (!name.startsWith(MODULES)) {
            return "";
        }
        return Arrays.stream(name.substring(MODULES.length()).split("\\."))
                .takeWhile(segment -> !RESERVED.contains(segment))
                .reduce((path, segment) -> path + "." + segment)
                .orElse("");
    }

    private static DescribedPredicate<JavaClass> areInInternal() {
        return DescribedPredicate.describe("are in an internal package",
                javaClass -> (javaClass.getPackageName() + ".").startsWith(
                        MODULES + modulePath(javaClass) + ".internal.") && !modulePath(javaClass).isEmpty());
    }

    private static ArchCondition<JavaClass> beNamedOnly(String by, BiPredicate<JavaClass, JavaClass> allowed) {
        return new ArchCondition<>("be named only " + by) {
            @Override
            public void check(JavaClass item, ConditionEvents events) {
                item.getDirectDependenciesToSelf().stream()
                        .filter(dependency -> !allowed.test(dependency.getOriginClass(), item))
                        .forEach(dependency -> events.add(SimpleConditionEvent.violated(item,
                                dependency.getDescription())));
            }
        };
    }
}
