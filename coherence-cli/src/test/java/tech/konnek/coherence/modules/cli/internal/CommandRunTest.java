package tech.konnek.coherence.modules.cli.internal;

import tech.konnek.coherence.*;
import tech.konnek.coherence.ProfileFixtures.Mistake;

import com.fasterxml.jackson.databind.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.nio.file.attribute.FileTime;
import java.time.*;
import java.util.*;
import java.util.stream.*;

import static org.junit.jupiter.api.Assertions.*;

class CommandRunTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-17T00:00:00Z"), ZoneOffset.UTC);

    @TempDir
    private Path repoDir;

    @TempDir
    private Path workDir;

    private final ByteArrayOutputStream out = new ByteArrayOutputStream();

    private final ByteArrayOutputStream err = new ByteArrayOutputStream();

    private int run(String... args) {
        return runWith("git", args);
    }

    private int runWith(String git, String... args) {
        return runIn(new Environment(git, false, CLOCK, new CancelSignal()), args);
    }

    private int runIn(Environment env, String... args) {
        return CommandRun.run(args, new PrintStream(out, true, StandardCharsets.UTF_8),
                new PrintStream(err, true, StandardCharsets.UTF_8), env);
    }

    private Path reports() {
        return workDir.resolve("coherence-out");
    }

    private String wrote(String... names) {
        return Arrays.stream(names).map(name -> "wrote " + reports().resolve(name))
                .collect(Collectors.joining("\n"));
    }

    private FixtureRepo commitTwoTypes() {
        final FixtureRepo repo = FixtureRepo.init(repoDir);
        SourceFixtures.ordersWithTwoTypes().forEach(repo::write);
        return repo.commit("two types");
    }

    private Path profile(String json) throws IOException {
        return Files.writeString(workDir.resolve("coherence.json"), json);
    }

    private int measure(Path profile) {
        return run("measure", "--repo", repoDir.toString(), "--profile", profile.toString(), "--out",
                reports().toString());
    }

    private String stdout() {
        return out.toString(StandardCharsets.UTF_8);
    }

    private String stderr() {
        return err.toString(StandardCharsets.UTF_8);
    }

    private static final String FAR_OUT = "\"fan_out_p90\": 50, \"fan_in_p90\": 50, \"reach_p90_normalized\": 5, "
            + "\"cross_family_reach\": 5";

    private static final String MAXIMA = "{\"normalized_entropy\": 0.50, \"suppressions_per_kloc\": 5.00, "
            + FAR_OUT + "}";

    private FixtureRepo shop(int jpaTypes, int jdbcTypes, int billingSuppressions) {
        final FixtureRepo repo = FixtureRepo.init(repoDir);
        SourceFixtures.checkShop(jpaTypes, jdbcTypes, billingSuppressions).forEach(repo::write);
        return repo;
    }

    private FixtureRepo commitShop(int jpaTypes, int jdbcTypes, int billingSuppressions) {
        return shop(jpaTypes, jdbcTypes, billingSuppressions).commit("the shop");
    }

    private int check(Path profile, String... more) {
        final List<String> args = new ArrayList<>(List.of("check", "--repo", repoDir.toString(), "--profile",
                profile.toString(), "--out", reports().toString()));
        args.addAll(List.of(more));
        return run(args.toArray(String[]::new));
    }

    @Test
    void check_over_both_maxima_lists_the_components_worst_first_exits_7_and_still_writes_the_report()
            throws IOException {
        commitShop(6, 2, 15);

        final int exitCode = check(profile(ProfileFixtures.withMaxima(MAXIMA)));

        assertEquals(7, exitCode, stderr());
        assertEquals(wrote("report.json", "index.html", "graph.svg", "coherence.css") + """

                Coherence check failed: score 1.62 > 1.00 (worst; mean 1.50)
                  com.acme.shop.modules.orders   normalized entropy 0.81 > 0.50  (database, layer db)
                  com.acme.shop.modules.billing  suppressions per 1000 lines 7.50 > 5.00  (whole component)
                """, stdout());
        assertEquals("", stderr());
        assertTrue(Files.isRegularFile(reports().resolve("report.json")));
        assertTrue(Files.isRegularFile(reports().resolve("index.html")));
    }

    @Test
    void check_without_a_maximum_for_suppressions_lists_only_orders_and_ends_with_the_no_maximum_line()
            throws IOException {
        commitShop(6, 2, 15);

        final int exitCode = check(profile(ProfileFixtures.withMaxima(
                "{\"normalized_entropy\": 0.50, " + FAR_OUT + "}")));

        assertEquals(7, exitCode, stderr());
        assertTrue(stdout().endsWith("""
                Coherence check failed: score 1.62 > 1.00 (worst; mean 0.02)
                  com.acme.shop.modules.orders  normalized entropy 0.81 > 0.50  (database, layer db)
                no maximum: suppressions per 1000 lines
                """), stdout());
    }

    private FixtureRepo commitScoredShop() {
        final FixtureRepo repo = FixtureRepo.init(repoDir);
        SourceFixtures.scoredShop().forEach(repo::write);
        return repo.commit("the scored shop");
    }

    private String lastLineOfStdout() {
        final String[] lines = stdout().split("\n");
        return lines[lines.length - 1];
    }

    @Test
    void measure_ends_its_summary_with_the_project_score_worst_and_mean() throws IOException {
        commitScoredShop();

        final int exitCode = measure(profile(ProfileFixtures.withMaxima(MAXIMA)));

        assertEquals(0, exitCode, stderr());
        assertEquals("3 components, 10 files, 0 skipped (0.0%), reliable, score 1.62 (worst; mean 0.71)",
                lastLineOfStdout());
    }

    private static final String FAN_IN_TWO = "{\"fan_in_p90\": 2}";

    private FixtureRepo magnetShop() {
        final FixtureRepo repo = FixtureRepo.init(repoDir);
        SourceFixtures.magnetShop().forEach(repo::write);
        return repo;
    }

    private List<String> classListRows(String heading) throws IOException {
        final List<String> page = Files.readAllLines(reports().resolve("index.html"));
        final List<String> fromHeading = page.subList(page.indexOf("<h2>" + heading + "</h2>"), page.size());
        return fromHeading.subList(0, fromHeading.indexOf("</table>")).stream()
                .filter(line -> line.matches("<tr[^>]*><td data-sort=\"\\d+\">.*")).toList();
    }

    @Test
    void measure_lists_the_magnet_first_under_used_by_the_most_classes_and_the_classes_using_it_under_uses_the_most()
            throws IOException {
        magnetShop().commit("the magnet shop");

        final int exitCode = measure(profile(ProfileFixtures.withMaxima(FAN_IN_TWO)));

        assertEquals(0, exitCode, stderr());
        assertEquals(List.of("<tr class=\"over\"><td data-sort=\"1\">1</td>"
                + "<td>com.<wbr>acme.<wbr>shop.<wbr>modules.<wbr>orders.<wbr>Json</td>"
                + "<td>com.<wbr>acme.<wbr>shop.<wbr>modules.<wbr>orders</td>"
                + "<td data-sort=\"3\">3</td>"
                + "<td data-sort=\"3\" class=\"over\">3 &gt; 2"
                + "<span class=\"visually-hidden\"> (over the maximum)</span></td>"
                + "<td data-sort=\"1.50\" class=\"over\">1.50"
                + "<span class=\"visually-hidden\"> (over the maximum)</span></td><td>no</td><td>no</td></tr>"),
                classListRows("Used by the most classes"));
        assertEquals(List.of("A", "B", "C"), classListRows("Uses the most classes").stream()
                .map(row -> row.replace("<wbr>", "").replaceAll("<[^>]*>", "|").split("\\|+")[2])
                .map(name -> name.replace("com.acme.shop.modules.orders.", "")).toList());
    }

    @Test
    void check_over_a_fan_in_maximum_names_the_component_and_exits_7() throws IOException {
        magnetShop().commit("the magnet shop");

        final int exitCode = check(profile(ProfileFixtures.withMaxima(FAN_IN_TWO)));

        assertEquals(7, exitCode, stderr());
        assertTrue(stdout().contains("""
                Coherence check failed: score 1.50 > 1.00 (worst; mean 1.50)
                  com.acme.shop.modules.orders  fan-in p90 3 > 2  (whole component)
                """), stdout());
        assertEquals("", stderr());
    }

    @Test
    void a_file_that_fails_to_parse_adds_no_fan_in_and_is_counted_as_skipped() throws IOException {
        magnetShop().write("src/main/java/com/acme/shop/modules/orders/Broken.java",
                "package com.acme.shop.modules.orders;\npublic class Broken { Json json; void f( { }\n")
                .commit("the magnet shop and a broken file");

        final int exitCode = measure(profile(ProfileFixtures.withMaxima(FAN_IN_TWO)));

        assertEquals(0, exitCode, stderr());
        assertTrue(classListRows("Used by the most classes").get(0).contains("3 &gt; 2"));
        assertTrue(stdout().contains("1 skipped"), stdout());
    }

    @Test
    void check_in_worst_mode_under_every_maximum_exits_0_and_ends_with_the_passed_score_line() throws IOException {
        commitScoredShop();

        final int exitCode = check(profile(ProfileFixtures.withMaxima(
                "{\"normalized_entropy\": 0.90, \"suppressions_per_kloc\": 8.00, " + FAR_OUT + "}")));

        assertEquals(0, exitCode, stderr());
        assertEquals("Coherence check passed: score 0.94 <= 1.00 (worst; mean 0.41)", lastLineOfStdout());
    }

    @Test
    void check_with_every_maximum_off_exits_0_and_says_no_maximum_is_set() throws IOException {
        commitScoredShop();

        final int exitCode = check(profile(ProfileFixtures.withMaxima("{\"normalized_entropy\": \"off\", "
                + "\"suppressions_per_kloc\": \"off\", \"fan_out_p90\": \"off\", \"reach_p90_normalized\": \"off\", "
                + "\"cross_family_reach\": \"off\"}")));

        assertEquals(0, exitCode, stderr());
        assertEquals("Coherence check passed: no maximum set", lastLineOfStdout());
    }

    @Test
    void check_in_mean_mode_under_1_00_exits_0_and_prints_the_components_over_a_maximum_as_warnings()
            throws IOException {
        commitScoredShop();

        final int exitCode = check(profile(ProfileFixtures.withScore(ProfileFixtures.withMaxima(MAXIMA), "mean")));

        assertEquals(0, exitCode, stderr());
        assertTrue(stdout().endsWith("""
                Coherence check passed: score 0.71 <= 1.00 (mean; worst 1.62)
                  com.acme.shop.modules.orders   normalized entropy 0.81 > 0.50  (database, layer db)
                  com.acme.shop.modules.billing  suppressions per 1000 lines 7.50 > 5.00  (whole component)
                """), stdout());
        assertEquals("", stderr());
    }

    @Test
    void check_in_mean_mode_above_1_00_exits_7_and_prints_nothing_on_stderr() throws IOException {
        commitShop(6, 2, 15);

        final int exitCode = check(profile(ProfileFixtures.withScore(ProfileFixtures.withMaxima(MAXIMA), "mean")));

        assertEquals(7, exitCode);
        assertTrue(stdout().contains("Coherence check failed: score 1.50 > 1.00 (mean; worst 1.62)\n"), stdout());
        assertEquals("", stderr());
    }

    private FixtureRepo commitCrossFamilyShop() {
        final FixtureRepo repo = FixtureRepo.init(repoDir);
        SourceFixtures.crossFamilyShop().forEach(repo::write);
        return repo.commit("the cross-family shop");
    }

    @Test
    void measure_writes_the_cross_family_reach_of_each_job_to_both_files_worst_first() throws IOException {
        commitCrossFamilyShop();

        final int exitCode = measure(profile(ProfileFixtures.withHttpJob(ProfileFixtures.MINIMAL)));

        assertEquals(0, exitCode, stderr());
        final String json = Files.readString(reports().resolve("report.json"));
        assertTrue(json.contains("""
                      "cross_family_reach": [
                        {
                          "concern": "database",
                          "edge_share": 0.0,
                          "share": 0.25
                        },
                        {
                          "concern": "http",
                          "edge_share": 1.0,
                          "share": 0.6
                        }
                      ],
                """), json);
        final List<String> page = Files.readAllLines(reports().resolve("index.html"));
        final int section = page.indexOf(
                "<h2>Cross-family reach (higher means more readers meet two ways of one job)</h2>");
        assertEquals(List.of("<tr><td>com.<wbr>acme.<wbr>shop.<wbr>modules.<wbr>orders</td><td>http</td>"
                        + "<td data-sort=\"0.60\">0.60</td>"
                        + "<td data-sort=\"1.00\">1.00</td></tr>",
                "<tr><td>com.<wbr>acme.<wbr>shop.<wbr>modules.<wbr>orders</td><td>database</td>"
                        + "<td data-sort=\"0.25\">0.25</td>"
                        + "<td data-sort=\"0.00\">0.00</td></tr>"),
                page.subList(section + 3, section + 5));
    }

    @Test
    void check_over_a_cross_family_reach_maximum_names_the_worst_job_of_the_component_and_exits_7()
            throws IOException {
        commitCrossFamilyShop();

        final int exitCode = check(profile(ProfileFixtures.withHttpJob(ProfileFixtures.withMaxima(
                "{\"normalized_entropy\": 5, \"suppressions_per_kloc\": 50, \"fan_out_p90\": 50, \"fan_in_p90\": 50, "
                        + "\"reach_p90_normalized\": 5, \"cross_family_reach\": 0.50}"))));

        assertEquals(7, exitCode, stderr());
        assertEquals(wrote("report.json", "index.html", "graph.svg", "coherence.css") + """

                Coherence check failed: score 1.20 > 1.00 (worst; mean 1.20)
                  com.acme.shop.modules.orders  cross-family reach 0.60 > 0.50  (http)
                """, stdout());
        assertEquals("", stderr());
    }

    @Test
    void check_refuses_a_cross_family_reach_maximum_that_is_text_with_exit_4_and_writes_nothing()
            throws IOException {
        commitCrossFamilyShop();
        final Path profile = profile(ProfileFixtures.withMaxima("{\"cross_family_reach\": \"x\"}"));

        final int exitCode = check(profile);

        assertEquals(4, exitCode);
        assertEquals("cause: " + profile + ": maximum \"cross_family_reach\" must be a number above 0 or off\n"
                + "next: write a number above 0 or off\n", stderr());
        assertFalse(Files.exists(reports()));
    }

    @Test
    void check_with_an_out_folder_inside_the_repository_exits_2_like_measure_and_writes_nothing()
            throws IOException {
        commitShop(6, 2, 15);
        final Path inside = repoDir.resolve("out");

        final int exitCode = run("check", "--repo", repoDir.toString(), "--profile",
                profile(ProfileFixtures.withMaxima(MAXIMA)).toString(), "--out", inside.toString());

        assertEquals(2, exitCode);
        assertEquals("cause: --out lies inside the measured repository\nnext: choose a directory outside it\n",
                stderr());
        assertFalse(Files.exists(inside));
    }

    @Test
    void check_under_every_maximum_exits_0_says_the_score_and_still_writes_the_report() throws IOException {
        commitShop(18, 2, 8);

        final int exitCode = check(profile(ProfileFixtures.withMaxima(MAXIMA)));

        assertEquals(0, exitCode, stderr());
        assertEquals(wrote("report.json", "index.html", "graph.svg", "coherence.css")
                + "\nCoherence check passed: score 0.94 <= 1.00 (worst; mean 0.80)\n", stdout());
        assertTrue(Files.isRegularFile(reports().resolve("report.json")));
        assertTrue(Files.isRegularFile(reports().resolve("index.html")));
    }

    @Test
    void check_strict_on_unreliable_data_exits_6_not_7_and_writes_nothing() throws IOException {
        final FixtureRepo repo = shop(6, 2, 15);
        for (int index = 0; index < 91; index++) {
            repo.write("src/main/java/com/acme/shop/modules/catalog/T%d.java".formatted(index), index < 3
                    ? "class T {" : "package com.acme.shop.modules.catalog;\nclass T%d {}\n".formatted(index));
        }
        repo.commit("the shop and a catalog");

        final int exitCode = check(profile(ProfileFixtures.withMaxima(MAXIMA)), "--strict");

        assertEquals(6, exitCode);
        assertEquals("", stdout());
        assertEquals("cause: 3 of 100 files cannot be read and --strict is set\n"
                + "next: fix or exclude the unreadable files, or run without --strict\n", stderr());
        assertFalse(Files.exists(reports()));
    }

    private int history(Environment env, Path profile, String... more) {
        final List<String> args = new ArrayList<>(List.of("history", "--repo", repoDir.toString(), "--profile",
                profile.toString(), "--out", reports().toString()));
        args.addAll(List.of(more));
        return runIn(env, args.toArray(String[]::new));
    }

    private int history(Path profile, String... more) {
        return history(new Environment("git", false, CLOCK, new CancelSignal()), profile, more);
    }

    private static String shortSha(FixtureRepo repo, int ordinal) {
        return repo.git("rev-list", "--first-parent", "--reverse", "HEAD").lines().toList().get(ordinal - 1)
                .substring(0, 7);
    }

    @Test
    void history_every_10_writes_both_files_shows_the_progress_and_ends_with_the_summary() throws IOException {
        final FixtureRepo repo = new ShopChanges(FixtureRepo.init(repoDir)).changes(19).withoutJava().changes(10)
                .repo();

        final int exitCode = history(new Environment("git", true, CLOCK, new CancelSignal()),
                profile(ProfileFixtures.MINIMAL), "--every", "10");

        assertEquals(0, exitCode, stderr());
        assertEquals("""
                3 samples, every 10 changes
                [1/3] %s (change #10)  measure  0.0s
                [2/3] %s (change #20)  measure  0.0s
                [3/3] %s (change #30)  measure  0.0s
                """.formatted(shortSha(repo, 10), shortSha(repo, 20), shortSha(repo, 30)), stderr());
        assertEquals(wrote("history.json", "history.html", "coherence.css")
                + "\n3 samples (2 ok, 1 empty), 0 stalled, 0 open\n", stdout());
        assertTrue(Files.isRegularFile(reports().resolve("history.json")));
        assertTrue(Files.isRegularFile(reports().resolve("history.html")));
        assertTrue(Files.isRegularFile(reports().resolve("coherence.css")));
        assertFalse(Files.exists(reports().resolve("graph.svg")));
    }

    @Test
    void history_every_10_window_10_writes_the_change_spread_of_the_windows_to_history_json() throws IOException {
        new ShopChanges(FixtureRepo.init(repoDir)).changes(25);

        final int exitCode = history(profile(ProfileFixtures.MINIMAL), "--every", "10", "--window", "10");

        assertEquals(0, exitCode, stderr());
        final JsonNode spread = new ObjectMapper().readTree(reports().resolve("history.json").toFile())
                .path("change_spread");
        assertEquals(List.of("1-10", "11-20", "21-25"), StreamSupport.stream(spread.spliterator(), false)
                .map(window -> window.path("from_ordinal").asInt() + "-" + window.path("to_ordinal").asInt()).toList());
        assertTrue(spread.get(2).path("partial").asBoolean());
    }

    @Test
    void history_without_window_reads_the_change_spread_in_windows_of_100_changes() throws IOException {
        new ShopChanges(FixtureRepo.init(repoDir)).changes(101);

        final int exitCode = history(profile(ProfileFixtures.MINIMAL), "--every", "101");

        assertEquals(0, exitCode, stderr());
        final JsonNode spread = new ObjectMapper().readTree(reports().resolve("history.json").toFile())
                .path("change_spread");
        assertEquals(List.of("1-100", "101-101"), StreamSupport.stream(spread.spliterator(), false)
                .map(window -> window.path("from_ordinal").asInt() + "-" + window.path("to_ordinal").asInt()).toList());
    }

    private static final Instant[] FOUR_CHANGES_IN_TWO_WEEKS = Stream.of("2026-03-02", "2026-03-04", "2026-03-17",
            "2026-03-18").map(day -> Instant.parse(day + "T10:00:00Z")).toArray(Instant[]::new);

    private List<String> sampleLabels() throws IOException {
        return StreamSupport.stream(new ObjectMapper().readTree(reports().resolve("history.json").toFile())
                .path("samples").spliterator(), false).map(sample -> sample.path("period").asText()).toList();
    }

    @Test
    void history_by_week_writes_one_sample_for_each_week_that_has_a_change() throws IOException {
        new ShopChanges(FixtureRepo.init(repoDir)).changesOn(FOUR_CHANGES_IN_TWO_WEEKS);

        final int exitCode = history(profile(ProfileFixtures.MINIMAL), "--period", "week");

        assertEquals(0, exitCode, stderr());
        assertEquals(List.of("2026-W10", "2026-W12"), sampleLabels());
    }

    private void assertRefused(int exitCode, String cause, String next) {
        assertEquals(2, exitCode);
        assertEquals("cause: %s\nnext: %s\n".formatted(cause, next), stderr());
        assertEquals("", stdout());
        assertFalse(Files.exists(reports()));
    }

    @ParameterizedTest(name = "--period \"{0}\"")
    @ValueSource(strings = {"weekly", "Week", "WEEK", "", " week"})
    void history_refuses_a_period_that_is_not_day_week_or_month(String period) throws IOException {
        new ShopChanges(FixtureRepo.init(repoDir)).changes(2);

        assertRefused(history(profile(ProfileFixtures.MINIMAL), "--period", period),
                "option --period must be day, week or month", "pass --period day, week or month");
    }

    private static final String COMBINED = "option --period cannot be combined with --every or --window";

    private static final String COMBINED_NEXT = "pass --period alone, or --every and --window";

    @ParameterizedTest(name = "--period week {0} {1}")
    @CsvSource({"--every,50", "--window,50", "--every,100"})
    void history_refuses_a_period_together_with_every_or_window_even_when_it_is_the_default(String option,
                                                                                           String number)
            throws IOException {
        new ShopChanges(FixtureRepo.init(repoDir)).changes(2);

        assertRefused(history(profile(ProfileFixtures.MINIMAL), "--period", "week", option, number), COMBINED,
                COMBINED_NEXT);
    }

    @Test
    void history_checks_the_period_before_the_combination_and_the_combination_before_the_numbers()
            throws IOException {
        new ShopChanges(FixtureRepo.init(repoDir)).changes(2);
        final Path profile = profile(ProfileFixtures.MINIMAL);

        assertRefused(history(profile, "--period", "weekly", "--every", "50"),
                "option --period must be day, week or month", "pass --period day, week or month");
        err.reset();
        assertRefused(history(profile, "--period", "week", "--every", "0"), COMBINED, COMBINED_NEXT);
    }

    @Test
    void history_refuses_the_period_given_twice_like_any_option_given_twice() throws IOException {
        new ShopChanges(FixtureRepo.init(repoDir)).changes(2);

        final int exitCode = history(profile(ProfileFixtures.MINIMAL), "--period", "week", "--period", "day");

        assertEquals(2, exitCode);
        assertTrue(stderr().endsWith("next: run --help to list the options\n"), stderr());
        assertEquals("", stdout());
        assertFalse(Files.exists(reports()));
    }

    @Test
    void history_of_a_shallow_clone_by_week_warns_and_samples_each_week_it_sees() throws IOException {
        final Instant[] eightChanges = Stream.of("2026-03-02", "2026-03-03", "2026-03-09", "2026-03-10", "2026-03-16",
                "2026-03-17", "2026-03-23", "2026-03-24").map(day -> Instant.parse(day + "T10:00:00Z"))
                .toArray(Instant[]::new);
        new ShopChanges(FixtureRepo.init(Files.createDirectory(workDir.resolve("origin")))).changesOn(eightChanges)
                .repo().shallowClone(repoDir, 5);

        final int exitCode = history(profile(ProfileFixtures.MINIMAL), "--period", "week");

        assertEquals(0, exitCode, stderr());
        assertEquals("warning: shallow clone; history sees only the last 5 changes\n", stderr());
        assertEquals(List.of("2026-W11", "2026-W12", "2026-W13"), sampleLabels());
    }

    @Test
    void history_without_period_every_or_window_samples_every_100_changes_and_reads_windows_of_100()
            throws IOException {
        new ShopChanges(FixtureRepo.init(repoDir)).changes(101);

        final int exitCode = history(profile(ProfileFixtures.MINIMAL));

        assertEquals(0, exitCode, stderr());
        final JsonNode json = new ObjectMapper().readTree(reports().resolve("history.json").toFile());
        assertEquals(List.of(100, 101), StreamSupport.stream(json.path("samples").spliterator(), false)
                .map(sample -> sample.path("ordinal").asInt()).toList());
        assertEquals(List.of(100, 101), StreamSupport.stream(json.path("change_spread").spliterator(), false)
                .map(window -> window.path("to_ordinal").asInt()).toList());
    }

    @Test
    void history_help_names_the_period_and_the_default_of_every_and_window() {
        assertEquals(0, run("history", "--help"), stderr());

        final String help = withoutSpaces(stdout());
        Stream.of("Measures every N-th change of the main line, or the last change of every day, week or month, and "
                        + "writes history.json and history.html.",
                "--period=<period> Measure the last change of every day, week or month instead.",
                "--every=<every> Measure every N-th change of the main line (default 100).",
                "--window=<window> Read the change spread over windows of N changes (default 100).")
                .forEach(line -> assertTrue(help.contains(withoutSpaces(line)), help));
    }

    private static String withoutSpaces(String text) {
        return text.replaceAll("\\s+", "");
    }

    @Test
    void history_of_a_shallow_clone_warns_on_stderr_with_the_number_of_changes_it_sees() throws IOException {
        new ShopChanges(FixtureRepo.init(Files.createDirectory(workDir.resolve("origin")))).changes(8).repo()
                .shallowClone(repoDir, 5);

        final int exitCode = history(profile(ProfileFixtures.MINIMAL));

        assertEquals(0, exitCode, stderr());
        assertEquals("warning: shallow clone; history sees only the last 5 changes\n", stderr());
        assertTrue(stdout().endsWith("1 samples (1 ok, 0 empty), 0 stalled, 0 open\n"), stdout());
    }

    @Test
    void history_refuses_an_output_folder_inside_the_measured_repository() throws IOException {
        new ShopChanges(FixtureRepo.init(repoDir)).changes(2);

        final int exitCode = run("history", "--repo", repoDir.toString(), "--profile",
                profile(ProfileFixtures.MINIMAL).toString(), "--out", repoDir.resolve("out").toString());

        assertEquals(2, exitCode);
        assertEquals("cause: --out lies inside the measured repository\nnext: choose a directory outside it\n",
                stderr());
        assertEquals("", stdout());
        assertFalse(Files.exists(repoDir.resolve("out")));
    }

    @ParameterizedTest(name = "{0} {1}")
    @CsvSource({"--every,0", "--every,-5", "--every,abc", "--window,0", "--window,-1", "--window,abc"})
    void history_refuses_an_every_or_a_window_that_is_not_a_whole_number_of_at_least_1(String option, String number)
            throws IOException {
        new ShopChanges(FixtureRepo.init(repoDir)).changes(2);

        final int exitCode = history(profile(ProfileFixtures.MINIMAL), option, number);

        assertEquals(2, exitCode);
        assertEquals("cause: option %s must be a whole number of at least 1\nnext: pass %s with a number such as 100\n"
                .formatted(option, option), stderr());
        assertEquals("", stdout());
        assertFalse(Files.exists(reports()));
    }

    @Test
    void history_with_an_unusable_outlier_limit_in_the_profile_exits_4_and_writes_nothing() throws IOException {
        new ShopChanges(FixtureRepo.init(repoDir)).changes(2);
        final Path profile = profile(ProfileFixtures.withOutlierComponents(ProfileFixtures.MINIMAL, "0"));

        final int exitCode = history(profile);

        assertEquals(4, exitCode);
        assertEquals("cause: %s: outlier_components must be a whole number of at least 1\n".formatted(profile)
                + "next: write a number such as 20 or remove the field\n", stderr());
        assertFalse(Files.exists(reports()));
    }

    @ParameterizedTest
    @ValueSource(strings = {"plain", "unknown-revision"})
    void history_ends_with_exit_3_and_the_cause_of_measure_for_an_unusable_repository(String kind)
            throws IOException {
        final Problem problem = arrange(kind);
        final List<String> args = new ArrayList<>(List.of("history", "--repo", problem.repo().toString(),
                "--profile", profile(ProfileFixtures.MINIMAL).toString(), "--out", reports().toString()));
        args.addAll(problem.extra());

        assertEquals(3, run(args.toArray(String[]::new)), stderr());
        assertEquals("cause: " + problem.cause() + "\nnext: " + problem.next() + "\n", stderr());
        assertFalse(Files.exists(reports()));
    }

    @Test
    void history_with_a_missing_profile_file_exits_4_with_the_cause_of_measure() {
        new ShopChanges(FixtureRepo.init(repoDir)).changes(2);
        final Path missing = workDir.resolve("nope.json");

        assertEquals(4, history(missing), stderr());
        assertEquals("cause: profile file " + missing + " not found\nnext: pass --profile with an existing file\n",
                stderr());
        assertFalse(Files.exists(reports()));
    }

    @Test
    void history_without_profile_or_out_exits_2_with_the_cause_of_measure() throws IOException {
        new ShopChanges(FixtureRepo.init(repoDir)).changes(2);

        assertEquals(2, run("history", "--repo", repoDir.toString(), "--out", reports().toString()), stderr());
        assertEquals("cause: option --profile is missing\nnext: pass --profile with the path of your coherence.json\n",
                stderr());
        err.reset();
        assertEquals(2, run("history", "--repo", repoDir.toString(), "--profile",
                profile(ProfileFixtures.MINIMAL).toString()), stderr());
        assertEquals("cause: option --out is missing\nnext: pass --out with a directory outside the repository\n",
                stderr());
    }

    @Test
    void history_exits_3_and_writes_nothing_when_git_fails_while_reading_the_change_log() throws IOException {
        new ShopChanges(FixtureRepo.init(repoDir)).changes(3);
        final Path failing = Files.writeString(workDir.resolve("failing-log-git"), """
                #!/bin/sh
                for argument in "$@"; do
                  if [ "$argument" = log ]; then echo "fatal: bad log" >&2; exit 128; fi
                done
                exec git "$@"
                """);
        assertTrue(failing.toFile().setExecutable(true));

        final int exitCode = history(new Environment(failing.toString(), false, CLOCK, new CancelSignal()),
                profile(ProfileFixtures.MINIMAL));

        assertEquals(3, exitCode, stderr());
        assertTrue(stderr().startsWith("cause: git failed: " + failing + " -C " + repoDir + " log"), stderr());
        assertTrue(stderr().endsWith(": fatal: bad log\nnext: check the repository with git fsck\n"), stderr());
        assertFalse(Files.exists(reports()));
    }

    @Test
    void history_exits_1_and_writes_nothing_when_git_prints_a_commit_time_that_is_not_a_number() throws IOException {
        new ShopChanges(FixtureRepo.init(repoDir)).changes(3);
        final Path odd = Files.writeString(workDir.resolve("odd-time-git"), """
                #!/bin/sh
                for argument in "$@"; do
                  if [ "$argument" = log ]; then printf '\\001%040d\\002soon\\002subject\\000' 0; exit 0; fi
                done
                exec git "$@"
                """);
        assertTrue(odd.toFile().setExecutable(true));

        final int exitCode = history(new Environment(odd.toString(), false, CLOCK, new CancelSignal()),
                profile(ProfileFixtures.MINIMAL));

        assertEquals(1, exitCode, stderr());
        assertTrue(stderr().startsWith("cause: cannot read the output of " + odd + " -C " + repoDir + " log"),
                stderr());
        assertTrue(stderr().endsWith("\nnext: check that the git on the PATH is a regular git\n"), stderr());
        assertEquals("", stdout());
        assertFalse(Files.exists(reports()));
    }

    @Test
    void history_exits_3_and_writes_nothing_when_no_sample_has_java_sources() throws IOException {
        final FixtureRepo repo = FixtureRepo.init(repoDir);
        for (int change = 1; change <= 30; change++) {
            repo.write("README.md", "change " + change).commit("change " + change);
        }

        final int exitCode = history(profile(ProfileFixtures.MINIMAL));

        assertEquals(3, exitCode, stderr());
        assertEquals("cause: no Java sources in any sample\n"
                + "next: name the folders that hold your code in the scan section of the profile\n", stderr());
        assertEquals("", stdout());
        assertFalse(Files.exists(reports()));
    }

    @Test
    void history_with_an_out_folder_that_cannot_be_written_exits_5_and_leaves_no_file() throws IOException {
        new ShopChanges(FixtureRepo.init(repoDir)).changes(3);
        final Path file = Files.writeString(workDir.resolve("a-file"), "not a folder");
        final Path blocked = file.resolve("reports");

        final int exitCode = run("history", "--repo", repoDir.toString(), "--profile",
                profile(ProfileFixtures.MINIMAL).toString(), "--out", blocked.toString());

        assertEquals(5, exitCode, stderr());
        assertEquals("cause: cannot write to " + blocked + "\nnext: choose an output folder you can write to\n",
                stderr());
        assertEquals("", stdout());
        assertFalse(Files.exists(blocked));
    }

    @Test
    void history_exits_6_and_writes_nothing_when_every_sample_failed() throws IOException {
        new ShopChanges(FixtureRepo.init(repoDir)).changes(3);
        final Path failing = Files.writeString(workDir.resolve("failing-tree-git"), """
                #!/bin/sh
                for argument in "$@"; do
                  if [ "$argument" = ls-tree ]; then echo "fatal: bad object" >&2; exit 128; fi
                done
                exec git "$@"
                """);
        assertTrue(failing.toFile().setExecutable(true));

        final int exitCode = history(new Environment(failing.toString(), false, CLOCK, new CancelSignal()),
                profile(ProfileFixtures.MINIMAL), "--every", "1");

        assertEquals(6, exitCode, stderr());
        assertEquals("cause: all 3 samples failed to measure\n"
                + "next: run measure on the newest commit to see the error\n", stderr());
        assertEquals("", stdout());
        assertFalse(Files.exists(reports()));
    }

    @Test
    void history_strict_exits_6_and_writes_nothing_when_one_sample_is_unreliable() throws IOException {
        final FixtureRepo repo = new ShopChanges(FixtureRepo.init(repoDir)).changes(2).repo();
        repo.write("src/main/java/com/acme/shop/modules/orders/Broken.java", "public class Broken { void f( { }")
                .commit("a file that does not parse");
        repo.git("rm", "--quiet", "src/main/java/com/acme/shop/modules/orders/Broken.java");
        repo.commit("remove it again");

        final int exitCode = history(profile(ProfileFixtures.MINIMAL), "--every", "1", "--strict");

        assertEquals(6, exitCode, stderr());
        assertEquals("cause: 1 of 4 samples are not reliable and --strict is set\n"
                + "next: fix or exclude the unreadable files, or run without --strict\n", stderr());
        assertEquals("", stdout());
        assertFalse(Files.exists(reports()));
    }

    @Test
    void ctrl_c_at_sample_5_exits_130_and_leaves_no_file() throws IOException {
        new ShopChanges(FixtureRepo.init(repoDir)).changes(6);
        final CancelSignal cancel = new CancelSignal();
        final ByteArrayOutputStream interrupting = new ByteArrayOutputStream() {
            @Override
            public synchronized void write(byte[] bytes, int offset, int length) {
                super.write(bytes, offset, length);
                if (toString(StandardCharsets.UTF_8).contains("[4/6]")) {
                    cancel.cancel();
                }
            }
        };

        final int exitCode = CommandRun.run(new String[] {"history", "--repo", repoDir.toString(), "--profile",
                profile(ProfileFixtures.MINIMAL).toString(), "--out", reports().toString(), "--every", "1"},
                new PrintStream(out, true, StandardCharsets.UTF_8),
                new PrintStream(interrupting, true, StandardCharsets.UTF_8),
                new Environment("git", true, CLOCK, cancel));

        final String shown = interrupting.toString(StandardCharsets.UTF_8);
        assertEquals(130, exitCode, shown);
        assertTrue(shown.endsWith("cause: interrupted\nnext: run the command again\n"), shown);
        assertFalse(shown.contains("[5/6]"), shown);
        assertEquals("", stdout());
        assertFalse(Files.exists(reports()));
    }

    @Test
    void history_leaves_the_measured_repository_as_it_was() throws IOException {
        final FixtureRepo repo = new ShopChanges(FixtureRepo.init(repoDir)).changes(3).repo();
        repo.write("src/main/java/com/acme/shop/modules/orders/Untracked.java", "class Untracked {}");
        final String status = repo.git("status", "--porcelain", "--ignored");
        final String head = repo.head();

        assertEquals(0, history(profile(ProfileFixtures.MINIMAL), "--every", "1"), stderr());

        assertEquals(status, repo.git("status", "--porcelain", "--ignored"));
        assertEquals(head, repo.head());
    }

    @Test
    void history_writes_no_progress_line_when_stderr_is_not_a_terminal() throws IOException {
        new ShopChanges(FixtureRepo.init(repoDir)).changes(3);

        assertEquals(0, history(profile(ProfileFixtures.MINIMAL), "--every", "1"), stderr());

        assertEquals("", stderr());
    }

    @Test
    void help_exits_zero_and_lists_the_measure_command() {
        assertEquals(0, run("--help"));
        assertTrue(stdout().contains("measure"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"measure", "check"})
    void the_help_of_a_measuring_command_shows_the_percent_sign_and_no_picocli_warning(String command) {
        final PrintStream jvmErr = System.err;
        final ByteArrayOutputStream warnings = new ByteArrayOutputStream();
        System.setErr(new PrintStream(warnings, true, StandardCharsets.UTF_8));
        try {
            assertEquals(0, run(command, "--help"));
        } finally {
            System.setErr(jvmErr);
        }

        assertTrue(stdout().contains("more than 2% of the"), stdout());
        assertEquals("", stderr());
        assertEquals("", warnings.toString(StandardCharsets.UTF_8));
    }

    @Test
    void measure_on_a_repository_of_two_types_writes_the_four_files_and_says_so() throws IOException {
        commitTwoTypes();

        final int exitCode = measure(profile(ProfileFixtures.MINIMAL));

        assertEquals(0, exitCode, stderr());
        assertEquals(wrote("report.json", "index.html", "graph.svg", "coherence.css")
                + "\n1 components, 2 files, 0 skipped (0.0%), reliable, score n/a\n", stdout());
        final String json = Files.readString(reports().resolve("report.json"));
        assertTrue(json.contains("\"name\": \"com.acme.shop.modules.orders\""), json);
        assertTrue(json.contains("\"types\": 2"), json);
        assertTrue(json.contains("\"generated_at\": \"2026-12-17T00:00:00Z\""), json);
        assertTrue(Files.readString(reports().resolve("index.html"))
                .contains("<td>com.<wbr>acme.<wbr>shop.<wbr>modules.<wbr>orders</td>"));
        assertTrue(Files.readString(reports().resolve("graph.svg"))
                .contains("data-name=\"com.acme.shop.modules.orders\""));
        assertTrue(Files.readString(reports().resolve("coherence.css")).contains("#2e3a8c"));
    }

    private FixtureRepo commitChainWithAnAmbiguousName() {
        final FixtureRepo repo = FixtureRepo.init(repoDir).write("pom.xml", "<project/>")
                .write("src/main/java/com/acme/shop/modules/billing/Dup.java",
                        "package com.acme.shop.modules.billing;\npublic class Dup {}\n")
                .write("src/main/java/com/acme/shop/modules/lib/Dup.java",
                        "package com.acme.shop.modules.lib;\npublic class Dup {}\n");
        final String[] uses = {"B", "C", "D", "E", "Dup"};
        for (int index = 0; index < 5; index++) {
            repo.write("src/main/java/com/acme/shop/modules/orders/%s.java".formatted("ABCDE".charAt(index)),
                    ("package com.acme.shop.modules.orders;\nimport com.acme.shop.modules.billing.*;\n"
                            + "import com.acme.shop.modules.lib.*;\npublic class %s { %s next; }\n")
                            .formatted("ABCDE".charAt(index), uses[index]));
        }
        return repo.commit("a chain of five");
    }

    @Test
    void measure_writes_the_reach_and_the_unresolved_names_of_a_chain_to_both_files() throws IOException {
        commitChainWithAnAmbiguousName();

        final int exitCode = measure(profile(ProfileFixtures.MINIMAL));

        assertEquals(0, exitCode, stderr());
        final String json = Files.readString(reports().resolve("report.json"));
        assertTrue(json.contains("\"reach\": {\n        \"p90\": 3,\n        \"p90_normalized\": 0.6\n      }"), json);
        assertTrue(json.contains("\"unresolved_references\": 0.2"), json);
        assertTrue(Files.readString(reports().resolve("index.html")).contains(
                "<tr><td>com.<wbr>acme.<wbr>shop.<wbr>modules.<wbr>orders</td><td data-sort=\"3\">3</td>"
                        + "<td data-sort=\"0.60\">0.60</td>"
                        + "<td data-sort=\"1\">1</td><td data-sort=\"20.0\">20.0%</td></tr>"));
    }

    @Test
    void a_suppress_warnings_annotation_is_counted_without_a_suppressions_list_in_the_profile() throws IOException {
        FixtureRepo.init(repoDir).write("pom.xml", "<project/>")
                .write(SourceFixtures.ORDERS, "package com.acme.shop.modules.orders;\n"
                        + SuppressionWords.ANNOTATION + "(\"unchecked\")\npublic class Orders {}\n")
                .commit("one suppression");

        final int exitCode = measure(profile(ProfileFixtures.MINIMAL));

        assertEquals(0, exitCode, stderr());
        assertTrue(Files.readString(reports().resolve("report.json")).contains("\"suppress_warnings\": 1"));
    }

    private void commitHundredFiles(int broken) {
        final FixtureRepo repo = FixtureRepo.init(repoDir).write("pom.xml", "<project/>");
        for (int index = 0; index < 100; index++) {
            final String component = index % 2 == 0 ? "orders" : "billing";
            repo.write("src/main/java/com/acme/shop/modules/%s/T%d.java".formatted(component, index),
                    index < broken ? "class T {" : "package com.acme.shop.modules.%s;\nclass T%d {}\n"
                            .formatted(component, index));
        }
        repo.commit("hundred files");
    }

    @Test
    void strict_on_unreliable_data_exits_6_and_writes_nothing() throws IOException {
        commitHundredFiles(3);

        final int exitCode = run("measure", "--repo", repoDir.toString(), "--profile",
                profile(ProfileFixtures.MINIMAL).toString(), "--out", reports().toString(), "--strict");

        assertEquals(6, exitCode);
        assertEquals("cause: 3 of 100 files cannot be read and --strict is set\n"
                + "next: fix or exclude the unreadable files, or run without --strict\n", stderr());
        assertFalse(Files.exists(reports()));
    }

    @ParameterizedTest
    @CsvSource({"--profile,pass --profile with the path of your coherence.json",
            "--out,pass --out with a directory outside the repository"})
    void a_left_out_option_ends_the_run_with_exit_2_and_leaves_no_file(String option, String next)
            throws IOException {
        commitTwoTypes();
        final Path profile = profile(ProfileFixtures.MINIMAL);
        final List<String> args = new ArrayList<>(List.of("measure", "--repo", repoDir.toString()));
        if (!"--profile".equals(option)) {
            args.addAll(List.of("--profile", profile.toString()));
        }
        if (!"--out".equals(option)) {
            args.addAll(List.of("--out", reports().toString()));
        }

        assertEquals(2, run(args.toArray(String[]::new)));
        assertEquals("cause: option " + option + " is missing\nnext: " + next + "\n", stderr());
        assertFalse(Files.exists(reports()));
    }

    @ParameterizedTest
    @CsvSource({"frobnicate,unknown command frobnicate,run --help to list the commands",
            "--verbose,unknown option --verbose,run --help to list the options"})
    void an_unknown_command_or_option_exits_2_with_cause_and_next(String unknown, String cause, String next) {
        final int exitCode = "frobnicate".equals(unknown) ? run(unknown) : run("measure", unknown);

        assertEquals(2, exitCode);
        assertEquals("cause: " + cause + "\nnext: " + next + "\n", stderr());
        assertEquals("", stdout());
    }

    @Test
    void an_option_without_its_value_exits_2_with_the_parsers_cause_and_a_next_line() {
        assertEquals(2, run("measure", "--rev"));
        assertTrue(stderr().startsWith("cause: Missing required parameter for option '--rev'"), stderr());
        assertTrue(stderr().endsWith("\nnext: run --help to list the options\n"), stderr());
    }

    @Test
    void an_out_folder_inside_the_repository_exits_2_and_writes_nothing() throws IOException {
        commitTwoTypes();
        final Path inside = repoDir.resolve("build/coherence");

        final int exitCode = run("measure", "--repo", repoDir.toString(), "--profile",
                profile(ProfileFixtures.MINIMAL).toString(), "--out", inside.toString());

        assertEquals(2, exitCode);
        assertEquals("cause: --out lies inside the measured repository\nnext: choose a directory outside it\n",
                stderr());
        assertFalse(Files.exists(inside));
    }

    private record Problem(Path repo, List<String> extra, String cause, String next) {
    }

    private static final String PASS_REPO = "pass --repo with the folder of a git repository";

    private Problem arrange(String kind) throws IOException {
        return switch (kind) {
            case "missing" -> new Problem(workDir.resolve("nope"), List.of(),
                    "repository folder %s does not exist".formatted(workDir.resolve("nope")), PASS_REPO);
            case "plain" -> new Problem(Files.createDirectory(workDir.resolve("plain")), List.of(),
                    "%s is not a git repository".formatted(workDir.resolve("plain")), PASS_REPO);
            case "empty" -> {
                FixtureRepo.init(repoDir);
                yield new Problem(repoDir, List.of(), "repository %s has no commit".formatted(repoDir),
                        "commit something or name another repository");
            }
            default -> {
                commitTwoTypes();
                yield new Problem(repoDir, List.of("--rev", "does-not-exist"),
                        "revision does-not-exist is not a commit in %s".formatted(repoDir),
                        "name a branch, tag or commit that exists");
            }
        };
    }

    @ParameterizedTest
    @ValueSource(strings = {"missing", "plain", "unknown-revision", "empty"})
    void a_repository_problem_ends_the_run_with_exit_3_and_leaves_no_file(String kind) throws IOException {
        final Problem problem = arrange(kind);
        final List<String> args = new ArrayList<>(List.of("measure", "--repo", problem.repo().toString(),
                "--profile", profile(ProfileFixtures.MINIMAL).toString(), "--out", reports().toString()));
        args.addAll(problem.extra());

        assertEquals(3, run(args.toArray(String[]::new)), stderr());
        assertEquals("cause: " + problem.cause() + "\nnext: " + problem.next() + "\n", stderr());
        assertFalse(Files.exists(reports()));
    }

    @ParameterizedTest
    @ValueSource(strings = {"does-not-exist", "--output=OUT/x", "HEAD^{tree}"})
    void a_revision_that_is_no_commit_exits_3_and_an_option_never_reaches_git(String revision) throws IOException {
        commitTwoTypes();
        final String named = revision.replace("OUT", workDir.toString());

        final int exitCode = run("measure", "--repo", repoDir.toString(), "--profile",
                profile(ProfileFixtures.MINIMAL).toString(), "--out", reports().toString(), "--rev=" + named);

        assertEquals(3, exitCode, stderr());
        assertEquals("cause: revision " + named + " is not a commit in " + repoDir
                + "\nnext: name a branch, tag or commit that exists\n", stderr());
        assertFalse(Files.exists(workDir.resolve("x")));
        assertFalse(Files.exists(reports()));
    }

    @Test
    void a_damaged_repository_exits_3_with_the_git_command_and_its_error_output() throws IOException {
        final String tree = commitTwoTypes().git("rev-parse", "HEAD^{tree}");
        Files.delete(repoDir.resolve(".git/objects").resolve(tree.substring(0, 2)).resolve(tree.substring(2)));

        final int exitCode = measure(profile(ProfileFixtures.MINIMAL));

        assertEquals(3, exitCode, stderr());
        assertTrue(stderr().startsWith("cause: git failed: git -C " + repoDir + " ls-tree"), stderr());
        assertTrue(stderr().endsWith("\nnext: check the repository with git fsck\n"), stderr());
        assertFalse(Files.exists(reports()));
    }

    @Test
    void a_missing_profile_file_exits_4_and_leaves_no_file() {
        commitTwoTypes();
        final Path missing = workDir.resolve("nope.json");

        final int exitCode = measure(missing);

        assertEquals(4, exitCode, stderr());
        assertEquals("cause: profile file " + missing + " not found\nnext: pass --profile with an existing file\n",
                stderr());
        assertFalse(Files.exists(reports()));
    }

    @Test
    void a_repository_without_java_sources_exits_3_and_names_the_roots_searched() throws IOException {
        FixtureRepo.init(repoDir).write("pom.xml", "<project/>").write("README.md", "hello").commit("no code");

        final int exitCode = measure(profile(ProfileFixtures.MINIMAL));

        assertEquals(3, exitCode, stderr());
        assertEquals("cause: no Java sources under the source roots src/main/java\n"
                + "next: name the folders that hold your code in the scan section of the profile\n", stderr());
        assertFalse(Files.exists(reports()));
    }

    @Test
    void a_git_that_prints_output_the_tool_cannot_read_exits_1_with_the_command() throws IOException {
        commitTwoTypes();
        final Path garbage = Files.writeString(workDir.resolve("garbage-git"), "#!/bin/sh\necho garbage\n");
        assertTrue(garbage.toFile().setExecutable(true));

        final int exitCode = runWith(garbage.toString(), "measure", "--repo", repoDir.toString(), "--profile",
                profile(ProfileFixtures.MINIMAL).toString(), "--out", reports().toString());

        assertEquals(1, exitCode, stderr());
        assertTrue(stderr().startsWith("cause: cannot read the output of " + garbage + " -C " + repoDir + " "),
                stderr());
        assertTrue(stderr().endsWith("\nnext: check that the git on the PATH is a regular git\n"), stderr());
        assertFalse(Files.exists(reports()));
    }

    @Test
    void without_git_the_run_exits_3_and_says_so() throws IOException {
        commitTwoTypes();

        final int exitCode = runWith(workDir.resolve("no-git").toString(), "measure", "--repo", repoDir.toString(),
                "--profile", profile(ProfileFixtures.MINIMAL).toString(), "--out", reports().toString());

        assertEquals(3, exitCode, stderr());
        assertEquals("cause: git not found\nnext: install git or add it to the PATH\n", stderr());
        assertFalse(Files.exists(reports()));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void progress_lines_appear_on_stderr_only_when_stderr_is_a_terminal(boolean terminal) throws IOException {
        commitTwoTypes();

        final int exitCode = runIn(new Environment("git", terminal, CLOCK, new CancelSignal()), "measure", "--repo",
                repoDir.toString(), "--profile", profile(ProfileFixtures.MINIMAL).toString(), "--out",
                reports().toString());

        assertEquals(0, exitCode);
        assertEquals(terminal ? "[read] 0 ms\n[parse] 0 ms\n[measure] 0 ms\n" : "", stderr());
    }

    @Test
    void an_out_folder_that_cannot_be_written_exits_5_and_leaves_no_file() throws IOException {
        commitTwoTypes();
        final Path file = Files.writeString(workDir.resolve("a-file"), "not a folder");
        final Path blocked = file.resolve("reports");

        final int exitCode = run("measure", "--repo", repoDir.toString(), "--profile",
                profile(ProfileFixtures.MINIMAL).toString(), "--out", blocked.toString());

        assertEquals(5, exitCode, stderr());
        assertEquals("cause: cannot write to " + blocked + "\nnext: choose an output folder you can write to\n",
                stderr());
        assertEquals("", stdout());
        assertFalse(Files.exists(blocked));
        assertFalse(Files.exists(blocked.resolve("graph.svg")));
        assertFalse(Files.exists(blocked.resolve("coherence.css")));
    }

    @Test
    void a_second_measure_replaces_graph_svg_and_coherence_css_and_leaves_no_temporary_file() throws IOException {
        commitTwoTypes();
        measure(profile(ProfileFixtures.MINIMAL));
        final FileTime old = FileTime.fromMillis(0);
        for (String name : List.of("graph.svg", "coherence.css")) {
            Files.setLastModifiedTime(reports().resolve(name), old);
        }

        final int exitCode = measure(profile(ProfileFixtures.MINIMAL));

        assertEquals(0, exitCode, stderr());
        for (String name : List.of("graph.svg", "coherence.css")) {
            assertNotEquals(old, Files.getLastModifiedTime(reports().resolve(name)), name);
        }
        try (Stream<Path> folder = Files.list(reports())) {
            assertEquals(Set.of("report.json", "index.html", "graph.svg", "coherence.css"),
                    folder.map(file -> file.getFileName().toString()).collect(Collectors.toSet()));
        }
    }

    @Test
    void a_cancelled_run_exits_130_and_leaves_no_file() throws IOException {
        commitTwoTypes();
        final CancelSignal cancel = new CancelSignal();
        cancel.cancel();

        final int exitCode = runIn(new Environment("git", false, CLOCK, cancel), "measure", "--repo",
                repoDir.toString(), "--profile", profile(ProfileFixtures.MINIMAL).toString(), "--out",
                reports().toString());

        assertEquals(130, exitCode, stderr());
        assertEquals("cause: interrupted\nnext: run the command again\n", stderr());
        assertFalse(Files.exists(reports()));
    }

    @Test
    void the_repository_is_unchanged_after_a_run() throws IOException {
        final FixtureRepo repo = commitTwoTypes();
        repo.write("src/main/java/com/acme/shop/modules/orders/Untracked.java", "class Untracked {}");
        final String status = repo.git("status", "--porcelain", "--ignored");
        final String head = repo.head();

        assertEquals(0, measure(profile(ProfileFixtures.MINIMAL)), stderr());

        assertEquals(status, repo.git("status", "--porcelain", "--ignored"));
        assertEquals(head, repo.head());
    }

    @Test
    void an_unexpected_failure_exits_1_with_a_cause_and_a_next_line() throws IOException {
        commitTwoTypes();
        final Path folder = Files.createDirectory(workDir.resolve("profile-is-a-folder"));

        final int exitCode = measure(folder);

        assertEquals(1, exitCode);
        assertTrue(stderr().startsWith("cause: "), stderr());
        assertTrue(stderr().endsWith("\nnext: report the problem with the cause above\n"), stderr());
        assertFalse(Files.exists(reports()));
    }

    @Test
    void the_readme_examples_run_with_the_exit_codes_the_readme_states() throws IOException {
        final FixtureRepo repo = commitTwoTypes();
        repo.write("src/main/java/com/acme/shop/modules/orders/Orders.java", "package com.acme.shop.modules.orders;\n"
                + "public class Orders {}\n").commit("second commit");
        final Path project = Path.of("..").toAbsolutePath().normalize();
        final List<String> examples = Files.readAllLines(project.resolve("README.md")).stream()
                .filter(line -> line.startsWith("coherence ")).toList();

        assertFalse(examples.isEmpty());
        for (String example : examples) {
            final String[] parts = example.substring("coherence ".length()).split("\\s+#\\s+exit\\s+");
            final List<String> args = new ArrayList<>();
            for (String token : parts[0].trim().split("\\s+")) {
                args.add(token.equals(".") ? repoDir.toString()
                        : token.startsWith("examples/") ? project.resolve(token).toString()
                        : token.startsWith("../") ? workDir.resolve(token.substring("../".length())).toString()
                        : token.startsWith("./") ? repoDir.resolve(token.substring("./".length())).toString()
                        : token);
            }
            out.reset();
            err.reset();

            assertEquals(Integer.parseInt(parts[1]), run(args.toArray(String[]::new)), example + "\n" + stderr());
        }
    }

    @Test
    void a_usage_error_wins_over_a_repository_problem_and_git_is_never_called() throws IOException {
        final Path called = workDir.resolve("called");
        final Path git = Files.writeString(workDir.resolve("fake-git"), "#!/bin/sh\ntouch '" + called + "'\n");
        assertTrue(git.toFile().setExecutable(true));

        final int exitCode = runWith(git.toString(), "measure", "--repo", workDir.resolve("missing").toString(),
                "--out", reports().toString());

        assertEquals(2, exitCode);
        assertTrue(stderr().startsWith("cause: option --profile is missing\n"), stderr());
        assertFalse(Files.exists(called));
    }

    @ParameterizedTest
    @CsvSource({"2,'2 components, 100 files, 2 skipped (2.0%), reliable, score n/a',true",
            "3,'2 components, 100 files, 3 skipped (3.0%), not reliable, score n/a',false"})
    void the_last_line_says_how_many_files_were_skipped_and_whether_the_measurement_is_reliable(int broken,
            String summary, boolean reliable) throws IOException {
        commitHundredFiles(broken);

        assertEquals(0, measure(profile(ProfileFixtures.MINIMAL)), stderr());

        final String[] lines = stdout().split("\n");
        assertEquals(summary, lines[lines.length - 1]);
        assertTrue(Files.readString(reports().resolve("report.json")).contains("\"reliable\": " + reliable));
    }

    @ParameterizedTest
    @MethodSource("tech.konnek.coherence.ProfileFixtures#mistakes")
    void a_broken_profile_ends_the_run_with_exit_4_and_leaves_no_file(Mistake mistake) throws IOException {
        commitTwoTypes();
        final Path profile = profile(mistake.json());

        final int exitCode = measure(profile);

        assertEquals(4, exitCode);
        assertEquals("cause: " + mistake.causeIn(profile.toString()) + "\nnext: " + mistake.next() + "\n", stderr());
        assertFalse(Files.exists(reports()));
    }
}
