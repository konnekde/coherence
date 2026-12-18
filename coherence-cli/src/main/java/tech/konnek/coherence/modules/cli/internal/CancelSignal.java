package tech.konnek.coherence.modules.cli.internal;

import java.util.concurrent.atomic.AtomicBoolean;

/** Set from outside when the run is to stop at the next phase boundary. */
public final class CancelSignal {

    /** Thrown at a phase boundary when the run was asked to stop. */
    static final class Cancelled extends RuntimeException {

        private static final long serialVersionUID = 1L;

        Cancelled() {
            super("the run was cancelled");
        }
    }

    private final AtomicBoolean cancelled = new AtomicBoolean();

    /** Asks the run to stop. */
    public void cancel() {
        cancelled.set(true);
    }

    /** Called at a phase boundary: ends the run when it was asked to stop. */
    void check() {
        if (cancelled.get()) {
            throw new Cancelled();
        }
    }
}
