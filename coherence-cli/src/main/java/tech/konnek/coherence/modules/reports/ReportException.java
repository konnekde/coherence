package tech.konnek.coherence.modules.reports;

/** A report.json the tool refuses to read back: the message says what is at fault, {@code next()} what to do. */
public final class ReportException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final String next;

    public ReportException(String message, String next) {
        super(message);
        this.next = next;
    }

    public String next() {
        return next;
    }
}
