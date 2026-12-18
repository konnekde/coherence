package tech.konnek.coherence.modules.reports.internal;

import java.util.*;
import java.util.stream.*;

/**
 * Places shapes: from a row, every pull draws its two shapes together, in a fixed number of steps; then what still
 * overlaps is pushed apart.
 */
final class ForceLayout {

    /** A shape is a rectangle of half sizes {@code halfWidth} and {@code halfHeight} grown by {@code radius}. */
    record Shape(double halfWidth, double halfHeight, double radius) {

        double reachX() {
            return halfWidth + radius;
        }

        double reachY() {
            return halfHeight + radius;
        }
    }

    /** A pull of this weight between the shapes at these two positions of the list. */
    record Pull(int from, int to, double weight) {
    }

    record Point(double x, double y) {
    }

    /** How far the second shape of an overlapping pair has to move away from the first. */
    private record Push(double x, double y) {

        static final Push NONE = new Push(0, 0);
    }

    private static final long SEED = 20261218L;

    private static final double SPACING = 1.3;

    private static final int STEPS = 150;

    private static final double MIDDLE = 0.5;

    private static final int MAX_PASSES = 1000;

    private static final double SMALLEST_SHORTFALL = 1e-6;

    private static final double GRAVITY = 1;

    private static final int COMPACT_ROUNDS = 8;

    private static final int COMPACT_STEPS = 40;

    /** A shape that cannot move by this much towards the middle counts as touching what is in its way. */
    private static final double TOUCH = 0.5;

    /** The least space left between two shapes. */
    static final double GAP = 3;

    List<Point> place(List<Shape> shapes, List<Pull> pulls) {
        final double[] x = new double[shapes.size()];
        final double[] y = new double[shapes.size()];
        final double side = SPACING * Math.sqrt(x.length) * shapes.stream()
                .mapToDouble(shape -> 2 * Math.max(shape.reachX(), shape.reachY())).average().orElse(0);
        final Random random = new Random(SEED);
        for (int index = 0; index < x.length; index++) {
            x[index] = (random.nextDouble() - MIDDLE) * side;
            y[index] = (random.nextDouble() - MIDDLE) * side;
        }
        final double reach = side / Math.sqrt(Math.max(x.length, 1));
        for (int step = 0; step < STEPS; step++) {
            advance(x, y, pulls, reach, reach * (1 - step / (double) STEPS));
        }
        separate(x, y, shapes);
        compact(x, y, shapes);
        return IntStream.range(0, x.length).mapToObj(index -> new Point(x[index], y[index])).toList();
    }

    /** Rounds in which every shape, the nearest to the middle first, moves towards the middle until it touches. */
    private static void compact(double[] x, double[] y, List<Shape> shapes) {
        for (int round = 0; round < COMPACT_ROUNDS; round++) {
            final double middleX = DoubleStream.of(x).average().orElse(0);
            final double middleY = DoubleStream.of(y).average().orElse(0);
            final double[] travelled = {0};
            IntStream.range(0, x.length).boxed()
                    .sorted(Comparator.comparingDouble(
                            index -> Math.pow(x[index] - middleX, 2) + Math.pow(y[index] - middleY, 2)))
                    .forEach(index -> travelled[0] += drawIn(index, middleX, middleY, x, y, shapes));
            if (travelled[0] < TOUCH) {
                return;
            }
        }
    }

    /** Moves one shape towards the point, straight or, when something is in the way, along one axis. */
    private static double drawIn(int item, double middleX, double middleY, double[] x, double[] y,
                                 List<Shape> shapes) {
        double travelled = 0;
        for (int step = 0; step < COMPACT_STEPS; step++) {
            final double dx = middleX - x[item];
            final double dy = middleY - y[item];
            final double moved = Stream.of(new double[] {dx, dy}, new double[] {dx, 0}, new double[] {0, dy})
                    .mapToDouble(way -> move(item, way[0], way[1], x, y, shapes)).filter(by -> by >= TOUCH)
                    .findFirst().orElse(0);
            if (moved == 0) {
                break;
            }
            travelled += moved;
        }
        return travelled;
    }

    /** Moves the shape along the vector, no further than its length and than the clearance it has ahead. */
    private static double move(int item, double dx, double dy, double[] x, double[] y, List<Shape> shapes) {
        final double length = Math.sqrt(dx * dx + dy * dy);
        if (length < TOUCH) {
            return 0;
        }
        final double advance = Math.min(clearanceAhead(item, dx / length, dy / length, x, y, shapes), length);
        if (advance < TOUCH) {
            return 0;
        }
        x[item] += dx / length * advance;
        y[item] += dy / length * advance;
        return advance;
    }

