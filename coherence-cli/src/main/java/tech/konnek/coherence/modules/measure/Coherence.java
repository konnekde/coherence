package tech.konnek.coherence.modules.measure;

import tech.konnek.coherence.modules.git.SourceTree;
import tech.konnek.coherence.modules.profile.Profile;
import tech.konnek.coherence.utils.Progress;

public interface Coherence {

    /** Reads the Java files of the tree and measures every component. */
    default Measurement measure(SourceTree tree, Profile profile) {
        return measure(tree, profile, Progress.NONE);
    }

    /** As {@link #measure(SourceTree, Profile)}; {@code progress} hears "parse" and then "measure". */
    Measurement measure(SourceTree tree, Profile profile, Progress progress);
}
