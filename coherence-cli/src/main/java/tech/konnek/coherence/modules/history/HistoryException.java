package tech.konnek.coherence.modules.history;

/** The sampled history cannot be given: why, what to say about it and what to do next. */
public final class HistoryException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /** What made the history unusable. */
    public enum Reason {
        /** No sample holds a Java source. */
        NO_JAVA,
        /** Every sample failed to measure. */
        ALL_FAILED,
        /** A sample cannot be relied on and the run is strict. */
        UNRELIABLE
    }

    private final Reason reason;

    private final String next;

    public HistoryException(Reason reason, String message, String next) {
        super(message);
        this.reason = reason;
        this.next = next;
    }

    public Reason reason() {
        return reason;
    }

    public String next() {
        return next;
    }
}
