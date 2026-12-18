package tech.konnek.coherence.modules.reports.internal;

import tech.konnek.coherence.modules.check.ProjectScore;
import tech.konnek.coherence.modules.history.HistoryResult;
import tech.konnek.coherence.modules.measure.Measurement;
import tech.konnek.coherence.modules.reports.Reports;
import tech.konnek.coherence.modules.validation.ValidationResult;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.*;
import java.util.*;

/**
 * Writes every report file to a temporary name next to its final one and renames them all at the end, so a run that
 * fails leaves the earlier run's files as they were.
 */
public final class FileReports implements Reports {

    private static final String TEMPORARY = ".tmp";

    private final Clock clock;

    private final List<ReportFile> files;

    private final List<HistoryFile> historyFiles;

    private final List<ValidationFile> validationFiles;

    private final ReportReader reader;

    private final HistoryReader historyReader;

    private final StyleSheet styleSheet;

    public FileReports(Clock clock, List<ReportFile> files, List<HistoryFile> historyFiles,
                       List<ValidationFile> validationFiles, ReportReader reader, HistoryReader historyReader,
                       StyleSheet styleSheet) {
        this.styleSheet = styleSheet;
        this.clock = clock;
        this.files = List.copyOf(files);
        this.historyFiles = List.copyOf(historyFiles);
        this.validationFiles = List.copyOf(validationFiles);
        this.reader = reader;
        this.historyReader = historyReader;
    }

    @Override
    public HistoryResult readHistory(Path file) {
        return historyReader.read(file);
    }

    @Override
    public Measurement readReport(Path file) {
        return reader.read(file);
    }

    @Override
    public List<Path> write(Measurement measurement, ProjectScore score, Path out) {
        final Instant generatedAt = clock.instant();
        final Map<String, String> contents = new LinkedHashMap<>();
        files.forEach(file -> contents.put(file.name(), file.render(measurement, score, generatedAt)));
        return replace(contents, out);
    }

    @Override
    public List<Path> write(HistoryResult history, Path out) {
        final Map<String, String> contents = new LinkedHashMap<>();
        historyFiles.forEach(file -> contents.put(file.name(), file.render(history)));
        return replace(contents, out);
    }

    @Override
    public List<Path> write(ValidationResult validation, Path out) {
        final Map<String, String> contents = new LinkedHashMap<>();
        validationFiles.forEach(file -> contents.put(file.name(), file.render(validation)));
        return replace(contents, out);
    }

    private List<Path> replace(Map<String, String> contents, Path out) {
        contents.put(styleSheet.name(), styleSheet.text());
        final List<Path> temporaries = new ArrayList<>();
        try {
            Files.createDirectories(out);
            for (Map.Entry<String, String> file : contents.entrySet()) {
                final Path temporary = out.resolve(file.getKey() + TEMPORARY);
                Files.writeString(temporary, file.getValue(), StandardCharsets.UTF_8);
                temporaries.add(temporary);
            }
            final List<Path> written = new ArrayList<>();
            for (String name : contents.keySet()) {
                final Path target = out.resolve(name);
                Files.move(temporaries.get(written.size()), target, StandardCopyOption.REPLACE_EXISTING);
                written.add(target);
            }
            return written;
        } catch (IOException e) {
            temporaries.forEach(FileReports::remove);
            throw new UncheckedIOException(e);
        }
    }

    private static void remove(Path temporary) {
        try {
            Files.deleteIfExists(temporary);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
