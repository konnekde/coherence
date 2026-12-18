package tech.konnek.coherence.modules.git;

import tech.konnek.coherence.modules.git.internal.*;
import tech.konnek.coherence.modules.git.internal.objectstore.ObjectStoreTree;

import java.nio.file.Path;

public final class GitFactory {

    private GitFactory() {
    }

    public static GitRepository open(Path repo, String gitExecutable) {
        final ProcessRunner runner = new ProcessRunner(gitExecutable, repo);
        return new CliGitRepository(repo, runner, commit -> new ObjectStoreTree(commit, runner));
    }
}
