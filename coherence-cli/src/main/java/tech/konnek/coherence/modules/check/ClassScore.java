package tech.konnek.coherence.modules.check;

import tech.konnek.coherence.modules.measure.*;

import java.util.*;
import java.util.stream.Stream;

/**
 * The highest ratio of a class's measures to their maxima, the key of the measure that gave it and its {@code value}
 * and {@code maximum}; all four are null when the class has no ratio. The flags are the class's own and do not enter
 * the score.
 */
public record ClassScore(String name, String component, Double score, String measure, Double value, Double maximum,
                         boolean mixesWays, boolean crossesWays) {

    /** One measure of a class against its maximum. */
    private record Ratio(Measure measure, double value, double maximum) {

        double score() {
            return value / maximum;
        }
    }

    public static ClassScore of(ClassMeasures figures, Maxima maxima) {
        return Stream.of(
                        ratio(Measure.SUPPRESSIONS_PER_KLOC, figures.suppressionsPerKloc(), maxima),
                        ratio(Measure.FAN_OUT_P90, figures.fanOut(), maxima),
                        ratio(Measure.FAN_IN_P90, figures.fanIn(), maxima),
                        ratio(Measure.REACH_P90_NORMALIZED, figures.reachNormalized(), maxima))
                .flatMap(Optional::stream).max(Comparator.comparing(Ratio::score))
                .map(highest -> new ClassScore(figures.name(), figures.component(), highest.score(),
                        highest.measure().key(), highest.value(), highest.maximum(), figures.mixesWays(),
                        figures.crossesWays()))
                .orElse(new ClassScore(figures.name(), figures.component(), null, null, null, null,
                        figures.mixesWays(), figures.crossesWays()));
    }

    private static Optional<Ratio> ratio(Measure measure, Number figure, Maxima maxima) {
        return Optional.ofNullable(figure)
                .flatMap(value -> maxima.maximum(measure.key()).stream().boxed().findFirst()
                        .map(maximum -> new Ratio(measure, value.doubleValue(), maximum)));
    }
}
