package tech.konnek.coherence.modules.history;

import tech.konnek.coherence.modules.change.SpreadWindow;

import java.util.List;

/**
 * The samples of one repository along its main line, the switches between ways they show, and how many components
 * a change touched, window by window.
 */
public record HistoryResult(String repository, String profileHash, boolean shallow, List<Sample> samples,
                            List<Migration> migrations, List<Birth> births, List<SpreadWindow> spread) {

    public HistoryResult {
        samples = List.copyOf(samples);
        migrations = List.copyOf(migrations);
        births = List.copyOf(births);
        spread = List.copyOf(spread);
    }
}
