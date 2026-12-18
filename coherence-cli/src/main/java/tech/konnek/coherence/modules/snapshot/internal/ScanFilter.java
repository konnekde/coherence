package tech.konnek.coherence.modules.snapshot.internal;

import tech.konnek.coherence.modules.profile.Scan;

import java.nio.file.*;
import java.util.List;

/** The part of the scan section that works on a path: the globs left out and the modules left out. */
final class ScanFilter {

    private final List<PathMatcher> globs;

    private final List<String> excludedModules;

    private final ModuleLocator modules;

    ScanFilter(Scan scan, ModuleLocator modules) {
        this.globs = scan.exclude().stream()
                .map(glob -> FileSystems.getDefault().getPathMatcher("glob:" + glob)).toList();
        this.excludedModules = scan.excludeModules();
        this.modules = modules;
    }

    boolean admits(String path) {
        return globs.stream().noneMatch(glob -> glob.matches(Path.of(path)))
                && modules.of(path).filter(excludedModules::contains).isEmpty();
    }
}
