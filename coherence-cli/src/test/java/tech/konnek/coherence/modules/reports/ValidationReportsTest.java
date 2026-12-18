package tech.konnek.coherence.modules.reports;

import tech.konnek.coherence.*;
import tech.konnek.coherence.modules.check.Maxima;
import tech.konnek.coherence.modules.validation.*;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.*;
import java.time.*;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class ValidationReportsTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-17T00:00:00Z"), ZoneOffset.UTC);

    @TempDir
    private Path out;

    private final Reports reports = ReportsFactory.reports(CLOCK, "0.1.0",
            Maxima.of(Profiles.minimal(), Map.of()));

    private static ProxyResult proxy(String name, double rho, double low, double high) {
        return new ProxyResult(name, rho, low, high, null);
    }

    private static Verdict verdict(Verdict.Outcome outcome) {
        return new Verdict(outcome, false);
    }

    /** What the validation of the shop found for mix: 34 components, both proxies going with it. */
    private static final MeasureVerdict MIX = new MeasureVerdict("mix", 34,
            List.of(proxy("churn/kLOC", 0.41, 0.12, 0.65), proxy("fix share", 0.36, 0.05, 0.61)),
            verdict(Verdict.Outcome.SUPPORTED), verdict(Verdict.Outcome.WEAK));

    /** What it found for migrations: the fix share could not be read, and no verdict over time is given. */
    private static final MeasureVerdict MIGRATIONS = new MeasureVerdict("migrations", 12,
            List.of(new ProxyResult("churn/kLOC", 0.45, null, null, null),
                    new ProxyResult("fix share", null, null, null,
                            "fewer than 60% of the subjects follow Conventional Commits")),
            new Verdict(Verdict.Outcome.UNSUPPORTED, false), null);

    private static ValidationResult validation(MeasureVerdict... measures) {
        return new ValidationResult(InMemorySourceTree.REPOSITORY, Profiles.HASH, List.of(measures));
    }

    @Test
    void validation_html_is_headed_exploratory_and_lists_a_measure_with_its_n_both_rhos_and_its_two_verdicts()
            throws IOException {
        reports.write(validation(MIX, MIGRATIONS), out);

        assertEquals(GoldenFile.read("validation.html"), Files.readString(out.resolve("validation.html")));
    }

    @Test
    void every_header_of_validation_html_is_a_sort_button_and_a_cell_sorts_by_its_first_number_and_dash_sorts_last()
            throws IOException {
        final MeasureVerdict inverse = new MeasureVerdict("inverse", 34,
                List.of(proxy("churn/kLOC", -0.22, -0.4, -0.05), proxy("fix share", 0.0, -0.1, 0.1)),
                verdict(Verdict.Outcome.CONTRADICTED), null);

        reports.write(validation(MIGRATIONS, inverse), out);

        final String page = Files.readString(out.resolve("validation.html"));
        assertEquals(1, count(page, "<table>"));
        assertEquals(6, count(page, "<th>"));
        assertEquals(6, count(page, "<th><button type=\"button\">"));
        assertEquals(1, count(page, "<script id=\"sort-tables\">"));
        assertTrue(page.contains("<tr><td>migrations</td><td data-sort=\"12\">12</td>"
                + "<td data-sort=\"0.45\">0.45 [no interval]</td><td>unavailable</td><td>unsupported</td>"
                + "<td data-sort=\"\">-</td></tr>"), page);
        assertTrue(page.contains("<td data-sort=\"-0.22\">-0.22 [-0.40, -0.05]</td>"), page);
        assertTrue(page.contains("<td data-sort=\"0.00\">0.00 [-0.10, 0.10]</td>"), page);
    }

    private static long count(String page, String needle) {
        return page.split(java.util.regex.Pattern.quote(needle), -1).length - 1L;
    }

    @Test
    void validation_json_holds_the_repository_the_profile_and_for_each_measure_its_proxies_and_two_verdicts()
            throws IOException {
        reports.write(validation(MIX, MIGRATIONS), out);

        assertEquals(GoldenFile.read("validation.json"), Files.readString(out.resolve("validation.json")));
    }

    @Test
    void validation_html_states_the_rule_explains_partial_rho_and_leaves_the_decision_to_the_maintainer()
            throws IOException {
        reports.write(validation(MIX), out);

        final String page = Files.readString(out.resolve("validation.html"));
        assertAll(
                () -> assertTrue(page.contains("<li>supported: n &gt;= 8, and every available proxy has rho &gt;= 0.3 "
                        + "with an interval excluding 0. With only one proxy available it is marked \"based on 1 "
                        + "proxy\".</li>"), page),
                () -> assertTrue(page.contains("<li>contradicted: the same, with rho &lt;= -0.3.</li>"), page),
                () -> assertTrue(page.contains("<li>weak: some proxies meet the bar and some do not, or the signs "
                        + "differ.</li>"), page),
                () -> assertTrue(page.contains("<li>unsupported: none meets the bar.</li>"), page),
                () -> assertTrue(page.contains("<li>insufficient data: n &lt; 8, or no variance.</li>"), page),
                () -> assertTrue(page.contains("<p>Partial rho is the rank correlation between a measure and a "
                        + "proxy once the lines of a component and the number of changes touching it are taken out."
                        + "</p>"), page),
                () -> assertTrue(page.contains("<p>Whether to keep, gate or drop a measure is your decision; this "
                        + "page only shows what the history of the repository says.</p>"), page));
    }

    @Test
    void validation_html_warns_next_to_change_spread_that_it_shares_its_changes_with_the_proxies()
            throws IOException {
        reports.write(validation(new MeasureVerdict("change spread", 12, List.of(), verdict(Verdict.Outcome.WEAK),
                verdict(Verdict.Outcome.WEAK))), out);

        final String page = Files.readString(out.resolve("validation.html"));
        assertTrue(page.contains("<td>change spread<br><small>shares its input changes with the proxies</small></td>"),
                page);
    }

    @Test
    void two_writes_of_one_validation_are_byte_identical() throws IOException {
        final ValidationResult validation = validation(MIX, MIGRATIONS);
        reports.write(validation, out);
        final byte[] json = Files.readAllBytes(out.resolve("validation.json"));
        final byte[] html = Files.readAllBytes(out.resolve("validation.html"));

        reports.write(validation, out);

        assertAll(
                () -> assertArrayEquals(json, Files.readAllBytes(out.resolve("validation.json"))),
                () -> assertArrayEquals(html, Files.readAllBytes(out.resolve("validation.html"))));
    }
}
