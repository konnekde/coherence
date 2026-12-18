package tech.konnek.coherence.modules.cli.internal;

import tech.konnek.coherence.utils.Progress;

import java.io.PrintStream;
import java.time.Clock;

/** Prints {@code [phase] N ms} for each phase once it is over. */
final class ProgressLines implements Progress {

    private final PrintStream target;

    private final Clock clock;

    private String phase;

    private long begun;

    private final CancelSignal cancel;

    ProgressLines(PrintStream target, Clock clock, CancelSignal cancel) {
        this.target = target;
        this.clock = clock;
        this.cancel = cancel;
    }

    @Override
    public void started(String next) {
        cancel.check();
        finish();
        phase = next;
        begun = clock.millis();
    }

    /** Ends the phase that is running, if one is. */
    void finish() {
        if (phase != null) {
            target.println("[" + phase + "] " + (clock.millis() - begun) + " ms");
            phase = null;
        }
    }
}
