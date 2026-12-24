package tech.konnek.coherence.modules.change;

import tech.konnek.coherence.modules.git.ChangeUnit;
import tech.konnek.coherence.modules.profile.Profile;

import java.util.List;

public interface ChangeSpread {

    /** What each of {@code units} did to the main sources, oldest first. */
    List<ChangeTouch> touches(List<ChangeUnit> units, Profile profile);

    /** The spread of {@code units} in tumbling windows of {@code window} ordinals, oldest first. */
    List<SpreadWindow> windows(List<ChangeUnit> units, Profile profile, int window);

    /** One window per group of {@link Period#groups}, in that order. */
    List<SpreadWindow> windows(List<ChangeUnit> units, Profile profile, Period period);
}
