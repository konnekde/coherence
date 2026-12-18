package tech.konnek.coherence.modules.profile;

/** A profile the tool refuses: the message says what is at fault, {@code next()} what to do about it. */
public final class ProfileException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final String next;

    public ProfileException(String message, String next) {
        super(message);
        this.next = next;
    }

    public String next() {
        return next;
    }
}
