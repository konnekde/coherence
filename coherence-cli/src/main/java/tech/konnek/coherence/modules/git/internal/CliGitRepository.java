package tech.konnek.coherence.modules.git.internal;

import tech.konnek.coherence.modules.git.*;

import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.function.Function;
import java.util.regex.Pattern;

public final class CliGitRepository implements GitRepository {

    private static final String REV_PARSE = "rev-parse";

    private static final String VERIFY = "--verify";

    private static final Pattern SHA = Pattern.compile("[0-9a-f]{40}|[0-9a-f]{64}");

    private final Path repo;

    private final ProcessRunner runner;

    private final Function<Commit, SourceTree> trees;

    public CliGitRepository(Path repo, ProcessRunner runner, Function<Commit, SourceTree> trees) {
        this.repo = repo;
        this.runner = runner;
        this.trees = trees;
    }

    @Override
    public Commit resolve(String rev) {
        if (!Files.isDirectory(repo)) {
            throw new RepositoryException(RepositoryException.Reason.MISSING);
        }
        try {
            final String[] arguments = {REV_PARSE, VERIFY, "--end-of-options", rev + "^{commit}"};
            final String sha = new String(runner.run(new byte[0], arguments), StandardCharsets.UTF_8).strip();
            if (!SHA.matcher(sha).matches()) {
                throw new GitOutputException(runner.describe(arguments));
            }
            return new Commit(repositoryName(), sha);
        } catch (GitException e) {
            ensureRepository();
            throw new UnknownRevisionException(rev);
        }
    }

    private void ensureRepository() {
        try {
            runner.run(new byte[0], REV_PARSE, "--git-dir");
        } catch (GitException e) {
            throw new RepositoryException(RepositoryException.Reason.NOT_A_REPOSITORY);
        }
        try {
            runner.run(new byte[0], REV_PARSE, VERIFY, "HEAD^{commit}");
        } catch (GitException e) {
            throw new RepositoryException(RepositoryException.Reason.NO_COMMIT);
        }
    }

    private String repositoryName() {
        final Path absolute = repo.toAbsolutePath().normalize();
        return Optional.ofNullable(absolute.getFileName()).map(Path::toString).orElse(absolute.toString());
    }

    @Override
    public SourceTree sourceTree(Commit commit) {
        return trees.apply(commit);
    }

    @Override
    public List<ChangeUnit> changeUnits(Commit head) {
        final String[] arguments = {"log", "--first-parent", "-m", "--numstat", "-M", "-z", LogParser.FORMAT,
                head.sha(), "--"};
        final String log = new String(runner.run(new byte[0], arguments), StandardCharsets.UTF_8);
        return LogParser.parse(head.repository(), log, runner.describe(arguments));
    }

    @Override
    public boolean isShallow() {
        return "true".equals(new String(runner.run(new byte[0], REV_PARSE, "--is-shallow-repository"),
                StandardCharsets.UTF_8).strip());
    }
}
