package tech.konnek.coherence.modules.profile;

import java.util.Map;

/** The jobs to watch, each with its competing ways. */
public record Families(Map<String, Map<String, Family>> waysByJob) {

    public Families {
        waysByJob = Map.copyOf(waysByJob);
    }
}