    /** How far the shape can go in this direction before it is closer than {@link #GAP} to another one. */
    private static double clearanceAhead(int item, double directionX, double directionY, double[] x, double[] y,
                                         List<Shape> shapes) {
        double clearance = Double.MAX_VALUE;
        for (int other = 0; other < x.length; other++) {
            final double dx = x[other] - x[item];
            final double dy = y[other] - y[item];
            if (other != item && dx * directionX + dy * directionY > 0) {
                clearance = Math.min(clearance, clearanceBetween(shapes.get(item), shapes.get(other), dx, dy));
            }
        }
        return clearance;
    }

    private static double clearanceBetween(Shape first, Shape second, double dx, double dy) {
        final double outsideX = Math.max(Math.abs(dx) - first.halfWidth() - second.halfWidth(), 0);
        final double outsideY = Math.max(Math.abs(dy) - first.halfHeight() - second.halfHeight(), 0);
        return Math.sqrt(outsideX * outsideX + outsideY * outsideY) - first.radius() - second.radius() - GAP;
    }

    /** One step: every shape repels every other, every pull draws two together, none moves more than the heat. */
    private static void advance(double[] x, double[] y, List<Pull> pulls, double reach, double heat) {
        final double[] moveX = new double[x.length];
        final double[] moveY = new double[x.length];
        for (int first = 0; first < x.length; first++) {
            for (int second = first + 1; second < x.length; second++) {
                final double dx = x[first] - x[second];
                final double dy = y[first] - y[second];
                final double push = reach * reach / Math.max(dx * dx + dy * dy, SMALLEST_SHORTFALL);
                moveX[first] += dx * push;
                moveY[first] += dy * push;
                moveX[second] -= dx * push;
                moveY[second] -= dy * push;
            }
        }
        for (final Pull pull : pulls) {
            final double dx = x[pull.from()] - x[pull.to()];
            final double dy = y[pull.from()] - y[pull.to()];
            final double draw = Math.sqrt(dx * dx + dy * dy) / reach * pull.weight();
            moveX[pull.from()] -= dx * draw;
            moveY[pull.from()] -= dy * draw;
            moveX[pull.to()] += dx * draw;
            moveY[pull.to()] += dy * draw;
        }
        for (int index = 0; index < x.length; index++) {
            moveX[index] -= x[index] * GRAVITY;
            moveY[index] -= y[index] * GRAVITY;
            final double length = Math.max(Math.sqrt(moveX[index] * moveX[index] + moveY[index] * moveY[index]),
                    SMALLEST_SHORTFALL);
            final double scale = Math.min(length, heat) / length;
            x[index] += moveX[index] * scale;
            y[index] += moveY[index] * scale;
        }
    }

    private static void separate(double[] x, double[] y, List<Shape> shapes) {
        boolean moved = true;
        for (int pass = 0; pass < MAX_PASSES && moved; pass++) {
            moved = false;
            for (int first = 0; first < x.length; first++) {
                for (int second = first + 1; second < x.length; second++) {
                    final Push push = pushOf(shapes.get(first), shapes.get(second), x[second] - x[first],
                            y[second] - y[first]);
                    x[first] -= push.x() / 2;
                    y[first] -= push.y() / 2;
                    x[second] += push.x() / 2;
                    y[second] += push.y() / 2;
                    moved |= push != Push.NONE;
                }
            }
        }
    }

    /** The push that leaves the second shape {@link #GAP} away from the first, or none when it is already. */
    private static Push pushOf(Shape first, Shape second, double dx, double dy) {
        final double gapX = Math.abs(dx) - first.halfWidth() - second.halfWidth();
        final double gapY = Math.abs(dy) - first.halfHeight() - second.halfHeight();
        final double need = first.radius() + second.radius() + GAP;
        final double outsideX = Math.max(gapX, 0);
        final double outsideY = Math.max(gapY, 0);
        final double apart = Math.sqrt(outsideX * outsideX + outsideY * outsideY);
        final double signX = dx < 0 ? -1 : 1;
        final double signY = dy < 0 ? -1 : 1;
        if (apart > 0) {
            final double shortfall = (need - apart) / apart;
            return shortfall > SMALLEST_SHORTFALL ? new Push(outsideX * signX * shortfall, outsideY * signY * shortfall)
                    : Push.NONE;
        }
        final double shortfall = need - Math.max(gapX, gapY);
        return gapX > gapY ? new Push(signX * shortfall, 0) : new Push(0, signY * shortfall);
    }
}
