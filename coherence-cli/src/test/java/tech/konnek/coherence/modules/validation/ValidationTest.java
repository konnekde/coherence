package tech.konnek.coherence.modules.validation;

import tech.konnek.coherence.*;
import tech.konnek.coherence.modules.measure.ComponentMeasures;

import org.junit.jupiter.api.Test;

import java.util.*;
import java.util.function.IntUnaryOperator;

import static org.junit.jupiter.api.Assertions.*;

class ValidationTest {

    /**
     * Components c1 to c8 of these lines and this many changes each, measured by a fan-out equal to the number, and
     * with 10 * number churn per 1000 lines per change.
     */
    private static ValidationResult validated(IntUnaryOperator lines, IntUnaryOperator touching) {
        return validated(lines, touching, index -> index);
    }

    /** As above, but the fan-out of component c<number> is {@code fanOut} of the number. */
    private static ValidationResult validated(IntUnaryOperator lines, IntUnaryOperator touching,
                                              IntUnaryOperator fanOut) {
        final ValidationShop shop = new ValidationShop();
        final List<ComponentMeasures> components = new ArrayList<>();
        for (int index = 1; index <= 8; index++) {
            final String name = "c" + index;
            shop.changes(touching.applyAsInt(index), name,
                    10 * index * (lines.applyAsInt(index) / 1000) * touching.applyAsInt(index), number -> "feat: add");
            components.add(MeasuredComponents.sized(ValidationShop.component(name), lines.applyAsInt(index),
                    fanOut.applyAsInt(index)));
        }
        return shop.sampleAtLastChange(components).validate();
    }

    private static Double rho(ValidationResult result, String measure) {
        return result.measures().stream().filter(verdict -> verdict.measure().equals(measure)).findFirst()
                .orElseThrow().proxies().get(0).partialRho();
    }

    @Test
    void size_is_not_controlled_for_its_own_lines_but_every_other_measure_is() {
        final ValidationResult result = validated(index -> 1000 * index, index -> 10);

        assertEquals(1.0, rho(result, "size"), 1e-9);
        assertNull(rho(result, "degree"));
    }

    @Test
    void a_measure_is_controlled_for_the_number_of_changes_touching_the_component() {
        final ValidationResult result = validated(index -> 1000, index -> 10 + index);

        assertNull(rho(result, "degree"));
    }

    @Test
    void a_measure_that_is_the_same_in_every_component_has_no_rho_no_interval_and_the_reason_no_variance() {
        final MeasureVerdict degree = validated(index -> 1000 * index, index -> 10, index -> 3).measures().stream()
                .filter(verdict -> verdict.measure().equals("degree")).findFirst().orElseThrow();

        assertEquals(List.of(new ProxyResult("churn/kLOC", null, null, null, "no variance"),
                new ProxyResult("fix share", null, null, null, "no variance")), degree.proxies());
        assertEquals(new Verdict(Verdict.Outcome.INSUFFICIENT_DATA, false), degree.crossSectional());
    }

    private static final int[] LINES = {3000, 1000, 4000, 2000, 8000, 5000, 7000, 6000};

    private static final int[] FAN_OUT = {2, 1, 4, 3, 6, 5, 8, 7};

    private static ValidationResult withFanOutsThatNearlyFollowTheNumber() {
        return validated(index -> LINES[index - 1], index -> 10, index -> FAN_OUT[index - 1]);
    }

    @Test
    void an_available_proxy_has_an_interval_around_its_rho_and_the_same_history_gives_the_same_interval() {
        final ValidationResult first = withFanOutsThatNearlyFollowTheNumber();
        final ProxyResult churn = first.measures().stream().filter(verdict -> verdict.measure().equals("degree"))
                .findFirst().orElseThrow().proxies().get(0);

        assertTrue(churn.ciLow() <= churn.partialRho() && churn.partialRho() <= churn.ciHigh(), churn.toString());
        assertEquals(first, withFanOutsThatNearlyFollowTheNumber());
    }

    @Test
    void size_is_controlled_for_the_number_of_changes_touching_the_component() {
        final ValidationResult result = validated(index -> 1000 * (10 + index), index -> 10 + index);

        assertNull(rho(result, "size"));
    }
}
