package tech.konnek.coherence.modules.snapshot;

import java.util.Optional;

/** Where a source file sits, read from its path alone: the files the measure reads, found without parsing them. */
public interface PathLocator {

    /** The location of the file at {@code path}, or empty when the measure would leave that path out. */
    Optional<Location> locate(String path);
}
