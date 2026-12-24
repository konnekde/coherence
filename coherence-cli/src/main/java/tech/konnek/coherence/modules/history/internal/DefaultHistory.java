package tech.konnek.coherence.modules.history.internal;

import tech.konnek.coherence.modules.change.*;
import tech.konnek.coherence.modules.check.*;
import tech.konnek.coherence.modules.git.*;
import tech.konnek.coherence.modules.history.*;
import tech.konnek.coherence.modules.measure.*;
import tech.konnek.coherence.modules.profile.Profile;
import tech.konnek.coherence.utils.Progress;

import java.util.*;

public final class DefaultHistory implements History {

    private final Coherence coherence;

    private final HistoryProgress progress;

    public DefaultHistory(Coherence coherence, HistoryProgress progress) {
        this.coherence = coherence;
        this.progress = progress;
    }

    @Override
    public HistoryResult sample(GitRepository git, Commit head, Profile profile, HistoryOptions options) {
        final List<ChangeUnit> units = git.changeUnits(head);
        final List<Labelled> sampled = sampled(units, options.sampling());
        final Maxima maxima = Maxima.of(profile, Map.of());
        final List<Sample> samples = new ArrayList<>();
        for (int index = 0; index < sampled.size(); index++) {
            final Progress phases = progress.sample(index + 1, sampled.size(), sampled.get(index).unit(),
                    sampled.get(index).period());
            phases.started("read");
            samples.add(sample(git, sampled.get(index), profile, maxima, phases));
        }
        if (samples.stream().allMatch(sample -> sample.status() == SampleStatus.FAILED)) {
            throw new HistoryException(HistoryException.Reason.ALL_FAILED,
                    "all %d samples failed to measure".formatted(samples.size()),
                    "run measure on the newest commit to see the error");
        }
        if (samples.stream().allMatch(sample -> sample.status() == SampleStatus.EMPTY)) {
            throw new HistoryException(HistoryException.Reason.NO_JAVA, "no Java sources in any sample",
                    "name the folders that hold your code in the scan section of the profile");
        }
        final long unreliable = samples.stream().filter(sample -> Boolean.FALSE.equals(sample.reliable())).count();
        if (options.strict() && unreliable > 0) {
            throw new HistoryException(HistoryException.Reason.UNRELIABLE,
                    "%d of %d samples are not reliable and --strict is set".formatted(unreliable, samples.size()),
                    "fix or exclude the unreadable files, or run without --strict");
        }
        final Migrations migrations = Migrations.of(samples);
        return new HistoryResult(head.repository(), profile.hash(), git.isShallow(),
                options.sampling(), samples,
                migrations.migrations(), migrations.births(),
                spread(git, units, profile, options.sampling()));
    }

    private static List<SpreadWindow> spread(GitRepository git, List<ChangeUnit> units, Profile profile,
                                             Sampling sampling) {
        final ChangeSpread spread = ChangeFactory.spread(git);
        return switch (sampling) {
            case Sampling.EveryChanges changes -> spread.windows(units, profile, changes.window());
            case Sampling.ByPeriod period -> spread.windows(units, profile, period.period());
        };
    }

    private static List<Labelled> sampled(List<ChangeUnit> units, Sampling sampling) {
        return switch (sampling) {
            case Sampling.EveryChanges changes -> units.stream()
                    .filter(unit -> unit.ordinal() % changes.every() == 0 || unit.ordinal() == units.size())
                    .map(unit -> new Labelled(null, unit)).toList();
            case Sampling.ByPeriod period -> period.period().groups(units).entrySet().stream()
                    .map(group -> new Labelled(group.getKey(), group.getValue().getLast())).toList();
        };
    }

    private Sample sample(GitRepository git, Labelled sampled, Profile profile, Maxima maxima, Progress phases) {
        final ChangeUnit unit = sampled.unit();
        final Measurement measurement;
        try {
            measurement = coherence.measure(git.sourceTree(unit.commit()), profile, phases);
        } catch (GitException | GitOutputException e) {
            return new Sample(unit.ordinal(), unit.commit(), sampled.period(), SampleStatus.FAILED, e.getMessage(),
                    null, null, List.of());
        }
        if (measurement.quality().files() == 0) {
            return new Sample(unit.ordinal(), unit.commit(), sampled.period(), SampleStatus.EMPTY, null, null, null,
                    List.of());
        }
        return new Sample(unit.ordinal(), unit.commit(), sampled.period(), SampleStatus.OK, null,
                measurement.quality().reliable(), Score.of(measurement, maxima, profile.score()),
                measurement.components());
    }

    private record Labelled(String period, ChangeUnit unit) {
    }
}
