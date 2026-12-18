package tech.konnek.coherence.modules.check;

import tech.konnek.coherence.Profiles;
import tech.konnek.coherence.modules.measure.*;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static tech.konnek.coherence.MeasuredComponents.*;

class BreachesTest {

    private static final Maxima ENTROPY_HALF_SUPPRESSIONS_FIVE = Maxima.of(Profiles.withMaxima(Profiles.minimal(),
            Map.of("normalized_entropy", "0.50", "suppressions_per_kloc", "5.00")), Map.of());

    private static List<Breach> breaches(ComponentMeasures... components) {
        return Breaches.of(measurement(components), ENTROPY_HALF_SUPPRESSIONS_FIVE);
    }

    @Test
    void a_component_over_each_maximum_is_listed_with_where_it_is_over_and_the_worst_comes_first() {
        final List<Breach> breaches = breaches(
                component("catalog", 0.0, mix("db", "database", 0.185)),
                component("billing", 7.5, mix("db", "database", 0.25)),
                component("orders", 4.0, mix("db", "database", 0.81)));

        assertEquals(List.of(
                new Breach("orders", "normalized_entropy", 0.81, 0.5, "database, layer db"),
                new Breach("billing", "suppressions_per_kloc", 7.5, 5.0, "whole component")), breaches);
    }

    @Test
    void components_are_ordered_by_how_far_over_the_maximum_they_are_whatever_the_measure() {
        final List<Breach> breaches = breaches(
                component("catalog", 4.0, mix("db", "database", 0.60)),
                component("billing", 7.5, mix("db", "database", 0.25)),
                component("orders", 4.0, mix("db", "database", 0.81)));

        assertEquals(List.of("orders", "billing", "catalog"),
                breaches.stream().map(Breach::component).toList());
    }

    @Test
    void a_component_over_two_maxima_is_listed_once_per_measure_ordered_by_ratio_then_component_then_measure() {
        final List<Breach> breaches = breaches(
                component("billing", 7.5, mix("db", "database", 0.75)),
                component("orders", 4.0, mix("db", "database", 0.81)));

        assertEquals(List.of("orders normalized_entropy", "billing normalized_entropy",
                "billing suppressions_per_kloc"),
                breaches.stream().map(breach -> breach.component() + " " + breach.measure()).toList());
    }

    @Test
    void two_components_equally_far_over_a_maximum_are_listed_in_name_order() {
        final List<Breach> breaches = breaches(
                component("orders", 4.0, mix("db", "database", 0.75)),
                component("billing", 4.0, mix("db", "database", 0.75)));

        assertEquals(List.of("billing", "orders"), breaches.stream().map(Breach::component).toList());
    }

    @Test
    void suppressions_are_compared_after_rounding_to_4_decimals_too() {
        assertEquals(List.of(), breaches(component("billing", 5.00004)));
        assertEquals(1, breaches(component("billing", 5.00006)).size());
    }

    @Test
    void a_measure_with_no_maximum_is_not_checked() {
        final Maxima unset = Maxima.of(Profiles.withMaxima(Profiles.minimal(), Map.of("suppressions_per_kloc", "off")),
                Map.of());

        assertEquals(List.of(), Breaches.of(measurement(component("orders", 99.0, mix("db", "database", 0.99))),
                unset));
    }

    @Test
    void a_measure_with_no_data_never_breaches() {
        assertEquals(List.of(), breaches(component("audit", null, mix("db", "database", null))));
    }

    @Test
    void an_intended_mix_over_the_maximum_does_not_breach_and_the_next_mix_still_can() {
        final ComponentMeasures orders = component("orders", 0.0,
                mix("db", "database", 0.9, true), mix("http", "json", 0.6));

        assertEquals(List.of(new Breach("orders", "normalized_entropy", 0.6, 0.5, "json, layer http")),
                breaches(orders));
        assertEquals(List.of(), breaches(component("billing", 0.0, mix("db", "database", 0.9, true))));
    }

