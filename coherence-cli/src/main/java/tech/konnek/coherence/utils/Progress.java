package tech.konnek.coherence.utils;

/** Told when a phase of a run begins, so that the caller can show where the run is. */
@FunctionalInterface
public interface Progress {

    /** A progress that tells nobody. */
    Progress NONE = phase -> {
    };

    void started(String phase);
}
