package tech.konnek.coherence;

import tech.konnek.coherence.modules.git.*;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.Instant;
import java.util.*;

/** A temporary git repository with pinned identity and dates, hooks off and no signing. */
public final class FixtureRepo {

    private static final String PINNED_DATE = "2026-12-17T00:00:00Z";

    private final Path dir;

    private FixtureRepo(Path dir) {
        this.dir = dir;
    }

    public static FixtureRepo init(Path dir) {
        final FixtureRepo repo = new FixtureRepo(dir);
        repo.git("init", "--quiet", "--initial-branch=main");
        return repo;
    }

    public Path dir() {
        return dir;
    }

    public GitRepository repository() {
        return GitFactory.open(dir, "git");
    }

    public FixtureRepo write(String path, String content) {
        try {
            final Path file = dir.resolve(path);
            Files.createDirectories(file.getParent());
            Files.writeString(file, content, StandardCharsets.UTF_8);
            return this;
        } catch (IOException e) {
            throw new IllegalStateException("cannot write " + path, e);
        }
    }

    public FixtureRepo commit(String message) {
        git("add", "--all");
        git("-c", "core.hooksPath=/dev/null", "-c", "commit.gpgsign=false", "commit", "--quiet", "--allow-empty",
                "--message", message);
        return this;
    }

    /** Commits like {@link #commit(String)}, with the committer date {@code committed} and the author date pinned. */
    public FixtureRepo commit(String message, Instant committed) {
        git(Map.of("GIT_COMMITTER_DATE", committed.toString()), "add", "--all");
        git(Map.of("GIT_COMMITTER_DATE", committed.toString()), "-c", "core.hooksPath=/dev/null", "-c",
                "commit.gpgsign=false", "commit", "--quiet", "--allow-empty", "--message", message);
        return this;
    }

    /** Starts a branch at the current commit and switches to it. */
    public FixtureRepo branch(String name) {
        git("checkout", "--quiet", "-b", name);
        return this;
    }

    public FixtureRepo checkout(String name) {
        git("checkout", "--quiet", name);
        return this;
    }

    /** Merges the branch into the current one with a merge commit, even when it could fast-forward. */
    public FixtureRepo merge(String branch, String message) {
        git("-c", "core.hooksPath=/dev/null", "-c", "commit.gpgsign=false", "merge", "--quiet", "--no-ff",
                "--message", message, branch);
        return this;
    }

    /** A clone of this repository at {@code target} that holds only its last {@code depth} changes. */
    public FixtureRepo shallowClone(Path target, int depth) {
        git("clone", "--quiet", "--depth", String.valueOf(depth), "file://" + dir, target.toString());
        return new FixtureRepo(target);
    }

    public FixtureRepo tag(String name) {
        git("-c", "tag.gpgsign=false", "tag", name);
        return this;
    }

    public String head() {
        return git("rev-parse", "HEAD");
    }

    public String git(String... args) {
        return git(Map.of(), args);
    }

    private String git(Map<String, String> environment, String... args) {
        final List<String> command = new ArrayList<>(List.of("git", "-C", dir.toString()));
        command.addAll(List.of(args));
        final ProcessBuilder builder = new ProcessBuilder(command);
        pin(builder.environment());
        builder.environment().putAll(environment);
        try {
            final Process process = builder.start();
            final String stdout = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            final String stderr = new String(process.getErrorStream().readAllBytes(), StandardCharsets.UTF_8);
            if (process.waitFor() != 0) {
                throw new IllegalStateException(String.join(" ", command) + ": " + stderr);
            }
            return stdout.strip();
        } catch (IOException e) {
            throw new IllegalStateException("cannot run " + String.join(" ", command), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("interrupted: " + String.join(" ", command), e);
        }
    }

    private static void pin(Map<String, String> environment) {
        environment.put("GIT_CONFIG_GLOBAL", "/dev/null");
        environment.put("GIT_CONFIG_NOSYSTEM", "1");
        environment.put("GIT_AUTHOR_NAME", "Fixture");
        environment.put("GIT_AUTHOR_EMAIL", "fixture@example.invalid");
        environment.put("GIT_AUTHOR_DATE", PINNED_DATE);
        environment.put("GIT_COMMITTER_NAME", "Fixture");
        environment.put("GIT_COMMITTER_EMAIL", "fixture@example.invalid");
        environment.put("GIT_COMMITTER_DATE", PINNED_DATE);
    }
}
