package tech.konnek.coherence.modules.change;

import tech.konnek.coherence.InMemoryGitRepository;
import tech.konnek.coherence.modules.git.ChangeUnit;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;

import java.time.Instant;
import java.util.*;
import java.util.stream.*;

import static org.junit.jupiter.api.Assertions.*;

class PeriodTest {

    private static final String WEEK_10 = "2026-03-02T10:00:00Z";

    private static final String WEEK_12 = "2026-03-17T10:00:00Z";

    /** The units in this order, the first one number 1, each committed at the instant given with it. */
    private static List<ChangeUnit> committedAt(String... instants) {
        return IntStream.range(0, instants.length).mapToObj(index -> new ChangeUnit(index + 1,
                InMemoryGitRepository.commit(index + 1), Instant.parse(instants[index]), "change", List.of())).toList();
    }

    private static List<String> described(Period period, List<ChangeUnit> units) {
        return period.groups(units).entrySet().stream()
                .map(group -> group.getKey() + group.getValue().stream().map(ChangeUnit::ordinal).toList()).toList();
    }

    @ParameterizedTest(name = "{0} names {1} {2}")
    @CsvSource({
            "DAY,2026-03-30T10:00:00Z,2026-03-30",
            "WEEK,2026-03-30T10:00:00Z,2026-W14",
            "MONTH,2026-03-30T10:00:00Z,2026-03",
            "WEEK,2027-01-01T00:00:00Z,2026-W53",
            "WEEK,2026-12-28T00:00:00Z,2026-W53",
            "WEEK,2025-12-29T00:00:00Z,2026-W01",
            "WEEK,2026-01-05T00:00:00Z,2026-W02",
            "DAY,2027-01-01T00:00:00Z,2027-01-01",
            "MONTH,2027-01-01T00:00:00Z,2027-01",
            "WEEK,2026-03-08T23:59:59Z,2026-W10",
            "WEEK,2026-03-09T00:00:00Z,2026-W11"})
    void a_period_names_the_stretch_an_instant_falls_in(Period period, Instant instant, String label) {
        assertEquals(label, period.label(instant));
    }

    @Test
    void a_label_is_taken_in_utc_whatever_the_zone_of_the_jvm() {
        final TimeZone before = TimeZone.getDefault();
        TimeZone.setDefault(TimeZone.getTimeZone("Pacific/Kiritimati"));
        try {
            final Instant sunday = Instant.parse("2026-03-08T23:30:00Z");

            assertEquals(List.of("2026-03-08", "2026-W10", "2026-03"),
                    Arrays.stream(Period.values()).map(period -> period.label(sunday)).toList());
        } finally {
            TimeZone.setDefault(before);
        }
    }

    @Test
    void the_three_keys_name_the_three_periods_and_give_the_text_back() {
        assertEquals(List.of(Period.DAY, Period.WEEK, Period.MONTH),
                Stream.of("day", "week", "month").map(Period::named).toList());
        assertEquals(List.of("day", "week", "month"), Arrays.stream(Period.values()).map(Period::key).toList());
    }

    @ParameterizedTest(name = "{0} names no period")
    @NullSource
    @ValueSource(strings = {"Week", "weekly", ""})
    void any_other_text_names_no_period(String text) {
        assertThrows(IllegalArgumentException.class, () -> Period.named(text));
    }

    @Test
    void groups_put_each_unit_under_its_label_in_ordinal_order_the_groups_by_their_highest_ordinal() {
        final List<ChangeUnit> units = committedAt(WEEK_10, WEEK_10, WEEK_12, WEEK_12);

        assertEquals(List.of("2026-W10[1, 2]", "2026-W12[3, 4]"), described(Period.WEEK, units));
    }

    @Test
    void groups_keep_a_label_once_when_dates_go_backwards() {
        final List<ChangeUnit> units = committedAt(WEEK_10, WEEK_12, WEEK_10);

        assertEquals(List.of("2026-W12[2]", "2026-W10[1, 3]"), described(Period.WEEK, units));
    }
}
