package tech.konnek.coherence.modules.history;

/**
 * How a history is sampled: which changes of the main line it measures and how the change spread is read
 * ({@code sampling}), and whether one sample that cannot be relied on refuses the whole history ({@code strict}).
 */
public record HistoryOptions(Sampling sampling, boolean strict) {
}
