package tech.konnek.coherence.modules.cli.internal;

import tech.konnek.coherence.modules.git.*;
import tech.konnek.coherence.utils.Progress;

import org.junit.jupiter.api.Test;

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

    private final HistoryProgressLines lines = new HistoryProgressLines(
            new PrintStream(bytes, true, StandardCharsets.UTF_8), clock, cancel, 100);

    private static ChangeUnit change(int ordinal, String sha) {
        return new ChangeUnit(ordinal, new Commit("shop", sha), "subject", List.of());
    }

    @Test
    void the_first_and_the_last_of_40_samples_show_their_commit_change_last_phase_and_seconds() {
        final Progress first = lines.sample(1, 40, change(100, "9c01b2e0000000000000000000000000000000aa"));
        first.started("parse");
        first.started("measure");
        clock.advance(3100);
        final Progress last = lines.sample(40, 40, change(3964, "4f2a9c10000000000000000000000000000000bb"));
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

        assertThrows(CancelSignal.Cancelled.class, () -> lines.sample(1, 3, change(1, "abcdef0123456789")));
    }
}
