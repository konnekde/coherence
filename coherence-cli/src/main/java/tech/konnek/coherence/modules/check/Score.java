package tech.konnek.coherence.modules.check;

import tech.konnek.coherence.modules.measure.*;
import tech.konnek.coherence.modules.profile.ScoreMode;
import tech.konnek.coherence.utils.Stats;

import java.util.*;

/** The ratio of every measure to its maximum, per component and for the project. */
public final class Score {

    private Score() {
    }

    public static ProjectScore of(Measurement measurement, Maxima maxima, ScoreMode mode) {
        final List<ComponentScore> scores = measurement.components().stream()
                .map(component -> componentScore(component, maxima)).toList();
        return scores.stream().filter(score -> score.score() != null)
                .min(Comparator.comparing(ComponentScore::score).reversed().thenComparing(ComponentScore::component))
                .map(worst -> project(mode, worst, mean(measurement.components(), scores), scores))
                .orElse(new ProjectScore(mode, null, null, null, null, null, scores));
    }

    private static ProjectScore project(ScoreMode mode, ComponentScore worst, double mean,
                                        List<ComponentScore> scores) {
        final double value = switch (mode) {
            case WORST -> worst.score();
            case MEAN -> mean;
        };
        return new ProjectScore(mode, value, worst.score(), worst.component(), worst.measure(), mean, scores);
    }

    private static double mean(List<ComponentMeasures> components, List<ComponentScore> scores) {
        double weighted = 0;
        long lines = 0;
        for (int index = 0; index < scores.size(); index++) {
            if (scores.get(index).score() != null) {
                final int size = components.get(index).size().lines();
                weighted += scores.get(index).score() * size;
                lines += size;
            }
        }
        return Stats.rounded(weighted / lines);
    }

    private static ComponentScore componentScore(ComponentMeasures component, Maxima maxima) {
        return Reading.forComponent(component).stream()
                .flatMap(reading -> maxima.maximum(reading.measure().key()).stream().boxed().findFirst()
                        .map(maximum -> new ComponentScore(component.name(), reading.value() / maximum,
                                reading.measure().key())).stream())
                .max(Comparator.comparing(ComponentScore::score))
                .orElse(new ComponentScore(component.name(), null, null));
    }
}
