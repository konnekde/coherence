package tech.konnek.coherence.modules.history;

import tech.konnek.coherence.modules.git.Commit;

/** The first sample in which a way shows up in a component's job. */
public record Birth(String component, String concern, String family, int ordinal, Commit commit) {

    /** The birth at the change that {@code sha} names in {@code repository}, as a file names it. */
    public static Birth of(String repository, String component, String concern, String family, int ordinal,
                           String sha) {
        return new Birth(component, concern, family, ordinal, new Commit(repository, sha));
    }

    /** The full object name of the change. */
    public String sha() {
        return commit.sha();
    }
}
