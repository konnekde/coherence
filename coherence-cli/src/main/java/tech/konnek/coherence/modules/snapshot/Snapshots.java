package tech.konnek.coherence.modules.snapshot;

import tech.konnek.coherence.modules.git.SourceTree;
import tech.konnek.coherence.modules.profile.Profile;
import tech.konnek.coherence.utils.Progress;

public interface Snapshots {

    /** Parses every Java file of the tree that the profile's scan section lets in. */
    default Snapshot take(SourceTree tree, Profile profile) {
        return take(tree, profile, Progress.NONE);
    }

    /** As {@link #take(SourceTree, Profile)}; {@code progress} hears "parse" once the files are read. */
    Snapshot take(SourceTree tree, Profile profile, Progress progress);
}
