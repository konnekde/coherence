package tech.konnek.coherence.modules.cli.internal;

import tech.konnek.coherence.*;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import java.util.stream.StreamSupport;

import static org.junit.jupiter.api.Assertions.*;

class ValidateCommandTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-17T00:00:00Z"), ZoneOffset.UTC);

    private static final String SHOP = "src/main/java/com/acme/shop/modules/";

    @TempDir
    private Path repoDir;

    @TempDir
    private Path workDir;

    private final ByteArrayOutputStream out = new ByteArrayOutputStream();

    private final ByteArrayOutputStream err = new ByteArrayOutputStream();

    private int run(String... args) {
        return CommandRun.run(args, new PrintStream(out, true, StandardCharsets.UTF_8),
                new PrintStream(err, true, StandardCharsets.UTF_8),
                new Environment("git", false, CLOCK, new CancelSignal()));
    }

    private Path reports() {
        return workDir.resolve("coherence-out");
    }

    private Path profile() throws IOException {
        return Files.writeString(workDir.resolve("coherence.json"), ProfileFixtures.MINIMAL);
    }

    private String stdout() {
        return out.toString(StandardCharsets.UTF_8);
    }

    private String stderr() {
        return err.toString(StandardCharsets.UTF_8);
    }

    /**
     * Four components of 12 types each in the first change, then one new type in one of them with each change up to
     * the 30th; every third change is a fix.
     */
    private FixtureRepo commitFourComponents(int changes) {
        final FixtureRepo repo = FixtureRepo.init(repoDir).write("pom.xml", "<project/>");
        for (final String component : List.of("a", "b", "c", "d")) {
            for (int number = 1; number <= 12; number++) {
                final boolean jpa = number % 3 != 0;
                repo.write("%s%s/db/T%d.java".formatted(SHOP, component, number),
                        "package com.acme.shop.modules.%s.db;\nimport %s;\npublic class T%d {}\n".formatted(component,
                                jpa ? "jakarta.persistence.Entity" : "java.sql.Connection", number));
            }
        }
        repo.commit("feat: the shop");
        for (int change = 2; change <= changes; change++) {
            repo.write("%s%s/Added%d.java".formatted(SHOP, List.of("a", "b", "c", "d").get(change % 4), change),
                    "package com.acme.shop.modules.%s;\npublic class Added%d {}\n".formatted(
                            List.of("a", "b", "c", "d").get(change % 4), change))
                    .commit(change % 3 == 0 ? "fix: change " + change : "feat: change " + change);
        }
        return repo;
    }

    private int history() throws IOException {
        return run("history", "--repo", repoDir.toString(), "--profile", profile().toString(), "--out",
                reports().toString(), "--every", "10");
    }

    private int validate(String... more) throws IOException {
        final List<String> args = new ArrayList<>(List.of("validate", "--repo", repoDir.toString(), "--profile",
                profile().toString(), "--out", reports().toString()));
        args.addAll(List.of(more));
        return run(args.toArray(String[]::new));
    }

    private JsonNode validation() throws IOException {
        return new ObjectMapper().readTree(reports().resolve("validation.json").toFile());
    }

    private static List<String> texts(JsonNode array, String field) {
        return StreamSupport.stream(array.spliterator(), false).map(node -> node.path(field).asText()).toList();
    }

    @Test
    void validate_writes_validation_json_and_validation_html_and_sums_up_the_verdicts() throws IOException {
        commitFourComponents(30);
        assertEquals(0, history(), stderr());
        out.reset();

        final int exitCode = validate("--history", reports().resolve("history.json").toString());

        assertEquals(0, exitCode, stderr());
        assertEquals("wrote " + reports().resolve("validation.json") + "\nwrote " + reports().resolve("validation.html")
                + "\nwrote " + reports().resolve("coherence.css")
                + "\n8 measures: 0 supported, 0 weak, 0 unsupported, 8 insufficient data\n", stdout());
        assertFalse(Files.exists(reports().resolve("graph.svg")));
        final JsonNode measures = validation().path("measures");
        assertEquals(List.of("size", "degree", "mix", "cross-family reach", "reach", "change spread", "suppressions",
                "migrations"), texts(measures, "measure"));
        assertEquals(List.of("4", "4", "4", "4", "4", "4", "4", "4"), texts(measures, "n"));
        assertEquals(List.of("insufficient data", "insufficient data", "insufficient data", "insufficient data",
                "insufficient data", "insufficient data", "insufficient data", "insufficient data"),
                texts(measures, "cross_sectional"));
        final String page = Files.readString(reports().resolve("validation.html"));
        for (final String measure : texts(measures, "measure")) {
            assertTrue(page.contains("<td>" + measure), measure);
        }
        assertTrue(page.contains("<li>supported: n &gt;= 8"), page);
    }

    @Test
    void validation_json_gives_no_verdict_over_time_for_a_measure_with_four_components_and_three_samples()
            throws IOException {
        commitFourComponents(30);
        assertEquals(0, history(), stderr());

        assertEquals(0, validate(), stderr());

        final JsonNode mix = StreamSupport.stream(validation().path("measures").spliterator(), false)
                .filter(measure -> measure.path("measure").asText().equals("mix")).findFirst().orElseThrow();
        assertEquals("insufficient data", mix.path("longitudinal").asText());
    }

    @Test
    void validate_reads_history_json_from_the_output_folder_unless_history_names_another_file() throws IOException {
        commitFourComponents(30);
        assertEquals(0, history(), stderr());
        final Path history = Files.createDirectory(workDir.resolve("old")).resolve("history.json");
        Files.copy(reports().resolve("history.json"), history);
        Files.delete(reports().resolve("history.json"));
        final Path fresh = workDir.resolve("fresh");

        assertEquals(0, run("validate", "--repo", repoDir.toString(), "--profile", profile().toString(), "--out",
                fresh.toString(), "--history", history.toString()), stderr());
        Files.copy(history, reports().resolve("history.json"));
        assertEquals(0, validate(), stderr());

        assertTrue(Files.isRegularFile(fresh.resolve("validation.json")));
        assertTrue(Files.isRegularFile(reports().resolve("validation.json")));
    }

    @Test
    void a_second_validate_run_replaces_validation_json_and_validation_html() throws IOException {
        commitFourComponents(30);
        assertEquals(0, history(), stderr());
        Files.writeString(reports().resolve("validation.json"), "old");
        Files.writeString(reports().resolve("validation.html"), "old");

        assertEquals(0, validate(), stderr());

        assertEquals(8, validation().path("measures").size());
        assertTrue(Files.readString(reports().resolve("validation.html")).startsWith("<!DOCTYPE html>"));
    }

    @Test
    void validate_reads_the_changes_up_to_the_newest_commit_of_its_history_and_not_a_repository_that_moved_on()
            throws IOException {
        final FixtureRepo repo = commitFourComponents(30);
        assertEquals(0, history(), stderr());
        assertEquals(0, validate(), stderr());
        final String first = Files.readString(reports().resolve("validation.json"))
                + Files.readString(reports().resolve("validation.html"));
        assertTrue(first.contains("\"unavailable_reason\": \"too few components\""), first);
        for (int change = 31; change <= 55; change++) {
            repo.write(SHOP + "a/Added" + change + ".java", "package com.acme.shop.modules.a;\npublic class Added"
                    + change + " {}\n").commit("wip " + change);
        }

        assertEquals(0, validate(), stderr());

        assertEquals(first, Files.readString(reports().resolve("validation.json"))
                + Files.readString(reports().resolve("validation.html")));
    }

    @Test
    void validate_refuses_an_output_folder_inside_the_measured_repository() throws IOException {
        commitFourComponents(30);
        assertEquals(0, history(), stderr());
        err.reset();
        out.reset();

        final int exitCode = run("validate", "--repo", repoDir.toString(), "--profile", profile().toString(), "--out",
                repoDir.resolve("out").toString(), "--history", reports().resolve("history.json").toString());

        assertEquals(2, exitCode);
        assertEquals("cause: --out lies inside the measured repository\nnext: choose a directory outside it\n",
                stderr());
        assertEquals("", stdout());
        assertFalse(Files.exists(repoDir.resolve("out")));
    }

    private void spoilHistory(String problem) throws IOException {
        final Path file = reports().resolve("history.json");
        final ObjectNode history = (ObjectNode) new ObjectMapper().readTree(file.toFile());
        switch (problem) {
            case "missing" -> Files.delete(file);
            case "not valid JSON" -> Files.writeString(file, "{\"schema_version\": ");
            case "of another schema_version" -> Files.writeString(file, history.put("schema_version", 99).toString());
            case "of another repository" -> Files.writeString(file, history.put("repository", "other").toString());
            case "of an unknown period" -> Files.writeString(file,
                    history.put("period", "weekly").without(List.of("every", "window")).toString());
            case "with an every but no window" -> Files.writeString(file, history.without("window").toString());
            case "with a window but no every" -> Files.writeString(file, history.without("every").toString());
            case "with an every of 0" -> Files.writeString(file, history.put("every", 0).toString());
            case "with an every of 1.5" -> Files.writeString(file, history.put("every", 1.5).toString());
            case "with an every as text" -> Files.writeString(file, history.put("every", "100").toString());
            case "naming both a period and an every" -> Files.writeString(file,
                    history.put("period", "week").toString());
            default -> Files.writeString(file, history.put("profile_hash", "sha256:other").toString());
        }
    }

    @ParameterizedTest(name = "a history file that is {0}")
    @CsvSource(delimiter = '|', value = {
            "missing|%s not found|run history first, or pass --history with the file",
            "not valid JSON|%s is not valid JSON|run history again",
            "of another schema_version|%s has schema_version 99, expected 1|"
                    + "run history again with the same tool version",
            "of another repository|%s was made from another repository|run history again on this repository",
            "of another profile|%s was made with another profile|run history again with this profile",
            "of an unknown period|%s names an unknown period: weekly|run history again with the same tool version",
            "with an every but no window|%s has an invalid every or window|"
                    + "run history again with the same tool version",
            "with a window but no every|%s has an invalid every or window|"
                    + "run history again with the same tool version",
            "with an every of 0|%s has an invalid every or window|run history again with the same tool version",
            "with an every of 1.5|%s has an invalid every or window|run history again with the same tool version",
            "with an every as text|%s has an invalid every or window|run history again with the same tool version",
            "naming both a period and an every|%s names both a period and every/window|"
                    + "run history again with the same tool version"})
    void validate_refuses_a_history_file_it_cannot_trust_and_writes_nothing(String problem, String cause,
            String next) throws IOException {
        commitFourComponents(30);
        assertEquals(0, history(), stderr());
        spoilHistory(problem);
        out.reset();

        final int exitCode = validate();

        assertEquals(4, exitCode, stderr());
        assertEquals("cause: " + cause.formatted(reports().resolve("history.json")) + "\nnext: " + next + "\n",
                stderr());
        assertEquals("", stdout());
        assertFalse(Files.exists(reports().resolve("validation.json")));
        assertFalse(Files.exists(reports().resolve("validation.html")));
    }

    @Test
    void validate_leaves_the_repository_and_an_earlier_validation_untouched_when_it_refuses() throws IOException {
        final FixtureRepo repo = commitFourComponents(30);
        assertEquals(0, history(), stderr());
        assertEquals(0, validate(), stderr());
        final String earlier = Files.readString(reports().resolve("validation.json"));
        final String status = repo.git("status", "--porcelain");
        spoilHistory("of another repository");
        err.reset();

        assertEquals(4, validate(), stderr());

        assertTrue(stderr().contains("next: run history again on this repository\n"), stderr());
        assertEquals(earlier, Files.readString(reports().resolve("validation.json")));
        assertEquals(status, repo.git("status", "--porcelain"));
    }

    @Test
    void validate_ends_with_exit_5_when_the_output_folder_cannot_be_written_and_leaves_no_file() throws IOException {
        commitFourComponents(30);
        assertEquals(0, history(), stderr());
        final Path blocker = Files.writeString(workDir.resolve("blocker"), "a file");
        err.reset();
        out.reset();

        final int exitCode = run("validate", "--repo", repoDir.toString(), "--profile", profile().toString(), "--out",
                blocker.resolve("out").toString(), "--history", reports().resolve("history.json").toString());

        assertEquals(5, exitCode, stderr());
        assertEquals("cause: cannot write to " + blocker.resolve("out")
                + "\nnext: choose an output folder you can write to\n", stderr());
        assertEquals("", stdout());
        assertTrue(Files.isRegularFile(blocker));
        assertEquals(List.of("blocker"), Files.list(workDir).map(file -> file.getFileName().toString())
                .filter(name -> name.startsWith("blocker")).toList());
    }
}