    @Test
    void components_whose_values_are_equal_after_rounding_are_listed_in_name_order() {
        final List<Breach> breaches = breaches(
                component("orders", 0.0, mix("db", "database", 0.60004)),
                component("billing", 0.0, mix("db", "database", 0.60001)));

        assertEquals(List.of("billing", "orders"), breaches.stream().map(Breach::component).toList());
    }

    @Test
    void suppressions_at_exactly_the_maximum_do_not_breach() {
        assertEquals(List.of(), breaches(component("billing", 5.0)));
    }

    @ParameterizedTest(name = "an entropy of {0} against 0.50 is {1}")
    @CsvSource({"0.50004,not a breach,0", "0.50006,a breach,1"})
    void a_value_is_compared_with_its_maximum_after_rounding_to_4_decimals(double entropy, String label,
                                                                          int expected) {
        assertEquals(expected, breaches(component("orders", 0.0, mix("db", "database", entropy))).size());
    }

    private static final Maxima ALL_FOUR = Maxima.of(Profiles.withMaxima(Profiles.minimal(), Map.of(
            "normalized_entropy", "0.50", "suppressions_per_kloc", "5.00", "fan_out_p90", "5",
            "reach_p90_normalized", "0.50")), Map.of());

    @Test
    void a_fan_out_p90_and_a_reach_above_their_maxima_breach_for_the_whole_component_and_no_data_never_does() {
        final List<Breach> breaches = Breaches.of(measurement(reaching("orders", 3, 0.64),
                reaching("billing", 7, 0.3), reaching("audit", null, null)), ALL_FOUR);

        assertEquals(List.of(new Breach("billing", "fan_out_p90", 7.0, 5.0, "whole component"),
                new Breach("orders", "reach_p90_normalized", 0.64, 0.5, "whole component")), breaches);
    }

    @ParameterizedTest(name = "a reach of {0} against 0.50 is {1}")
    @CsvSource({"0.50004,not a breach,0", "0.50006,a breach,1"})
    void a_reach_is_compared_with_its_maximum_after_rounding_to_4_decimals(double reach, String label,
                                                                          int expected) {
        assertEquals(expected, Breaches.of(measurement(reaching("orders", 1, reach)), ALL_FOUR).size());
    }

    private static final Maxima FAN_IN_TWO = Maxima.of(Profiles.withMaxima(Profiles.minimal(),
            Map.of("fan_in_p90", "2")), Map.of());

    @Test
    void a_fan_in_p90_above_its_maximum_breaches_for_the_whole_component_and_at_it_or_with_no_data_never_does() {
        final List<Breach> breaches = Breaches.of(measurement(used("orders", 3), used("billing", 2),
                used("audit", null)), FAN_IN_TWO);

        assertEquals(List.of(new Breach("orders", "fan_in_p90", 3.0, 2.0, "whole component")), breaches);
    }

    private static final Maxima CROSS_HALF = Maxima.of(Profiles.withMaxima(Profiles.minimal(),
            Map.of("cross_family_reach", "0.50")), Map.of());

    @Test
    void a_component_is_checked_for_cross_family_reach_at_its_worst_job_and_no_data_never_breaches() {
        final List<Breach> breaches = Breaches.of(measurement(
                crossing("orders", new CrossFamily("database", 0.25, 0.5), new CrossFamily("http", 0.6, null)),
                crossing("billing", new CrossFamily("database", 0.4, 0.5)),
                crossing("audit", new CrossFamily("database", null, null))), CROSS_HALF);

        assertEquals(List.of(new Breach("orders", "cross_family_reach", 0.6, 0.5, "http")), breaches);
    }

    @ParameterizedTest(name = "a cross-family reach of {0} against 0.50 is {1}")
    @CsvSource({"0.50004,not a breach,0", "0.50006,a breach,1"})
    void a_cross_family_reach_is_compared_with_its_maximum_after_rounding_to_4_decimals(double share, String label,
                                                                                       int expected) {
        assertEquals(expected,
                Breaches.of(measurement(crossing("orders", new CrossFamily("database", share, null))),
                        CROSS_HALF).size());
    }
}
