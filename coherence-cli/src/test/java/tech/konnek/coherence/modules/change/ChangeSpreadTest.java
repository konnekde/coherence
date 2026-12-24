package tech.konnek.coherence.modules.change;

import tech.konnek.coherence.*;
import tech.konnek.coherence.modules.git.*;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import java.util.stream.*;

import static org.junit.jupiter.api.Assertions.*;

class ChangeSpreadTest {

    @TempDir
    Path dir;

    private FixtureRepo repo() {
        return FixtureRepo.init(dir).write("pom.xml", "<project/>");
    }

    private static String path(String component, String type) {
        return "src/main/java/com/acme/shop/modules/%s/%s.java".formatted(component, type);
    }

    private static String source(String component, String type) {
        return "package com.acme.shop.modules.%s;\npublic class %s {}\n".formatted(component, type);
    }

    private static FixtureRepo write(FixtureRepo repo, String component, String type) {
        return repo.write(path(component, type), source(component, type));
    }

    private static List<SpreadWindow> windows(FixtureRepo repo, int window) {
        final GitRepository git = repo.repository();
        return ChangeFactory.spread(git).windows(git.changeUnits(git.resolve("HEAD")), Profiles.minimal(), window);
    }

    private static List<SpreadWindow> windows(FixtureRepo repo, Period period) {
        final GitRepository git = repo.repository();
        return ChangeFactory.spread(git).windows(git.changeUnits(git.resolve("HEAD")), Profiles.minimal(), period);
    }

    /** One change per instant, each adding one type of component a, which is 2 lines of churn. */
    private FixtureRepo changesCommittedAt(String... instants) {
        final FixtureRepo repo = repo();
        for (int index = 0; index < instants.length; index++) {
            write(repo, "a", "T" + index).commit("change " + index, Instant.parse(instants[index]));
        }
        return repo;
    }

    private static List<List<Object>> periodWindows(List<SpreadWindow> windows) {
        return windows.stream().<List<Object>>map(window -> List.of(window.period(), window.fromOrdinal(),
                window.toOrdinal(), window.churn(), window.partial())).toList();
    }

    private static String lines(String prefix, int count) {
        return IntStream.rangeClosed(1, count).mapToObj(line -> prefix + line + "\n").collect(Collectors.joining());
    }

    private static List<List<Integer>> medianAndChurn(List<SpreadWindow> windows) {
        return windows.stream().map(window -> List.of(window.fromOrdinal(), window.median(), window.churn())).toList();
    }

    @Test
    void only_the_lines_of_main_java_sources_count_as_the_churn_of_a_change() {
        final String original = "package com.acme.shop.modules.a;\npublic class A {\n" + lines("int f", 17) + "}\n";
        final String edited = "package com.acme.shop.modules.a;\npublic class A {\n" + lines("int g", 10)
                + lines("int f", 17).lines().skip(4).collect(Collectors.joining("\n", "", "\n")) + "}\n";
        final String testPath = "src/test/java/com/acme/shop/modules/a/ATest.java";
        final FixtureRepo repo = repo().write(path("a", "A"), original).write(testPath, lines("old", 100))
                .write("README.md", lines("old", 100)).write("logo.bin", "\0" + lines("old", 100))
                .commit("create");
        repo.write(path("a", "A"), edited).write(testPath, lines("new", 100)).write("README.md", lines("new", 100))
                .write("logo.bin", "\0" + lines("new", 100)).commit("edit");

        assertEquals(List.of(List.of(1, 1, 20), List.of(2, 1, 14)), medianAndChurn(windows(repo, 1)));
    }

    @Test
    void a_change_touching_only_tests_keeps_its_ordinal_but_is_left_out_of_the_window_statistics() {
        final String testPath = "src/test/java/com/acme/shop/modules/a/ATest.java";
        final FixtureRepo repo = write(repo(), "a", "A").commit("create a");
        repo.write(testPath, "class ATest {}\n").commit("test one");
        repo.write(testPath, "class ATest { int x; }\n").commit("test two");
        repo.write(path("a", "A"), "package com.acme.shop.modules.a;\npublic class A { int x; }\n")
                .commit("edit a");

        assertEquals(List.of(List.of(1, 3, 1, 1), List.of(4, 4, 1, 1)),
                windows(repo, 3).stream().map(window -> List.of(window.fromOrdinal(), window.toOrdinal(),
                        window.median(), window.p90())).toList());
    }

