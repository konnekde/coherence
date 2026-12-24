package tech.konnek.coherence.modules.history;

import tech.konnek.coherence.*;
import tech.konnek.coherence.modules.change.*;
import tech.konnek.coherence.modules.git.*;
import tech.konnek.coherence.modules.measure.MeasureFactory;
import tech.konnek.coherence.utils.Progress;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;

import java.io.IOException;
import java.nio.file.*;
import java.time.Instant;
import java.util.*;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.params.provider.Arguments.arguments;

class HistoryTest {

    private static final String PACKAGE = "com.acme.shop.modules.orders";

    private static final Instant WEEK_10 = Instant.parse("2026-03-02T10:00:00Z");

    private static final Instant WEEK_11 = Instant.parse("2026-03-09T10:00:00Z");

    private static final Instant WEEK_12 = Instant.parse("2026-03-17T10:00:00Z");

    @TempDir
    Path dir;

    /** A repository of this many changes; change n adds the type Orders<n> to the component orders. */
    private FixtureRepo changes(int count) {
        final FixtureRepo repo = FixtureRepo.init(dir).write("pom.xml", "<project/>");
        for (int ordinal = 1; ordinal <= count; ordinal++) {
            repo.write("src/main/java/%s/Orders%d.java".formatted(PACKAGE.replace('.', '/'), ordinal),
                    "package %s;\npublic class Orders%d {}\n".formatted(PACKAGE, ordinal)).commit("change " + ordinal);
        }
        return repo;
    }

    private static List<String> shasOf(FixtureRepo repo) {
        return repo.git("rev-list", "--first-parent", "--reverse", "HEAD").lines().toList();
    }

    private static HistoryOptions everyChanges(int every, int window) {
        return new HistoryOptions(new Sampling.EveryChanges(every, window), false);
    }

    private static HistoryResult sample(GitRepository git, int every) {
        return HistoryFactory.history(MeasureFactory.coherence()).sample(git, git.resolve("HEAD"),
                Profiles.minimal(), everyChanges(every, 100));
    }

    /** A repository whose changes each rewrite 20 types of orders to use jdbc in this many of them, jpa in the rest. */
    private FixtureRepo changesToJdbc(int... jdbcTypes) {
        final FixtureRepo repo = FixtureRepo.init(dir).write("pom.xml", "<project/>");
        for (int count : jdbcTypes) {
            for (int type = 1; type <= 20; type++) {
                repo.write("src/main/java/%s/db/Type%d.java".formatted(PACKAGE.replace('.', '/'), type),
                        "package %s.db;\nimport %s;\npublic class Type%d {}\n".formatted(PACKAGE,
                                type <= count ? "java.sql.Connection" : "jakarta.persistence.Entity", type));
            }
            repo.commit("jdbc in %d types".formatted(count));
        }
        return repo;
    }

    @Test
    void the_result_carries_the_stalled_switch_of_the_samples_it_took() {
        final FixtureRepo repo = changesToJdbc(12, 9, 6, 6, 6, 6);
        final GitRepository git = repo.repository();

        final HistoryResult result = HistoryFactory.history(MeasureFactory.coherence()).sample(git,
                git.resolve("HEAD"), Profiles.database(), everyChanges(1, 100));

        assertEquals(List.of(new Migration(3, PACKAGE, "database", "jdbc", MigrationState.STALLED, 4,
                new Commit(dir.getFileName().toString(), shasOf(repo).get(3)),
                List.of(60.0, 45.0, 30.0, 30.0, 30.0, 30.0))),
                result.migrations().stream()
                        .filter(migration -> migration.family().equals("jdbc") && migration.patience() == 3).toList());
    }

