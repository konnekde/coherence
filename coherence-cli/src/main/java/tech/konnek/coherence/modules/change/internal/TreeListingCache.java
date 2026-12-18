package tech.konnek.coherence.modules.change.internal;

import tech.konnek.coherence.modules.git.*;
import tech.konnek.coherence.modules.profile.Profile;
import tech.konnek.coherence.modules.snapshot.*;

import java.util.*;
import java.util.stream.Stream;

/**
 * The poms of the tree, listed at the first change and listed again at every change that touches a pom. The change
 * that touches a pom sees the poms from before and after it, so a file it deletes still has its module.
 */
final class TreeListingCache {

    private static final String POM = "pom.xml";

    private final GitRepository git;

    private final Profile profile;

    private List<String> poms = List.of();

    private PathLocator locator;

    TreeListingCache(GitRepository git, Profile profile) {
        this.git = git;
        this.profile = profile;
    }

    PathLocator at(ChangeUnit unit) {
        if (locator != null && unit.files().stream().noneMatch(TreeListingCache::touchesPom)) {
            return locator;
        }
        final List<String> after = git.sourceTree(unit.commit()).pomPaths();
        final PathLocator during = SnapshotsFactory.pathLocator(profile,
                Stream.concat(poms.stream(), after.stream()).distinct().toList());
        poms = after;
        locator = SnapshotsFactory.pathLocator(profile, after);
        return during;
    }

    private static boolean touchesPom(FileChange file) {
        return Stream.of(file.path(), file.oldPath()).anyMatch(path -> path != null
                && (POM.equals(path) || path.endsWith("/" + POM)));
    }
}
