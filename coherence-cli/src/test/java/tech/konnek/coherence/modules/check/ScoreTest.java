package tech.konnek.coherence.modules.check;

import tech.konnek.coherence.Profiles;
import tech.konnek.coherence.modules.measure.*;
import tech.konnek.coherence.modules.profile.ScoreMode;

import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static tech.konnek.coherence.MeasuredComponents.*;

class ScoreTest {

    private static final Maxima ENTROPY_HALF_SUPPRESSIONS_FIVE = Maxima.of(Profiles.withMaxima(Profiles.minimal(),
            Map.of("normalized_entropy", "0.50", "suppressions_per_kloc", "5.00")), Map.of());

    private static final Measurement CHECK_FAILS = measurement(
            component("orders", 1000, 4.0, mix("db", "database", 0.81)),
            component("billing", 1000, 7.5, mix("db", "database", 0.25)),
            component("catalog", 5000, 0.0, mix("db", "database", 0.185)));

    @Test
    void the_worst_component_is_the_one_with_the_highest_ratio_and_the_score_names_it_and_its_measure() {
        final ProjectScore score = Score.of(CHECK_FAILS, ENTROPY_HALF_SUPPRESSIONS_FIVE, ScoreMode.WORST);

        assertEquals(1.62, score.worst());
        assertEquals("orders", score.worstComponent());
        assertEquals("normalized_entropy", score.worstMeasure());
        assertEquals(score.worst(), score.value());
    }

    @Test
    void the_mean_weighs_each_component_score_by_its_lines() {
        final ProjectScore score = Score.of(CHECK_FAILS, ENTROPY_HALF_SUPPRESSIONS_FIVE, ScoreMode.WORST);

        assertEquals(0.71, score.mean());
    }

    @Test
    void a_component_scores_its_highest_ratio_and_the_ratio_of_an_off_measure_is_left_out() {
        final Maxima suppressionsOff = Maxima.of(Profiles.withMaxima(Profiles.minimal(),
                Map.of("normalized_entropy", "0.50", "suppressions_per_kloc", "off")), Map.of());

        final ProjectScore score = Score.of(CHECK_FAILS, suppressionsOff, ScoreMode.WORST);

        assertEquals(List.of(new ComponentScore("orders", 1.62, "normalized_entropy"),
                new ComponentScore("billing", 0.5, "normalized_entropy"),
                new ComponentScore("catalog", 0.37, "normalized_entropy")), score.components());
    }

    @Test
    void a_component_with_no_data_or_only_an_intended_mix_has_no_score_and_does_not_change_the_mean() {
        final ComponentMeasures audit = component("audit", 500, null, mix("db", "database", null));
        final ComponentMeasures legacy = component("legacy", 500, null, mix("db", "database", 0.9, true));
        final List<ComponentMeasures> shop = new ArrayList<>(CHECK_FAILS.components());
        shop.addAll(List.of(audit, legacy));

        final ProjectScore score = Score.of(measurement(shop.toArray(ComponentMeasures[]::new)),
                ENTROPY_HALF_SUPPRESSIONS_FIVE, ScoreMode.WORST);

        assertEquals(List.of(new ComponentScore("audit", null, null), new ComponentScore("legacy", null, null)),
                score.components().subList(3, 5));
        assertEquals(0.71, score.mean());
        assertEquals(1.62, score.worst());
    }

    @Test
    void equal_worst_scores_name_the_component_that_comes_first_by_name() {
        final ProjectScore score = Score.of(measurement(
                component("orders", 4.0, mix("db", "database", 0.81)),
                component("billing", 4.0, mix("db", "database", 0.81))), ENTROPY_HALF_SUPPRESSIONS_FIVE,
                ScoreMode.WORST);

        assertEquals("billing", score.worstComponent());
    }

    @Test
    void with_no_maximum_anywhere_there_is_no_worst_and_no_mean() {
        final Maxima everyMaximumOff = Maxima.of(Profiles.withMaxima(Profiles.minimal(), Map.of(
                "normalized_entropy", "off", "suppressions_per_kloc", "off")), Map.of());

        final ProjectScore score = Score.of(CHECK_FAILS, everyMaximumOff, ScoreMode.WORST);

        assertEquals(new ProjectScore(ScoreMode.WORST, null, null, null, null, null, List.of(
                new ComponentScore("orders", null, null), new ComponentScore("billing", null, null),
                new ComponentScore("catalog", null, null))), score);
    }
}
