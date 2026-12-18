package tech.konnek.coherence.modules.reports.internal;

import tech.konnek.coherence.modules.measure.*;
import tech.konnek.coherence.modules.reports.internal.ForceLayout.*;

import java.util.*;
import java.util.stream.*;

/** Lays the types out in a box per package, the boxes of nested packages inside each other. */
final class ClassMapLayout {

    static final double RADIUS = 10;

    private static final double PADDING = 12;

    private static final double HEADER = 14;

    private static final double MARGIN = 10;

    static final double PACKAGE_FONT = 9;

    static final double CLASS_FONT = 7.5;

    static final double INTERFACE_FONT = 6.5;

    private static final double GLYPH_WIDTH = 0.6;

    private static final Shape CIRCLE = new Shape(0, 0, RADIUS);

    /** A box or the canvas laid out: its size, and where its circles and its inner boxes sit. */
    private record Frame(double width, double height, List<Point> circles, List<Point> boxes, List<Frame> inner) {

        Shape shape() {
            return new Shape(width / 2, height / 2, 0);
        }
    }

    /** What a box keeps free around its content, and at its top for its label. */
    private record Border(double padding, double header) {
    }

    /** Two items of a box, the lower position first. */
    private record Pair(int first, int second) {
    }

    private static final Border BOX = new Border(PADDING, HEADER);

    private static final Border CANVAS = new Border(MARGIN, 0);

    private final ForceLayout force = new ForceLayout();

    ClassMap of(TypeMap map) {
        final List<PackageNode> roots = PackageNode.rootsOf(map.types());
        final Frame canvas = frameOf(List.of(), roots, map.usages(), CANVAS, 0);
        final List<ClassMap.Box> boxes = new ArrayList<>();
        final List<ClassMap.Circle> circles = new ArrayList<>();
        emitInside(List.of(), roots, canvas, new Point(0, 0), 0, boxes, circles);
        final Map<String, ClassMap.Circle> byName = circles.stream()
                .collect(Collectors.toMap(circle -> circle.type().name(), circle -> circle));
        final List<ClassMap.Line> lines = map.usages().stream().map(usage -> lineOf(usage, byName)).toList();
        return new ClassMap(canvas.width(), canvas.height(), boxes, circles, lines);
    }

    private static ClassMap.Line lineOf(Usage usage, Map<String, ClassMap.Circle> byName) {
        final ClassMap.Circle from = byName.get(usage.from());
        final ClassMap.Circle to = byName.get(usage.to());
        return new ClassMap.Line(usage.from(), usage.to(), from.x(), from.y(), to.x(), to.y());
    }

    private Frame frameOf(List<TypeNode> types, List<PackageNode> children, List<Usage> usages, Border border,
                          double labelWidth) {
        final List<Frame> inner = children.stream().map(child -> frameOf(child.types(), child.children(), usages, BOX,
                widthOf(child.label(), PACKAGE_FONT))).toList();
        final List<Shape> shapes = Stream.concat(types.stream().map(ClassMapLayout::shapeOf),
                inner.stream().map(Frame::shape)).toList();
        final List<Point> centres = force.place(shapes, pullsOf(types, children, usages));
        final double left = IntStream.range(0, shapes.size())
                .mapToDouble(index -> centres.get(index).x() - shapes.get(index).reachX()).min().orElse(0);
        final double right = IntStream.range(0, shapes.size())
                .mapToDouble(index -> centres.get(index).x() + shapes.get(index).reachX()).max().orElse(0);
        final double top = IntStream.range(0, shapes.size())
                .mapToDouble(index -> centres.get(index).y() - shapes.get(index).reachY()).min().orElse(0);
        final double bottom = IntStream.range(0, shapes.size())
                .mapToDouble(index -> centres.get(index).y() + shapes.get(index).reachY()).max().orElse(0);
        final double width = Math.max(right - left + 2 * border.padding(), labelWidth + 2 * border.padding());
        final double shiftX = (width - (right - left)) / 2 - left;
        final double shiftY = border.header() + border.padding() - top;
        final List<Point> shifted = centres.stream().map(centre -> new Point(centre.x() + shiftX, centre.y() + shiftY))
                .toList();
        return new Frame(width, border.header() + 2 * border.padding() + bottom - top,
                shifted.subList(0, types.size()), IntStream.range(0, inner.size())
                .mapToObj(index -> new Point(shifted.get(types.size() + index).x() - inner.get(index).width() / 2,
                        shifted.get(types.size() + index).y() - inner.get(index).height() / 2)).toList(),
                inner);
    }

