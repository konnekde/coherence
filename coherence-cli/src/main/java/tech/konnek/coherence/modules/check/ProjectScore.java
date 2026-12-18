package tech.konnek.coherence.modules.check;

import tech.konnek.coherence.modules.profile.ScoreMode;

import java.util.*;

/**
 * One figure for the whole project: {@code value} is the {@code worst} component's score, naming the component and
 * the key of the measure that gave it, or the {@code mean} of the scores weighted by lines. {@code components} holds
 * one score per component of the measurement, in its order.
 */
public record ProjectScore(ScoreMode mode, Double value, Double worst, String worstComponent, String worstMeasure,
                           Double mean, List<ComponentScore> components) {

    private static final double LIMIT = 1.0;

    public ProjectScore {
        components = List.copyOf(components);
    }

    /** True when the selected score is above 1.00. */
    public boolean failed() {
        return value != null && value > LIMIT;
    }

    /** The mode and the figure of the other mode, as the output writes them: {@code worst; mean 0.71}. */
    public String modes() {
        return switch (mode) {
            case WORST -> "worst; mean %s".formatted(twoDecimals(mean));
            case MEAN -> "mean; worst %s".formatted(twoDecimals(worst));
        };
    }

    /** The score with 2 decimals and its modes, {@code 1.62 (worst; mean 0.71)}; {@code n/a} without a score. */
    public String summary() {
        return value == null ? "n/a" : "%s (%s)".formatted(twoDecimals(value), modes());
    }

    private static String twoDecimals(double figure) {
        return String.format(Locale.ROOT, "%.2f", figure);
    }
}
