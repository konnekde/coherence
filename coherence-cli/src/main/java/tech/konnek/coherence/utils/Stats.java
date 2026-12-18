package tech.konnek.coherence.utils;

import java.math.*;
import java.util.*;
import java.util.stream.IntStream;

/** The small statistics the measures need. */
public final class Stats {

    private static final int DECIMALS = 4;

    private static final int PERCENT = 100;

    private static final int MIN_USABLE = 100;

    private static final double LOW_TAIL = 0.025;

    private static final double HIGH_TAIL = 0.975;

    /** A sum of squares of ranks below this is rounding noise: the list holds one value. */
    private static final double NO_VARIANCE = 1e-9;

    private Stats() {
    }

    /** The figure rounded half-even to 4 decimals, the precision report.json keeps. */
    public static double rounded(double figure) {
        return BigDecimal.valueOf(figure).setScale(DECIMALS, RoundingMode.HALF_EVEN).doubleValue();
    }

    /** The nearest-rank percentile, for a percent from 1 to 100; null when there are no values. */
    public static Double percentile(List<? extends Number> values, int percent) {
        if (values.isEmpty()) {
            return null;
        }
        final double[] sorted = values.stream().mapToDouble(Number::doubleValue).sorted().toArray();
        return sorted[(int) Math.ceil(percent * sorted.length / (double) PERCENT) - 1];
    }

    /** The entropy of shares that add up to 1, in bits; a share of 0 adds nothing. */
    public static double entropyBits(double... shares) {
        return Arrays.stream(shares).filter(share -> share > 0)
                .map(share -> -share * Math.log(share) / Math.log(2)).reduce(0.0, Double::sum);
    }

    /** The Spearman rank correlation, ties given their average rank. */
    public static Double spearman(double[] x, double[] y) {
        return partialSpearman(x, y, new double[0][]);
    }

    /**
     * The Spearman correlation of x and y once the ranks of each control (a list of the same length) are taken out
     * of both, as the correlation of their residuals.
     */
    public static Double partialSpearman(double[] x, double[] y, double[][] controls) {
        if (x.length <= controls.length + 2) {
            return null;
        }
        final List<double[]> basis = new ArrayList<>();
        for (final double[] control : controls) {
            final double[] rest = withoutBasis(centered(ranks(control)), basis);
            final double length = Math.sqrt(dot(rest, rest));
            if (length > NO_VARIANCE) {
                basis.add(Arrays.stream(rest).map(value -> value / length).toArray());
            }
        }
        final double[] residualX = withoutBasis(centered(ranks(x)), basis);
        final double[] residualY = withoutBasis(centered(ranks(y)), basis);
        final double varianceX = dot(residualX, residualX);
        final double varianceY = dot(residualY, residualY);
        return varianceX < NO_VARIANCE || varianceY < NO_VARIANCE ? null
                : dot(residualX, residualY) / Math.sqrt(varianceX * varianceY);
    }

    /**
     * The 2.5th and 97.5th percentile of the partial Spearman correlation over {@code resamples} resamples of the
     * rows with replacement, drawn from {@code seed}.
     */
    public static Interval bootstrap(double[] x, double[] y, double[][] controls, int resamples, long seed) {
        final Random random = new Random(seed);
        final List<Double> rhos = new ArrayList<>();
        for (int draw = 0; draw < resamples; draw++) {
            final int[] rows = random.ints(x.length, 0, x.length).toArray();
            rhos.add(partialSpearman(pick(x, rows), pick(y, rows),
                    Arrays.stream(controls).map(control -> pick(control, rows)).toArray(double[][]::new)));
        }
        final double[] sorted = rhos.stream().filter(Objects::nonNull).mapToDouble(Double::doubleValue).sorted()
                .toArray();
        final int skipped = resamples - sorted.length;
        if (sorted.length < MIN_USABLE) {
            return new Interval(null, null, skipped);
        }
        return new Interval(sorted[(int) (LOW_TAIL * sorted.length)],
                sorted[(int) Math.ceil(HIGH_TAIL * sorted.length) - 1], skipped);
    }

    private static double[] pick(double[] values, int[] rows) {
        return Arrays.stream(rows).mapToDouble(row -> values[row]).toArray();
    }

    private static double[] centered(double[] values) {
        final double mean = Arrays.stream(values).average().orElse(0);
        return Arrays.stream(values).map(value -> value - mean).toArray();
    }

    /** The vector with its part along each unit vector of the orthogonal basis taken away. */
    private static double[] withoutBasis(double[] vector, List<double[]> basis) {
        final double[] rest = vector.clone();
        for (final double[] unit : basis) {
            final double along = dot(rest, unit);
            for (int index = 0; index < rest.length; index++) {
                rest[index] -= along * unit[index];
            }
        }
        return rest;
    }

    private static double dot(double[] left, double[] right) {
        return IntStream.range(0, left.length).mapToDouble(index -> left[index] * right[index]).sum();
    }

    private static double[] ranks(double[] values) {
        final Integer[] order = IntStream.range(0, values.length).boxed().toArray(Integer[]::new);
        Arrays.sort(order, Comparator.comparingDouble(index -> values[index]));
        final double[] ranks = new double[values.length];
        int first = 0;
        while (first < order.length) {
            int last = first;
            while (last + 1 < order.length && Double.compare(values[order[last + 1]], values[order[first]]) == 0) {
                last++;
            }
            for (int index = first; index <= last; index++) {
                ranks[order[index]] = (first + last) / 2.0 + 1;
            }
            first = last + 1;
        }
        return ranks;
    }
}
