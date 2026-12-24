package tech.konnek.coherence.modules.history;

import tech.konnek.coherence.modules.change.Period;

import java.util.Objects;

/** Which changes of the main line a history measures, and how it groups changes for the change spread. */
public sealed interface Sampling permits Sampling.EveryChanges, Sampling.ByPeriod {

    /**
     * Every {@code every}-th change and HEAD; the spread in tumbling windows of {@code window} changes.
     *
     * @throws IllegalArgumentException when {@code every} or {@code window} is below 1
     */
    record EveryChanges(int every, int window) implements Sampling {

        /** The default of --every, --window, coherence.every and coherence.window. */
        public static final int DEFAULT_CHANGES = 100;

        public EveryChanges {
            if (every < 1) {
                throw new IllegalArgumentException("every must be at least 1: " + every);
            }
            if (window < 1) {
                throw new IllegalArgumentException("window must be at least 1: " + window);
            }
        }
    }

    /**
     * The last change of each {@code period} that has one; the spread in one window per such period.
     *
     * @throws NullPointerException when {@code period} is null
     */
    record ByPeriod(Period period) implements Sampling {

        public ByPeriod {
            Objects.requireNonNull(period, "period");
        }
    }
}
