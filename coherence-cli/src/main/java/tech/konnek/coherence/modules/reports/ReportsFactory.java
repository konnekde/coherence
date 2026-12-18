package tech.konnek.coherence.modules.reports;

import tech.konnek.coherence.modules.check.Maxima;
import tech.konnek.coherence.modules.reports.internal.*;

import java.time.Clock;
import java.util.List;

public final class ReportsFactory {

    private ReportsFactory() {
    }

    /** The report files show {@code maxima} next to the measures that have one. */
    public static Reports reports(Clock clock, String toolVersion, Maxima maxima) {
        final SortScript sortScript = new SortScript();
        return new FileReports(clock, List.of(new JsonReport(toolVersion, maxima),
                new HtmlReport(maxima, sortScript), new ClassMapSvg()),
                List.of(new HistoryJson(), new HistoryHtml(sortScript)),
                List.of(new ValidationJson(), new ValidationHtml(sortScript)),
                new ReportReader(), new HistoryReader(), new StyleSheet());
    }
}
