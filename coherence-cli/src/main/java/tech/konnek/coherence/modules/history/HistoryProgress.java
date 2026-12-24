package tech.konnek.coherence.modules.history;

import tech.konnek.coherence.modules.git.ChangeUnit;
import tech.konnek.coherence.utils.Progress;

/** Told when the measurement of one sample begins, so that the caller can show where the run is. */
@FunctionalInterface
public interface HistoryProgress {

    /** A progress that tells nobody. */
    HistoryProgress NONE = (index, total, unit, period) -> Progress.NONE;

    /**
     * The sample number {@code index} of {@code total} is about to be measured; the result hears its phases.
     * {@code period} is the sample's label, null when sampled by changes.
     */
    Progress sample(int index, int total, ChangeUnit unit, String period);
}
