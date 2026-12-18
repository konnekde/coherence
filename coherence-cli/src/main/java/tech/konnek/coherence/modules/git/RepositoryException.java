package tech.konnek.coherence.modules.git;

/** The folder named as the repository cannot be measured; {@code reason} says why. */
public final class RepositoryException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /** Why the repository cannot be measured. */
    public enum Reason {
        /** The folder does not exist. */
        MISSING,
        /** The folder is not a git repository. */
        NOT_A_REPOSITORY,
        /** The repository holds no commit yet. */
        NO_COMMIT,
        /** The git program cannot be started. */
        GIT_NOT_FOUND
    }

    private final Reason reason;

    public RepositoryException(Reason reason) {
        super("repository problem: " + reason);
        this.reason = reason;
    }

    public Reason reason() {
        return reason;
    }
}
