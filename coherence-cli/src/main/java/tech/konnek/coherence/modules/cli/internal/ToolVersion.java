package tech.konnek.coherence.modules.cli.internal;

import java.util.Optional;

/** The version of the tool that runs, as its jar says; a run from classes alone is {@code dev}. */
final class ToolVersion {

    private static final String DEV_VERSION = "dev";

    private ToolVersion() {
    }

    static String current() {
        return Optional.ofNullable(ToolVersion.class.getPackage().getImplementationVersion()).orElse(DEV_VERSION);
    }
}
