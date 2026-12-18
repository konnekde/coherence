package tech.konnek.coherence;

import org.w3c.dom.*;
import org.xml.sax.SAXException;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.stream.*;

import javax.xml.XMLConstants;
import javax.xml.parsers.*;

/** The class map a test reads back from {@code graph.svg}: its shapes by class attribute, name and figures. */
public final class GraphSvg {

    /** A package box: its qualified name and rectangle. */
    public record Box(String name, double x, double y, double width, double height) {

        public boolean contains(Circle circle) {
            return x <= circle.x() - circle.radius() && circle.x() + circle.radius() <= x + width
                    && y <= circle.y() - circle.radius() && circle.y() + circle.radius() <= y + height;
        }

        public boolean intersects(Circle circle) {
            return x < circle.x() + circle.radius() && circle.x() - circle.radius() < x + width
                    && y < circle.y() + circle.radius() && circle.y() - circle.radius() < y + height;
        }

        /** The free space between the edge of the circle and the box, none when they touch or overlap. */
        public double gapTo(Circle circle) {
            final double across = Math.max(Math.max(x - circle.x(), circle.x() - (x + width)), 0);
            final double down = Math.max(Math.max(y - circle.y(), circle.y() - (y + height)), 0);
            return Math.max(Math.hypot(across, down) - circle.radius(), 0);
        }

        public boolean contains(Box other) {
            return x <= other.x && other.x + other.width <= x + width && y <= other.y
                    && other.y + other.height <= y + height;
        }

        public boolean overlaps(Box other) {
            return x < other.x + other.width && other.x < x + width && y < other.y + other.height
                    && other.y < y + height;
        }
    }

    /** A class or an interface: its qualified name, centre and radius. */
    public record Circle(String name, double x, double y, double radius) {

        public boolean overlaps(Circle other) {
            return Math.hypot(x - other.x, y - other.y) < radius + other.radius;
        }
    }

    private final Document document;

    private GraphSvg(Document document) {
        this.document = document;
    }

    public static GraphSvg read(Path file) {
        try {
            final DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            return new GraphSvg(factory.newDocumentBuilder().parse(file.toFile()));
        } catch (IOException | ParserConfigurationException | SAXException e) {
            throw new IllegalArgumentException(file + " is not well-formed SVG", e);
        }
    }

    public Element root() {
        return document.getDocumentElement();
    }

    /** The elements with this class attribute, in document order. */
    public List<Element> withClass(String cssClass) {
        final NodeList all = document.getElementsByTagName("*");
        return IntStream.range(0, all.getLength()).mapToObj(index -> (Element) all.item(index))
                .filter(element -> cssClass.equals(element.getAttribute("class"))).toList();
    }

    /** The one element with this class attribute and data-name. */
    public Element named(String cssClass, String name) {
        return withClass(cssClass).stream().filter(element -> name.equals(element.getAttribute("data-name")))
                .findFirst().orElseThrow(() -> new NoSuchElementException(cssClass + " " + name));
    }

    /** The text of the label of this shape, by its data-name. */
    public String label(String name) {
        return named("label", name).getTextContent();
    }

    public List<Box> boxes() {
        return withClass("package").stream().map(element -> new Box(element.getAttribute("data-name"),
                number(element, "x"), number(element, "y"), number(element, "width"), number(element, "height")))
                .toList();
    }

    public Box box(String name) {
        return boxes().stream().filter(box -> box.name().equals(name)).findFirst().orElseThrow();
    }

    public List<Circle> circles() {
        return Stream.concat(withClass("class").stream(), withClass("interface").stream())
                .map(element -> new Circle(element.getAttribute("data-name"), number(element, "cx"),
                        number(element, "cy"), number(element, "r")))
                .sorted(Comparator.comparing(Circle::name)).toList();
    }

    public Circle circle(String name) {
        return circles().stream().filter(circle -> circle.name().equals(name)).findFirst().orElseThrow();
    }

    /** The class attribute of every element that has one, in the order the elements are drawn. */
    public List<String> drawnClasses() {
        final NodeList all = document.getElementsByTagName("*");
        return IntStream.range(0, all.getLength()).mapToObj(index -> ((Element) all.item(index)).getAttribute("class"))
                .filter(cssClass -> !cssClass.isEmpty()).toList();
    }

    /** The qualified names of the usages as {@code from->to}, in document order. */
    public List<String> usages() {
        return withClass("usage").stream()
                .map(element -> element.getAttribute("data-from") + "->" + element.getAttribute("data-to")).toList();
    }

    private static double number(Element element, String attribute) {
        return Double.parseDouble(element.getAttribute(attribute));
    }
}
