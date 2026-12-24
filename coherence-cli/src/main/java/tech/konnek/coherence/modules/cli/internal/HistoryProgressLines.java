package tech.konnek.coherence.modules.cli.internal;

import tech.konnek.coherence.modules.git.ChangeUnit;
import tech.konnek.coherence.modules.history.*;
import tech.konnek.coherence.utils.Progress;

import java.io.PrintStream;
import java.time.Clock;
import java.util.Locale;

/** Prints a line per sample once it is measured: its number, commit, change, last phase and the seconds it took. */
final class HistoryProgressLines implements HistoryProgress {

    private static final double MILLIS_PER_SECOND = 1000.0;

    private static final int SHORT_SHA = 7;

    private final PrintStream target;

    private final Clock clock;

    private final CancelSignal cancel;

    private final Sampling sampling;

    private String line;

    private String phase;

    private long begun;

    HistoryProgressLines(PrintStream target, Clock clock, CancelSignal cancel, Sampling sampling) {
        this.target = target;
        this.clock = clock;
        this.cancel = cancel;
        this.sampling = sampling;
    }

    @Override
    public Progress sample(int index, int total, ChangeUnit unit, String period) {
        cancel.check();
        finish();
        if (index == 1) {
            target.println(new HistoryHeader(total, sampling));
        }
        final String counter = "[" + index + "/" + total + "]";
        final int width = ("[" + total + "/" + total + "]").length();
        line = String.format(Locale.ROOT, "%-" + width + "s %s (change #%d%s)", counter,
                unit.commit().sha().substring(0, SHORT_SHA), unit.ordinal(), period == null ? "" : ", " + period);
        phase = "read";
        begun = clock.millis();
        return next -> {
            cancel.check();
            phase = next;
        };
    }

    /** Ends the sample that is running, if one is. */
    void finish() {
        if (line != null) {
            target.println(String.format(Locale.ROOT, "%s  %s  %.1fs", line, phase,
                    (clock.millis() - begun) / MILLIS_PER_SECOND));
            line = null;
        }
    }
}
