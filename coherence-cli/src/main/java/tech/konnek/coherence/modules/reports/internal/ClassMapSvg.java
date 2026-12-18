package tech.konnek.coherence.modules.reports.internal;

import tech.konnek.coherence.modules.check.ProjectScore;
import tech.konnek.coherence.modules.measure.Measurement;

import java.time.Instant;
import java.util.*;

/**
 * {@code graph.svg}: the class map as plain SVG text, so that the same measurement gives the same bytes. Boxes come
 * first, then the usage lines, then the circles, then every label.
 */
public final class ClassMapSvg implements ReportFile {

    private static final String INK = "#0f172a";

    /** The fills of the package boxes by depth: each box inside another is one step darker, the last repeats. */
    private static final List<String> YELLOWS = List.of("#fef9e7", "#fdf0b8", "#fde68a", "#fcd34d");

    private static final double LABEL_INSET = 4;

    private static final double LABEL_BASELINE = 10;

    private final ClassMapLayout layout = new ClassMapLayout();

    @Override
    public String name() {
        return "graph.svg";
    }

    @Override
    public String render(Measurement measurement, ProjectScore score, Instant generatedAt) {
        final ClassMap map = layout.of(measurement.typeMap());
        final String size = "width=\"%s\" height=\"%s\"".formatted(figure(map.width()), figure(map.height()));
        final List<String> lines = new ArrayList<>();
        lines.add(("<svg xmlns=\"http://www.w3.org/2000/svg\" %s viewBox=\"0 0 %s %s\" role=\"img\""
                + " aria-label=\"Class map\">").formatted(size, figure(map.width()), figure(map.height())));
        lines.add("<rect %s fill=\"#ffffff\"/>".formatted(size));
        map.boxes().stream().map(ClassMapSvg::box).forEach(lines::add);
        map.lines().stream().map(ClassMapSvg::line).forEach(lines::add);
        map.circles().stream().map(ClassMapSvg::circle).forEach(lines::add);
        lines.add("<g font-family=\"system-ui, sans-serif\" fill=\"%s\">".formatted(INK));
        map.boxes().stream().map(ClassMapSvg::boxLabel).forEach(lines::add);
        map.circles().stream().map(ClassMapSvg::circleLabel).forEach(lines::add);
        lines.add("</g>");
        lines.add("</svg>");
        return String.join("\n", lines) + "\n";
    }

    private static String box(ClassMap.Box box) {
        return ("<rect class=\"package\" data-name=\"%s\" x=\"%s\" y=\"%s\" width=\"%s\" height=\"%s\" fill=\"%s\""
                + " stroke=\"#d4a017\"/>").formatted(escaped(box.name()), figure(box.x()), figure(box.y()),
                figure(box.width()), figure(box.height()), YELLOWS.get(Math.min(box.depth(), YELLOWS.size() - 1)));
    }

    private static String line(ClassMap.Line line) {
        return ("<line class=\"usage\" data-from=\"%s\" data-to=\"%s\" x1=\"%s\" y1=\"%s\" x2=\"%s\" y2=\"%s\""
                + " stroke=\"rgb(71 85 105)\" stroke-opacity=\"0.28\"/>").formatted(escaped(line.from()),
                escaped(line.to()), figure(line.x1()), figure(line.y1()), figure(line.x2()), figure(line.y2()));
    }

    private static String circle(ClassMap.Circle circle) {
        return ("<circle class=\"%s\" data-name=\"%s\" cx=\"%s\" cy=\"%s\" r=\"%s\" fill=\"%s\""
                + " stroke=\"rgb(15 23 42)\" stroke-opacity=\"0.16\"/>")
                .formatted(circle.type().isInterface() ? "interface" : "class", escaped(circle.type().name()),
                        figure(circle.x()), figure(circle.y()), figure(ClassMapLayout.RADIUS),
                        circle.type().isInterface() ? "#3b82f6" : "#3db87a");
    }

    private static String boxLabel(ClassMap.Box box) {
        return "<text class=\"label\" data-name=\"%s\" x=\"%s\" y=\"%s\" font-size=\"%s\">%s</text>".formatted(
                escaped(box.name()), figure(box.x() + LABEL_INSET), figure(box.y() + LABEL_BASELINE),
                figure(ClassMapLayout.PACKAGE_FONT), escaped(box.label()));
    }

    /** A class carries its capitals inside its circle; an interface its name under the circle. */
    private static String circleLabel(ClassMap.Circle circle) {
        final boolean interfaced = circle.type().isInterface();
        return ("<text class=\"label\" data-name=\"%s\" x=\"%s\" y=\"%s\" font-size=\"%s\" text-anchor=\"middle\""
                + "%s>%s</text>").formatted(escaped(circle.type().name()), figure(circle.x()),
                figure(interfaced ? circle.y() + ClassMapLayout.RADIUS + ClassMapLayout.INTERFACE_FONT : circle.y()),
                figure(interfaced ? ClassMapLayout.INTERFACE_FONT : ClassMapLayout.CLASS_FONT),
                interfaced ? "" : " dy=\"0.35em\"", escaped(circle.label()));
    }

    private static String escaped(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }

    private static String figure(double value) {
        return String.format(Locale.ROOT, "%.1f", value);
    }
}
