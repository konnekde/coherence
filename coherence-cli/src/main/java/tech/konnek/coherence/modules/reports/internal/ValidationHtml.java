package tech.konnek.coherence.modules.reports.internal;

import tech.konnek.coherence.modules.validation.*;

import java.util.*;

/** {@code validation.html}: one self-contained page with no time on it, so that one validation gives one page. */
public final class ValidationHtml implements ValidationFile {

    private static final String CHANGE_SPREAD = "change spread";

    private final SortScript sortScript;

    public ValidationHtml(SortScript sortScript) {
        this.sortScript = sortScript;
    }

    private static final String NOT_GIVEN = "-";

    private static final List<String> RULE = List.of(
            "<h2>The rule</h2>",
            "<p>The expected sign is positive: a worse measure goes with costlier change.</p>",
            "<ul>",
            "<li>supported: n &gt;= 8, and every available proxy has rho &gt;= 0.3 with an interval excluding 0. "
                    + "With only one proxy available it is marked \"based on 1 proxy\".</li>",
            "<li>contradicted: the same, with rho &lt;= -0.3.</li>",
            "<li>weak: some proxies meet the bar and some do not, or the signs differ.</li>",
            "<li>unsupported: none meets the bar.</li>",
            "<li>insufficient data: n &lt; 8, or no variance.</li>",
            "</ul>",
            "<p>Partial rho is the rank correlation between a measure and a proxy once the lines of a component and "
                    + "the number of changes touching it are taken out.</p>",
            "<p>Whether to keep, gate or drop a measure is your decision; this page only shows what the history of "
                    + "the repository says.</p>");

    @Override
    public String name() {
        return "validation.html";
    }

    @Override
    public String render(ValidationResult validation) {
        final List<String> page = new ArrayList<>(List.of(
                "<!DOCTYPE html>",
                "<html lang=\"en\">",
                "<head>",
                "<meta charset=\"utf-8\">",
                "<title>Coherence validation " + validation.repository() + "</title>",
                StyleSheet.LINK,
                "</head>",
                "<body>"));
        page.addAll(Credit.HEADER);
        page.addAll(List.of("<h1>Which measures go with costly change here (exploratory)</h1>",
                "<table>",
                Tables.head("Measure", "n", "churn/kLOC rho [95%]", "fix share rho [95%]", "Across", "Over time")));
        validation.measures().stream().map(ValidationHtml::row).forEach(page::add);
        page.add("</table>");
        page.addAll(RULE);
        page.addAll(Credit.FOOTER);
        page.addAll(sortScript.lines());
        page.addAll(List.of("</body>", "</html>"));
        return String.join("\n", page) + "\n";
    }

    private static String row(MeasureVerdict verdict) {
        final String measure = CHANGE_SPREAD.equals(verdict.measure())
                ? verdict.measure() + "<br><small>shares its input changes with the proxies</small>"
                : verdict.measure();
        final List<String> cells = new ArrayList<>(List.of(measure, String.valueOf(verdict.n())));
        verdict.proxies().stream().map(ValidationHtml::cell).forEach(cells::add);
        cells.add(verdict.crossSectional().label());
        cells.add(verdict.longitudinal() == null ? NOT_GIVEN : verdict.longitudinal().label());
        return Tables.row(cells.toArray(String[]::new));
    }

    private static String cell(ProxyResult proxy) {
        if (proxy.partialRho() == null) {
            return "unavailable";
        }
        return proxy.ciLow() == null ? String.format(Locale.ROOT, "%.2f [no interval]", proxy.partialRho())
                : String.format(Locale.ROOT, "%.2f [%.2f, %.2f]", proxy.partialRho(), proxy.ciLow(), proxy.ciHigh());
    }
}
