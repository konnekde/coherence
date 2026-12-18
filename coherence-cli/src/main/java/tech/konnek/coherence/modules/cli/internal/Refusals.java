package tech.konnek.coherence.modules.cli.internal;

import tech.konnek.coherence.modules.git.*;
import tech.konnek.coherence.modules.history.HistoryException;
import tech.konnek.coherence.modules.profile.ProfileException;
import tech.konnek.coherence.modules.reports.ReportException;

import java.io.PrintStream;
import java.util.OptionalInt;
import java.util.function.IntSupplier;

/**
 * What the commands that read a repository and a profile refuse alike: the options that are wrong, and the repository,
 * profile or run that cannot go on. Each refusal prints its cause and next lines and gives the exit code.
 */
final class Refusals {

    static final int USAGE = 2;

    static final int REPOSITORY_PROBLEM = 3;

    static final int PROFILE_PROBLEM = 4;

    static final int WRITE_PROBLEM = 5;

    static final int UNRELIABLE = 6;

    static final int INTERRUPTED = 130;

    private static final String PASS_REPO = "pass --repo with the folder of a git repository";

    private final RunOptions options;

    private final PrintStream err;

    Refusals(RunOptions options, PrintStream err) {
        this.options = options;
        this.err = err;
    }

    /** The exit code when an option is missing or the output lies in the repository; empty when they are fine. */
    OptionalInt optionProblem() {
        if (options.profile() == null) {
            return OptionalInt.of(fail(USAGE, "option --profile is missing",
                    "pass --profile with the path of your coherence.json"));
        }
        if (options.reports() == null) {
            return OptionalInt.of(fail(USAGE, "option --out is missing",
                    "pass --out with a directory outside the repository"));
        }
        if (options.reports().toAbsolutePath().normalize().startsWith(options.repo().toAbsolutePath().normalize())) {
            return OptionalInt.of(fail(USAGE, "--out lies inside the measured repository",
                    "choose a directory outside it"));
        }
        return OptionalInt.empty();
    }

    /** Runs the command; a profile, repository, git or interrupt problem ends it with its exit code. */
    int guard(IntSupplier command) {
        try {
            return command.getAsInt();
        } catch (ProfileException e) {
            return fail(PROFILE_PROBLEM, e.getMessage(), e.next());
        } catch (ReportException e) {
            return fail(PROFILE_PROBLEM, e.getMessage(), e.next());
        } catch (RepositoryException e) {
            return repositoryProblem(e);
        } catch (HistoryException e) {
            return fail(e.reason() == HistoryException.Reason.NO_JAVA ? REPOSITORY_PROBLEM : UNRELIABLE,
                    e.getMessage(), e.next());
        } catch (CancelSignal.Cancelled e) {
            return fail(INTERRUPTED, "interrupted", "run the command again");
        } catch (GitOutputException e) {
            return fail(1, e.getMessage(), "check that the git on the PATH is a regular git");
        } catch (GitException e) {
            return fail(REPOSITORY_PROBLEM, e.getMessage(), "check the repository with git fsck");
        } catch (UnknownRevisionException e) {
            return fail(REPOSITORY_PROBLEM, "revision %s is not a commit in %s".formatted(e.revision(),
                    options.repo()), "name a branch, tag or commit that exists");
        }
    }

    /** The refusal when the output folder cannot be written to. */
    int writeProblem() {
        return fail(WRITE_PROBLEM, "cannot write to " + options.reports(),
                "choose an output folder you can write to");
    }

    int fail(int exitCode, String cause, String next) {
        err.print("cause: " + cause + "\nnext: " + next + "\n");
        return exitCode;
    }

    private int repositoryProblem(RepositoryException problem) {
        return switch (problem.reason()) {
            case MISSING -> fail(REPOSITORY_PROBLEM, "repository folder %s does not exist".formatted(options.repo()),
                    PASS_REPO);
            case NOT_A_REPOSITORY -> fail(REPOSITORY_PROBLEM,
                    "%s is not a git repository".formatted(options.repo()), PASS_REPO);
            case GIT_NOT_FOUND -> fail(REPOSITORY_PROBLEM, "git not found", "install git or add it to the PATH");
            case NO_COMMIT -> fail(REPOSITORY_PROBLEM, "repository %s has no commit".formatted(options.repo()),
                    "commit something or name another repository");
        };
    }
}
