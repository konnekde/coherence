package tech.konnek.coherence.modules.check;

/** The highest ratio of a component's measures to their maxima, and the key of the measure that gave it. */
public record ComponentScore(String component, Double score, String measure) {
}
