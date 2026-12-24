package tech.konnek.coherence.modules.change;

import tech.konnek.coherence.*;
import tech.konnek.coherence.modules.git.*;

import org.junit.jupiter.api.Test;

import java.util.*;
import java.util.stream.*;

import static org.junit.jupiter.api.Assertions.*;

class SpreadWindowTest {

    private static final InMemoryGitRepository GIT = new InMemoryGitRepository(0)
            .tree(1, new InMemorySourceTree().with("pom.xml", "<project/>"));

    /** The change with this ordinal edits one main source of 1 line in each of these components. */
    private static ChangeUnit change(int ordinal, String... components) {
        return new ChangeUnit(ordinal, InMemoryGitRepository.commit(ordinal), InMemoryGitRepository.COMMITTED,
                "change " + ordinal,
                Arrays.stream(components).map(component -> new FileChange(
                        "src/main/java/com/acme/shop/modules/%s/T.java".formatted(component), null, 1, 0, false))
                        .toList());
    }

    private static List<SpreadWindow> windows(List<ChangeUnit> units, int window) {
        return ChangeFactory.spread(GIT).windows(units, Profiles.minimal(), window);
    }

    @Test
    void no_changes_give_no_window() {
        assertEquals(List.of(), windows(List.of(), 10));
    }

    @Test
    void five_changes_give_one_partial_window_of_ten() {
        final List<ChangeUnit> units = IntStream.rangeClosed(1, 5).mapToObj(ordinal -> change(ordinal, "a")).toList();

        assertEquals(List.of(List.of(1, 5, 1, 1, true)), windows(units, 10).stream().map(window -> List.of(
                window.fromOrdinal(), window.toOrdinal(), window.median(), window.p90(), window.partial())).toList());
    }

    @Test
    void a_window_in_which_no_change_touches_a_main_source_has_no_median_and_no_p90_and_no_churn() {
        final FileChange testFile = new FileChange("src/test/java/com/acme/shop/modules/a/ATest.java", null, 9, 9,
                false);
        final List<ChangeUnit> units = IntStream.rangeClosed(1, 20).mapToObj(ordinal -> ordinal == 1
                ? change(ordinal, "a") : new ChangeUnit(ordinal, InMemoryGitRepository.commit(ordinal),
                        InMemoryGitRepository.COMMITTED, "test",
                        List.of(testFile))).toList();

        final SpreadWindow second = windows(units, 10).get(1);

        assertEquals(new SpreadWindow(11, 20, null, null, null, 0, false, 0), second);
    }

    @Test
    void changes_of_spread_1_then_3_then_2_give_windows_of_ten_with_their_median_and_p90_and_a_partial_last_one() {
        final List<ChangeUnit> units = IntStream.rangeClosed(1, 25).mapToObj(ordinal -> ordinal <= 10
                ? change(ordinal, "a") : ordinal <= 20 ? change(ordinal, "a", "b", "c") : change(ordinal, "a", "b"))
                .toList();

        final List<SpreadWindow> windows = windows(units, 10);

        assertEquals(List.of(List.of(1, 10, 1, 1, false), List.of(11, 20, 3, 3, false), List.of(21, 25, 2, 2, true)),
                windows.stream().map(window -> List.of(window.fromOrdinal(), window.toOrdinal(), window.median(),
                        window.p90(), window.partial())).toList());
    }
}