    @Test
    void a_change_touching_only_an_excluded_generated_source_keeps_its_ordinal_but_is_left_out_of_the_windows() {
        final String generated = "src/main/java/com/acme/shop/modules/a/generated/G.java";
        final FixtureRepo repo = write(repo(), "a", "A").commit("create a");
        repo.write(generated, "class G {}\n").commit("generated one");
        repo.write(generated, "class G { int x; }\n").commit("generated two");
        repo.write(path("a", "A"), "package com.acme.shop.modules.a;\npublic class A { int x; }\n")
                .commit("edit a");
        final GitRepository git = repo.repository();

        final List<SpreadWindow> windows = ChangeFactory.spread(git).windows(git.changeUnits(git.resolve("HEAD")),
                Profiles.excluding(List.of("**/generated/**"), List.of()), 3);

        assertEquals(List.of(List.of(1, 3, 1, 1), List.of(4, 4, 1, 1)),
                windows.stream().map(window -> List.of(window.fromOrdinal(), window.toOrdinal(), window.median(),
                        window.p90())).toList());
    }

    @Test
    void a_merged_branch_touching_three_components_is_one_change_with_a_spread_of_3() {
        final FixtureRepo repo = write(repo(), "a", "A").commit("create a");
        repo.branch("side").write(path("a", "A"), "package com.acme.shop.modules.a;\npublic class A { int x; }\n")
                .commit("edit a");
        write(write(repo, "b", "B"), "c", "C").commit("create b and c");
        repo.checkout("main").merge("side", "merge side");

        assertEquals(List.of(List.of(1, 1), List.of(2, 3)), windows(repo, 1).stream()
                .map(window -> List.of(window.fromOrdinal(), window.median())).toList());
    }

    private static String eightLines(String component) {
        return "package com.acme.shop.modules.%s;\npublic class X {\n%s}\n".formatted(component, lines("int f", 5));
    }

    @Test
    void renaming_a_source_from_one_component_to_another_touches_both_and_has_no_churn() {
        final FixtureRepo repo = repo().write(path("a", "X"), eightLines("a")).commit("create a/X");
        repo.git("rm", "--quiet", path("a", "X"));
        repo.write(path("b", "X"), eightLines("a")).commit("rename to b/X");

        assertEquals(List.of(List.of(1, 1, 8), List.of(2, 2, 0)), windows(repo, 1).stream()
                .map(window -> List.of(window.fromOrdinal(), window.median(), window.churn())).toList());
    }

    @Test
    void renaming_a_source_and_editing_it_counts_the_edited_lines_as_churn() {
        final FixtureRepo repo = repo().write(path("a", "X"), eightLines("a")).commit("create a/X");
        repo.git("rm", "--quiet", path("a", "X"));
        repo.write(path("b", "X"), "package com.acme.shop.modules.a;\npublic class X {\n"
                + lines("int f", 5).lines().skip(2).collect(Collectors.joining("\n", "", "\n")) + lines("int g", 3)
                + "}\n").commit("rename to b/X and edit");

        assertEquals(List.of(2, 5), windows(repo, 1).stream().skip(1)
                .flatMap(window -> Stream.of(window.median(), window.churn())).toList());
    }

    @Test
    void a_source_maps_to_its_module_from_the_change_that_adds_its_pom_to_the_one_that_deletes_it() {
        final String pom = "b/pom.xml";
        final String inB = "b/" + path("b", "B");
        final FixtureRepo repo = FixtureRepo.init(dir).write("a/pom.xml", "<project/>")
                .write("a/" + path("a", "A"), source("a", "A")).commit("module a");
        repo.write(pom, "<project/>").write(inB, source("b", "B")).commit("module b");
        repo.write(inB, source("b", "B").replace("{}", "{ int x; }")).commit("edit b");
        repo.git("rm", "--quiet", pom, inB);
        repo.commit("delete module b");

        assertEquals(List.of(1, 1, 1, 1), windows(repo, 1).stream().map(SpreadWindow::median).toList());
    }