    private static double widthOf(String label, double fontSize) {
        return label.length() * fontSize * GLYPH_WIDTH;
    }

    /** A class is a circle; an interface also holds its name, which is drawn under the circle. */
    private static Shape shapeOf(TypeNode type) {
        return type.isInterface()
                ? new Shape(Math.max(0, widthOf(labelOf(type), INTERFACE_FONT) / 2 - RADIUS), INTERFACE_FONT, RADIUS)
                : CIRCLE;
    }

    /** The usages between two different items of the box, an item being a type or a box with everything in it. */
    private static List<Pull> pullsOf(List<TypeNode> types, List<PackageNode> children, List<Usage> usages) {
        final Map<String, Integer> itemOf = new HashMap<>();
        for (int index = 0; index < types.size(); index++) {
            itemOf.put(types.get(index).name(), index);
        }
        for (int index = 0; index < children.size(); index++) {
            final int item = types.size() + index;
            children.get(index).subtreeTypes().forEach(type -> itemOf.put(type.name(), item));
        }
        return usages.stream().filter(usage -> itemOf.containsKey(usage.from()) && itemOf.containsKey(usage.to()))
                .map(usage -> new Pair(Math.min(itemOf.get(usage.from()), itemOf.get(usage.to())),
                        Math.max(itemOf.get(usage.from()), itemOf.get(usage.to()))))
                .filter(pair -> pair.first() != pair.second())
                .collect(Collectors.groupingBy(pair -> pair, LinkedHashMap::new, Collectors.counting()))
                .entrySet().stream()
                .map(pull -> new Pull(pull.getKey().first(), pull.getKey().second(), Math.log1p(pull.getValue())))
                .toList();
    }

    private void emitInside(List<TypeNode> types, List<PackageNode> children, Frame frame, Point origin, int depth,
                            List<ClassMap.Box> boxes, List<ClassMap.Circle> circles) {
        for (int index = 0; index < types.size(); index++) {
            circles.add(new ClassMap.Circle(types.get(index), labelOf(types.get(index)),
                    origin.x() + frame.circles().get(index).x(), origin.y() + frame.circles().get(index).y()));
        }
        for (int index = 0; index < children.size(); index++) {
            final PackageNode child = children.get(index);
            final Frame inside = frame.inner().get(index);
            final Point corner = new Point(origin.x() + frame.boxes().get(index).x(),
                    origin.y() + frame.boxes().get(index).y());
            boxes.add(new ClassMap.Box(child.name(), child.label(), depth, corner.x(), corner.y(), inside.width(),
                    inside.height()));
            emitInside(child.types(), child.children(), inside, corner, depth + 1, boxes, circles);
        }
    }

    /** An interface is labelled with its simple name, a class with the capitals of it or, with none, its first one. */
    private static String labelOf(TypeNode type) {
        final String simple = type.name().substring(type.name().lastIndexOf('.') + 1);
        final String capitals = simple.chars().filter(Character::isUpperCase)
                .mapToObj(letter -> String.valueOf((char) letter)).collect(Collectors.joining());
        if (type.isInterface()) {
            return simple;
        }
        return capitals.isEmpty() ? simple.substring(0, 1) : capitals;
    }
}
