package tech.konnek.coherence.modules.check;

import tech.konnek.coherence.Profiles;
import tech.konnek.coherence.modules.measure.ClassMeasures;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;

import java.util.*;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.params.provider.Arguments.arguments;

class ClassScoreTest {

    private static final Map<String, String> FIVE_HALF_FIVE = Map.of(
            "fan_out_p90", "5", "reach_p90_normalized", "0.50", "suppressions_per_kloc", "5.00");

    private static Maxima maxima(Map<String, String> chosen) {
        return Maxima.of(Profiles.withMaxima(Profiles.minimal(), chosen), Map.of());
    }

    private static ClassMeasures router(int fanOut, OptionalDouble reach, OptionalDouble suppressions) {
        return new ClassMeasures("orders.Router", "orders", 100, fanOut, 0,
                reach.isPresent() ? reach.getAsDouble() : null,
                suppressions.isPresent() ? suppressions.getAsDouble() : null, false,
                false);
    }

    private static ClassScore scored(Double score, String measure, Double value, Double maximum) {
        return new ClassScore("orders.Router", "orders", score, measure, value, maximum, false, false);
    }

    @Test
    void a_class_scores_its_highest_ratio_to_a_maximum_and_names_the_measure_behind_it() {
        final ClassScore score = ClassScore.of(router(10, OptionalDouble.of(0.25), OptionalDouble.of(0.0)),
                maxima(FIVE_HALF_FIVE));

        assertEquals(2.0, score.score());
        assertEquals("fan_out_p90", score.measure());
    }

    @Test
    void a_class_used_by_12_classes_against_a_fan_in_maximum_of_6_scores_2_from_fan_in_p90() {
        final ClassMeasures magnet = new ClassMeasures("orders.Json", "orders", 100, 1, 12, 0.25, 0.0, false, false);

        final ClassScore score = ClassScore.of(magnet, maxima(with("fan_in_p90", "6")));

        assertEquals(2.0, score.score());
        assertEquals("fan_in_p90", score.measure());
    }

    private static Map<String, String> with(String measure, String maximum) {
        final Map<String, String> chosen = new HashMap<>(FIVE_HALF_FIVE);
        chosen.put(measure, maximum);
        return chosen;
    }

    static Stream<Arguments> skipped() {
        return Stream.of(
                arguments("a measure that is off is left out", with("fan_out_p90", "off"),
                        router(10, OptionalDouble.of(0.25), OptionalDouble.empty()),
                        scored(0.5, "reach_p90_normalized", 0.25, 0.5)),
                arguments("a measure with no maximum is left out", Map.of("fan_out_p90", "5"),
                        router(1, OptionalDouble.of(0.9), OptionalDouble.of(3.0)),
                        scored(0.2, "fan_out_p90", 1.0, 5.0)),
                arguments("a figure that is null is left out", with("fan_out_p90", "off"),
                        router(10, OptionalDouble.empty(), OptionalDouble.of(2.5)),
                        scored(0.5, "suppressions_per_kloc", 2.5, 5.0)),
                arguments("no maximum at all gives no score, not 0.00", Map.of(),
                        router(10, OptionalDouble.of(0.25), OptionalDouble.of(1.0)), scored(null, null, null, null)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("skipped")
    void a_measure_that_is_off_has_no_maximum_or_no_figure_does_not_count_in_the_score(String label,
            Map<String, String> maxima, ClassMeasures figures, ClassScore expected) {
        assertEquals(expected, ClassScore.of(figures, maxima(maxima)));
    }
}
