package tech.konnek.coherence.modules.history;

import tech.konnek.coherence.modules.git.*;
import tech.konnek.coherence.modules.profile.Profile;

public interface History {

    /** Measures the repository at every N-th change up to {@code head} and at {@code head} itself. */
    HistoryResult sample(GitRepository git, Commit head, Profile profile, HistoryOptions options);
}
