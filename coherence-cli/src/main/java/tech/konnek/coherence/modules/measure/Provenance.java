package tech.konnek.coherence.modules.measure;

import java.util.List;

/** What was measured: the commit, the profile that steered it and what the profile left out. */
public record Provenance(String repository, String commit, String profileName, String profileHash,
                         List<String> excluded) {

    public Provenance {
        excluded = List.copyOf(excluded);
    }
}
