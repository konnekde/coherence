package tech.konnek.coherence.modules.validation.internal;

import tech.konnek.coherence.modules.change.ChangeSpread;
import tech.konnek.coherence.modules.git.ChangeUnit;
import tech.konnek.coherence.modules.history.*;
import tech.konnek.coherence.modules.profile.Profile;
import tech.konnek.coherence.modules.validation.*;

import java.util.*;
import java.util.stream.Collectors;

public final class DefaultValidation implements Validation {

    private final ChangeSpread spread;

    public DefaultValidation(ChangeSpread spread) {
        this.spread = spread;
    }

    @Override
    public ValidationResult validate(HistoryResult history, List<ChangeUnit> units, Profile profile) {
        final Proxies proxies = new Proxies(units, spread.touches(units, profile));
        final Map<String, Long> unfinished = history.migrations().stream()
                .filter(migration -> migration.patience() == Migration.HEADLINE_PATIENCE
                        && migration.state() != MigrationState.STABLE_PLURALITY)
                .collect(Collectors.groupingBy(Migration::component, Collectors.counting()));
        final List<Observed> components = history.samples().getLast().components().stream()
                .map(component -> new Observed(component, unfinished.getOrDefault(component.name(), 0L).intValue(),
                        proxies.meanSpread(component.name())))
                .toList();
        return new ValidationResult(history.repository(), history.profileHash(), Arrays.stream(
                ValidatedMeasure.values()).map(measure -> verdict(measure, components, history, proxies)).toList());
    }

    private static MeasureVerdict verdict(ValidatedMeasure measure, List<Observed> components, HistoryResult history,
                                          Proxies proxies) {
        final List<Point> points = components.stream().filter(component -> measure.of(component) != null)
                .map(component -> Point.of(measure.of(component), proxies, component.measured().name(),
                        component.measured().size().lines())).toList();
        final List<ProxyResult> across = Correlations.of(points, measure.controlsLines(), proxies.fixesAreReadable());
        return new MeasureVerdict(measure.label(), points.size(), across, Verdict.of(points.size(), across),
                measure.overTime() ? overTime(measure, history.samples(), proxies) : null);
    }

    /** The verdict over the pairs of the samples; null when there are fewer than three measured samples. */
    private static Verdict overTime(ValidatedMeasure measure, List<Sample> samples, Proxies proxies) {
        final List<Point> pairs = Longitudinal.pairs(measure, samples, proxies);
        if (pairs.isEmpty()) {
            return null;
        }
        return Verdict.of(pairs.size(), Correlations.of(pairs, measure.controlsLines(), proxies.fixesAreReadable()));
    }
}
