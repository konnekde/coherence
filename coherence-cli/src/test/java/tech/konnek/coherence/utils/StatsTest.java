package tech.konnek.coherence.utils;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class StatsTest {

    @ParameterizedTest(name = "shares {0} give {1} bits")
    @CsvSource(delimiter = '|', textBlock = """
            0.8 0.2 | 0.7219
            1.0     | 0
            0.5 0.5 | 1
            """)
    void the_entropy_of_a_layer_follows_its_shares(String shares, double bits) {
        final double[] parsed = Arrays.stream(shares.split(" ")).mapToDouble(Double::parseDouble).toArray();

        assertEquals(bits, Stats.entropyBits(parsed), 0.00005);
    }

    @ParameterizedTest(name = "{0} is {1} to 4 decimals")
    @CsvSource({"0.12345,0.1234", "0.12355,0.1236", "0.50006,0.5001", "0.50004,0.5"})
    void a_figure_is_rounded_half_even_to_4_decimals(double figure, double rounded) {
        assertEquals(rounded, Stats.rounded(figure));
    }

    @ParameterizedTest(name = "p{0} of [1, 2, 3, 4, 10] is {1}")
    @CsvSource({"50,3", "90,10"})
    void a_percentile_is_the_nearest_rank_value(int percent, double expected) {
        assertEquals(expected, Stats.percentile(List.of(1, 2, 3, 4, 10), percent));
    }

    @Test
    void the_percentile_of_no_values_is_null() {
        assertNull(Stats.percentile(List.of(), 90));
    }

    @Test
    void spearman_ranks_ties_by_their_average() {
        assertEquals(0.9487, Stats.spearman(new double[] {1, 2, 2, 3}, new double[] {1, 3, 2, 4}), 0.00005);
    }

    @Test
    void a_control_takes_its_share_out_of_the_rank_correlation() {
        final double[] x = {1, 2, 3, 4, 5, 6, 7, 8};
        final double[] y = {2, 1, 4, 3, 6, 5, 8, 7};
        final double[] z = {1, 3, 2, 5, 4, 7, 6, 8};

        assertEquals(0.9048, Stats.spearman(x, y), 0.00005);
        assertEquals(0.9819, Stats.partialSpearman(x, y, new double[][] {z}), 0.00005);
    }

    @ParameterizedTest(name = "{0} against 1 2 3 4 is {1}")
    @CsvSource({"10 20 30 40,1", "40 30 20 10,-1"})
    void sorted_input_gives_plus_1_and_reversed_input_minus_1(String y, double expected) {
        assertEquals(expected, Stats.spearman(new double[] {1, 2, 3, 4}, parsed(y)), 0.00005);
    }

    private static final double[] X = {1, 2, 3, 4, 5, 6, 7, 8, 9, 10};

    private static final double[] Y = {2, 1, 4, 3, 7, 5, 6, 10, 8, 9};

    private static final double[][] NO_CONTROLS = {};

    @Test
    void the_same_seed_gives_the_same_bootstrap_interval_and_it_contains_the_estimate() {
        final Interval first = Stats.bootstrap(X, Y, NO_CONTROLS, 1000, 7);

        assertEquals(first, Stats.bootstrap(X, Y, NO_CONTROLS, 1000, 7));
        final double estimate = Stats.spearman(X, Y);
        assertTrue(first.low() <= estimate && estimate <= first.high(), first.toString());
    }

    @Test
    void a_resample_without_variance_is_skipped_and_counted_and_the_rest_still_give_an_interval() {
        final double[] mostlyOne = {1, 1, 1, 1, 1, 1, 1, 2};

        final Interval interval = Stats.bootstrap(mostlyOne, Y, NO_CONTROLS, 1000, 7);

        assertTrue(interval.skipped() > 0 && interval.skipped() < 900, interval.toString());
        assertNotNull(interval.low());
    }

    @ParameterizedTest(name = "{0} usable resamples give an interval: {1}")
    @CsvSource({"99,false", "100,true"})
    void fewer_than_100_usable_resamples_give_no_interval(int resamples, boolean given) {
        assertEquals(given, Stats.bootstrap(X, Y, NO_CONTROLS, resamples, 7).low() != null);
    }

    @Test
    void a_list_without_variance_skips_every_resample_and_gives_no_interval() {
        final Interval interval = Stats.bootstrap(new double[] {4, 4, 4, 4, 4, 4, 4, 4}, Y, NO_CONTROLS, 1000, 7);

        assertEquals(1000, interval.skipped());
        assertNull(interval.low());
        assertNull(interval.high());
    }

    @ParameterizedTest(name = "{0} against {1} has no coefficient")
    @CsvSource({"5 5 5 5,1 2 3 4", "1 2 3 4,7 7 7 7"})
    void a_constant_list_gives_no_coefficient(String x, String y) {
        assertNull(Stats.spearman(parsed(x), parsed(y)));
    }

    @Test
    void a_constant_control_takes_nothing_out() {
        final double[] x = {1, 2, 3, 4, 5};
        final double[] y = {2, 1, 4, 3, 5};

        assertEquals(Stats.spearman(x, y), Stats.partialSpearman(x, y, new double[][] {{9, 9, 9, 9, 9}}), 1e-12);
    }

    private static double[] parsed(String numbers) {
        return Arrays.stream(numbers.split(" ")).mapToDouble(Double::parseDouble).toArray();
    }

    @Test
    void three_values_and_one_control_give_no_coefficient() {
        assertNull(Stats.partialSpearman(new double[] {1, 2, 3}, new double[] {3, 1, 2},
                new double[][] {{1, 3, 2}}));
    }
}
