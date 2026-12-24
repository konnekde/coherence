package tech.konnek.coherence.modules.maven.internal;

import tech.konnek.coherence.modules.check.Measure;

import java.nio.file.Path;
import java.util.*;

/**
 * What one run of a goal is told: where the profile is, where the report files go, whether to skip, whether
 * unreadable files above the limit fail the build, the maxima the pom overrides (by measure key, a number or
 * {@code off}), the score mode it overrides ({@code worst} or {@code mean}; null when it does not), the step at
 * which a history is sampled, the number of changes in a window of its change spread, the period ({@code day},
 * {@code week} or {@code month}) it is sampled by instead (each null when the pom does not set it) and the history
 * file to read (null: {@code history.json} in the output folder).
 */
record PluginSettings(Path profile, Path outputDirectory, boolean skip, boolean strict, Map<String, String> maxima,
                      String score, Integer every, Integer window, String period, Path historyFile) {

    static final String STRICT_PARAMETER = "coherence.strict";

    static final String EVERY_PARAMETER = "coherence.every";

    static final String WINDOW_PARAMETER = "coherence.window";

    static final String PERIOD_PARAMETER = "coherence.period";

    PluginSettings {
        maxima = Map.copyOf(maxima);
        historyFile = Optional.ofNullable(historyFile).orElseGet(() -> outputDirectory.resolve("history.json"));
    }

    /** The settings of a goal that neither samples a history nor reads one. */
    PluginSettings(Path profile, Path outputDirectory, boolean skip, boolean strict, Map<String, String> maxima,
                   String score) {
        this(profile, outputDirectory, skip, strict, maxima, score, null, null, null, null);
    }

    static final String ENTROPY_PARAMETER = "coherence.maxNormalizedEntropy";

    static final String SUPPRESSIONS_PARAMETER = "coherence.maxSuppressionsPerKloc";

    static final String FAN_OUT_PARAMETER = "coherence.maxFanOutP90";

    static final String FAN_IN_PARAMETER = "coherence.maxFanInP90";

    static final String REACH_PARAMETER = "coherence.maxReachP90Normalized";

    static final String CROSS_FAMILY_PARAMETER = "coherence.maxCrossFamilyReach";

    static final String SCORE_PARAMETER = "coherence.score";

    /** The maxima the pom writes, each by the measure it belongs to; a parameter left out has no entry. */
    static Map<String, String> maximaOf(String entropy, String suppressions, String fanOut, String fanIn,
                                        String reach, String crossFamily) {
        final Map<String, String> written = new HashMap<>();
        Optional.ofNullable(entropy).ifPresent(text -> written.put(Measure.NORMALIZED_ENTROPY.key(), text));
        Optional.ofNullable(suppressions).ifPresent(text -> written.put(Measure.SUPPRESSIONS_PER_KLOC.key(), text));
        Optional.ofNullable(fanOut).ifPresent(text -> written.put(Measure.FAN_OUT_P90.key(), text));
        Optional.ofNullable(fanIn).ifPresent(text -> written.put(Measure.FAN_IN_P90.key(), text));
        Optional.ofNullable(reach).ifPresent(text -> written.put(Measure.REACH_P90_NORMALIZED.key(), text));
        Optional.ofNullable(crossFamily).ifPresent(text -> written.put(Measure.CROSS_FAMILY_REACH.key(), text));
        return written;
    }

    private static final Map<Measure, String> PARAMETERS = Map.of(
            Measure.NORMALIZED_ENTROPY, ENTROPY_PARAMETER,
            Measure.SUPPRESSIONS_PER_KLOC, SUPPRESSIONS_PARAMETER,
            Measure.FAN_OUT_P90, FAN_OUT_PARAMETER,
            Measure.FAN_IN_P90, FAN_IN_PARAMETER,
            Measure.REACH_P90_NORMALIZED, REACH_PARAMETER,
            Measure.CROSS_FAMILY_REACH, CROSS_FAMILY_PARAMETER);

    /** The parameter of the pom that sets the maximum of this measure. */
    static String parameterOf(Measure measure) {
        return PARAMETERS.get(measure);
    }
}