    @Test
    void thirty_changes_every_10_give_the_samples_10_20_and_30_with_the_shas_of_those_changes() {
        final FixtureRepo repo = changes(30);
        final List<String> shas = shasOf(repo);

        final HistoryResult result = sample(repo.repository(), 10);

        assertEquals(List.of(10, 20, 30), result.samples().stream().map(Sample::ordinal).toList());
        assertEquals(List.of(shas.get(9), shas.get(19), shas.get(29)),
                result.samples().stream().map(sample -> sample.commit().sha()).toList());
        assertEquals(List.of(10, 20, 30), result.samples().stream()
                .map(sample -> sample.components().get(0).size().types()).toList());
    }

    @ParameterizedTest(name = "{0} changes every 10 give the samples {1}")
    @CsvSource(delimiter = '|', value = {"35|10,20,30,35", "30|10,20,30", "4|4"})
    void the_newest_change_is_always_sampled_and_never_twice(int changes, String expected) {
        final InMemoryGitRepository git = new InMemoryGitRepository(changes)
                .tree(changes, new OrdersTree().types(1, "db", "Type").tree());

        final HistoryResult result = HistoryFactory.history(MeasureFactory.coherence())
                .sample(git, git.resolve("HEAD"), Profiles.minimal(), everyChanges(10, 100));

        assertEquals(Arrays.stream(expected.split(",")).map(Integer::valueOf).toList(),
                result.samples().stream().map(Sample::ordinal).toList());
    }

    @Test
    void thirty_five_one_component_changes_give_three_whole_windows_of_median_1_and_a_partial_one() {
        final GitRepository git = changes(35).repository();

        final HistoryResult result = HistoryFactory.history(MeasureFactory.coherence()).sample(git,
                git.resolve("HEAD"), Profiles.minimal(), everyChanges(10, 10));

        assertEquals(List.of(List.of(1, 10, 1, false), List.of(11, 20, 1, false), List.of(21, 30, 1, false),
                        List.of(31, 35, 1, true)),
                result.spread().stream().map(window -> List.of(window.fromOrdinal(), window.toOrdinal(),
                        window.median(), window.partial())).toList());
    }

    @Test
    void a_merged_branch_of_three_commits_is_one_ordinal_in_the_samples() {
        final FixtureRepo repo = new ShopChanges(FixtureRepo.init(dir)).changes(2).repo();
        repo.branch("side").write("src/main/java/com/acme/shop/modules/orders/S1.java",
                "package com.acme.shop.modules.orders;\npublic class S1 {}\n").commit("side 1")
                .write("src/main/java/com/acme/shop/modules/orders/S2.java",
                        "package com.acme.shop.modules.orders;\npublic class S2 {}\n").commit("side 2")
                .write("src/main/java/com/acme/shop/modules/orders/S3.java",
                        "package com.acme.shop.modules.orders;\npublic class S3 {}\n").commit("side 3");
        repo.checkout("main").merge("side", "merge side");

        final HistoryResult result = sample(repo.repository(), 1);

        assertEquals(List.of(1, 2, 3), result.samples().stream().map(Sample::ordinal).toList());
        assertEquals(5, result.samples().get(2).components().get(0).size().types());
    }

    @Test
    void a_sample_without_java_sources_is_empty_and_has_no_score() {
        final FixtureRepo repo = new ShopChanges(FixtureRepo.init(dir)).changes(19).withoutJava().changes(10).repo();

        final Sample sample = sample(repo.repository(), 10).samples().get(1);

        assertEquals(20, sample.ordinal());
        assertEquals(SampleStatus.EMPTY, sample.status());
        assertNull(sample.score());
        assertNull(sample.reliable());
        assertEquals(List.of(), sample.components());
    }

    @Test
    void a_failure_at_one_sample_marks_it_failed_with_its_reason_and_the_other_samples_are_still_taken() {
        final ShopHistory shop = ShopHistory.ofJdbcAndJpa(40).at(10, 50).at(20, 50).at(30, 50).at(40, 50);
        final InMemoryGitRepository git = shop.repository().failing(30, "fatal: bad object");

        final HistoryResult result = HistoryFactory.history(MeasureFactory.coherence())
                .sample(git, git.resolve("HEAD"), shop.profile(), everyChanges(10, 100));

        assertEquals(List.of(SampleStatus.OK, SampleStatus.OK, SampleStatus.FAILED, SampleStatus.OK),
                result.samples().stream().map(Sample::status).toList());
        assertEquals("git failed: git ls-tree %040x: fatal: bad object".formatted(30),
                result.samples().get(2).reason());
        assertNull(result.samples().get(2).score());
    }

