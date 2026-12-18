package tech.konnek.coherence.modules.measure;

import tech.konnek.coherence.*;
import tech.konnek.coherence.modules.measure.internal.DefaultCoherence;
import tech.konnek.coherence.modules.profile.Profile;
import tech.konnek.coherence.modules.snapshot.*;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static tech.konnek.coherence.SuppressionWords.*;

class SuppressionDensityTest {

    private static final int KLOC = 1000;

    private static final String SUPPRESS_WARNINGS = "SuppressWarnings";

    private final Coherence coherence = MeasureFactory.coherence();

    private Suppressions measured(Profile profile, String afterPackage, int lines) {
        return coherence.measure(SourceFixtures.ordersFile(afterPackage, lines), profile).components().get(0)
                .suppressions();
    }

    @Test
    void each_value_of_a_suppress_warnings_annotation_counts_as_one_suppression() {
        final Suppressions suppressions = measured(Profiles.minimal(),
                ANNOTATION + "({\"unchecked\", \"rawtypes\"})\npublic class Orders {}", KLOC);

        assertEquals(new Suppressions(2.0, Map.of("suppress_warnings", 2)), suppressions);
    }

    @Test
    void a_component_of_0_lines_has_no_figure_per_1000_lines() {
        final Location location = new Location(".", "com.acme.shop.modules.orders", null, "unmapped");
        final Snapshots oneEmptyFile = (tree, profile, progress) -> new Snapshot(
                List.of(new ParsedFile("Orders.java", location, 0, List.of())), List.of(), List.of());

        final Measurement measurement = new DefaultCoherence(oneEmptyFile).measure(new InMemorySourceTree(),
                Profiles.minimal());

        assertEquals(new Suppressions(null, Map.of()), measurement.components().get(0).suppressions());
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = ';', value = {
            "fully qualified;@java.lang.SuppressWarnings(\"x\");1",
            "value written out;" + ANNOTATION + "(value = \"x\");1",
            "values written out as an array;" + ANNOTATION + "(value = {\"x\", \"y\"});2",
            "no value at all;" + ANNOTATION + ";0"})
    void the_written_forms_of_a_suppress_warnings_annotation_count_their_values(String form, String annotation,
                                                                              double values) {
        final Suppressions suppressions = measured(Profiles.minimal(), annotation + "\npublic class Orders {}", KLOC);

        assertEquals(values, suppressions.perKloc());
        assertEquals((int) values, suppressions.byKind().getOrDefault("suppress_warnings", 0), form);
    }

    @Test
    void a_marker_word_in_a_string_literal_or_a_text_block_is_not_counted() {
        final Suppressions suppressions = measured(Profiles.suppressing(NO_PMD), """
                public class Orders {
                    String s = "%1$s"; // %1$s
                    String t = \"""
                        %1$s
                        \""";
                }""".formatted(NO_PMD), KLOC);

        assertEquals(new Suppressions(1.0, Map.of("nopmd", 1)), suppressions);
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = ';', value = {"a line comment;// %s", "a block comment;/* %s */",
            "a Javadoc comment;/** %s */"})
    void a_comment_marker_is_counted_in_a_line_a_block_and_a_javadoc_comment(String kind, String comment) {
        final Suppressions suppressions = measured(Profiles.suppressing(NO_PMD),
                "public class Orders {\n    %s\n    int f;\n}".formatted(comment.formatted(NO_PMD)), KLOC);

        assertEquals(new Suppressions(1.0, Map.of("nopmd", 1)), suppressions);
    }

    @Test
    void a_comment_above_the_type_is_counted() {
        final Suppressions suppressions = measured(Profiles.suppressing(NO_PMD),
                "// %s\npublic class Orders {}".formatted(NO_PMD), KLOC);

        assertEquals(new Suppressions(1.0, Map.of("nopmd", 1)), suppressions);
    }

    @Test
    void only_the_markers_of_the_profile_list_are_counted() {
        final String source = "%s(\"x\")\npublic class Orders {\n    int f; // %s\n    // %s\n}"
                .formatted(ANNOTATION, NO_PMD, CHECKSTYLE_OFF);

        assertEquals(new Suppressions(2.0, Map.of("suppress_warnings", 1, "nopmd", 1)),
                measured(Profiles.suppressing(SUPPRESS_WARNINGS, NO_PMD), source, KLOC));
        assertEquals(new Suppressions(1.0, Map.of("checkstyle_off", 1)),
                measured(Profiles.suppressing(CHECKSTYLE_OFF), source, KLOC));
    }

    @Test
    void a_comment_marker_of_the_profile_list_is_counted_for_each_comment_that_holds_it() {
        final Suppressions suppressions = measured(Profiles.suppressing(SUPPRESS_WARNINGS, NO_PMD, CHECKSTYLE_OFF),
                SourceFixtures.SUPPRESSED, KLOC);

        assertEquals(new Suppressions(4.0, Map.of("suppress_warnings", 2, "nopmd", 1, "checkstyle_off", 1)),
                suppressions);
    }
}
