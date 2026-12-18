package tech.konnek.coherence.modules.check;

import tech.konnek.coherence.modules.profile.Profile;

import java.util.*;

/** The highest value each measure may have: from an override, the profile, or the built-in table, in that order. */
public final class Maxima {

    /** Each is the 90th percentile of its measure over the gated codebase; none is recorded yet. */
    private static final Map<String, String> BUILT_IN = Map.of();

    private final Map<String, OptionalDouble> chosen;

    private Maxima(Map<String, OptionalDouble> chosen) {
        this.chosen = chosen;
    }

    /**
     * {@code overrides} hold a number above 0 or {@code off} per measure; a measure left out takes the profile's value.
     *
     * @throws InvalidMaximumException when an override or a profile value is neither
     */
    public static Maxima of(Profile profile, Map<String, String> overrides) {
        return of(profile, overrides, BUILT_IN);
    }

    static Maxima of(Profile profile, Map<String, String> overrides, Map<String, String> builtIn) {
        final Map<String, String> text = new HashMap<>(builtIn);
        text.putAll(profile.maxima());
        text.putAll(overrides);
        final Map<String, OptionalDouble> chosen = new HashMap<>();
        text.forEach((measure, written) -> chosen.put(measure, parse(measure, written)));
        return new Maxima(chosen);
    }

    private static OptionalDouble parse(String measure, String written) {
        try {
            return Profile.parseMaximum(written);
        } catch (IllegalArgumentException e) {
            throw new InvalidMaximumException(measure);
        }
    }

    /** The maximum of the measure; empty when it is off or no source names one. */
    public OptionalDouble maximum(String measure) {
        return chosen.getOrDefault(measure, OptionalDouble.empty());
    }
}
