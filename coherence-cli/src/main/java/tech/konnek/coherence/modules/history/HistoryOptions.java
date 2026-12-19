package tech.konnek.coherence.modules.history;

/**
 * How a history is sampled: every {@code every}-th change of the main line, the {@code window} of changes over
 * which the change spread is read, and whether one sample that cannot be relied on refuses the whole history
 * ({@code strict}).
 */
public record HistoryOptions(int every, int window, boolean strict) {

    /**
     * @throws IllegalArgumentException when {@code every} or {@code window} is below 1
     */
    public HistoryOptions {
        if (every < 1) {
            throw new IllegalArgumentException("every must be at least 1: " + every);
        }
        if (window < 1) {
            throw new IllegalArgumentException("window must be at least 1: " + window);
        }
    }
}
