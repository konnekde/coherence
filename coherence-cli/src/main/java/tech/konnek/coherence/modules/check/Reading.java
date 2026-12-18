package tech.konnek.coherence.modules.check;

import tech.konnek.coherence.modules.measure.*;
import tech.konnek.coherence.utils.Stats;

import java.util.*;
import java.util.stream.Stream;

/**
 * The figure of one measure that a component is judged on, rounded to the 4 decimals report.json keeps, and the
 * place it comes from: a job and layer, or the whole component.
 */
record Reading(String component, Measure measure, double value, String where) {

    private static final String WHOLE_COMPONENT = "whole component";

    /** The readings of a component in the order of {@link Measure}; a measure with no data has none. */
    static List<Reading> forComponent(ComponentMeasures component) {
        return Stream.of(entropy(component),
                        wholeComponent(component, Measure.SUPPRESSIONS_PER_KLOC, component.suppressions().perKloc()),
                        wholeComponent(component, Measure.FAN_OUT_P90, component.degree().fanOutP90()),
                        wholeComponent(component, Measure.FAN_IN_P90, component.degree().fanInP90()),
                        wholeComponent(component, Measure.REACH_P90_NORMALIZED, component.reach().p90Normalized()),
                        crossFamilyReach(component))
                .flatMap(Optional::stream).toList();
    }

    private static Optional<Reading> entropy(ComponentMeasures component) {
        return component.paradigmMix().stream()
                .filter(mix -> mix.normalizedEntropy() != null && !mix.intentional())
                .max(Comparator.comparing(MixRow::normalizedEntropy))
                .map(worst -> new Reading(component.name(), Measure.NORMALIZED_ENTROPY,
                        Stats.rounded(worst.normalizedEntropy()), "%s, layer %s".formatted(worst.concern(),
                        worst.role())));
    }

    private static Optional<Reading> crossFamilyReach(ComponentMeasures component) {
        return component.crossFamilyReach().stream().filter(job -> job.share() != null)
                .max(Comparator.comparing(CrossFamily::share))
                .map(worst -> new Reading(component.name(), Measure.CROSS_FAMILY_REACH, Stats.rounded(worst.share()),
                        worst.concern()));
    }

    /** A figure of the whole component; null means the component has no data for it. */
    private static Optional<Reading> wholeComponent(ComponentMeasures component, Measure measure, Number figure) {
        return Optional.ofNullable(figure).map(Number::doubleValue).map(Stats::rounded)
                .map(value -> new Reading(component.name(), measure, value, WHOLE_COMPONENT));
    }
}