    @Test
    void five_percent_unreadable_files_make_a_sample_ok_but_not_reliable() {
        final ShopHistory shop = ShopHistory.ofJdbcAndJpa(40).at(10, 50).at(20, 50).at(30, 50).unreliableAt(40, 50);
        final InMemoryGitRepository git = shop.repository();

        final HistoryResult result = HistoryFactory.history(MeasureFactory.coherence())
                .sample(git, git.resolve("HEAD"), shop.profile(), everyChanges(10, 100));

        assertEquals(List.of(true, true, true, false), result.samples().stream().map(Sample::reliable).toList());
        assertEquals(SampleStatus.OK, result.samples().get(3).status());
    }

    @Test
    void a_shallow_clone_of_five_changes_gives_five_ordinals_and_records_shallow() throws IOException {
        final FixtureRepo origin = new ShopChanges(FixtureRepo.init(Files.createDirectory(dir.resolve("origin"))))
                .changes(8).repo();
        final FixtureRepo clone = origin.shallowClone(dir.resolve("clone"), 5);

        final HistoryResult result = sample(clone.repository(), 1);

        assertTrue(result.shallow());
        assertEquals(List.of(1, 2, 3, 4, 5), result.samples().stream().map(Sample::ordinal).toList());
        assertFalse(sample(origin.repository(), 1).shallow());
    }

    @Test
    void an_unchanged_file_is_parsed_once_over_all_samples() {
        final String path = "src/main/java/com/acme/shop/modules/orders/Order.java";
        final String blob = "9f8e7d6c";
        final InMemoryGitRepository git = new InMemoryGitRepository(2)
                .tree(1, new InMemorySourceTree().with("pom.xml", "<project/>")
                        .with(path, blob, "package " + PACKAGE + ";\nclass Order {}\n"))
                // a blob sha names its content: a second text under the same sha shows up only if parsed again
                .tree(2, new InMemorySourceTree().with("pom.xml", "<project/>")
                        .with(path, blob, "package " + PACKAGE + ";\nclass Order {}\nclass Other {}\n"));

        final HistoryResult result = sample(git, 1);

        assertEquals(List.of(1, 1), result.samples().stream()
                .map(sample -> sample.components().get(0).size().types()).toList());
    }

    @ParameterizedTest
    @CsvSource({"0", "-5"})
    void an_every_below_1_is_no_option(int every) {
        assertThrows(IllegalArgumentException.class, () -> new Sampling.EveryChanges(every, 100));
    }

    @ParameterizedTest
    @CsvSource({"0", "-1"})
    void a_window_below_1_is_no_option(int window) {
        assertThrows(IllegalArgumentException.class, () -> new Sampling.EveryChanges(10, window));
    }

    @Test
    void sampling_by_no_period_is_refused() {
        assertThrows(NullPointerException.class, () -> new Sampling.ByPeriod(null));
    }

    private static HistoryResult sampledByWeek(Instant... committed) {
        final InMemoryGitRepository git = new InMemoryGitRepository(committed.length);
        for (int ordinal = 1; ordinal <= committed.length; ordinal++) {
            git.committed(ordinal, committed[ordinal - 1])
                    .tree(ordinal, new OrdersTree().types(1, "db", "Type").tree());
        }
        return HistoryFactory.history(MeasureFactory.coherence()).sample(git, git.resolve("HEAD"),
                Profiles.minimal(), new HistoryOptions(new Sampling.ByPeriod(Period.WEEK), false));
    }

