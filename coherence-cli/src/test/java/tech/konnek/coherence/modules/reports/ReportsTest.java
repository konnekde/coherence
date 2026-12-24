package tech.konnek.coherence.modules.reports;

import tech.konnek.coherence.*;
import tech.konnek.coherence.modules.change.*;
import tech.konnek.coherence.modules.change.Period;
import tech.konnek.coherence.modules.check.*;
import tech.konnek.coherence.modules.history.*;
import tech.konnek.coherence.modules.measure.*;
import tech.konnek.coherence.modules.profile.ScoreMode;
import tech.konnek.coherence.modules.snapshot.SkippedFile;
import tech.konnek.coherence.modules.validation.ValidationResult;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;
import org.w3c.dom.Element;

import java.io.*;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import java.util.function.*;
import java.util.regex.*;
import java.util.stream.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.params.provider.Arguments.arguments;

class ReportsTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-17T00:00:00Z"), ZoneOffset.UTC);

    private static final Suppressions NONE = new Suppressions(0.0, Map.of());

    private static final Degree NO_USES = new Degree(0, 0, 0, List.of());

    private static final Reach NO_REACH = new Reach(0, 0.0);

    @TempDir
    private Path out;

    private static final Maxima NO_MAXIMA = Maxima.of(Profiles.minimal(), Map.of());

    private final Reports reports = ReportsFactory.reports(CLOCK, "0.1.0", NO_MAXIMA);

    private static List<Path> write(Reports reports, Measurement measurement, Path to) {
        return reports.write(measurement, Score.of(measurement, NO_MAXIMA, ScoreMode.WORST), to);
    }

    private static final Maxima ENTROPY_HALF_SUPPRESSIONS_FIVE = Maxima.of(Profiles.withMaxima(Profiles.minimal(),
            Map.of("normalized_entropy", "0.50", "suppressions_per_kloc", "5.00")), Map.of());

    private static final Measurement CHECK_FAILS = MeasuredComponents.measurement(
            MeasuredComponents.component("orders", 1000, 4.0, MeasuredComponents.mix("db", "database", 0.81)),
            MeasuredComponents.component("billing", 1000, 7.5, MeasuredComponents.mix("db", "database", 0.25)),
            MeasuredComponents.component("catalog", 5000, 0.0, MeasuredComponents.mix("db", "database", 0.185)));

    private static Measurement twoTypes() {
        return MeasureFactory.coherence().measure(
                InMemorySourceTree.of(SourceFixtures.ordersWithTwoTypes()), Profiles.minimal());
    }

    @Test
    void a_class_is_a_green_circle_and_an_interface_a_blue_circle_inside_the_yellow_box_of_their_package() {
        write(reports, new TypeFixtures().aClass("orders.OrderService").anInterface("orders.OrderRepository")
                .measurement(), out);

        final GraphSvg svg = GraphSvg.read(out.resolve("graph.svg"));
        final GraphSvg.Box box = svg.box("orders");
        assertEquals("#fef9e7", svg.named("package", "orders").getAttribute("fill"));
        assertEquals("#d4a017", svg.named("package", "orders").getAttribute("stroke"));
        assertEquals("orders", svg.label("orders"));
        assertEquals("#3db87a", svg.named("class", "orders.OrderService").getAttribute("fill"));
        assertEquals("#3b82f6", svg.named("interface", "orders.OrderRepository").getAttribute("fill"));
        assertEquals(2, svg.circles().size());
        svg.circles().forEach(circle -> assertTrue(box.contains(circle), circle.toString()));
    }

    private static final List<String> YELLOWS = List.of("#fef9e7", "#fdf0b8", "#fde68a", "#fcd34d");

    @Test
    void a_box_inside_another_box_is_a_darker_yellow_than_the_box_around_it() {
        write(reports, new TypeFixtures().aClass("tech.Top").aClass("tech.mid.Mid").aClass("tech.mid.low.Low")
                .aClass("tech.mid.low.deep.Deep").aClass("tech.mid.low.deep.deeper.Deeper").measurement(), out);

        final GraphSvg svg = GraphSvg.read(out.resolve("graph.svg"));
        final List<String> fills = Stream.of("tech", "tech.mid", "tech.mid.low", "tech.mid.low.deep")
                .map(name -> svg.named("package", name).getAttribute("fill")).toList();
        assertEquals(YELLOWS, fills);
        assertEquals("#fcd34d", svg.named("package", "tech.mid.low.deep.deeper").getAttribute("fill"));
        assertEquals("#d4a017", svg.named("package", "tech.mid").getAttribute("stroke"));
    }

    @Test
    void a_class_and_an_interface_are_written_as_the_golden_graph_svg() throws IOException {
        write(reports, new TypeFixtures().aClass("orders.OrderService").anInterface("orders.OrderRepository")
                .measurement(), out);

        assertEquals(GoldenFile.read("graph.svg"), Files.readString(out.resolve("graph.svg")));
    }

    private static List<String> classMapSection(String page) {
        final List<String> lines = page.lines().toList();
        return lines.subList(lines.indexOf("<section id=\"class-map\">"), lines.indexOf("</section>") + 1);
    }

    @Test
    void index_html_shows_the_class_map_in_a_viewer_with_alt_text_and_three_buttons() throws IOException {
        write(reports, new TypeFixtures().aClass("a.A", "a.I", "b.B").anInterface("a.I").aClass("b.B", "b.J")
                .anInterface("b.J").measurement(), out);

        assertEquals(GoldenFile.read("index-class-map.html").lines().toList(),
                classMapSection(Files.readString(out.resolve("index.html"))));
    }

    @Test
    void a_class_is_labelled_with_its_capitals_and_an_interface_with_its_name() {
        write(reports, new TypeFixtures().aClass("orders.OrderService").aClass("orders.URLParser")
                .aClass("orders.lower").anInterface("orders.OrderRepository").measurement(), out);

        final GraphSvg svg = GraphSvg.read(out.resolve("graph.svg"));
        assertEquals(List.of("OS", "URLP", "l", "OrderRepository"), Stream.of("OrderService", "URLParser", "lower",
                "OrderRepository").map(name -> svg.label("orders." + name)).toList());
    }

    @Test
    void a_usage_is_a_slate_line_between_the_centres_drawn_once_per_direction_under_the_circles() {
        write(reports, new TypeFixtures().aClass("p.A", "p.B", "p.A", "java.util.List<String>").aClass("p.B", "p.A")
                .measurement(), out);

        final GraphSvg svg = GraphSvg.read(out.resolve("graph.svg"));
        assertEquals(List.of("p.A->p.B", "p.B->p.A"), svg.usages());
        final Element line = svg.withClass("usage").get(0);
        final GraphSvg.Circle from = svg.circle("p.A");
        final GraphSvg.Circle to = svg.circle("p.B");
        assertEquals(List.of(from.x(), from.y(), to.x(), to.y()), Stream.of("x1", "y1", "x2", "y2")
                .map(attribute -> Double.parseDouble(line.getAttribute(attribute))).toList());
        assertEquals("rgb(71 85 105)", line.getAttribute("stroke"));
        assertEquals("0.28", line.getAttribute("stroke-opacity"));
        assertEquals("", line.getAttribute("marker-end"));
        final List<String> drawn = svg.drawnClasses();
        assertTrue(drawn.lastIndexOf("usage") < drawn.indexOf("class"), drawn.toString());
        assertTrue(drawn.lastIndexOf("package") < drawn.indexOf("usage"), drawn.toString());
    }

    @Test
    void a_thousand_classes_are_written_as_a_well_formed_graph_svg_within_seconds() {
        final TypeFixtures types = new TypeFixtures();
        IntStream.range(0, 1000).forEach(index -> types.aClass("m.p%d.C%d".formatted(index % 40, index),
                "m.p%d.C%d".formatted((index + 1) % 40, (index + 1) % 1000),
                "m.p%d.C%d".formatted((index + 7) % 40, (index + 7) % 1000),
                "m.p%d.C%d".formatted((index + 13) % 40, (index + 13) % 1000)));
        final Measurement thousand = types.measurement();

        assertTimeout(Duration.ofSeconds(10), () -> write(reports, thousand, out));

        final GraphSvg svg = GraphSvg.read(out.resolve("graph.svg"));
        assertEquals(1000, svg.withClass("class").size());
        assertEquals(3000, svg.withClass("usage").size());
    }

    @Test
    void the_xml_special_characters_of_a_name_are_escaped_so_that_graph_svg_stays_well_formed() {
        final Measurement odd = twoTypes();
        write(reports, new Measurement(odd.provenance(), odd.components(), odd.classes(), odd.quality(), new TypeMap(
                List.of(new TypeNode("a<b&c.D\"E", "a<b&c", false), new TypeNode("a<b&c.F", "a<b&c", true)),
                List.of(new Usage("a<b&c.D\"E", "a<b&c.F")))), out);

        final GraphSvg svg = GraphSvg.read(out.resolve("graph.svg"));
        assertEquals("a<b&c", svg.label("a<b&c"));
        assertEquals("DE", svg.label("a<b&c.D\"E"));
        assertEquals(List.of("a<b&c.D\"E->a<b&c.F"), svg.usages());
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"#2e3a8c", "#ff7a59", "#f2f4fa", "Space Grotesk", "Outfit", "system-ui"})
    void coherence_css_holds_the_konnek_tokens(String token) throws IOException {
        write(reports, twoTypes(), out);

        assertTrue(Files.readString(out.resolve("coherence.css")).contains(token), token);
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {
        "th button {\n  padding: 0;\n  border: 0;\n  background: none;\n  color: inherit;\n  font: inherit;\n"
                + "  cursor: pointer;\n}",
        "th[aria-sort=\"ascending\"] button::after {\n  content: \" \\25B2\";\n}",
        "th[aria-sort=\"descending\"] button::after {\n  content: \" \\25BC\";\n}"})
    void a_sort_button_looks_like_its_header_and_shows_the_order(String rule) throws IOException {
        write(reports, twoTypes(), out);

        assertTrue(Files.readString(out.resolve("coherence.css")).contains(rule), rule);
    }

    @Test
    void the_class_map_viewer_is_three_quarters_of_the_screen_high() throws IOException {
        write(reports, twoTypes(), out);

        assertTrue(Files.readString(out.resolve("coherence.css"))
                .contains(".class-map-viewport {\n  height: 75vh;\n"));
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"url(", "@import", "http"})
    void coherence_css_loads_nothing(String loading) throws IOException {
        write(reports, twoTypes(), out);

        assertFalse(Files.readString(out.resolve("coherence.css")).contains(loading), loading);
    }

    private static final Maxima CLASS_MAXIMA = Maxima.of(Profiles.withMaxima(Profiles.minimal(),
            Map.of("fan_out_p90", "5", "fan_in_p90", "40", "reach_p90_normalized", "0.50",
                    "suppressions_per_kloc", "5.00")), Map.of());

    private static final ClassMeasures ROUTER = new ClassMeasures("orders.Router", "orders", 100, 10, 0, 0.25, 0.0,
            false, false);

    private static Measurement measurementOfClasses(ClassMeasures... classes) {
        return new Measurement(new Provenance("shop-backend", InMemorySourceTree.SHA, "coherence.json",
                Profiles.HASH, List.of()), List.of(), List.of(classes), new DataQuality(10, List.of(), 0.0, 0.0),
                TypeMap.EMPTY);
    }

    private void writeWithClassMaxima(Measurement measurement) {
        ReportsFactory.reports(CLOCK, "0.1.0", CLASS_MAXIMA).write(measurement,
                Score.of(measurement, CLASS_MAXIMA, ScoreMode.WORST), out);
    }

    private static final ClassMeasures JSON = new ClassMeasures("orders.Json", "orders", 100, 2, 64, 0.0, 0.0,
            false, false);

    private List<String> classListsSection() throws IOException {
        final List<String> page = Files.readAllLines(out.resolve("index.html"));
        return page.subList(page.indexOf("<h2>Uses the most classes</h2>"), page.indexOf("<section id=\"class-map\">"));
    }

    private List<String> namesUnder(String heading) throws IOException {
        final List<String> section = classListsSection();
        final List<String> fromHeading = section.subList(section.indexOf("<h2>" + heading + "</h2>"),
                section.size());
        return fromHeading.subList(0, fromHeading.indexOf("</table>")).stream()
                .filter(line -> line.matches("<tr><td data-sort=\"\\d+\">.*"))
                .map(line -> line.replace("<wbr>", "").replaceAll("<[^>]*>", "|").split("\\|+")[2]).toList();
    }

    @Test
    void index_html_lists_the_classes_that_use_and_are_used_the_most_with_their_count_over_the_maximum()
            throws IOException {
        writeWithClassMaxima(measurementOfClasses(ROUTER, JSON));

        assertEquals(GoldenFile.read("index-class-lists.html").lines().toList(), classListsSection());
    }

    @Test
    void report_json_holds_most_using_and_most_used_with_count_maximum_and_score_and_no_worst_classes()
            throws IOException {
        writeWithClassMaxima(measurementOfClasses(ROUTER, JSON));

        final String json = Files.readString(out.resolve("report.json"));
        assertTrue(json.contains("""
                  "most_used": [
                    {
                      "component": "orders",
                      "count": 64,
                      "crosses_ways": false,
                      "maximum": 40.0,
                      "mixes_ways": false,
                      "name": "orders.Json",
                      "score": 1.6
                    }
                  ],
                  "most_using": [
                    {
                      "component": "orders",
                      "count": 10,
                      "crosses_ways": false,
                      "maximum": 5.0,
                      "mixes_ways": false,
                      "name": "orders.Router",
                      "score": 2.0
                    },
                    {
                      "component": "orders",
                      "count": 2,
                      "crosses_ways": false,
                      "maximum": 5.0,
                      "mixes_ways": false,
                      "name": "orders.Json",
                      "score": 1.6
                    }
                  ],
                """), json);
        assertFalse(json.contains("worst_classes"), json);
    }

    @ParameterizedTest(name = "fan-out {0} over a maximum of 17 reads {1} and is {2}")
    @CsvSource(delimiter = '|', value = {"31|31 &gt; 17|over", "17|17 &lt;= 17|near", "15|15 &lt;= 17|near"})
    void the_value_cell_says_greater_than_only_when_the_value_exceeds_the_maximum(int fanOut, String reads,
                                                                                   String standing)
            throws IOException {
        final Maxima seventeen = Maxima.of(Profiles.withMaxima(Profiles.minimal(), Map.of("fan_out_p90", "17")),
                Map.of());
        final Measurement measurement = measurementOfClasses(new ClassMeasures("orders.Router", "orders", 100,
                fanOut, 0, 0.0, 0.0, false, false));

        ReportsFactory.reports(CLOCK, "0.1.0", seventeen).write(measurement,
                Score.of(measurement, seventeen, ScoreMode.WORST), out);

        final String section = String.join("\n", classListsSection());
        assertTrue(section.contains(cell(standing, reads)), section);
    }

    private static ClassMeasures used(String name, int fanOut, int fanIn) {
        return new ClassMeasures("orders." + name, "orders", 100, fanOut, fanIn, 0.0, 0.0, false, false);
    }

    private List<String> namesInJson(String list) throws IOException {
        return new ObjectMapper().readTree(Files.readString(out.resolve("report.json"))).get(list)
                .findValuesAsText("name");
    }

    @Test
    void twelve_classes_of_distinct_fan_out_and_fan_in_give_ten_rows_in_each_list_highest_count_first()
            throws IOException {
        final Measurement twelve = measurementOfClasses(Stream.of(7, 2, 11, 4, 9, 1, 12, 5, 10, 3, 8, 6)
                .map(number -> used("C%02d".formatted(number), number, 13 - number)).toArray(ClassMeasures[]::new));

        write(reports, twelve, out);

        final List<String> using = IntStream.rangeClosed(3, 12).boxed().sorted(Comparator.reverseOrder())
                .map(number -> "orders.C%02d".formatted(number)).toList();
        final List<String> used = IntStream.rangeClosed(1, 10).mapToObj(number -> "orders.C%02d".formatted(number))
                .toList();
        assertEquals(using, namesUnder("Uses the most classes"));
        assertEquals(used, namesUnder("Used by the most classes"));
        assertEquals(using, namesInJson("most_using"));
        assertEquals(used, namesInJson("most_used"));
    }

    @Test
    void two_classes_tied_at_the_tenth_place_of_fan_in_list_the_one_first_by_name() throws IOException {
        final Measurement eleven = measurementOfClasses(used("Beta", 0, 5), used("High9", 0, 12),
                used("High1", 0, 20), used("Low", 0, 4), used("High8", 0, 13), used("Alpha", 0, 5),
                used("High2", 0, 19), used("High7", 0, 14), used("High3", 0, 18), used("High6", 0, 15),
                used("High4", 0, 17), used("High5", 0, 16));

        write(reports, eleven, out);

        final List<String> expected = List.of("orders.High1", "orders.High2", "orders.High3", "orders.High4",
                "orders.High5", "orders.High6", "orders.High7", "orders.High8", "orders.High9", "orders.Alpha");
        assertEquals(expected, namesUnder("Used by the most classes"));
        assertEquals(expected, namesInJson("most_used"));
    }

    @Test
    void with_no_maximum_set_both_lists_show_bare_counts_and_the_class_score_n_a_and_report_json_holds_null()
            throws IOException {
        write(reports, measurementOfClasses(ROUTER, JSON), out);

        final List<String> section = classListsSection();
        assertTrue(section.contains(tr(num("1"), text("orders.<wbr>Router"), text("orders"), num("10"), num("10"),
                num("n/a"), text("no"), text("no"))), section.toString());
        assertTrue(section.contains(tr(num("1"), text("orders.<wbr>Json"), text("orders"), num("64"), num("64"),
                num("n/a"), text("no"), text("no"))), section.toString());
        final JsonNode entry = new ObjectMapper().readTree(Files.readString(out.resolve("report.json")))
                .get("most_used").get(0);
        assertEquals(List.of(64, true, true), List.of(entry.get("count").asInt(), entry.get("maximum").isNull(),
                entry.get("score").isNull()));
    }

    @Test
    void three_classes_that_use_no_project_class_give_the_no_use_text_under_both_headings_and_empty_lists()
            throws IOException {
        write(reports, measurementOfClasses(used("A", 0, 0), used("B", 0, 0), used("C", 0, 0)), out);

        assertEquals(List.of("<h2>Uses the most classes</h2>", "<p>No class uses another project class</p>",
                "<h2>Used by the most classes</h2>", "<p>No class uses another project class</p>"),
                classListsSection());
        assertEquals(List.of(List.of(), List.of()), List.of(namesInJson("most_using"), namesInJson("most_used")));
    }

    @Test
    void a_class_that_mixes_and_crosses_ways_is_flagged_yes_in_index_html_and_true_in_report_json()
            throws IOException {
        writeWithClassMaxima(measurementOfClasses(new ClassMeasures("orders.Store", "orders", 100, 10, 0, 0.25, 0.0,
                true, true)));

        assertTrue(classListsSection().contains(open("tr", "over") + String.join("", num("1"),
                text("orders.<wbr>Store"), text("orders"), num("10"), cell("over", "10 &gt; 5"), cell("over", "2.00"),
                text("yes"), text("yes")) + "</tr>"), classListsSection().toString());
        final JsonNode entry = new ObjectMapper().readTree(Files.readString(out.resolve("report.json")))
                .get("most_using").get(0);
        assertEquals(List.of(true, true), List.of(entry.get("mixes_ways").asBoolean(),
                entry.get("crosses_ways").asBoolean()));
    }

    private static String head(String... labels) {
        return Arrays.stream(labels).map("<th><button type=\"button\">%s</button></th>"::formatted)
                .collect(Collectors.joining("", "<tr>", "</tr>"));
    }

    private static String tr(String... cells) {
        return "<tr>" + String.join("", cells) + "</tr>";
    }

    private static String text(String cell) {
        return "<td>" + cell + "</td>";
    }

    private static String keyed(String key, String cell) {
        return "<td data-sort=\"%s\">%s</td>".formatted(key, cell);
    }

    /** A cell holding a number as written, or n/a, which sorts last. */
    private static String num(String cell) {
        return keyed("n/a".equals(cell) ? "" : cell, cell);
    }

    /** The row of the component table: the name and module, then the figures of the other nine columns. */
    private static String componentRow(String name, String... figures) {
        return tr(text(name), text("."), Arrays.stream(figures).map(ReportsTest::num).collect(Collectors.joining()));
    }

    private static long occurrences(String page, String needle) {
        return page.split(java.util.regex.Pattern.quote(needle), -1).length - 1L;
    }

    @Test
    void every_header_of_every_table_of_index_html_is_a_sort_button_and_the_page_carries_the_sort_script_once()
            throws IOException {
        writeWithClassMaxima(measurementOfClasses(ROUTER));

        final String page = Files.readString(out.resolve("index.html"));
        assertEquals(5, occurrences(page, "<table>"));
        assertEquals(occurrences(page, "<th>") + occurrences(page, "<th "),
                occurrences(page, "<th><button type=\"button\">"));
        assertEquals(1, occurrences(page, "<script id=\"sort-tables\">"));
    }

    private static String sortScriptOf(String page) {
        final int start = page.indexOf("<script id=\"sort-tables\">");
        return page.substring(start, page.indexOf("</script>", start));
    }

    @Test
    void the_script_reads_the_sort_keys_and_sets_aria_sort_on_the_header_it_sorts_and_the_page_has_none_itself()
            throws IOException {
        writeWithClassMaxima(measurementOfClasses(ROUTER));

        final String page = Files.readString(out.resolve("index.html"));
        final String script = sortScriptOf(page);
        Stream.of("getAttribute('data-sort')", "setAttribute('aria-sort', direction", "'ascending'", "'descending'")
                .forEach(wired -> assertTrue(script.contains(wired), wired));
        assertFalse(page.replace(script, "").contains("aria-sort"));
    }

    @Test
    void a_cell_carries_the_first_number_of_its_text_as_its_sort_key_and_n_a_carries_the_marker_that_sorts_last()
            throws IOException {
        writeWithClassMaxima(new Measurement(new Provenance("shop-backend", InMemorySourceTree.SHA, "coherence.json",
                Profiles.HASH, List.of()), List.of(reaching("empty", null, null, null, null)), List.of(ROUTER),
                new DataQuality(10, List.of(), 0.0, 0.0), TypeMap.EMPTY));

        final List<String> page = Files.readAllLines(out.resolve("index.html"));
        assertTrue(page.contains(open("tr", "over") + String.join("", num("1"), text("orders.<wbr>Router"),
                text("orders"), num("10"), cell("over", "10 &gt; 5"), cell("over", "2.00"), text("no"), text("no"))
                + "</tr>"), page.toString());
        assertTrue(page.contains(componentRow("empty", "10", "100", "0", "n/a", "0.00", "n/a", "n/a", "n/a",
                "0.00")), page.toString());
    }

    private static final String BILLING = "com.acme.shop.modules.billing";

    private static Migration migration(int patience, String component, String concern, String family,
                                       MigrationState state, Integer since, Double... shares) {
        return new Migration(patience, component, concern, family, state, since,
                since == null ? null : InMemoryGitRepository.commit(since), List.of(shares));
    }

    /** What a history of the shop holds that the writer shows; the writer prints what it is given: hand-built. */
    private static final HistoryResult STALLED_SHOP = HistoryFixtures.history(List.of(
            HistoryFixtures.ok(2100, true, 1.62, 0.71, MeasuredComponents.component(HistoryFixtures.ORDERS, 1000, 4.0,
                    MeasuredComponents.mix("db", "database", 0.8113))),
            HistoryFixtures.ok(2625, true, 1.5, 0.7, MeasuredComponents.component(HistoryFixtures.ORDERS, 1000, 4.0)),
            HistoryFixtures.empty(3150),
            HistoryFixtures.failed(3675, "git failed: git ls-tree: fatal: bad object"),
            HistoryFixtures.ok(4200, false, 1.25, 0.5,
                    MeasuredComponents.component(HistoryFixtures.ORDERS, 1000, 4.0))),
            List.of(migration(2, HistoryFixtures.ORDERS, "database", "jdbc", MigrationState.STALLED, 2100, 30.0, 30.0),
                    migration(3, HistoryFixtures.ORDERS, "database", "jdbc", MigrationState.STALLED, 2100, 30.0, 30.0),
                    migration(5, HistoryFixtures.ORDERS, "database", "jdbc", MigrationState.STALLED, 2100, 30.0, 30.0),
                    migration(2, BILLING, "json", "jsonp", MigrationState.OPEN, null, 35.0, 45.0),
                    migration(3, BILLING, "json", "jsonp", MigrationState.OPEN, null, 35.0, 45.0),
                    migration(5, BILLING, "json", "jsonp", MigrationState.OPEN, null, 35.0, 45.0)),
            List.of(new Birth(HistoryFixtures.ORDERS, "database", "jpa", 2100, InMemoryGitRepository.commit(2100))),
            List.of(new SpreadWindow(3301, 3400, null, 1, 3, 4210, false, 0),
                    new SpreadWindow(3401, 3500, null, null, null, 0, false, 0),
                    new SpreadWindow(3901, 3964, null, 3, 7, 6880, true, 1)));

    private static final HistoryResult WEEKLY = HistoryFixtures.history(new Sampling.ByPeriod(Period.WEEK),
            List.of(HistoryFixtures.labelled(HistoryFixtures.failed(3, "git failed: git ls-tree: fatal: bad object"),
                            "2026-W10"),
                    HistoryFixtures.labelled(HistoryFixtures.ok(7, true, 1.62, 0.71, MeasuredComponents.component(
                            HistoryFixtures.ORDERS, 1000, 4.0)), "2026-W12")),
            List.of(), List.of(),
            List.of(new SpreadWindow(1, 3, "2026-W10", 1, 3, 4210, false, 0),
                    new SpreadWindow(4, 7, "2026-W12", 3, 7, 6880, true, 1)));

    private static List<String> periodsOf(JsonNode array) {
        return StreamSupport.stream(array.spliterator(), false).map(entry -> entry.path("period").asText()).toList();
    }

    @Test
    void a_history_by_week_writes_its_period_at_the_top_and_on_each_sample_and_window() throws IOException {
        reports.write(WEEKLY, out);

        final JsonNode json = new ObjectMapper().readTree(out.resolve("history.json").toFile());
        assertEquals("week", json.path("period").asText());
        assertEquals(List.of("2026-W10", "2026-W12"), periodsOf(json.path("samples")));
        assertEquals(List.of("2026-W10", "2026-W12"), periodsOf(json.path("change_spread")));
        assertFalse(json.has("every"));
        assertFalse(json.has("window"));
    }

    @Test
    void a_history_by_changes_writes_every_and_window_at_the_top_and_no_period_anywhere() throws IOException {
        reports.write(STALLED_SHOP, out);

        final String text = Files.readString(out.resolve("history.json"));
        final JsonNode json = new ObjectMapper().readTree(text);
        assertEquals(100, json.path("every").asInt());
        assertEquals(100, json.path("window").asInt());
        assertFalse(text.contains("\"period\""), text);
    }

    @Test
    void the_stalled_switch_is_listed_in_the_golden_history_html_with_its_change_its_share_and_its_patiences()
            throws IOException {
        reports.write(STALLED_SHOP, out);

        assertEquals(GoldenFile.read("history.html"), Files.readString(out.resolve("history.html")));
    }

    @Test
    void by_week_history_html_reads_the_period_where_it_read_the_change_and_sorts_a_period_by_its_last_change()
            throws IOException {
        reports.write(WEEKLY, out);

        final String page = Files.readString(out.resolve("history.html"));
        assertTrue(page.contains(head("Score", "2026-W10", "2026-W12")), page);
        assertTrue(page.contains(head("Period", "Median", "p90", "Churn", "Outliers")), page);
        assertTrue(page.contains(tr(keyed("3", "2026-W10"), num("1"), num("3"), keyed("4210", "4,210"), num("0"))),
                page);
        assertTrue(page.contains(tr(keyed("7", "2026-W12"), num("3"), num("7"), keyed("6880", "6,880"),
                keyed("1", "1 (partial)"))), page);
        assertTrue(page.contains("<li>2026-W10 (change 3): failed: git failed: git ls-tree: fatal: bad object</li>"),
                page);
    }

    static Stream<Arguments> the_header_list_says_how_the_history_was_sampled() {
        return Stream.of(
                arguments(new Sampling.ByPeriod(Period.DAY), "<li>sampled: the last change of every day</li>"),
                arguments(new Sampling.ByPeriod(Period.WEEK), "<li>sampled: the last change of every week</li>"),
                arguments(new Sampling.ByPeriod(Period.MONTH), "<li>sampled: the last change of every month</li>"),
                arguments(new Sampling.EveryChanges(50, 10), "<li>sampled: every 50 changes</li>"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource
    void the_header_list_says_how_the_history_was_sampled(Sampling sampling, String line) throws IOException {
        reports.write(HistoryFixtures.history(sampling, List.of(), List.of(), List.of(), List.of()), out);

        assertTrue(Files.readString(out.resolve("history.html")).contains(
                "<li>profile hash: %s</li>\n%s\n</ul>".formatted(Profiles.HASH, line)));
    }

    @Test
    void a_history_without_a_recorded_sampling_has_no_sampled_line() throws IOException {
        reports.write(HistoryFixtures.history(null, List.of(), List.of(), List.of(), List.of()), out);

        assertFalse(Files.readString(out.resolve("history.html")).contains("sampled:"));
    }

    @Test
    void by_week_a_stalled_switch_still_reads_stalled_since_the_change_number() throws IOException {
        reports.write(HistoryFixtures.history(new Sampling.ByPeriod(Period.WEEK), WEEKLY.samples(),
                STALLED_SHOP.migrations(), List.of(), List.of()), out);

        assertTrue(Files.readString(out.resolve("history.html")).contains("stalled since change #2100"));
    }

    @Test
    void every_header_of_history_html_is_a_sort_button_and_a_cell_sorts_by_its_first_number_with_commas_left_out()
            throws IOException {
        reports.write(STALLED_SHOP, out);

        final String page = Files.readString(out.resolve("history.html"));
        assertEquals(occurrences(page, "<th>") + occurrences(page, "<th "),
                occurrences(page, "<th><button type=\"button\">"));
        assertEquals(2, occurrences(page, "<table>"));
        assertEquals(1, occurrences(page, "<script id=\"sort-tables\">"));
        assertTrue(page.contains(tr(keyed("3301", "3301-3400"), num("1"), num("3"), keyed("4210", "4,210"),
                num("0"))), page);
        assertTrue(page.contains(tr(keyed("3401", "3401-3500"), num("n/a"), num("n/a"), num("0"), num("0"))), page);
        assertTrue(page.contains(tr(keyed("3901", "3901-3964"), num("3"), num("7"), keyed("6880", "6,880"),
                keyed("1", "1 (partial)"))), page);
    }

    private static final String CREDIT = "<p class=\"credit\">made by <a href=\"https://konnek.de\">konnek.de</a>"
            + " with love, published on <a href=\"https://konnek.tech\">konnek.tech</a></p>";

    private static Arguments pageWrittenBy(String page, BiConsumer<Reports, Path> writer) {
        return arguments(page, writer);
    }

    static Stream<Arguments> every_page_credits_konnek_in_its_header_and_its_footer() {
        return Stream.of(
                pageWrittenBy("index.html", (reports, to) -> write(reports, twoTypes(), to)),
                pageWrittenBy("history.html", (reports, to) -> reports.write(STALLED_SHOP, to)),
                pageWrittenBy("validation.html", (reports, to) -> reports.write(
                        new ValidationResult(InMemorySourceTree.REPOSITORY, Profiles.HASH, List.of()), to)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource
    void every_page_credits_konnek_in_its_header_and_its_footer(String page, BiConsumer<Reports, Path> writer)
            throws IOException {
        writer.accept(reports, out);

        final String html = Files.readString(out.resolve(page));
        assertTrue(html.contains("<body>\n<header>\n%s\n</header>\n<h1>".formatted(CREDIT)), html);
        assertTrue(html.contains("\n<footer>\n%s\n</footer>\n<script id=\"sort-tables\">".formatted(CREDIT)), html);
    }

    @Test
    void a_history_is_written_as_the_golden_history_json_with_samples_migrations_and_births() throws IOException {
        final List<Path> written = reports.write(STALLED_SHOP, out);

        assertEquals(List.of(out.resolve("history.json"), out.resolve("history.html"), out.resolve("coherence.css")),
                written);
        assertEquals(GoldenFile.read("history.json"), Files.readString(out.resolve("history.json")));
    }

    @Test
    void a_history_without_a_recorded_sampling_writes_neither_period_nor_every_nor_window() throws IOException {
        reports.write(HistoryFixtures.history(null, List.of(), List.of(), List.of(), List.of()), out);

        final JsonNode json = new ObjectMapper().readTree(out.resolve("history.json").toFile());
        assertEquals(List.of(false, false, false), Stream.of("period", "every", "window").map(json::has).toList());
    }

    @Test
    void a_history_that_was_written_is_read_back_as_the_history_it_was() {
        reports.write(STALLED_SHOP, out);

        assertEquals(STALLED_SHOP, reports.readHistory(out.resolve("history.json")));
    }

    @Test
    void a_history_by_week_that_was_written_is_read_back_as_the_history_it_was() {
        reports.write(WEEKLY, out);

        assertEquals(WEEKLY, reports.readHistory(out.resolve("history.json")));
    }

    private ObjectNode writtenHistory(HistoryResult history) throws IOException {
        reports.write(history, out);
        return (ObjectNode) new ObjectMapper().readTree(out.resolve("history.json").toFile());
    }

    private HistoryResult readAfter(ObjectNode json) throws IOException {
        Files.writeString(out.resolve("history.json"), json.toString());
        return reports.readHistory(out.resolve("history.json"));
    }

    private ReportException refusedAfter(ObjectNode json) throws IOException {
        Files.writeString(out.resolve("history.json"), json.toString());
        return assertThrows(ReportException.class, () -> reports.readHistory(out.resolve("history.json")));
    }

    @Test
    void a_file_with_neither_period_nor_every_and_window_or_with_a_null_period_reads_with_no_sampling()
            throws IOException {
        final HistoryResult unsampled = HistoryFixtures.history(null, WEEKLY.samples().stream()
                .map(sample -> HistoryFixtures.labelled(sample, null)).toList(), List.of(), List.of(), List.of());
        reports.write(unsampled, out);

        assertEquals(unsampled, reports.readHistory(out.resolve("history.json")));
        assertEquals(unsampled, readAfter(writtenHistory(unsampled).putNull("period")));
    }

    @Test
    void a_file_that_names_an_unknown_period_is_refused() throws IOException {
        final ReportException refusal = refusedAfter(writtenHistory(WEEKLY).put("period", "weekly"));

        assertEquals(out.resolve("history.json") + " names an unknown period: weekly", refusal.getMessage());
        assertEquals("run history again with the same tool version", refusal.next());
    }

    private static Arguments spoilt(String label, Consumer<ObjectNode> spoil) {
        return arguments(label, spoil);
    }

    static Stream<Arguments> a_file_with_an_every_or_a_window_that_cannot_be_trusted_is_refused() {
        return Stream.of(
                spoilt("every without window", json -> json.remove("window")),
                spoilt("window without every", json -> json.remove("every")),
                spoilt("every of 0", json -> json.put("every", 0)),
                spoilt("window of 0", json -> json.put("window", 0)),
                spoilt("every of 1.5", json -> json.put("every", 1.5)),
                spoilt("every as text", json -> json.put("every", "100")),
                spoilt("every as true", json -> json.put("every", true)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource
    void a_file_with_an_every_or_a_window_that_cannot_be_trusted_is_refused(String label, Consumer<ObjectNode> spoil)
            throws IOException {
        final ObjectNode json = writtenHistory(STALLED_SHOP);
        spoil.accept(json);

        final ReportException refusal = refusedAfter(json);

        assertEquals(out.resolve("history.json") + " has an invalid every or window", refusal.getMessage());
        assertEquals("run history again with the same tool version", refusal.next());
    }

    @Test
    void a_file_that_names_both_a_period_and_every_is_refused() throws IOException {
        final ReportException refusal = refusedAfter(writtenHistory(STALLED_SHOP).put("period", "week"));

        assertEquals(out.resolve("history.json") + " names both a period and every/window", refusal.getMessage());
        assertEquals("run history again with the same tool version", refusal.next());
    }

    @Test
    void two_writes_of_one_history_are_byte_identical(@TempDir Path other) throws IOException {
        reports.write(STALLED_SHOP, out);
        reports.write(STALLED_SHOP, other);

        assertArrayEquals(Files.readAllBytes(out.resolve("history.json")),
                Files.readAllBytes(other.resolve("history.json")));
        assertArrayEquals(Files.readAllBytes(out.resolve("history.html")),
                Files.readAllBytes(other.resolve("history.html")));
    }

    @Test
    void a_second_history_write_replaces_both_files_and_leaves_other_files_alone() throws IOException {
        Files.writeString(out.resolve("notes.txt"), "mine");
        Files.writeString(out.resolve("history.json"), "old");
        Files.writeString(out.resolve("history.html"), "old");

        reports.write(STALLED_SHOP, out);

        assertEquals(GoldenFile.read("history.json"), Files.readString(out.resolve("history.json")));
        assertEquals(GoldenFile.read("history.html"), Files.readString(out.resolve("history.html")));
        assertEquals("mine", Files.readString(out.resolve("notes.txt")));
    }

    @Test
    void windows_of_median_1_1_2_2_3_3_are_six_rows_in_order_and_the_first_wider_one_is_201_to_300()
            throws IOException {
        final List<Integer> medians = List.of(1, 1, 2, 2, 3, 3);
        final List<SpreadWindow> spread = IntStream.range(0, medians.size()).mapToObj(index -> new SpreadWindow(
                index * 100 + 1, index * 100 + 100, null, medians.get(index), medians.get(index), 10, false, 0))
                .toList();

        reports.write(HistoryFixtures.history(List.of(), List.of(), List.of(), spread), out);

        final Matcher rows = Pattern.compile(
                "<tr><td data-sort=\"\\d+\">(\\d+-\\d+)</td><td data-sort=\"\\d+\">(\\d+)</td>")
                .matcher(Files.readString(out.resolve("history.html")));
        final Map<String, Integer> medianOfRows = new LinkedHashMap<>();
        while (rows.find()) {
            medianOfRows.put(rows.group(1), Integer.valueOf(rows.group(2)));
        }
        assertEquals(List.of("1-100", "101-200", "201-300", "301-400", "401-500", "501-600"),
                List.copyOf(medianOfRows.keySet()));
        assertEquals(List.of(1, 1, 2, 2, 3, 3), List.copyOf(medianOfRows.values()));
        assertEquals("201-300", medianOfRows.entrySet().stream().filter(row -> row.getValue() > 1)
                .map(Map.Entry::getKey).findFirst().orElseThrow());
    }

    @Test
    void a_stable_plurality_is_not_listed_among_the_migrations_of_the_page() throws IOException {
        reports.write(HistoryFixtures.history(List.of(), List.of(migration(3, HistoryFixtures.ORDERS, "database",
                "jdbc", MigrationState.STABLE_PLURALITY, null, 40.0, 40.0, 40.0)), List.of()), out);

        assertTrue(Files.readString(out.resolve("history.html")).contains(
                "<h2>Migrations (patience 3)</h2>\n<ul>\n</ul>\n"));
    }

    @Test
    void a_history_that_cannot_be_written_throws_and_leaves_no_file(@TempDir Path other) throws IOException {
        final Path file = Files.writeString(other.resolve("a-file"), "not a folder");

        assertThrows(UncheckedIOException.class, () -> reports.write(STALLED_SHOP, file.resolve("reports")));

        try (Stream<Path> left = Files.list(other)) {
            assertEquals(List.of(file), left.toList());
        }
    }

    @Test
    void a_two_type_measurement_is_written_as_the_golden_report_json() throws IOException {
        write(reports, twoTypes(), out);

        assertEquals(GoldenFile.read("report.json"), Files.readString(out.resolve("report.json")));
    }

    @Test
    void the_project_score_and_the_score_of_each_component_are_written_to_report_json() throws IOException {
        reports.write(CHECK_FAILS, Score.of(CHECK_FAILS, ENTROPY_HALF_SUPPRESSIONS_FIVE, ScoreMode.WORST), out);

        assertEquals(GoldenFile.read("report-score.json"), Files.readString(out.resolve("report.json")));
    }

    private static String scoredRow(String name, String lines, String entropy, String suppressions, String score,
                                    String standing) {
        return open("tr", standing) + String.join("", text(name), text("."), num("10"), num(lines), num("1"),
                num(entropy), num(suppressions), num("0"), num("0.00"), num("n/a"), cell(standing, score)) + "</tr>";
    }

    @Test
    void index_html_shows_the_score_in_its_header_and_a_score_for_every_component() throws IOException {
        reports.write(CHECK_FAILS, Score.of(CHECK_FAILS, ENTROPY_HALF_SUPPRESSIONS_FIVE, ScoreMode.WORST), out);

        final List<String> page = Files.readAllLines(out.resolve("index.html"));
        assertTrue(page.contains("<p class=\"over\">Score 1.62 (worst: orders, normalized entropy)   mean 0.71   "
                + "mode: worst" + notice("over") + "</p>"), page.toString());
        assertTrue(page.stream().anyMatch(line -> line.endsWith(head("Cross", "Score").substring("<tr>".length()))),
                page.toString());
        assertEquals(List.of(scoredRow("orders", "1000", "0.81", "4.00", "1.62", "over"),
                scoredRow("billing", "1000", "0.25", "7.50", "1.50", "over"),
                scoredRow("catalog", "5000", "0.19", "0.00", "0.37", "")),
                page.subList(page.indexOf("<table>") + 2, page.indexOf("<table>") + 5));
    }

    @Test
    void in_mean_mode_the_header_leads_with_the_mean_and_ends_with_the_mode() throws IOException {
        reports.write(CHECK_FAILS, Score.of(CHECK_FAILS, ENTROPY_HALF_SUPPRESSIONS_FIVE, ScoreMode.MEAN), out);

        assertTrue(Files.readAllLines(out.resolve("index.html")).contains(
                "<p>Score 0.71 (mean)   worst 1.62 (orders, normalized entropy)   mode: mean</p>"));
    }

    @Test
    void the_suppressions_of_a_component_are_written_to_report_json_per_1000_lines_and_by_kind()
            throws IOException {
        final Measurement suppressed = MeasureFactory.coherence().measure(
                SourceFixtures.ordersFile(SourceFixtures.SUPPRESSED, 1000),
                Profiles.suppressing("SuppressWarnings", SuppressionWords.NO_PMD, SuppressionWords.CHECKSTYLE_OFF));

        write(reports, suppressed, out);

        assertEquals(GoldenFile.read("report-suppressions.json"), Files.readString(out.resolve("report.json")));
    }

    @Test
    void a_mixed_layer_is_written_to_report_json_with_its_shares_and_figures() throws IOException {
        final Measurement mixed = MeasureFactory.coherence().measure(new OrdersTree()
                .types(8, "db", "Jpa", "jakarta.persistence.Entity").types(2, "db", "Jdbc", "java.sql.Connection")
                .tree(), Profiles.database());

        write(reports, mixed, out);

        assertEquals(GoldenFile.read("report-mix.json"), Files.readString(out.resolve("report.json")));
    }

    @Test
    void every_object_lists_its_keys_in_sorted_order_and_no_number_has_more_than_4_decimals() throws IOException {
        final Measurement mixed = MeasureFactory.coherence().measure(new OrdersTree()
                .types(8, "db", "Jpa", "jakarta.persistence.Entity").types(2, "db", "Jdbc", "java.sql.Connection")
                .source("db", "Broken", "public class Broken { void f( { }").tree(), Profiles.database());

        write(reports, mixed, out);

        final JsonNode report = new ObjectMapper().enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS)
                .readTree(Files.readString(out.resolve("report.json")));
        final List<String> problems = new ArrayList<>();
        check(report, "$", problems);
        assertEquals(List.of(), problems);
        assertEquals(0.0909, report.get("skipped_ratio").asDouble(), 0.0);
    }

    private static void check(JsonNode node, String where, List<String> problems) {
        if (node.isObject()) {
            final List<String> keys = new ArrayList<>();
            node.fieldNames().forEachRemaining(keys::add);
            if (!keys.equals(keys.stream().sorted().toList())) {
                problems.add(where + " keys " + keys);
            }
            node.fields().forEachRemaining(field -> check(field.getValue(), where + "." + field.getKey(), problems));
        } else if (node.isArray()) {
            for (int index = 0; index < node.size(); index++) {
                check(node.get(index), where + "[" + index + "]", problems);
            }
        } else if (node.isNumber() && node.decimalValue().stripTrailingZeros().scale() > 4) {
            problems.add(where + " number " + node);
        }
    }

    @Test
    void a_measure_with_no_data_is_null_in_report_json_and_n_a_in_index_html() throws IOException {
        final Measurement unclassified = MeasureFactory.coherence().measure(
                new OrdersTree().types(3, "db", "Plain").tree(), Profiles.database());

        write(reports, unclassified, out);

        assertTrue(Files.readString(out.resolve("report.json")).contains("\"entropy_bits\": null"));
        assertTrue(Files.readAllLines(out.resolve("index.html")).contains(componentRow(
                "com.<wbr>acme.<wbr>shop.<wbr>modules.<wbr>orders", "3",
                String.valueOf(unclassified.components().get(0).size().lines()),
                "0", "n/a", "0.00", "0", "0.00", "n/a", "n/a")));
    }

    @Test
    void the_maximum_cell_of_a_measure_reads_the_maximum_or_no_maximum() throws IOException {
        final Maxima entropyOnly = Maxima.of(Profiles.withMaxima(Profiles.minimal(),
                Map.of("normalized_entropy", "0.5", "fan_out_p90", "5", "reach_p90_normalized", "0.7",
                        "cross_family_reach", "0.2")), Map.of());

        write(ReportsFactory.reports(CLOCK, "0.1.0", entropyOnly), twoTypes(), out);

        final List<String> page = Files.readAllLines(out.resolve("index.html"));
        assertTrue(page.contains(tr(text("normalized entropy"), num("0.50"))), page.toString());
        assertTrue(page.contains(tr(text("suppressions per 1000 lines"), text("no maximum"))), page.toString());
        assertTrue(page.contains(tr(text("fan-out p90"), num("5"))), page.toString());
        assertTrue(page.contains(tr(text("reach p90 normalized"), num("0.70"))), page.toString());
        assertTrue(page.contains(tr(text("cross-family reach"), num("0.20"))), page.toString());
    }

    @Test
    void a_report_json_that_was_written_is_read_back_as_an_equal_measurement() {
        final Measurement written = new Measurement(new Provenance("shop-backend", InMemorySourceTree.SHA,
                "coherence.json", Profiles.HASH, List.of("**/generated/**", "module legacy")),
                List.of(new ComponentMeasures("orders", "api", "LEGACY", new Size(1000, 10),
                        List.of(new MixRow("db", "database", 8, Map.of("jpa", 0.75, "jdbc", 0.25), 0.8113, 1.7548,
                                        0.8113, 1.0, List.of("hibernate"), List.of("OrderRepository"),
                                        List.of("jdbc"), true),
                                new MixRow("http", "json", 3, Map.of(), null, null, null, 0.3333, List.of(),
                                        List.of(), List.of(), false)),
                                new Suppressions(7.5, Map.of("suppress_warnings", 3, "nopmd", 12)),
                                new Degree(7, 12, 5, List.of("orders.Util")), new Reach(41, 0.64), 0.05,
                                List.of(new CrossFamily("database", 0.25, 0.5), new CrossFamily("http", 0.6, null))),
                        new ComponentMeasures("audit", ".", null, new Size(0, 0), List.of(),
                                new Suppressions(null, Map.of()), new Degree(null, null, null, List.of()),
                                new Reach(null, null), null, List.of(new CrossFamily("database", null, null)))),
                List.of(), new DataQuality(1000, List.of(new SkippedFile("a/A.java", "empty file"),
                        new SkippedFile("b/B.java", "unparsable")), 0.031, 0.18), TypeMap.EMPTY);
        write(reports, written, out);

        assertEquals(written, reports.readReport(out.resolve("report.json")));
    }

    @Test
    void a_report_json_that_is_not_there_is_refused_naming_the_path_and_the_goal_to_add() {
        final Path missing = out.resolve("report.json");

        final ReportException refusal = assertThrows(ReportException.class, () -> reports.readReport(missing));

        assertEquals(missing + " not found", refusal.getMessage());
        assertEquals("add the report goal before check", refusal.next());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource
    void a_report_json_that_cannot_be_read_back_is_refused_naming_the_path(String state, String content,
            String cause, String next) throws IOException {
        final Path file = Files.writeString(out.resolve("report.json"), content);

        final ReportException refusal = assertThrows(ReportException.class, () -> reports.readReport(file));

        assertEquals(file + " " + cause, refusal.getMessage());
        assertEquals(next, refusal.next());
    }

    static Stream<Arguments> a_report_json_that_cannot_be_read_back_is_refused_naming_the_path() {
        return Stream.of(
                arguments("not valid JSON", "{\"schema_version\": 1,", "is not valid JSON",
                        "run the report goal again before check"),
                arguments("another schema_version", "{\"schema_version\": 2}", "has schema_version 2, expected 1",
                        "run the report goal of the same plugin version before check"));
    }

    @Test
    void index_html_opens_with_the_header_of_the_golden_file() throws IOException {
        final Measurement seen = new Measurement(new Provenance("shop-backend", InMemorySourceTree.SHA,
                "coherence.json", Profiles.HASH, List.of("**/generated/**", "module legacy")), List.of(), List.of(),
                new DataQuality(1000, List.of(new SkippedFile("a/A.java", "empty file"),
                        new SkippedFile("b/B.java", "empty file"), new SkippedFile("c/C.java", "empty file")),
                0.031, 0.0), TypeMap.EMPTY);

        write(reports, seen, out);

        assertTrue(Files.readString(out.resolve("index.html")).startsWith(GoldenFile.read("index-header.html")));
    }

    @Test
    void over_2_percent_skipped_files_the_header_says_not_reliable() throws IOException {
        final List<SkippedFile> skipped = List.of(new SkippedFile("a/A.java", "empty file"),
                new SkippedFile("b/B.java", "empty file"), new SkippedFile("c/C.java", "empty file"));

        write(reports, new Measurement(new Provenance("shop-backend", InMemorySourceTree.SHA, "coherence.json",
                Profiles.HASH, List.of()), List.of(), List.of(), new DataQuality(100, skipped, 0.0, 0.0),
                TypeMap.EMPTY), out);

        assertTrue(Files.readAllLines(out.resolve("index.html"))
                .contains("<li>skipped files: 3 (3.0%) not reliable</li>"));
    }

    @Test
    void a_second_run_replaces_both_files_and_leaves_an_unrelated_file_alone() throws IOException {
        write(reports, twoTypes(), out);
        Files.writeString(out.resolve("notes.txt"), "mine");

        write(reports, MeasureFactory.coherence().measure(new OrdersTree().types(3, "db", "Plain").tree(),
                Profiles.database()), out);

        assertEquals("mine", Files.readString(out.resolve("notes.txt")));
        assertTrue(Files.readString(out.resolve("report.json")).contains("\"types\": 3"));
        assertTrue(Files.readString(out.resolve("index.html")).contains("<td data-sort=\"3\">3</td>"));
    }

    @Test
    void a_stale_temporary_file_is_removed() throws IOException {
        Files.writeString(out.resolve("report.json.tmp"), "half a file");

        write(reports, twoTypes(), out);

        assertEquals(Set.of("report.json", "index.html", "graph.svg", "coherence.css"), fileNames());
    }

    @Test
    void when_writing_index_html_fails_the_earlier_files_stay_and_no_temporary_file_is_left() throws IOException {
        write(reports, twoTypes(), out);
        final String earlierJson = Files.readString(out.resolve("report.json"));
        final String earlierHtml = Files.readString(out.resolve("index.html"));
        Files.createDirectory(out.resolve("index.html.tmp"));

        assertThrows(UncheckedIOException.class, () -> write(reports, MeasureFactory.coherence().measure(
                new OrdersTree().types(3, "db", "Plain").tree(), Profiles.database()), out));

        assertEquals(earlierJson, Files.readString(out.resolve("report.json")));
        assertEquals(earlierHtml, Files.readString(out.resolve("index.html")));
        assertFalse(Files.exists(out.resolve("report.json.tmp")));
    }

    @Test
    void two_runs_with_one_clock_are_byte_identical_and_a_later_clock_changes_only_the_time() throws IOException {
        final Path first = Files.createDirectory(out.resolve("first"));
        final Path second = Files.createDirectory(out.resolve("second"));
        final Path later = Files.createDirectory(out.resolve("later"));
        final Clock nextDay = Clock.fixed(Instant.parse("2026-12-18T00:00:00Z"), ZoneOffset.UTC);

        write(reports, twoTypes(), first);
        write(reports, twoTypes(), second);
        write(ReportsFactory.reports(nextDay, "0.1.0", NO_MAXIMA), twoTypes(), later);

        for (String name : List.of("report.json", "index.html")) {
            assertEquals(Files.readString(first.resolve(name)), Files.readString(second.resolve(name)));
            assertEquals(Files.readString(first.resolve(name)),
                    Files.readString(later.resolve(name)).replace("2026-12-18T", "2026-12-17T"));
        }
    }

    private Set<String> fileNames() throws IOException {
        try (Stream<Path> folder = Files.list(out)) {
            return folder.map(file -> file.getFileName().toString()).collect(Collectors.toSet());
        }
    }

    @Test
    void the_paradigm_mix_section_defines_its_measure_in_one_line_and_says_which_way_is_worse() throws IOException {
        write(reports, twoTypes(), out);

        final List<String> page = Files.readAllLines(out.resolve("index.html"));
        assertEquals("<p>How evenly the ways of doing one job are spread over the types of a layer, as normalized"
                + " entropy from 0 to 1; higher means more mixed.</p>",
                page.get(page.indexOf("<h2>Paradigm mix</h2>") + 1));
    }

    @Test
    void places_are_ranked_by_normalized_entropy_with_ties_by_name_and_small_layers_left_out() throws IOException {
        write(reports, measurementOf(place("b", 5, 0.8), place("a", 6, 0.8), place("c", 5, 0.4), place("d", 4, 0.9)),
                out);

        assertEquals(List.of("a", "b", "c"), ranked(Files.readAllLines(out.resolve("index.html"))));
    }

    @Test
    void a_layer_with_a_single_present_way_is_not_ranked() throws IOException {
        write(reports, MeasureFactory.coherence().measure(new OrdersTree()
                .types(10, "db", "Jpa", "jakarta.persistence.Entity").tree(), Profiles.database()), out);

        assertEquals(List.of(), ranked(Files.readAllLines(out.resolve("index.html"))));
    }

    @Test
    void a_ranked_place_shows_component_layer_job_shares_and_entropy() throws IOException {
        write(reports, MeasureFactory.coherence().measure(new OrdersTree()
                .types(8, "db", "Jpa", "jakarta.persistence.Entity").types(2, "db", "Jdbc", "java.sql.Connection")
                .tree(), Profiles.database()), out);

        assertTrue(Files.readAllLines(out.resolve("index.html"))
                .contains("<li>com.acme.shop.modules.orders db database jpa 80% jdbc 20% 0.72</li>"));
    }

    @Test
    void an_intended_mix_is_not_ranked() throws IOException {
        final ComponentMeasures intended = place("a", 6, 0.8);
        final MixRow row = intended.paradigmMix().get(0);

        write(reports, measurementOf(new ComponentMeasures("a", ".", null, intended.size(),
                List.of(new MixRow(row.role(), row.concern(), row.types(), row.shares(), row.entropyBits(),
                        row.effectiveFamilies(), row.normalizedEntropy(), row.coverage(), List.of(), List.of(),
                        List.of(), true)), NONE, NO_USES, NO_REACH, null, List.of())), out);

        assertEquals(List.of(), ranked(Files.readAllLines(out.resolve("index.html"))));
    }

    private static ComponentMeasures suppressing(String component, int types, double perKloc, int suppressWarnings,
                                                 int nopmd, int checkstyleOff) {
        final Map<String, Integer> byKind = new LinkedHashMap<>();
        byKind.put("suppress_warnings", suppressWarnings);
        byKind.put("nopmd", nopmd);
        byKind.put("checkstyle_off", checkstyleOff);
        return new ComponentMeasures(component, ".", null, new Size(types * 10, types), List.of(),
                new Suppressions(perKloc, byKind), NO_USES, NO_REACH, null, List.of());
    }

    @Test
    void the_suppressions_section_lists_the_component_with_the_most_suppressions_per_1000_lines_first()
            throws IOException {
        write(reports, measurementOf(suppressing("orders", 6, 4.0, 2, 1, 1), suppressing("billing", 7, 7.5, 11, 3, 1)),
                out);

        assertEquals(GoldenFile.read("index-suppressions.html"), Files.readString(out.resolve("index.html")));
    }

    private static List<String> suppressionRanking(List<String> page) {
        return page.subList(page.indexOf("<h2>Suppressions</h2>"), page.size()).stream()
                .filter(line -> line.startsWith("<li>")).map(line -> line.split(" ")[0].substring("<li>".length()))
                .toList();
    }

    @Test
    void a_component_of_fewer_than_5_types_is_left_out_of_the_suppressions_ranking_and_stays_in_the_table()
            throws IOException {
        write(reports, measurementOf(suppressing("tiny", 4, 20.0, 8, 0, 0), suppressing("orders", 6, 4.0, 2, 1, 1)),
                out);

        final List<String> page = Files.readAllLines(out.resolve("index.html"));
        assertEquals(List.of("orders"), suppressionRanking(page));
        assertTrue(page.stream().anyMatch(line -> line.startsWith("<tr><td>tiny</td>")));
    }

    @Test
    void a_component_with_no_figure_per_1000_lines_is_null_in_report_json_and_n_a_in_index_html_after_the_ranked()
            throws IOException {
        final ComponentMeasures noLines = new ComponentMeasures("empty", ".", null, new Size(0, 5), List.of(),
                new Suppressions(null, Map.of()), NO_USES, NO_REACH, null, List.of());

        write(reports, measurementOf(noLines, suppressing("orders", 6, 4.0, 2, 1, 1)), out);

        assertTrue(Files.readString(out.resolve("report.json")).contains("\"per_kloc\": null"));
        final List<String> page = Files.readAllLines(out.resolve("index.html"));
        assertTrue(page.contains(componentRow("empty", "5", "0", "0", "n/a", "n/a", "0", "0.00", "n/a", "n/a")));
        assertEquals(List.of("orders", "empty"), suppressionRanking(page));
        assertTrue(page.contains("<li>empty n/a</li>"));
    }

    private static List<String> ranked(List<String> page) {
        return page.stream().filter(line -> line.startsWith("<li>") && line.contains(" db database "))
                .map(line -> line.substring("<li>".length(), line.indexOf(' '))).toList();
    }

    private static Measurement measurementOf(ComponentMeasures... components) {
        return new Measurement(new Provenance("shop-backend", InMemorySourceTree.SHA, "coherence.json",
                Profiles.HASH, List.of()), List.of(components), List.of(), new DataQuality(10, List.of(), 0.0, 0.0),
                TypeMap.EMPTY);
    }

    private static ComponentMeasures place(String component, int types, double normalizedEntropy) {
        return new ComponentMeasures(component, ".", null, new Size(types * 10, types),
                List.of(new MixRow("db", "database", types, Map.of("jpa", 0.8, "jdbc", 0.2), 0.72, 1.65,
                        normalizedEntropy, 1.0, List.of(), List.of(), List.of(), false)), NONE, NO_USES, NO_REACH,
                null, List.of());
    }

    @Test
    void the_group_of_a_component_is_written_to_report_json() throws IOException {
        final Measurement legacy = MeasureFactory.coherence().measure(new InMemorySourceTree()
                .with("pom.xml", "<project/>")
                .with("src/main/java/com/acme/shop/legacy/Old.java", "package com.acme.shop.legacy;\nclass Old {}\n"),
                Profiles.grouped(Map.of("com.acme.shop.legacy", "LEGACY")));

        write(reports, legacy, out);

        assertTrue(Files.readString(out.resolve("report.json")).contains("\"group\": \"LEGACY\""));
    }

    @Test
    void the_same_measurement_is_written_as_the_golden_index_html_and_no_temporary_file_remains()
            throws IOException {
        final List<Path> written = write(reports, twoTypes(), out);

        assertEquals(GoldenFile.read("index.html"), Files.readString(out.resolve("index.html")));
        assertEquals(List.of(out.resolve("report.json"), out.resolve("index.html"), out.resolve("graph.svg"),
                out.resolve("coherence.css")), written);
        try (Stream<Path> folder = Files.list(out)) {
            assertEquals(Set.of("report.json", "index.html", "graph.svg", "coherence.css"),
                    folder.map(file -> file.getFileName().toString()).collect(Collectors.toSet()));
        }
    }

    private static ComponentMeasures reaching(String component, Integer p90, Double normalized, Integer fanOut,
                                              Double unresolved) {
        return new ComponentMeasures(component, ".", null, new Size(100, 10), List.of(), NONE,
                new Degree(fanOut, fanOut, fanOut, List.of()), new Reach(p90, normalized), unresolved, List.of());
    }

    private static Measurement withDataQuality(double unresolved, double tangle, ComponentMeasures... components) {
        return new Measurement(new Provenance("shop-backend", InMemorySourceTree.SHA, "coherence.json",
                Profiles.HASH, List.of()), List.of(components), List.of(),
                new DataQuality(10, List.of(), unresolved, tangle), TypeMap.EMPTY);
    }

    private List<String> reachSection() throws IOException {
        final List<String> page = Files.readAllLines(out.resolve("index.html"));
        return page.subList(page.indexOf("<h2>Reach (higher means a change there has to read more)</h2>") + 1,
                page.indexOf("<h2>Cross-family reach (higher means more readers meet two ways of one job)</h2>"));
    }

    @Test
    void the_reach_section_lists_the_component_where_a_type_reaches_the_most_first_and_shows_the_data_quality()
            throws IOException {
        write(reports, withDataQuality(0.031, 0.18, reaching("catalog", 12, 0.3, 4, null),
                reaching("orders", 41, 0.64, 7, 0.264), reaching("empty", null, null, null, null)), out);

        assertEquals(List.of("<table>",
                head("Component", "Reach p90", "normalized", "Fan-out p90", "Unresolved"),
                tr(text("orders"), num("41"), num("0.64"), num("7"), keyed("26.4", "26.4%")),
                tr(text("catalog"), num("12"), num("0.30"), num("4"), num("n/a")), "</table>"),
                reachSection());
    }

    @Test
    void the_component_table_has_a_fan_out_and_a_reach_column_that_read_n_a_without_types() throws IOException {
        write(reports, withDataQuality(0.0, 0.0, reaching("orders", 41, 0.64, 7, null),
                reaching("empty", null, null, null, null)), out);

        final List<String> page = Files.readAllLines(out.resolve("index.html"));
        assertTrue(page.contains(componentRow("orders", "10", "100", "0", "n/a", "0.00", "7", "0.64", "n/a", "n/a")),
                page.toString());
        assertTrue(page.contains(componentRow("empty", "10", "100", "0", "n/a", "0.00", "n/a", "n/a", "n/a", "n/a")),
                page.toString());
        assertFalse(reachSection().stream().anyMatch(line -> line.contains("<td>empty</td>")));
        final String json = Files.readString(out.resolve("report.json"));
        assertTrue(json.contains("\"fan_out_p90\": null") && json.contains("\"p90\": null")
                && json.contains("\"p90_normalized\": null"), json);
    }

    @ParameterizedTest(name = "a tangle of {0} of the types")
    @CsvSource({"0.6,true", "0.18,false", "0.4,false"})
    void the_reach_section_notes_a_tangle_only_above_40_percent_of_the_types(double tangle, boolean noted)
            throws IOException {
        write(reports, withDataQuality(0.0, tangle, reaching("orders", 41, 0.64, 7, null)), out);

        assertEquals(noted ? List.of("<p>Note: 60% of types form one tangle; reach there mostly measures it.</p>")
                : List.of(), reachSection().stream().filter(line -> line.startsWith("<p>")).toList());
    }

    private static ComponentMeasures crossing(String component, CrossFamily... jobs) {
        return new ComponentMeasures(component, ".", null, new Size(100, 10), List.of(), NONE, NO_USES, NO_REACH,
                null, List.of(jobs));
    }

    private List<String> crossFamilySection() throws IOException {
        final List<String> page = Files.readAllLines(out.resolve("index.html"));
        return page.subList(page.indexOf(
                "<h2>Cross-family reach (higher means more readers meet two ways of one job)</h2>") + 1,
                page.indexOf("<h2>Maxima</h2>"));
    }

    @Test
    void the_cross_family_section_lists_each_job_of_the_component_with_the_most_types_touching_both_ways_first()
            throws IOException {
        write(reports, measurementOf(crossing("catalog", new CrossFamily("database", 0.1, 0.0)),
                crossing("orders", new CrossFamily("database", 0.25, 0.5), new CrossFamily("http", 0.6, null)),
                crossing("utils", new CrossFamily("database", null, null))), out);

        assertEquals(List.of("<table>",
                head("Component", "Job", "Share", "Edge share"),
                tr(text("orders"), text("http"), num("0.60"), num("n/a")),
                tr(text("orders"), text("database"), num("0.25"), num("0.50")),
                tr(text("catalog"), text("database"), num("0.10"), num("0.00")), "</table>"),
                crossFamilySection());
    }

    @Test
    void a_qualified_component_name_breaks_after_its_dots_in_every_table_cell_and_is_sorted_by_its_plain_text()
            throws IOException {
        write(reports, measurementOf(new ComponentMeasures("orders.core.db", ".", null, new Size(100, 10),
                List.of(), NONE, new Degree(7, 7, 7, List.of()), new Reach(41, 0.64), null,
                List.of(new CrossFamily("database", 0.25, 0.5)))), out);

        final String page = Files.readString(out.resolve("index.html"));
        assertEquals(3, occurrences(page, "<td>orders.<wbr>core.<wbr>db</td>"));
        assertEquals(0, occurrences(page, "data-sort=\"orders"));
    }

    @Test
    void coherence_css_lets_a_table_cell_break_a_word_that_cannot_fit() throws IOException {
        write(reports, twoTypes(), out);

        assertTrue(Files.readString(out.resolve("coherence.css")).contains("td {\n  overflow-wrap: break-word;"));
    }

    @Test
    void the_component_table_shows_the_worst_cross_family_share_of_a_component_and_n_a_without_a_classified_type()
            throws IOException {
        write(reports, measurementOf(
                crossing("orders", new CrossFamily("database", 0.25, 0.5), new CrossFamily("http", 0.6, null)),
                crossing("utils", new CrossFamily("database", null, null))), out);

        final List<String> page = Files.readAllLines(out.resolve("index.html"));
        assertTrue(page.contains(componentRow("orders", "10", "100", "0", "n/a", "0.00", "0", "0.00", "0.60", "n/a")),
                page.toString());
        assertTrue(page.contains(componentRow("utils", "10", "100", "0", "n/a", "0.00", "0", "0.00", "n/a", "n/a")),
                page.toString());
    }

    @Test
    void a_component_with_no_classified_type_is_not_ranked_for_cross_family_reach_and_has_null_in_report_json()
            throws IOException {
        write(reports, measurementOf(crossing("utils", new CrossFamily("database", null, null))), out);

        assertEquals(List.of("<table>",
                head("Component", "Job", "Share", "Edge share"), "</table>"),
                crossFamilySection());
        assertTrue(Files.readString(out.resolve("report.json")).contains("""
                      "cross_family_reach": [
                        {
                          "concern": "database",
                          "edge_share": null,
                          "share": null
                        }
                      ],
                """), Files.readString(out.resolve("report.json")));
    }

    @Test
    void the_cross_family_reach_of_each_job_is_written_to_report_json_as_concern_edge_share_and_share()
            throws IOException {
        write(reports, measurementOf(crossing("orders", new CrossFamily("database", 0.25, 0.5))), out);

        assertTrue(Files.readString(out.resolve("report.json")).contains("""
                      "cross_family_reach": [
                        {
                          "concern": "database",
                          "edge_share": 0.5,
                          "share": 0.25
                        }
                      ],
                """), Files.readString(out.resolve("report.json")));
    }

    private static String open(String tag, String standing) {
        return standing.isEmpty() ? "<%s>".formatted(tag) : "<%s class=\"%s\">".formatted(tag, standing);
    }

    private static String notice(String standing) {
        return standing.isEmpty() ? "" : "<span class=\"visually-hidden\"> (%s the maximum)</span>".formatted(standing);
    }

    /** A cell holding a figure that stands as {@code standing} (near, over or empty) against its maximum. */
    private static String cell(String standing, String figure) {
        final String key = "n/a".equals(figure) ? "" : figure.split(" ")[0];
        return standing.isEmpty() ? keyed(key, figure)
                : "<td data-sort=\"%s\" class=\"%s\">%s%s</td>".formatted(key, standing, figure, notice(standing));
    }

    private void writeScored(Maxima maxima, Measurement measurement) {
        ReportsFactory.reports(CLOCK, "0.1.0", maxima).write(measurement,
                Score.of(measurement, maxima, ScoreMode.WORST), out);
    }

    static Stream<Arguments> a_component_row_its_figure_and_the_score_line_stand_against_the_maximum() {
        return Stream.of(
                arguments("7.9 of 10 is below 80 percent: nothing is marked", "10", 7.9, "7.90", "0.79", ""),
                arguments("8 of 10 is exactly 80 percent: near", "10", 8.0, "8.00", "0.80", "near"),
                arguments("9.5 of 10 is between 80 percent and the maximum: near", "10", 9.5, "9.50", "0.95", "near"),
                arguments("10 of 10 is exactly the maximum: near", "10", 10.0, "10.00", "1.00", "near"),
                arguments("10.5 of 10 is above the maximum: over", "10", 10.5, "10.50", "1.05", "over"),
                arguments("with no maximum nothing is marked", "off", 50.0, "50.00", "n/a", ""));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource
    void a_component_row_its_figure_and_the_score_line_stand_against_the_maximum(String label, String maximum,
            double perKloc, String figure, String score, String standing) throws IOException {
        final Maxima maxima = Maxima.of(Profiles.withMaxima(Profiles.minimal(),
                Map.of("suppressions_per_kloc", maximum)), Map.of());

        writeScored(maxima, MeasuredComponents.measurement(MeasuredComponents.component("orders", 1000, perKloc)));

        final List<String> page = Files.readAllLines(out.resolve("index.html"));
        assertTrue(page.contains(open("tr", standing) + String.join("", text("orders"), text("."), num("10"),
                num("1000"), num("0"), num("n/a"), cell(standing, figure), num("0"), num("0.00"), num("n/a"),
                cell(standing, score)) + "</tr>"), page.toString());
        assertTrue(page.contains("n/a".equals(score) ? "<p>Score n/a   mode: worst</p>"
                : open("p", standing) + "Score %s (worst: orders, suppressions per 1000 lines)   mean %s   mode: worst"
                .formatted(score, score) + notice(standing) + "</p>"), page.toString());
    }

    static Stream<Arguments> a_class_row_its_value_and_its_score_stand_against_the_maximum() {
        return Stream.of(
                arguments("3 of 5 is below 80 percent: nothing is marked", 3, "3 &lt;= 5", "0.60", ""),
                arguments("4 of 5 is exactly 80 percent: near", 4, "4 &lt;= 5", "0.80", "near"),
                arguments("5 of 5 is exactly the maximum: near", 5, "5 &lt;= 5", "1.00", "near"),
                arguments("6 of 5 is above the maximum: over", 6, "6 &gt; 5", "1.20", "over"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource
    void a_class_row_its_value_and_its_score_stand_against_the_maximum(String label, int fanOut, String value,
            String score, String standing) throws IOException {
        writeWithClassMaxima(measurementOfClasses(new ClassMeasures("orders.Router", "orders", 100, fanOut, 0, 0.25,
                0.0, false, false)));

        assertTrue(classListsSection().contains(open("tr", standing) + String.join("", num("1"),
                text("orders.<wbr>Router"), text("orders"), num(String.valueOf(fanOut)), cell(standing, value),
                cell(standing, score), text("no"), text("no")) + "</tr>"), classListsSection().toString());
    }

    @Test
    void the_reach_cross_family_paradigm_mix_and_suppression_listings_mark_their_figures_and_a_row_by_its_worst()
            throws IOException {
        final Maxima maxima = Maxima.of(Profiles.withMaxima(Profiles.minimal(), Map.of("normalized_entropy", "0.50",
                "suppressions_per_kloc", "5.00", "fan_out_p90", "5", "reach_p90_normalized", "0.70",
                "cross_family_reach", "0.20")), Map.of());
        final ComponentMeasures orders = new ComponentMeasures("orders", ".", null, new Size(1000, 10),
                List.of(MeasuredComponents.mix("db", "database", 0.9)), new Suppressions(7.5, Map.of()),
                new Degree(7, 7, 7, List.of()), new Reach(41, 0.64), 0.0,
                List.of(new CrossFamily("database", 0.25, 0.5)));

        writeScored(maxima, measurementOf(orders));

        final List<String> page = Files.readAllLines(out.resolve("index.html"));
        assertTrue(page.contains(open("tr", "over") + String.join("", text("orders"), num("41"),
                cell("near", "0.64"), cell("over", "7"), keyed("0.0", "0.0%")) + "</tr>"), page.toString());
        assertTrue(page.contains(open("tr", "over") + String.join("", text("orders"), text("database"),
                cell("over", "0.25"), num("0.50")) + "</tr>"), page.toString());
        assertTrue(page.contains("<li class=\"over\">orders db database jpa 75% jdbc 25% 0.90" + notice("over")
                + "</li>"), page.toString());
        assertTrue(page.contains("<li class=\"over\">orders 7.50" + notice("over") + "</li>"), page.toString());
    }

    @Test
    void coherence_css_colours_near_yellow_and_over_red_and_keeps_the_notice_for_screen_readers() throws IOException {
        write(reports, twoTypes(), out);

        final String css = Files.readString(out.resolve("coherence.css"));
        Stream.of("--color-near: #fef3c7;", "--color-over: #fee2e2;", "td.near {", "td.over {", ".visually-hidden {")
                .forEach(rule -> assertTrue(css.contains(rule), rule));
    }
}
