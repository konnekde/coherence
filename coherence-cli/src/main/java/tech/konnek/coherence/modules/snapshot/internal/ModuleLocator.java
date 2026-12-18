package tech.konnek.coherence.modules.snapshot.internal;

import java.util.*;

/** Finds the module of a file: the folder of the nearest {@code pom.xml} above it, "." for the root. */
final class ModuleLocator {

    static final String ROOT = ".";

    private static final String POM = "/pom.xml";

    private final Set<String> pomFolders = new HashSet<>();

    ModuleLocator(List<String> pomPaths) {
        for (final String pom : pomPaths) {
            pomFolders.add(pom.equals("pom.xml") ? ROOT : pom.substring(0, pom.length() - POM.length()));
        }
    }

    Optional<String> of(String path) {
        String folder = path;
        while (folder.contains("/")) {
            folder = folder.substring(0, folder.lastIndexOf('/'));
            if (pomFolders.contains(folder)) {
                return Optional.of(folder);
            }
        }
        return Optional.of(ROOT).filter(pomFolders::contains);
    }
}
