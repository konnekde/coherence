package tech.konnek.coherence.modules.profile;

import tech.konnek.coherence.*;
import tech.konnek.coherence.ProfileFixtures.Mistake;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class ProfileFactoryTest {

    @TempDir
    private Path dir;

    private Path write(String json) throws IOException {
        return Files.writeString(dir.resolve("coherence.json"), json);
    }

    @Test
    void a_minimal_profile_loads() throws IOException {
        final Profile expected = new Profile("coherence.json",
                "sha256:891ca93ecfe678f2c252cc45cf34b452eac223d3fb1e7f6733aeeca7a870f450",
                new Scan(List.of("src/main/java"), List.of("**/generated/**"), List.of("api-client")),
                new Components(List.of(new ComponentRule("com.acme.shop.modules", 1)), List.of("internal"),
                        Map.of("com.acme.shop.legacy", "LEGACY")),
                new Roles(Map.of("db", List.of("db", "persistence"))),
                new Families(Map.of("database", Map.of(
                        "jpa", new Family(List.of(new ImportPrefix("jakarta.persistence")), Set.of("db"),
                                "our standard"),
                        "jdbc", new Family(List.of(new ImportPrefix("java.sql")), Set.of(), "the old way")))),
                List.of(), new SuppressionMarkers(List.of("SuppressWarnings")), Map.of(), new Hubs(Set.of()),
                ScoreMode.WORST, 20);

        assertEquals(expected, ProfileFactory.load(write(ProfileFixtures.MINIMAL)));
    }

    @Test
    void the_outlier_limit_is_read_as_written() throws IOException {
        final Profile profile = ProfileFactory.load(write(ProfileFixtures.withOutlierComponents(
                ProfileFixtures.MINIMAL, "5")));

        assertEquals(5, profile.outlierComponents());
    }

    @ParameterizedTest
    @MethodSource("tech.konnek.coherence.ProfileFixtures#mistakes")
    void a_profile_with_a_mistake_is_refused_with_what_is_at_fault(Mistake mistake) throws IOException {
        final Path file = write(mistake.json());

        final ProfileException refusal = assertThrows(ProfileException.class, () -> ProfileFactory.load(file));

        assertEquals(mistake.causeIn(file.toString()), refusal.getMessage());
        assertEquals(mistake.next(), refusal.next());
    }

    @Test
    void an_unknown_field_in_the_scan_section_is_refused_with_the_section() throws IOException {
        final Path file = write(ProfileFixtures.MINIMAL.replace("\"source_roots\"",
                "\"colour\": \"red\", \"source_roots\""));

        final ProfileException refusal = assertThrows(ProfileException.class, () -> ProfileFactory.load(file));

        assertEquals(file + ": section \"scan\" has the unknown field \"colour\"", refusal.getMessage());
        assertEquals("remove the field", refusal.next());
    }

    @Test
    void every_matcher_kind_and_the_intended_mixes_load() throws IOException {
        final Path file = write(ProfileFixtures.MINIMAL.replace(
                "\"matchers\": [{\"import_prefix\": \"java.sql\"}]",
                "\"matchers\": [{\"annotation\": \"Entity\"}, {\"method_call\": \"Thread.ofVirtual\"}, "
                        + "{\"path_glob\": \"**/db/**\"}, {\"import_prefix\": \"java.sql\"}]")
                .replace("\"families\"", "\"intentional\": [{\"component\": \"com.acme.shop.modules.reports\", "
                        + "\"concern\": \"database\", \"families\": [\"jpa\", \"jdbc\"]}], \"families\""));

        final Profile profile = ProfileFactory.load(file);

        assertEquals(List.of(new AnnotationName("Entity"), new MethodCall("Thread.ofVirtual"),
                        new PathGlob("**/db/**"), new ImportPrefix("java.sql")),
                profile.families().waysByJob().get("database").get("jdbc").matchers());
        assertEquals(List.of(new Intentional("com.acme.shop.modules.reports", "database", List.of("jpa", "jdbc"))),
                profile.intentional());
    }

    @Test
    void a_suppressions_list_is_read_as_written() throws IOException {
        final Profile profile = ProfileFactory.load(write(ProfileFixtures.MINIMAL.replace("\"roles\"",
                "\"suppressions\": [\"%s\", \"%s\"], \"roles\"".formatted(SuppressionWords.NO_PMD,
                        SuppressionWords.CHECKSTYLE_OFF))));

        assertEquals(new SuppressionMarkers(List.of(SuppressionWords.NO_PMD, SuppressionWords.CHECKSTYLE_OFF)),
                profile.suppressions());
    }

    @Test
    void the_maxima_section_is_read_as_written_with_numbers_and_off_kept_as_text() throws IOException {
        final Profile profile = ProfileFactory.load(write(ProfileFixtures.MINIMAL.replace("\"roles\"",
                "\"maxima\": {\"normalized_entropy\": 0.5, \"suppressions_per_kloc\": \"off\", "
                        + "\"fan_out_p90\": 5, \"reach_p90_normalized\": \"off\"}, \"roles\"")));

        assertEquals(Map.of("normalized_entropy", "0.5", "suppressions_per_kloc", "off", "fan_out_p90", "5",
                "reach_p90_normalized", "off"), profile.maxima());
    }

    @ParameterizedTest(name = "the score mode {0} is read as {1}")
    @CsvSource({"worst,WORST", "mean,MEAN"})
    void the_score_mode_is_read_as_written(String written, ScoreMode expected) throws IOException {
        assertEquals(expected, ProfileFactory.load(write(ProfileFixtures.withScore(ProfileFixtures.MINIMAL, written)))
                .score());
    }

    @Test
    void a_profile_without_a_score_mode_scores_by_the_worst_component() throws IOException {
        assertEquals(ScoreMode.WORST, ProfileFactory.load(write(ProfileFixtures.MINIMAL)).score());
    }

    @Test
    void the_types_declared_as_hubs_are_read_as_written() throws IOException {
        final Profile profile = ProfileFactory.load(write(ProfileFixtures.MINIMAL.replace("\"roles\"",
                "\"hubs\": [\"com.acme.shop.Util\", \"com.acme.shop.Clock\"], \"roles\"")));

        assertEquals(new Hubs(Set.of("com.acme.shop.Util", "com.acme.shop.Clock")), profile.hubs());
    }

    @Test
    void a_matcher_that_is_not_exactly_one_kind_is_refused() throws IOException {
        final Path file = write(ProfileFixtures.MINIMAL.replace("{\"import_prefix\": \"java.sql\"}",
                "{\"import_prefix\": \"java.sql\", \"annotation\": \"Entity\"}"));

        final ProfileException refusal = assertThrows(ProfileException.class, () -> ProfileFactory.load(file));

        assertEquals(file + ": way \"jdbc\" has a matcher that is not exactly one of import_prefix, annotation, "
                + "method_call and path_glob", refusal.getMessage());
        assertEquals("give each matcher exactly one of them", refusal.next());
    }

    @Test
    void the_same_import_prefix_in_two_different_jobs_loads() throws IOException {
        final Path file = write(ProfileFixtures.MINIMAL.replace("\"families\": {", """
                "families": {"reporting": {"sql": {"matchers": [{"import_prefix": "java.sql"}],
                                                   "rationale": "reports read with plain sql"}},
                """));

        final Profile profile = ProfileFactory.load(file);

        assertEquals(Set.of("database", "reporting"), profile.families().waysByJob().keySet());
    }
}
