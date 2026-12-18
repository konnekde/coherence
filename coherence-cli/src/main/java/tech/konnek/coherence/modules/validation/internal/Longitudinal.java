package tech.konnek.coherence.modules.validation.internal;

import tech.konnek.coherence.modules.history.*;
import tech.konnek.coherence.modules.measure.ComponentMeasures;

import java.util.*;
import java.util.stream.*;

/**
 * The pairs of a rise in a measure and the cost of change after it: between two samples the measure of a component
 * rose by some figure, and the changes after the second sample up to the third cost it so much.
 */
final class Longitudinal {

    private static final int RUN = 3;

    private Longitudinal() {
    }

    /** The pairs of every run of three consecutive measured samples, pooled. */
    static List<Point> pairs(ValidatedMeasure measure, List<Sample> samples, Proxies proxies) {
        final List<Sample> measured = samples.stream().filter(sample -> sample.status() == SampleStatus.OK).toList();
        return IntStream.rangeClosed(0, measured.size() - RUN)
                .mapToObj(first -> pairs(measure, measured, first, proxies)).flatMap(List::stream).toList();
    }

    private static List<Point> pairs(ValidatedMeasure measure, List<Sample> measured, int first, Proxies proxies) {
        final Sample before = measured.get(first);
        final Sample from = measured.get(first + 1);
        final Sample to = measured.get(first + 2);
        final int start = first == 0 ? 0 : measured.get(first - 1).ordinal();
        final Map<String, Double> beforeValues = values(measure, before, proxies.within(start, before.ordinal()));
        final Map<String, Double> fromValues = values(measure, from, proxies.within(before.ordinal(), from.ordinal()));
        final Proxies after = proxies.within(from.ordinal(), to.ordinal());
        return to.components().stream()
                .filter(component -> beforeValues.get(component.name()) != null
                        && fromValues.get(component.name()) != null)
                .map(component -> Point.of(fromValues.get(component.name()) - beforeValues.get(component.name()),
                        after, component.name(), component.size().lines())).toList();
    }

    private static Map<String, Double> values(ValidatedMeasure measure, Sample sample, Proxies window) {
        final Map<String, Double> values = new HashMap<>();
        for (final ComponentMeasures component : sample.components()) {
            values.put(component.name(), measure.of(new Observed(component, 0, window.meanSpread(component.name()))));
        }
        return values;
    }
}
