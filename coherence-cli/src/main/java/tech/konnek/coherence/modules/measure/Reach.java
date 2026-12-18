package tech.konnek.coherence.modules.measure;

/**
 * How many other project types a type reaches within three steps of use, as the nearest-rank 90th percentile over
 * the types of a component, and that figure divided by the number of its types; null when it has no types.
 */
public record Reach(Integer p90, Double p90Normalized) {
}
