package tech.konnek.coherence.modules.validation.internal;

import tech.konnek.coherence.modules.validation.ProxyResult;
import tech.konnek.coherence.utils.*;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Stream;

/** How a measure goes with each proxy, once the lines and the number of changes are taken out. */
final class Correlations {

    private static final int RESAMPLES = 1000;

    /** The seed is fixed, so that one history gives one interval. */
    private static final long SEED = 20261217L;

    private static final String FIX_SHARE = "fix share";

    private Correlations() {
    }

    /** The two proxies of the points that have a figure; the fix share is unavailable unless it can be read. */
    static List<ProxyResult> of(List<Point> points, boolean controlsLines, boolean fixesAreReadable) {
        return List.of(
                proxy("churn/kLOC", points, controlsLines, Point::churnPerKloc),
                fixesAreReadable
                        ? proxy(FIX_SHARE, points, controlsLines, Point::fixShare)
                        : new ProxyResult(FIX_SHARE, null, null, null,
                                "fewer than 60% of the subjects follow Conventional Commits"));
    }

    private static ProxyResult proxy(String name, List<Point> points, boolean controlsLines,
                                     Function<Point, Double> proxy) {
        final List<Point> usable = points.stream().filter(point -> proxy.apply(point) != null).toList();
        final double[] x = usable.stream().mapToDouble(Point::value).toArray();
        final double[] y = usable.stream().mapToDouble(point -> proxy.apply(point)).toArray();
        final double[][] controls = Stream.of(
                        controlsLines ? usable.stream().mapToDouble(point -> Math.log(point.lines())).toArray() : null,
                        usable.stream().mapToDouble(Point::touching).toArray())
                .filter(Objects::nonNull).toArray(double[][]::new);
        final Double rho = Stats.partialSpearman(x, y, controls);
        if (rho == null) {
            return new ProxyResult(name, null, null, null, x.length <= controls.length + 2
                    ? "too few components" : "no variance");
        }
        final Interval interval = Stats.bootstrap(x, y, controls, RESAMPLES, SEED);
        return new ProxyResult(name, rho, interval.low(), interval.high(), null);
    }
}
