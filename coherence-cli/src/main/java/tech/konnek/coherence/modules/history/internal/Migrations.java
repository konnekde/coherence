package tech.konnek.coherence.modules.history.internal;

import tech.konnek.coherence.modules.history.*;
import tech.konnek.coherence.modules.measure.*;
import tech.konnek.coherence.utils.Stats;

import java.util.*;
import java.util.stream.IntStream;

/**
 * The switches between ways that a series of samples shows. A way's share is in percent; the band is 10 to 90
 * exclusive, a move is 5 points or more, and a way is open while such a move lies within the last {@code patience}
 * samples; each way is judged at the patiences 2, 3 and 5.
 */
final class Migrations {

    private static final double BAND_LOW = 10;

    private static final double BAND_HIGH = 90;

    private static final double EPSILON = 5;

    private static final List<Integer> PATIENCES = List.of(2, Migration.HEADLINE_PATIENCE, 5);

    private static final int PERCENT = 100;

    private final List<Migration> migrations;

    private final List<Birth> births;

    private Migrations(List<Migration> migrations, List<Birth> births) {
        this.migrations = migrations;
        this.births = births;
    }

    /** One job in one component. */
    private record Job(String component, String concern) {
    }

    /** One way of one job in one component. */
    private record Key(Job job, String family) {
    }

    /** Only the samples that measured and are reliable are looked at; an empty, failed or unreliable one is bridged. */
    static Migrations of(List<Sample> all) {
        final List<Sample> samples = all.stream()
                .filter(sample -> sample.status() == SampleStatus.OK && Boolean.TRUE.equals(sample.reliable()))
                .toList();
        final List<Map<Key, Double>> percentages = samples.stream().map(Migrations::percentages).toList();
        final Set<Key> keys = new TreeSet<>(Comparator.comparing((Key key) -> key.job().component())
                .thenComparing(key -> key.job().concern()).thenComparing(Key::family));
        percentages.forEach(sample -> keys.addAll(sample.keySet()));
        final List<Migration> found = new ArrayList<>();
        final List<Birth> births = new ArrayList<>();
        for (final Key key : keys) {
            final int born = firstSampleWith(percentages, key);
            final List<Double> series = percentages.subList(born, percentages.size()).stream()
                    .map(sample -> sample.getOrDefault(key, 0.0)).toList();
            found.addAll(judge(key, series, samples.subList(born, samples.size())));
            births.add(new Birth(key.job().component(), key.job().concern(), key.family(),
                    samples.get(born).ordinal(), samples.get(born).commit()));
        }
        return new Migrations(found, births);
    }

    List<Migration> migrations() {
        return migrations;
    }

    List<Birth> births() {
        return births;
    }

    private static int firstSampleWith(List<Map<Key, Double>> percentages, Key key) {
        int index = 0;
        while (!percentages.get(index).containsKey(key)) {
            index++;
        }
        return index;
    }

    private static List<Migration> judge(Key key, List<Double> series, List<Sample> samples) {
        return PATIENCES.stream().flatMap(patience -> judge(key, series, samples, patience).stream()).toList();
    }

    private static Optional<Migration> judge(Key key, List<Double> series, List<Sample> samples, int patience) {
        final int last = series.size() - 1;
        if (!inBand(series.get(last))) {
            return Optional.empty();
        }
        final int start = quietStart(series);
        if (last + 1 - start >= patience) {
            return Optional.of(settled(key, series, samples, start, patience));
        }
        if (open(series, last, patience)) {
            return Optional.of(new Migration(patience, key.job().component(), key.job().concern(), key.family(),
                    MigrationState.OPEN, null, null, series));
        }
        return Optional.empty();
    }

    /** Where the run of quiet samples that ends the series begins; the series size when the last is not quiet. */
    private static int quietStart(List<Double> series) {
        int start = series.size();
        while (start > 1 && quiet(series, start - 1)) {
            start--;
        }
        return start;
    }

    /** A way quiet for its patience: stalled when it moved before the quiet stretch, else a stable plurality. */
    private static Migration settled(Key key, List<Double> series, List<Sample> samples, int start, int patience) {
        if (!movedBefore(series, start, patience)) {
            return new Migration(patience, key.job().component(), key.job().concern(),
                    key.family(), MigrationState.STABLE_PLURALITY, null, null, series);
        }
        return new Migration(patience, key.job().component(), key.job().concern(), key.family(),
                MigrationState.STALLED, samples.get(start).ordinal(), samples.get(start).commit(), series);
    }

    /** Whether the way was open at some sample before the quiet stretch that begins at {@code start}. */
    private static boolean movedBefore(List<Double> series, int start, int window) {
        return IntStream.range(1, start).anyMatch(index -> open(series, index, window));
    }

    private static boolean inBand(double share) {
        return share > BAND_LOW && share < BAND_HIGH;
    }

    private static double delta(List<Double> series, int index) {
        return Math.abs(series.get(index) - series.get(index - 1));
    }

    private static boolean quiet(List<Double> series, int index) {
        return delta(series, index) < EPSILON && inBand(series.get(index));
    }

    private static boolean open(List<Double> series, int index, int window) {
        for (int moved = Math.max(1, index - window + 1); moved <= index; moved++) {
            if (delta(series, moved) >= EPSILON) {
                return inBand(series.get(index));
            }
        }
        return false;
    }

    /** The share in percent of every way that a sample shows, by job of component; rows with no data are left out. */
    private static Map<Key, Double> percentages(Sample sample) {
        final Map<Key, Double> weighted = new HashMap<>();
        final Map<Job, Integer> typesOfJob = new HashMap<>();
        for (final ComponentMeasures component : sample.components()) {
            for (final MixRow row : component.paradigmMix()) {
                if (!row.shares().isEmpty()) {
                    final Job job = new Job(component.name(), row.concern());
                    typesOfJob.merge(job, row.types(), Integer::sum);
                    row.shares().forEach((family, share) -> weighted.merge(new Key(job, family),
                            share * row.types(), Double::sum));
                }
            }
        }
        final Map<Key, Double> percent = new HashMap<>();
        weighted.forEach((key, sum) -> percent.put(key,
                Stats.rounded(sum / typesOfJob.get(key.job()) * PERCENT)));
        return percent;
    }
}
