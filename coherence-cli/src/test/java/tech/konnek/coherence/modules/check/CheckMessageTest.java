package tech.konnek.coherence.modules.check;

import tech.konnek.coherence.Profiles;
import tech.konnek.coherence.modules.measure.Measurement;
import tech.konnek.coherence.modules.profile.ScoreMode;

import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static tech.konnek.coherence.MeasuredComponents.*;

class CheckMessageTest {

    private static final Maxima BOTH_SET = Maxima.of(Profiles.withMaxima(Profiles.minimal(),
            Map.of("normalized_entropy", "0.50", "suppressions_per_kloc", "5.00", "fan_out_p90", "50",
                    "fan_in_p90", "50", "reach_p90_normalized", "5", "cross_family_reach", "5")), Map.of());

    private static final ProjectScore WORST_1_62_MEAN_0_71 = new ProjectScore(ScoreMode.WORST, 1.62, 1.62, "orders",
            "normalized_entropy", 0.71, List.of());

    @Test
    void the_header_is_the_score_line_and_each_line_pads_the_component_to_the_longest_name_plus_two() {
        final String message = CheckMessage.of(WORST_1_62_MEAN_0_71, List.of(
                new Breach("orders", "normalized_entropy", 0.81, 0.5, "database, layer db"),
                new Breach("billing", "suppressions_per_kloc", 7.5, 5.0, "whole component")), BOTH_SET);

        assertEquals("""
                Coherence check failed: score 1.62 > 1.00 (worst; mean 0.71)
                  orders   normalized entropy 0.81 > 0.50  (database, layer db)
                  billing  suppressions per 1000 lines 7.50 > 5.00  (whole component)""", message);
    }

    @Test
    void in_mean_mode_a_mean_within_1_00_passes_and_the_components_over_a_maximum_follow_as_warnings() {
        final ProjectScore mean = new ProjectScore(ScoreMode.MEAN, 0.71, 1.62, "orders", "normalized_entropy", 0.71,
                List.of());

        final String message = CheckMessage.of(mean, List.of(
                new Breach("orders", "normalized_entropy", 0.81, 0.5, "database, layer db"),
                new Breach("billing", "suppressions_per_kloc", 7.5, 5.0, "whole component")), BOTH_SET);

        assertEquals("""
                Coherence check passed: score 0.71 <= 1.00 (mean; worst 1.62)
                  orders   normalized entropy 0.81 > 0.50  (database, layer db)
                  billing  suppressions per 1000 lines 7.50 > 5.00  (whole component)""", message);
    }

    private static final Maxima ENTROPY_HALF_SUPPRESSIONS_FIVE = Maxima.of(Profiles.withMaxima(Profiles.minimal(),
            Map.of("normalized_entropy", "0.50", "suppressions_per_kloc", "5.00")), Map.of());

    private static String meanMessage(double ordersEntropy, double billingSuppressions) {
        final Measurement shop = measurement(component("orders", 0.0, mix("db", "database", ordersEntropy)),
                component("billing", billingSuppressions));
        return CheckMessage.of(Score.of(shop, ENTROPY_HALF_SUPPRESSIONS_FIVE, ScoreMode.MEAN), List.of(),
                ENTROPY_HALF_SUPPRESSIONS_FIVE).lines().findFirst().orElseThrow();
    }

    @Test
    void in_mean_mode_a_mean_above_1_00_fails_though_it_is_lower_than_the_worst_component() {
        assertEquals("Coherence check failed: score 1.41 > 1.00 (mean; worst 1.62)", meanMessage(0.81, 6.0));
    }

    @Test
    void a_mean_of_exactly_1_00_passes() {
        assertEquals("Coherence check passed: score 1.00 <= 1.00 (mean; worst 1.50)", meanMessage(0.75, 2.5));
    }

    @Test
    void with_no_ratio_at_all_the_check_passes_and_says_no_maximum_is_set() {
        final Maxima everyMaximumOff = Maxima.of(Profiles.withMaxima(Profiles.minimal(), Map.of(
                "normalized_entropy", "off", "suppressions_per_kloc", "off", "fan_out_p90", "off",
                "reach_p90_normalized", "off", "cross_family_reach", "off")), Map.of());
        final Measurement shop = measurement(component("orders", 4.0, mix("db", "database", 0.81)));

        assertEquals("Coherence check passed: no maximum set",
                CheckMessage.of(Score.of(shop, everyMaximumOff, ScoreMode.WORST), List.of(), everyMaximumOff));
    }

    @Test
    void a_component_over_two_maxima_has_a_line_for_each_measure() {
        final String message = CheckMessage.of(WORST_1_62_MEAN_0_71, List.of(
                new Breach("orders", "normalized_entropy", 0.81, 0.5, "database, layer db"),
                new Breach("orders", "suppressions_per_kloc", 7.5, 5.0, "whole component")), BOTH_SET);

        assertEquals("""
                Coherence check failed: score 1.62 > 1.00 (worst; mean 0.71)
                  orders  normalized entropy 0.81 > 0.50  (database, layer db)
                  orders  suppressions per 1000 lines 7.50 > 5.00  (whole component)""", message);
    }

    @Test
    void measures_with_no_maximum_are_named_on_a_last_line() {
        final String message = CheckMessage.of(WORST_1_62_MEAN_0_71, List.of(
                new Breach("orders", "normalized_entropy", 0.81, 0.5, "database, layer db")),
                Maxima.of(Profiles.withMaxima(Profiles.minimal(), Map.of("normalized_entropy", "0.50",
                        "fan_out_p90", "50", "reach_p90_normalized", "off")), Map.of()));

        assertTrue(message.endsWith("\nno maximum: suppressions per 1000 lines, fan-in p90, reach p90 normalized, "
                + "cross-family reach"), message);
    }

    @Test
    void a_fan_in_line_names_fan_in_p90_with_whole_numbers() {
        final String message = CheckMessage.of(WORST_1_62_MEAN_0_71, List.of(
                new Breach("orders", "fan_in_p90", 3.0, 2.0, "whole component")), BOTH_SET);

        assertEquals("""
                Coherence check failed: score 1.62 > 1.00 (worst; mean 0.71)
                  orders  fan-in p90 3 > 2  (whole component)""", message);
    }

    @Test
    void a_cross_family_reach_line_names_the_worst_job_in_brackets() {
        final String message = CheckMessage.of(WORST_1_62_MEAN_0_71, List.of(
                new Breach("orders", "cross_family_reach", 0.6, 0.5, "http")), BOTH_SET);

        assertEquals("""
                Coherence check failed: score 1.62 > 1.00 (worst; mean 0.71)
                  orders  cross-family reach 0.60 > 0.50  (http)""", message);
    }
}