    @Test
    void a_change_touching_more_components_than_the_limit_is_an_outlier_and_still_counts() {
        final FixtureRepo repo = repo();
        IntStream.rangeClosed(1, 21).forEach(index -> write(repo, "c" + index, "T"));
        repo.commit("create 21 components");
        IntStream.rangeClosed(1, 20).forEach(index -> repo.write(path("c" + index, "T"),
                source("c" + index, "T").replace("{}", "{ int x; }")));
        repo.commit("edit 20 of them");
        repo.write(path("c1", "T"), source("c1", "T").replace("{}", "{ int y; }")).commit("edit one");

        assertEquals(List.of(1, 3, 20, 21, 1), windows(repo, 3).stream().flatMap(window -> Stream.of(
                window.fromOrdinal(), window.toOrdinal(), window.median(), window.p90(), window.outliers())).toList());
    }

    @Test
    void the_outlier_limit_is_the_one_of_the_profile() {
        final FixtureRepo repo = write(write(repo(), "a", "A"), "b", "B").commit("a and b");
        final GitRepository git = repo.repository();

        final List<SpreadWindow> windows = ChangeFactory.spread(git).windows(git.changeUnits(git.resolve("HEAD")),
                Profiles.withOutlierLimit(Profiles.minimal(), 1), 1);

        assertEquals(1, windows.get(0).outliers());
        assertEquals(0, windows(repo, 1).get(0).outliers());
    }

    @Test
    void a_change_lists_the_lines_it_changed_in_each_component_it_touched() {
        final String a = "com.acme.shop.modules.a";
        final String b = "com.acme.shop.modules.b";
        final FixtureRepo repo = write(write(repo(), "a", "A"), "b", "B").commit("a and b");
        repo.write(path("a", "A"), source("a", "A").replace("{}", "{ int x; }")).commit("edit a");
        repo.write("README.md", "read me").commit("readme");
        final GitRepository git = repo.repository();

        final List<ChangeTouch> touches = ChangeFactory.spread(git).touches(git.changeUnits(git.resolve("HEAD")),
                Profiles.minimal());

        assertEquals(List.of(Map.of(a, 2, b, 2), Map.of(a, 2), Map.<String, Integer>of()),
                touches.stream().map(ChangeTouch::churnByComponent).toList());
        assertEquals(List.of(true, true, false), touches.stream().map(ChangeTouch::inScope).toList());
    }

    @Test
    void a_change_touching_two_components_has_a_spread_of_2() {
        final FixtureRepo repo = write(write(repo(), "a", "A"), "b", "B").commit("a and b");

        assertEquals(2, windows(repo, 1).get(0).median());
    }

    private static final String WEEK_10 = "2026-03-02T10:00:00Z";

    private static final String WEEK_12 = "2026-03-17T10:00:00Z";

    @Test
    void by_week_each_window_holds_exactly_the_changes_of_a_week_that_has_one_and_only_the_last_is_partial() {
        final FixtureRepo repo = changesCommittedAt(WEEK_10, "2026-03-04T10:00:00Z", WEEK_12);

        assertEquals(List.of(List.of("2026-W10", 1, 2, 4, false), List.of("2026-W12", 3, 3, 2, true)),
                periodWindows(windows(repo, Period.WEEK)));
    }

    @Test
    void by_week_a_single_change_is_one_partial_window() {
        assertEquals(List.of(List.of("2026-W10", 1, 1, 2, true)),
                periodWindows(windows(changesCommittedAt(WEEK_10), Period.WEEK)));
    }

    @Test
    void by_week_with_dates_going_backwards_the_windows_follow_the_groups() {
        final FixtureRepo repo = changesCommittedAt(WEEK_10, WEEK_12, "2026-03-05T10:00:00Z");

        assertEquals(List.of(List.of("2026-W12", 2, 2, 2, false), List.of("2026-W10", 1, 3, 4, true)),
                periodWindows(windows(repo, Period.WEEK)));
    }

    @Test
    void windows_of_n_changes_carry_no_label() {
        assertEquals(Arrays.asList(null, null), windows(changesCommittedAt(WEEK_10, WEEK_12), 1).stream()
                .map(SpreadWindow::period).toList());
    }
}
