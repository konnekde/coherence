package tech.konnek.coherence.modules.check;

import tech.konnek.coherence.Profiles;
import tech.konnek.coherence.modules.profile.Profile;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class MaximaTest {

    private static final String ENTROPY = "normalized_entropy";

    @Test
    void a_number_in_the_profile_is_the_maximum_and_an_absent_value_is_none() {
        final Maxima maxima = Maxima.of(Profiles.withMaxima(Profiles.minimal(), Map.of(ENTROPY, "0.5")), Map.of());

        assertEquals(OptionalDouble.of(0.5), maxima.maximum(ENTROPY));
        assertEquals(OptionalDouble.empty(), maxima.maximum("suppressions_per_kloc"));
    }

    @Test
    void an_override_beats_the_value_in_the_profile() {
        final Maxima maxima = Maxima.of(Profiles.withMaxima(Profiles.minimal(), Map.of(ENTROPY, "0.5")),
                Map.of(ENTROPY, "0.9"));

        assertEquals(OptionalDouble.of(0.9), maxima.maximum(ENTROPY));
    }

    @Test
    void the_built_in_value_applies_only_when_neither_an_override_nor_the_profile_names_one() {
        final Map<String, String> builtIn = Map.of(ENTROPY, "0.7");

        assertEquals(OptionalDouble.of(0.7), Maxima.of(Profiles.minimal(), Map.of(), builtIn).maximum(ENTROPY));
        assertEquals(OptionalDouble.of(0.5), Maxima.of(Profiles.withMaxima(Profiles.minimal(),
                Map.of(ENTROPY, "0.5")), Map.of(), builtIn).maximum(ENTROPY));
    }

    @Test
    void off_in_the_profile_or_in_an_override_gives_no_maximum() {
        final Maxima fromProfile = Maxima.of(Profiles.withMaxima(Profiles.minimal(), Map.of(ENTROPY, "off")),
                Map.of(), Map.of(ENTROPY, "0.7"));
        final Maxima fromOverride = Maxima.of(Profiles.withMaxima(Profiles.minimal(), Map.of(ENTROPY, "0.5")),
                Map.of(ENTROPY, "off"));

        assertEquals(OptionalDouble.empty(), fromProfile.maximum(ENTROPY));
        assertEquals(OptionalDouble.empty(), fromOverride.maximum(ENTROPY));
    }

    @ParameterizedTest(name = "an override of {0} is refused")
    @ValueSource(strings = {"abc", "0", "-1"})
    void an_override_that_is_no_number_above_0_and_not_off_is_refused_naming_the_measure(String text) {
        final InvalidMaximumException refusal = assertThrows(InvalidMaximumException.class,
                () -> Maxima.of(Profiles.minimal(), Map.of(ENTROPY, text)));

        assertEquals(ENTROPY, refusal.measure());
        assertEquals("maximum \"normalized_entropy\" must be a number above 0 or off", refusal.getMessage());
    }

    @Test
    void no_built_in_value_is_recorded_yet_so_nothing_is_checked_unless_the_profile_or_pom_says_so() {
        final Maxima maxima = Maxima.of(Profiles.minimal(), Map.of());

        assertEquals(OptionalDouble.empty(), maxima.maximum(ENTROPY));
        assertEquals(OptionalDouble.empty(), maxima.maximum("suppressions_per_kloc"));
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"fan_out_p90", "fan_in_p90", "reach_p90_normalized", "cross_family_reach"})
    void an_override_beats_the_profile_which_beats_the_built_in_value_and_off_gives_none(String measure) {
        final Map<String, String> builtIn = Map.of(measure, "9");
        final Profile profiled = Profiles.withMaxima(Profiles.minimal(), Map.of(measure, "5"));

        assertEquals(OptionalDouble.of(9), Maxima.of(Profiles.minimal(), Map.of(), builtIn).maximum(measure));
        assertEquals(OptionalDouble.of(5), Maxima.of(profiled, Map.of(), builtIn).maximum(measure));
        assertEquals(OptionalDouble.of(7), Maxima.of(profiled, Map.of(measure, "7"), builtIn).maximum(measure));
        assertEquals(OptionalDouble.empty(), Maxima.of(profiled, Map.of(measure, "off"), builtIn).maximum(measure));
    }
}
