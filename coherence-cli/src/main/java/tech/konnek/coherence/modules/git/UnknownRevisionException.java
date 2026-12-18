package tech.konnek.coherence.modules.git;

/** The revision the user named is no commit of the repository. */
public final class UnknownRevisionException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final String revision;

    public UnknownRevisionException(String revision) {
        super("revision " + revision + " is not a commit");
        this.revision = revision;
    }

    public String revision() {
        return revision;
    }
}
