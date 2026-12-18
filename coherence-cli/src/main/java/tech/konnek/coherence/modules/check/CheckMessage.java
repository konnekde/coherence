package tech.konnek.coherence.modules.check;

import java.util.*;

/**
 * What a check says: the score line, one line for each breach, and the measures that have no maximum and so were
 * not checked.
 */
public final class CheckMessage {

    private static final int GAP = 2;

    private static final String NO_MAXIMUM_SET = "Coherence check passed: no maximum set";

    private CheckMessage() {
    }

    public static String of(ProjectScore score, List<Breach> breaches, Maxima maxima) {
        if (score.value() == null) {
            return NO_MAXIMUM_SET;
        }
        final int width = breaches.stream().mapToInt(breach -> breach.component().length()).max().orElse(0) + GAP;
        final List<String> unchecked = Arrays.stream(Measure.values())
                .filter(measure -> maxima.maximum(measure.key()).isEmpty()).map(Measure::label).toList();
        final List<String> lines = new ArrayList<>(List.of(header(score)));
        breaches.forEach(breach -> lines.add(line(breach, width)));
        if (!unchecked.isEmpty()) {
            lines.add("no maximum: %s".formatted(String.join(", ", unchecked)));
        }
        return String.join("\n", lines);
    }

    private static String header(ProjectScore score) {
        return (score.failed() ? "Coherence check failed: score %s > 1.00 (%s)"
                : "Coherence check passed: score %s <= 1.00 (%s)").formatted(twoDecimals(score.value()),
                score.modes());
    }

    private static String twoDecimals(double figure) {
        return String.format(Locale.ROOT, "%.2f", figure);
    }

    private static String line(Breach breach, int width) {
        final Measure measure = Measure.named(breach.measure());
        return "  %s%s %s > %s  (%s)".formatted(breach.component() + " ".repeat(width - breach.component().length()),
                measure.label(), measure.show(breach.value()), measure.show(breach.maximum()), breach.where());
    }
}
