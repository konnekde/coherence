package tech.konnek.coherence.modules.check;

/** A maximum that is neither a number above 0 nor {@code off}; {@code measure} says which one. */
public final class InvalidMaximumException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final String measure;

    public InvalidMaximumException(String measure) {
        super("maximum \"%s\" must be a number above 0 or off".formatted(measure));
        this.measure = measure;
    }

    public String measure() {
        return measure;
    }
}
