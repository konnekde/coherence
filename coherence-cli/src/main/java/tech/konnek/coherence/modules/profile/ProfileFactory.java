package tech.konnek.coherence.modules.profile;

import tech.konnek.coherence.modules.profile.internal.ProfileReader;

import java.nio.file.Path;

public final class ProfileFactory {

    private ProfileFactory() {
    }

    public static Profile load(Path file) {
        return ProfileReader.read(file);
    }
}
