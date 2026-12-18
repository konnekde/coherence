package tech.konnek.coherence.modules.reports.internal;

import tech.konnek.coherence.modules.check.ProjectScore;
import tech.konnek.coherence.modules.measure.Measurement;

import java.time.Instant;

/** One file of the report: its name and its content. */
public interface ReportFile {

    String name();

    String render(Measurement measurement, ProjectScore score, Instant generatedAt);
}
