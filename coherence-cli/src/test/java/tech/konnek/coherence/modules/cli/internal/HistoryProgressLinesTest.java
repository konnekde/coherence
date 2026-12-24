package tech.konnek.coherence.modules.cli.internal;

import tech.konnek.coherence.InMemoryGitRepository;
import tech.konnek.coherence.modules.change.Period;
import tech.konnek.coherence.modules.git.*;
import tech.konnek.coherence.modules.history.Sampling;
import tech.konnek.coherence.utils.Progress;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class HistoryProgressLinesTest {

    /** A clock the test moves by hand. */
    private static final class SteppedClock extends Clock {

        private long millis;

        void advance(long by) {
            millis += by;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return Instant.ofEpochMilli(millis);
        }
    }

    private final ByteArrayOutputStream bytes = new ByteArrayOutputStream();

    private final SteppedClock clock = new SteppedClock();

    private final CancelSignal cancel = new CancelSignal();

    private final HistoryProgressLines lines = linesFor(new Sampling.EveryChanges(100, 100));

    private HistoryProgressLines linesFor(Sampling sampling) {
        return new HistoryProgressLines(new PrintStream(bytes, true, StandardCharsets.UTF_8), clock, cancel,
                sampling);
    }

    private static ChangeUnit change(int ordinal, String sha) {
        return new ChangeUnit(ordinal, new Commit("shop", sha), InMemoryGitRepository.COMMITTED, "subject", List.of());
    }

    @Test
    void the_first_and_the_last_of_40_samples_show_their_commit_change_last_phase_and_seconds() {
        final Progress first = lines.sample(1, 40, change(100, "9c01b2e0000000000000000000000000000000aa"), null);
        first.started("parse");
        first.started("measure");
        clock.advance(3100);
        final Progress last = lines.sample(40, 40, change(3964, "4f2a9c10000000000000000000000000000000bb"), null);
        last.started("measure");
        clock.advance(2400);
        lines.finish();

        assertEquals("""
                40 samples, every 100 changes
                [1/40]  9c01b2e (change #100)  measure  3.1s
                [40/40] 4f2a9c1 (change #3964)  measure  2.4s
                """, bytes.toString(StandardCharsets.UTF_8));
    }

    @Test
    void a_cancelled_run_stops_at_the_next_sample() {
        cancel.cancel();

        assertThrows(CancelSignal.Cancelled.class, () -> lines.sample(1, 3, change(1, "abcdef0123456789"), null));
    }

    @ParameterizedTest(name = "by {0} the header reads {1}")
    @CsvSource(delimiter = '|', value = {"DAY|55 samples, one per day", "WEEK|55 samples, one per week",
            "MONTH|55 samples, one per month"})
    void the_header_of_a_history_by_period_counts_the_samples_and_names_the_period(Period period, String header) {
        linesFor(new Sampling.ByPeriod(period)).sample(1, 55, change(100, "9c01b2e0000000000000000000000000000000aa"),
                "label");

        assertTrue(bytes.toString(StandardCharsets.UTF_8).startsWith(header + "\n"), bytes.toString());
    }

    @Test
    void a_line_of_a_history_by_week_names_the_week_after_the_change() {
        final HistoryProgressLines byWeek = linesFor(new Sampling.ByPeriod(Period.WEEK));
        byWeek.sample(3, 55, change(212, "a1b2c3d0000000000000000000000000000000cc"), "2026-W14")
                .started("measure");
        clock.advance(1200);
        byWeek.finish();

        assertTrue(bytes.toString(StandardCharsets.UTF_8).endsWith(
                "[3/55]  a1b2c3d (change #212, 2026-W14)  measure  1.2s\n"), bytes.toString());
    }
}
