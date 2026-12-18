package tech.konnek.coherence.modules.git;

/** A git process printed something that is not what git prints; {@code command} is what ran. */
public final class GitOutputException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final String command;

    public GitOutputException(String command) {
        super("cannot read the output of " + command);
        this.command = command;
    }

    public String command() {
        return command;
    }
}
