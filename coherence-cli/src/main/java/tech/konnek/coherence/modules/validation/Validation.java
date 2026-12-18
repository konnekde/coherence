package tech.konnek.coherence.modules.validation;

import tech.konnek.coherence.modules.git.ChangeUnit;
import tech.konnek.coherence.modules.history.HistoryResult;
import tech.konnek.coherence.modules.profile.Profile;

import java.util.List;

public interface Validation {

    /**
     * Asks of each measure whether the components that score worse also change at a higher cost, across the
     * components at the newest sample and over time. {@code units} are the changes up to that sample; the profile
     * tells which component each of their files belongs to.
     */
    ValidationResult validate(HistoryResult history, List<ChangeUnit> units, Profile profile);
}
