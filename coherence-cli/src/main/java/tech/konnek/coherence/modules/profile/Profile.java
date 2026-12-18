package tech.konnek.coherence.modules.profile;

import java.math.BigDecimal;
import java.util.*;

/**
 * What the maintainer wrote in coherence.json: where to look, how code groups, and the competing ways per job.
 * {@code name} is the file name, {@code hash} the SHA-256 of its bytes. {@code maxima} holds the text written for
 * each measure: a number or {@code off}. {@code score} says which project figure the check holds to 1.00.
 * {@code outlierComponents} is how many components a change may touch before the change spread flags it.
 */
public record Profile(String name, String hash, Scan scan, Components components, Roles roles, Families families,
                      List<Intentional> intentional, SuppressionMarkers suppressions, Map<String, String> maxima,
                      Hubs hubs, ScoreMode score, int outlierComponents) {

    /** The measures the maxima section may name, by their key in coherence.json. */
    public static final Set<String> MAXIMUM_MEASURES = Set.of("normalized_entropy", "suppressions_per_kloc",
            "fan_out_p90", "fan_in_p90", "reach_p90_normalized", "cross_family_reach");

    private static final String OFF = "off";

    public Profile {
        intentional = List.copyOf(intentional);
        maxima = Map.copyOf(maxima);
    }

    /**
     * A maximum as written: a number above 0, or {@code off}, which gives none.
     *
     * @throws IllegalArgumentException when the text is neither
     */
    public static OptionalDouble parseMaximum(String text) {
        if (OFF.equals(text)) {
            return OptionalDouble.empty();
        }
        final BigDecimal number = new BigDecimal(text);
        if (number.signum() <= 0) {
            throw new IllegalArgumentException("a maximum is above 0: " + text);
        }
        return OptionalDouble.of(number.doubleValue());
    }
}
