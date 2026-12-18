package tech.konnek.coherence.modules.check;

/**
 * A component whose {@code measure} (its key, as in coherence.json) is above its maximum. {@code where} names the
 * place that is over: a job and layer, or the whole component.
 */
public record Breach(String component, String measure, double value, double maximum, String where) {
}
