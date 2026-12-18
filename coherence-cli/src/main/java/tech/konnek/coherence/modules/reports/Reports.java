package tech.konnek.coherence.modules.reports;

import tech.konnek.coherence.modules.check.ProjectScore;
import tech.konnek.coherence.modules.history.HistoryResult;
import tech.konnek.coherence.modules.measure.Measurement;
import tech.konnek.coherence.modules.validation.ValidationResult;

import java.nio.file.Path;
import java.util.List;

public interface Reports {

    /** Writes the report files into the folder, replacing those of an earlier run; returns the files written. */
    List<Path> write(Measurement measurement, ProjectScore score, Path out);

    /** Writes the history files into the folder, replacing those of an earlier run; returns the files written. */
    List<Path> write(HistoryResult history, Path out);

    /** Writes the validation files into the folder, replacing those of an earlier run; returns the files written. */
    List<Path> write(ValidationResult validation, Path out);

    /** Reads a history.json this tool wrote back into the history it holds. */
    HistoryResult readHistory(Path file);

    /** Reads a report.json this tool wrote back into the measurement it holds. */
    Measurement readReport(Path file);
}
