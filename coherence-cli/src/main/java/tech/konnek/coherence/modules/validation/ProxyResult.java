package tech.konnek.coherence.modules.validation;

/**
 * How one proxy for costly change goes with a measure: the partial Spearman correlation and its 95% interval, each
 * null when there is none. {@code unavailableReason} says why the proxy cannot be used at all, and is null otherwise.
 */
public record ProxyResult(String proxy, Double partialRho, Double ciLow, Double ciHigh, String unavailableReason) {
}
