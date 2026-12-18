package tech.konnek.coherence.modules.reports.internal;

import tech.konnek.coherence.modules.measure.*;
import tech.konnek.coherence.modules.reports.ReportException;
import tech.konnek.coherence.modules.snapshot.SkippedFile;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.json.JsonMapper;

import java.io.*;
import java.nio.file.*;
import java.util.List;

/** Reads a {@code report.json} back into the measurement it was written from. */
public final class ReportReader {

    private final ObjectMapper mapper = JsonMapper.builder()
            .propertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE)
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES).build();

    /** The parts of report.json a measurement is made of; the rest (time, tool version, ratios) is derived. */
    private record Report(String repository, String commit, String profileName, String profileHash,
                          List<String> excluded, int files, List<SkippedFile> skipped,
                          List<ComponentMeasures> components, DataQualityFigures dataQuality) {
    }

    /** The figures of report.json's data_quality object. */
    private record DataQualityFigures(double unresolvedReferences, double largestSccShare) {
    }

    public Measurement read(Path file) {
        try {
            final JsonNode tree = mapper.readTree(Files.readAllBytes(file));
            final int version = tree.path("schema_version").asInt();
            if (version != JsonReport.SCHEMA_VERSION) {
                throw new ReportException("%s has schema_version %d, expected %d".formatted(file, version,
                        JsonReport.SCHEMA_VERSION), "run the report goal of the same plugin version before check");
            }
            final Report report = mapper.treeToValue(tree, Report.class);
            return new Measurement(new Provenance(report.repository(), report.commit(), report.profileName(),
                    report.profileHash(), report.excluded()), report.components(), List.of(),
                    new DataQuality(report.files(), report.skipped(),
                            report.dataQuality().unresolvedReferences(), report.dataQuality().largestSccShare()),
                    TypeMap.EMPTY);
        } catch (NoSuchFileException e) {
            throw new ReportException(file + " not found", "add the report goal before check");
        } catch (JsonProcessingException e) {
            throw new ReportException(file + " is not valid JSON", "run the report goal again before check");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
