package tech.konnek.coherence.modules.git;

/** A git process ended with a failure: the command that ran and what git printed on its error output. */
public final class GitException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final String command;

    private final String stderr;

    public GitException(String command, String stderr) {
        super("git failed: " + command + ": " + stderr);
        this.command = command;
        this.stderr = stderr;
    }

    public String command() {
        return command;
    }

    public String stderr() {
        return stderr;
    }
}
