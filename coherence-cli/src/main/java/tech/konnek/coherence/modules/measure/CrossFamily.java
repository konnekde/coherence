package tech.konnek.coherence.modules.measure;

/**
 * For one job of a component: the share of its classified types that reach more than one way of the job within
 * three steps, and the share of its eligible edges that cross ways. Each is null when there is nothing to divide.
 */
public record CrossFamily(String concern, Double share, Double edgeShare) {
}
