package tech.konnek.coherence.modules.validation.internal;

import tech.konnek.coherence.modules.measure.*;

import java.util.Comparator;
import java.util.function.Function;

/** A measure of the report, and the one figure it gives for a component; null when the component has none. */
enum ValidatedMeasure {

    SIZE("size", false, observed -> (double) observed.measured().size().lines()),
    DEGREE("degree", true, observed -> observed.measured().degree().fanOutP90() == null ? null
            : observed.measured().degree().fanOutP90().doubleValue()),
    MIX("mix", true, observed -> highestMix(observed.measured())),
    CROSS_FAMILY_REACH("cross-family reach", true, observed -> highestCrossing(observed.measured())),
    REACH("reach", true, observed -> observed.measured().reach().p90Normalized()),
    CHANGE_SPREAD("change spread", true, Observed::meanSpread),
    SUPPRESSIONS("suppressions", true, observed -> observed.measured().suppressions().perKloc()),
    MIGRATIONS("migrations", true, observed -> (double) observed.migrations());

    /** A row speaks for a job only from this many classified types. */
    private static final int MIN_CLASSIFIED = 10;

    private final String label;

    private final boolean controlsLines;

    private final Function<Observed, Double> value;

    ValidatedMeasure(String label, boolean controlsLines, Function<Observed, Double> value) {
        this.label = label;
        this.controlsLines = controlsLines;
        this.value = value;
    }

    String label() {
        return label;
    }

    /** Whether the lines of a component are taken out of it: size is those lines, so it is not. */
    boolean controlsLines() {
        return controlsLines;
    }

    /** Whether the measure is known at each sample: the switches are known at the newest one only. */
    boolean overTime() {
        return this != MIGRATIONS;
    }

    Double of(Observed component) {
        return value.apply(component);
    }

    private static Double highestMix(ComponentMeasures component) {
        return component.paradigmMix().stream().filter(row -> row.normalizedEntropy() != null
                && classified(row) >= MIN_CLASSIFIED)
                .map(MixRow::normalizedEntropy).max(Comparator.naturalOrder()).orElse(null);
    }

    private static Double highestCrossing(ComponentMeasures component) {
        return component.crossFamilyReach().stream().filter(job -> job.share() != null
                && classified(component, job.concern()) >= MIN_CLASSIFIED)
                .map(CrossFamily::share).max(Comparator.naturalOrder()).orElse(null);
    }

    /** The types of a job that use at least one of its ways, over all layers of the component. */
    private static long classified(ComponentMeasures component, String job) {
        return component.paradigmMix().stream().filter(row -> row.concern().equals(job))
                .mapToLong(ValidatedMeasure::classified).sum();
    }

    private static long classified(MixRow row) {
        return Math.round(row.types() * row.coverage());
    }
}
