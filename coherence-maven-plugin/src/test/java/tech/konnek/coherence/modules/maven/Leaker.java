package tech.konnek.coherence.modules.maven;

import tech.konnek.coherence.modules.cli.internal.Environment;

public final class Leaker {

    public Class<?> leak() {
        return Environment.class;
    }
}
