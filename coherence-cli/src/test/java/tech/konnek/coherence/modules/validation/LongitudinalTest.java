package tech.konnek.coherence.modules.validation;

import tech.konnek.coherence.*;
import tech.konnek.coherence.modules.measure.ComponentMeasures;

import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/** The pairs of a rise in a measure and the cost of change after it, seen through the verdict over time. */
class LongitudinalTest {

    private static final int FILLER = 10;

    /**
     * Components c1 to c<components> over this many samples. Their mix moves by 0.02 * number per sample, so the
     * rise rises with the number while the level falls with it at the second sample; the changes after each sample
     * cost 10 * number churn per 1000 lines per change.
     */
    private static ValidationShop shop(int samples, int components) {
        final ValidationShop shop = new ValidationShop();
        for (int sample = 1; sample <= samples; sample++) {
            if (sample == 1) {
                shop.changes(FILLER, "elsewhere", FILLER, number -> "feat: add");
            } else {
                for (int index = 1; index <= components; index++) {
                    shop.changes(FILLER, "c" + index, FILLER * 10 * index, number -> "feat: add");
                }
            }
            final int at = sample;
            shop.sampleAtLastChange(java.util.stream.IntStream.rangeClosed(1, components)
                    .mapToObj(index -> component(index, 0.5 - 0.04 * index + 0.02 * index * (at - 1))).toList());
        }
        return shop;
    }

    private static ComponentMeasures component(int index, double entropy) {
        return MeasuredComponents.component(ValidationShop.component("c" + index), 1000, 0.0,
                MeasuredComponents.mix("db", "database", 12, entropy));
    }

    private static Verdict overTime(ValidationShop shop, String measure) {
        return shop.validate().measures().stream().filter(verdict -> verdict.measure().equals(measure)).findFirst()
                .orElseThrow().longitudinal();
    }

    @Test
    void a_rise_in_a_measure_is_paired_with_the_change_cost_after_it_and_the_pairs_of_eight_components_decide() {
        assertEquals(new Verdict(Verdict.Outcome.SUPPORTED, true), overTime(shop(3, 8), "mix"));
    }

    @Test
    void four_pairs_are_too_few() {
        assertEquals(new Verdict(Verdict.Outcome.INSUFFICIENT_DATA, false), overTime(shop(3, 4), "mix"));
    }

    @Test
    void the_pairs_of_each_run_of_three_samples_are_pooled() {
        assertEquals(new Verdict(Verdict.Outcome.SUPPORTED, true), overTime(shop(4, 4), "mix"));
    }

    @Test
    void two_samples_give_no_verdict_over_time() {
        assertNull(overTime(shop(2, 8), "mix"));
    }

    @Test
    void the_switches_are_known_at_the_newest_sample_only_so_they_give_no_verdict_over_time() {
        assertNull(overTime(shop(4, 8), "migrations"));
    }
}
