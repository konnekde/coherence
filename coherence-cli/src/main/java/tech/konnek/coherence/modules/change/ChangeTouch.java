package tech.konnek.coherence.modules.change;

import java.util.*;

/**
 * What one change did to the main sources: the lines it added and deleted in each component it touched, the lines it
 * changed in all, whether it touched any main source at all, and whether it touched more components than the
 * profile's outlier limit.
 */
public record ChangeTouch(int ordinal, Map<String, Integer> churnByComponent, int churn, boolean inScope,
                          boolean outlier) {

    public ChangeTouch {
        churnByComponent = Map.copyOf(churnByComponent);
    }

    /** The components the change touched. */
    public Set<String> components() {
        return churnByComponent.keySet();
    }
}
