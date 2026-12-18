package tech.konnek.coherence.modules.reports;

import tech.konnek.coherence.*;
import tech.konnek.coherence.modules.check.*;
import tech.konnek.coherence.modules.measure.Measurement;
import tech.konnek.coherence.modules.profile.ScoreMode;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import java.util.stream.*;

import static org.junit.jupiter.api.Assertions.*;

class ClassMapLayoutTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-17T00:00:00Z"), ZoneOffset.UTC);

    private static final Maxima NO_MAXIMA = Maxima.of(Profiles.minimal(), Map.of());

    @TempDir
    private Path out;

    private final Reports reports = ReportsFactory.reports(CLOCK, "0.1.0", NO_MAXIMA);

    private GraphSvg laidOut(TypeFixtures types) {
        final Measurement measurement = types.measurement();
        reports.write(measurement, Score.of(measurement, NO_MAXIMA, ScoreMode.WORST), out);
        return GraphSvg.read(out.resolve("graph.svg"));
    }

    @Test
    void a_package_inside_another_package_is_a_box_inside_its_box_named_relative_to_it() {
        final GraphSvg svg = laidOut(new TypeFixtures().aClass("com.example.orders.Orders")
                .aClass("com.example.orders.mail.MailSender"));

        assertEquals("com.example.orders", svg.label("com.example.orders"));
        assertEquals("mail", svg.label("com.example.orders.mail"));
        assertTrue(svg.box("com.example.orders").contains(svg.box("com.example.orders.mail")));
    }

    private static final List<String> PACKAGES = List.of("app", "app.web", "app.web.rest", "lib", "lib.util", "tools");

    /** 40 classes over 6 packages, declared in this order; each uses three others, in its package and the others. */
    private static TypeFixtures fortyClassesUsingEachOther(IntStream declaredInOrder) {
        final List<String> names = IntStream.range(0, 40)
                .mapToObj(index -> PACKAGES.get(index % PACKAGES.size()) + ".C" + index).toList();
        final TypeFixtures types = new TypeFixtures();
        declaredInOrder.forEach(index -> types.aClass(names.get(index), names.get((index + 1) % 40),
                names.get((index + 7) % 40), names.get((index + 13) % 40)));
        return types;
    }

    private static TypeFixtures fortyClassesUsingEachOther() {
        return fortyClassesUsingEachOther(IntStream.range(0, 40));
    }

    private static String packageOf(GraphSvg.Circle circle) {
        return circle.name().substring(0, circle.name().lastIndexOf('.'));
    }

    private static boolean sitsInside(String packageName, GraphSvg.Box box) {
        return packageName.equals(box.name()) || packageName.startsWith(box.name() + ".");
    }

    @Test
    void no_two_circles_overlap_no_two_boxes_of_one_parent_overlap_and_every_circle_lies_inside_its_box() {
        final GraphSvg svg = laidOut(fortyClassesUsingEachOther());

        assertEquals(40, svg.circles().size());
        final List<String> overlaps = new ArrayList<>();
        for (final GraphSvg.Circle circle : svg.circles()) {
            assertTrue(svg.box(packageOf(circle)).contains(circle), circle.toString());
            svg.circles().stream().filter(other -> circle.name().compareTo(other.name()) < 0)
                    .filter(circle::overlaps).forEach(other -> overlaps.add(circle.name() + " " + other.name()));
            svg.boxes().stream().filter(box -> !sitsInside(packageOf(circle), box))
                    .filter(box -> box.intersects(circle))
                    .forEach(box -> overlaps.add(circle.name() + " in " + box.name()));
        }
        for (final GraphSvg.Box box : svg.boxes()) {
            svg.boxes().stream().filter(other -> box.name().compareTo(other.name()) < 0)
                    .filter(other -> !sitsInside(other.name(), box) && !sitsInside(box.name(), other))
                    .filter(box::overlaps).forEach(other -> overlaps.add(box.name() + " " + other.name()));
        }
        assertEquals(List.of(), overlaps);
    }

    @Test
    void the_same_types_laid_out_again_or_declared_in_another_order_give_the_same_picture() throws IOException {
        laidOut(fortyClassesUsingEachOther());
        final String first = Files.readString(out.resolve("graph.svg"));

        laidOut(fortyClassesUsingEachOther());
        assertEquals(first, Files.readString(out.resolve("graph.svg")));

        laidOut(fortyClassesUsingEachOther(IntStream.range(0, 40).map(index -> 39 - index)));
        assertEquals(first, Files.readString(out.resolve("graph.svg")));
    }

    private static double distance(GraphSvg svg, int first, int second) {
        final GraphSvg.Circle one = svg.circle("p.C" + first);
        final GraphSvg.Circle other = svg.circle("p.C" + second);
        return Math.hypot(one.x() - other.x(), one.y() - other.y());
    }

    @Test
    void classes_that_use_each_other_sit_closer_than_classes_that_do_not() {
        final TypeFixtures types = new TypeFixtures();
        for (int index = 0; index < 10; index++) {
            final int own = index;
            types.aClass("p.C" + index, IntStream.range(0, 10).filter(other -> other % 2 == own % 2 && other != own)
                    .mapToObj(other -> "p.C" + other).toArray(String[]::new));
        }

        final GraphSvg svg = laidOut(types);

        final Map<Boolean, Double> meanDistance = IntStream.range(0, 10).boxed()
                .flatMap(first -> IntStream.range(first + 1, 10).mapToObj(second -> List.of(first, second)))
                .collect(Collectors.partitioningBy(pair -> (pair.get(1) - pair.get(0)) % 2 == 0,
                        Collectors.averagingDouble(pair -> distance(svg, pair.get(0), pair.get(1)))));
        final double within = meanDistance.get(true);
        final double across = meanDistance.get(false);
        assertTrue(within * 1.5 < across, within + " " + across);
    }

    @Test
    void a_hundred_classes_that_use_nothing_fill_a_box_that_is_no_strip() {
        final TypeFixtures types = new TypeFixtures();
        IntStream.range(0, 100).forEach(index -> types.aClass("p.C" + index));

        final GraphSvg.Box box = laidOut(types).box("p");

        assertTrue(box.width() < 3 * box.height() && box.height() < 3 * box.width(), box.toString());
    }

    @Test
    void forty_classes_using_each_other_in_one_package_fill_a_box_of_at_most_six_times_their_own_area() {
        final TypeFixtures types = new TypeFixtures();
        IntStream.range(0, 40).forEach(index -> types.aClass("p.C" + index, "p.C" + (index + 1) % 40,
                "p.C" + (index + 7) % 40, "p.C" + (index + 13) % 40));

        final GraphSvg svg = laidOut(types);

        final double own = svg.circles().stream().mapToDouble(circle -> Math.pow(2 * circle.radius() + 3, 2)).sum();
        assertTrue(svg.box("p").width() * svg.box("p").height() < 6 * own, svg.box("p") + " " + own);
    }

    @Test
    void classes_that_use_and_are_used_by_nothing_stay_with_the_others_in_the_box() {
        final TypeFixtures types = new TypeFixtures();
        IntStream.range(0, 20).forEach(index -> types.aClass("p.C" + index, "p.C" + (index + 1) % 20,
                "p.C" + (index + 7) % 20));
        IntStream.range(0, 10).forEach(index -> types.aClass("p.Alone" + index));

        final GraphSvg svg = laidOut(types);

        final double own = svg.circles().stream().mapToDouble(circle -> Math.pow(2 * circle.radius() + 3, 2)).sum();
        assertTrue(svg.box("p").width() * svg.box("p").height() < 6 * own, svg.box("p") + " " + own);
    }

    @Test
    void a_box_holding_a_few_classes_and_a_big_box_is_at_most_two_and_a_half_times_as_big_as_the_two_together() {
        final TypeFixtures types = new TypeFixtures();
        IntStream.range(0, 6).forEach(index -> types.aClass("app.A" + index, "app.sub.S" + index,
                "app.sub.S" + (index + 9)));
        IntStream.range(0, 30).forEach(index -> types.aClass("app.sub.S" + index, "app.sub.S" + (index + 1) % 30,
                "app.A" + index % 6));

        final GraphSvg svg = laidOut(types);

        final GraphSvg.Box outer = svg.box("app");
        final GraphSvg.Box sub = svg.box("app.sub");
        final double circles = 6 * Math.pow(2 * svg.circle("app.A0").radius() + 3, 2);
        assertTrue(outer.width() * outer.height() < 2.5 * (sub.width() * sub.height() + circles), outer + " " + sub);
    }

    private static double area(GraphSvg.Box box) {
        return box.width() * box.height();
    }

    /**
     * Rectangles of very different sizes placed edge to edge around a chain of usages leave voids in the corners of
     * their bounding rectangle; the layout gives 1.9 here and the loose layout it replaced gave 3.7.
     */
    private static final double MOST_WASTE = 2.25;

    private static final int[] PACKAGE_SIZES = {1, 2, 3, 5, 8, 13, 30, 60};

    /** One parent holding eight packages of very different sizes, linked in a ring, and three classes of its own. */
    private static TypeFixtures aParentOfEightPackagesAndThreeLoners() {
        final TypeFixtures types = new TypeFixtures();
        for (int packageIndex = 0; packageIndex < PACKAGE_SIZES.length; packageIndex++) {
            final int size = PACKAGE_SIZES[packageIndex];
            final String own = "com.example.p" + packageIndex + ".C";
            final String next = "com.example.p" + (packageIndex + 1) % PACKAGE_SIZES.length + ".C0";
            for (int index = 0; index < size; index++) {
                types.aClass(own + index, own + (index + 1) % size, index == 0 ? next : own + 0);
            }
        }
        IntStream.range(0, 3).forEach(index -> types.aClass("com.example.Alone" + index));
        return types;
    }

    @Test
    void eight_packages_of_very_different_sizes_and_three_loners_fill_at_most_2_25_times_their_total_area() {
        final GraphSvg svg = laidOut(aParentOfEightPackagesAndThreeLoners());

        final double children = IntStream.range(0, PACKAGE_SIZES.length)
                .mapToDouble(index -> area(svg.box("com.example.p" + index))).sum();
        final double loners = 3 * Math.pow(2 * svg.circle("com.example.Alone0").radius() + 3, 2);
        final GraphSvg.Box parent = svg.box("com.example");
        assertTrue(area(parent) < MOST_WASTE * (children + loners), parent + " " + children + " " + loners);
    }

    @Test
    void loners_sit_against_the_boxes_around_them_and_not_on_the_rim_of_the_parent() {
        final GraphSvg svg = laidOut(aParentOfEightPackagesAndThreeLoners());

        for (int loner = 0; loner < 3; loner++) {
            final GraphSvg.Circle alone = svg.circle("com.example.Alone" + loner);
            final double nearest = Stream.concat(
                    IntStream.range(0, PACKAGE_SIZES.length).mapToObj(
                            index -> svg.box("com.example.p" + index).gapTo(alone)),
                    svg.circles().stream().filter(other -> !other.name().equals(alone.name()))
                            .map(other -> Math.hypot(alone.x() - other.x(), alone.y() - other.y())
                                    - alone.radius() - other.radius())).min(Double::compare).orElseThrow();
            assertTrue(nearest <= alone.radius(), alone + " " + nearest);
        }
    }

    @Test
    void an_interface_with_a_long_name_keeps_its_name_clear_of_the_next_circle() {
        final GraphSvg svg = laidOut(new TypeFixtures().anInterface("p.AVeryLongInterfaceNumberOne")
                .anInterface("p.AVeryLongInterfaceNumberTwo"));

        final GraphSvg.Circle one = svg.circle("p.AVeryLongInterfaceNumberOne");
        final GraphSvg.Circle two = svg.circle("p.AVeryLongInterfaceNumberTwo");
        final double across = Math.abs(one.x() - two.x());
        final double down = Math.abs(one.y() - two.y());
        assertTrue(across >= 80 || down >= 2 * one.radius() + 8, across + " " + down);
    }

    @Test
    void the_same_package_in_two_modules_is_one_box() {
        final GraphSvg svg = laidOut(new TypeFixtures().inModule("m1").aClass("shop.Cart").inModule("m2")
                .aClass("shop.Order"));

        assertEquals(1, svg.boxes().size());
        svg.circles().forEach(circle -> assertTrue(svg.box("shop").contains(circle), circle.toString()));
        assertEquals(2, svg.circles().size());
    }
}
