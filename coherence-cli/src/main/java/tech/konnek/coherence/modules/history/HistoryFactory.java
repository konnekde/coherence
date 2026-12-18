package tech.konnek.coherence.modules.history;

import tech.konnek.coherence.modules.history.internal.DefaultHistory;
import tech.konnek.coherence.modules.measure.Coherence;

public final class HistoryFactory {

    private HistoryFactory() {
    }

    public static History history(Coherence coherence) {
        return history(coherence, HistoryProgress.NONE);
    }

    /** The history tells {@code progress} when each sample begins. */
    public static History history(Coherence coherence, HistoryProgress progress) {
        return new DefaultHistory(coherence, progress);
    }
}
