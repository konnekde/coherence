package tech.konnek.coherence.modules.snapshot.internal;

import tech.konnek.coherence.modules.profile.Profile;
import tech.konnek.coherence.modules.snapshot.*;

import java.util.*;

/** Reads the component of a path from the folders below its source root, which is the package it declares. */
public final class DefaultPathLocator implements PathLocator {

    private final List<String> roots;

    private final ModuleLocator modules;

    private final ScanFilter scope;

    private final ComponentLocator components;

    public DefaultPathLocator(Profile profile, List<String> pomPaths) {
        this.roots = profile.scan().sourceRoots();
        this.modules = new ModuleLocator(pomPaths);
        this.scope = new ScanFilter(profile.scan(), modules);
        this.components = new ComponentLocator(profile.components(), profile.roles());
    }

    @Override
    public Optional<Location> locate(String path) {
        if (!path.endsWith(".java") || !scope.admits(path)) {
            return Optional.empty();
        }
        return roots.stream().map(root -> belowRoot(path, root)).flatMap(Optional::stream).findFirst()
                .flatMap(below -> {
                    final int folderEnd = below.lastIndexOf('/');
                    final String packageName = folderEnd < 0 ? "" : below.substring(0, folderEnd).replace('/', '.');
                    return modules.of(path).map(module -> components.locate(module, packageName));
                });
    }

    private static Optional<String> belowRoot(String path, String root) {
        if (path.startsWith(root + "/")) {
            return Optional.of(path.substring(root.length() + 1));
        }
        final int inside = path.indexOf("/" + root + "/");
        return inside < 0 ? Optional.empty() : Optional.of(path.substring(inside + root.length() + 2));
    }
}