    @Test
    void by_week_the_change_spread_has_one_window_per_week() {
        assertEquals(List.of("2026-W10", "2026-W12"), sampledByWeek(WEEK_10, WEEK_10, WEEK_12).spread().stream()
                .map(SpreadWindow::period).toList());
    }

    @Test
    void sampled_by_changes_the_samples_carry_no_label() {
        final InMemoryGitRepository git = new InMemoryGitRepository(3)
                .tree(3, new OrdersTree().types(1, "db", "Type").tree());

        final HistoryResult result = HistoryFactory.history(MeasureFactory.coherence()).sample(git,
                git.resolve("HEAD"), Profiles.minimal(), everyChanges(1, 100));

        assertTrue(result.samples().stream().allMatch(sample -> sample.period() == null));
    }

    private static List<String> labelsHeardBy(InMemoryGitRepository git, Sampling sampling) {
        final List<String> heard = new ArrayList<>();
        HistoryFactory.history(MeasureFactory.coherence(), (index, total, unit, period) -> {
            heard.add(period);
            return Progress.NONE;
        }).sample(git, git.resolve("HEAD"), Profiles.minimal(), new HistoryOptions(sampling, false));
        return heard;
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource
    void the_result_names_the_sampling_it_was_run_with(Sampling sampling) {
        final InMemoryGitRepository git = new InMemoryGitRepository(3)
                .tree(3, new OrdersTree().types(1, "db", "Type").tree());

        final HistoryResult result = HistoryFactory.history(MeasureFactory.coherence()).sample(git,
                git.resolve("HEAD"), Profiles.minimal(), new HistoryOptions(sampling, false));

        assertEquals(sampling, result.sampling());
    }

    static Stream<Sampling> the_result_names_the_sampling_it_was_run_with() {
        return Stream.of(new Sampling.ByPeriod(Period.MONTH), new Sampling.EveryChanges(2, 50));
    }

    @Test
    void the_progress_hears_the_label_of_each_sample() {
        final InMemoryGitRepository git = new InMemoryGitRepository(3).committed(1, WEEK_10).committed(2, WEEK_12)
                .committed(3, WEEK_12).tree(3, new OrdersTree().types(1, "db", "Type").tree());

        assertEquals(List.of("2026-W10", "2026-W12"), labelsHeardBy(git, new Sampling.ByPeriod(Period.WEEK)));
    }

    @Test
    void the_progress_hears_no_label_when_sampled_by_changes() {
        final InMemoryGitRepository git = new InMemoryGitRepository(2)
                .tree(2, new OrdersTree().types(1, "db", "Type").tree());

        assertEquals(Arrays.asList(null, null), labelsHeardBy(git, new Sampling.EveryChanges(1, 100)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource
    void by_week_the_samples_are_the_last_change_of_each_week_that_has_one(String label, Instant[] committed,
                                                                         List<String> expected) {
        assertEquals(expected, sampledByWeek(committed).samples().stream()
                .map(sample -> sample.ordinal() + " " + sample.period()).toList());
    }

    static Stream<Arguments> by_week_the_samples_are_the_last_change_of_each_week_that_has_one() {
        return Stream.of(
                arguments("the change with the highest ordinal of each week",
                        new Instant[] {WEEK_10, WEEK_10, WEEK_11, WEEK_11}, List.of("2 2026-W10", "4 2026-W11")),
                arguments("a week with no change has no sample", new Instant[] {WEEK_10, WEEK_12},
                        List.of("1 2026-W10", "2 2026-W12")),
                arguments("HEAD is the sample of its own week and is not sampled twice",
                        new Instant[] {WEEK_10, WEEK_12, WEEK_12}, List.of("1 2026-W10", "3 2026-W12")),
                arguments("dates going backwards: the last unit is still sampled once",
                        new Instant[] {WEEK_10, WEEK_12, WEEK_10}, List.of("2 2026-W12", "3 2026-W10")),
                arguments("a single change is one sample", new Instant[] {WEEK_10}, List.of("1 2026-W10")));
    }
}
