package tech.konnek.coherence.modules.change;

import tech.konnek.coherence.modules.change.internal.DefaultChangeSpread;
import tech.konnek.coherence.modules.git.GitRepository;

public final class ChangeFactory {

    private ChangeFactory() {
    }

    public static ChangeSpread spread(GitRepository git) {
        return new DefaultChangeSpread(git);
    }
}
