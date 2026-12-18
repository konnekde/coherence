package tech.konnek.coherence.modules.reports.internal;

import tech.konnek.coherence.modules.measure.TypeNode;

import java.util.List;

/** The class map laid out in units of the picture: its size, and the boxes, circles and lines in it. */
record ClassMap(double width, double height, List<Box> boxes, List<Circle> circles, List<Line> lines) {

    /** A package box, parents before the boxes inside them; {@code depth} counts the boxes around it. */
    record Box(String name, String label, int depth, double x, double y, double width, double height) {
    }

    /** A class or an interface, by the centre of its circle. */
    record Circle(TypeNode type, String label, double x, double y) {
    }

    /** A use of one type by another, from centre to centre. */
    record Line(String from, String to, double x1, double y1, double x2, double y2) {
    }
}
