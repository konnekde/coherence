package tech.konnek.coherence.modules.measure;

import java.util.List;

/**
 * How many project types each type of a component uses directly (fan-out) and is used by (fan-in), as nearest-rank
 * percentiles over its types; null when the component has no types. {@code hubCandidates} are the qualified names
 * of its types used far more than the others.
 */
public record Degree(Integer fanOutP90, Integer fanOutMax, Integer fanInP90, List<String> hubCandidates) {

    public Degree {
        hubCandidates = List.copyOf(hubCandidates);
    }
}
