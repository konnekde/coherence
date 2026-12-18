package tech.konnek.coherence.modules.check;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;

import static org.junit.jupiter.api.Assertions.assertEquals;

class StandingTest {

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', value = {
            "below 80 percent of the maximum is within|7.0|10.0|WITHIN",
            "exactly 80 percent of the maximum is near|8.0|10.0|NEAR",
            "80 percent written in decimals is near whatever the binary rounding|0.56|0.7|NEAR",
            "between 80 percent and the maximum is near|9.0|10.0|NEAR",
            "exactly the maximum is near|10.0|10.0|NEAR",
            "above the maximum is over|10.01|10.0|OVER"})
    void a_value_stands_within_near_or_over_its_maximum(String label, double value, double maximum,
                                                        Standing expected) {
        assertEquals(expected, Standing.of(value, maximum));
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', value = {
            "a score below 0.8 is within|0.79|WITHIN",
            "a score that is 0.8 but for the binary division of 0.56 by 0.7 is near|0.7999999999999999|NEAR",
            "a score of 1 is near|1.0|NEAR",
            "a score above 1 is over|1.0001|OVER"})
    void a_score_is_a_value_against_a_maximum_of_1(String label, double score, Standing expected) {
        assertEquals(expected, Standing.ofScore(score));
    }
}
