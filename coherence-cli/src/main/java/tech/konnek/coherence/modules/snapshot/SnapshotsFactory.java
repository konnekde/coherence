package tech.konnek.coherence.modules.snapshot;

import tech.konnek.coherence.modules.profile.Profile;
import tech.konnek.coherence.modules.snapshot.internal.*;

import java.util.List;

public final class SnapshotsFactory {

    private SnapshotsFactory() {
    }

    public static Snapshots snapshots() {
        return new JavaParserSnapshots();
    }

    /** Locates the files of a tree that holds these poms, as the profile's scan section lets them in. */
    public static PathLocator pathLocator(Profile profile, List<String> pomPaths) {
        return new DefaultPathLocator(profile, pomPaths);
    }
}
