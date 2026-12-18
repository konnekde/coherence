package tech.konnek.coherence.modules.check;

import tech.konnek.coherence.modules.measure.*;

import java.util.*;
import java.util.function.ToIntFunction;

/**
 * One class of a list of the classes that use or are used by the most: its {@code count} of project types, the
 * {@code maximum} of that count (null when there is none), and its class {@code score} (null with no ratio). The
 * flags are the class's own.
 */
public record ClassUse(String name, String component, int count, Double maximum, Double score, boolean mixesWays,
                       boolean crossesWays) {

    private static final int LISTED = 10;

    /** The ten classes that use the most project types, the most first and ties by name. */
    public static List<ClassUse> mostUsing(Measurement measurement, Maxima maxima) {
        return top(measurement, maxima, ClassMeasures::fanOut, Measure.FAN_OUT_P90);
    }

    /** The ten classes that the most project types use, the most first and ties by name. */
    public static List<ClassUse> mostUsed(Measurement measurement, Maxima maxima) {
        return top(measurement, maxima, ClassMeasures::fanIn, Measure.FAN_IN_P90);
    }

    private static List<ClassUse> top(Measurement measurement, Maxima maxima, ToIntFunction<ClassMeasures> count,
                                      Measure measure) {
        final Double maximum = maxima.maximum(measure.key()).stream().boxed().findFirst().orElse(null);
        return measurement.classes().stream().filter(figures -> count.applyAsInt(figures) > 0)
                .sorted(Comparator.comparingInt(count).reversed().thenComparing(ClassMeasures::name))
                .limit(LISTED)
                .map(figures -> new ClassUse(figures.name(), figures.component(), count.applyAsInt(figures), maximum,
                        ClassScore.of(figures, maxima).score(), figures.mixesWays(), figures.crossesWays()))
                .toList();
    }
}
