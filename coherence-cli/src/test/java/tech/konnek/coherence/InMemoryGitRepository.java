package tech.konnek.coherence;

import tech.konnek.coherence.modules.git.*;

import java.time.Instant;
import java.util.*;
import java.util.stream.IntStream;

/**
 * A repository held in memory: a straight line of changes, numbered from 1, each with the source tree it was given
 * (an empty one when it was given none) or the failure it was made to raise when its tree is read.
 */
public final class InMemoryGitRepository implements GitRepository {

    /** When a change was committed, unless it was given another date. */
    public static final Instant COMMITTED = Instant.parse("2026-12-17T00:00:00Z");

    private final int changes;

    private final Map<Integer, SourceTree> trees = new HashMap<>();

    private final Map<Integer, String> failures = new HashMap<>();

    private final Map<Integer, Instant> dates = new HashMap<>();

    public InMemoryGitRepository(int changes) {
        this.changes = changes;
    }

    public InMemoryGitRepository tree(int ordinal, SourceTree tree) {
        trees.put(ordinal, tree);
        return this;
    }

    /** This change was committed at {@code at}. */
    public InMemoryGitRepository committed(int ordinal, Instant at) {
        dates.put(ordinal, at);
        return this;
    }

    /** Reading the tree of this change fails as a git process that printed {@code reason} would. */
    public InMemoryGitRepository failing(int ordinal, String reason) {
        failures.put(ordinal, reason);
        return this;
    }

    /** The commit of a change: its sha holds the ordinal. */
    public static Commit commit(int ordinal) {
        return new Commit(InMemorySourceTree.REPOSITORY, "%040x".formatted(ordinal));
    }

    @Override
    public Commit resolve(String rev) {
        return commit(changes);
    }

    @Override
    public SourceTree sourceTree(Commit commit) {
        final int ordinal = Integer.parseInt(commit.sha(), 16);
        if (failures.containsKey(ordinal)) {
            throw new GitException("git ls-tree " + commit.sha(), failures.get(ordinal));
        }
        return trees.getOrDefault(ordinal, new InMemorySourceTree());
    }

    @Override
    public boolean isShallow() {
        return false;
    }

    @Override
    public List<ChangeUnit> changeUnits(Commit head) {
        return IntStream.rangeClosed(1, changes)
                .mapToObj(ordinal -> new ChangeUnit(ordinal, commit(ordinal), dates.getOrDefault(ordinal, COMMITTED),
                        "change " + ordinal, List.of()))
                .toList();
    }
}
