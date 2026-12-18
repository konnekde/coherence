package tech.konnek.coherence.modules.profile;

import java.util.List;

/** Which files are read: the source roots, the path globs left out and the modules left out. */
public record Scan(List<String> sourceRoots, List<String> exclude, List<String> excludeModules) {

    public Scan {
        sourceRoots = List.copyOf(sourceRoots);
        exclude = List.copyOf(exclude);
        excludeModules = List.copyOf(excludeModules);
    }
}
