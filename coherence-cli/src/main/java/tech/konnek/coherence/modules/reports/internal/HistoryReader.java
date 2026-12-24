package tech.konnek.coherence.modules.reports.internal;

import tech.konnek.coherence.modules.change.*;
import tech.konnek.coherence.modules.check.*;
import tech.konnek.coherence.modules.history.*;
import tech.konnek.coherence.modules.measure.ComponentMeasures;
import tech.konnek.coherence.modules.profile.ScoreMode;
import tech.konnek.coherence.modules.reports.ReportException;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.json.JsonMapper;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.function.Function;
import java.util.stream.StreamSupport;

/** Reads a {@code history.json} back into the history it was written from. */
public final class HistoryReader {

    private static final String COMMIT = "commit";

    private static final String COMPONENT = "component";

    private static final String COMPONENTS = "components";

    private static final String RELIABLE = "reliable";

    private static final String SCORE = "score";

    private static final String SINCE_ORDINAL = "since_ordinal";

    private static final String CONCERN = "concern";

    private static final String FAMILY = "family";

    private static final String ORDINAL = "ordinal";

    private static final String PERIOD = "period";

    private static final String EVERY = "every";

    private static final String WINDOW = "window";

    private static final String SAME_VERSION = "run history again with the same tool version";

    private final ObjectMapper mapper = JsonMapper.builder()
            .propertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE)
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES).build();

    public HistoryResult read(Path file) {
        try {
            final JsonNode tree = mapper.readTree(Files.readAllBytes(file));
            final int version = tree.path("schema_version").asInt();
            if (version != HistoryJson.SCHEMA_VERSION) {
                throw new ReportException("%s has schema_version %d, expected %d".formatted(file, version,
                        HistoryJson.SCHEMA_VERSION), SAME_VERSION);
            }
            final String repository = tree.path("repository").asText();
            return new HistoryResult(repository, tree.path("profile_hash").asText(), tree.path("shallow").asBoolean(),
                    sampling(file, tree),
                    list(tree.path("samples"), sample -> sample(repository, sample)),
                    list(tree.path("migrations"), migration -> migration(repository, migration)),
                    list(tree.path("births"), birth -> Birth.of(repository, birth.path(COMPONENT).asText(),
                            birth.path(CONCERN).asText(), birth.path(FAMILY).asText(), birth.path(ORDINAL).asInt(),
                            birth.path(COMMIT).asText())),
                    list(tree.path("change_spread"), HistoryReader::window));
        } catch (NoSuchFileException e) {
            throw new ReportException(file + " not found", "run history first, or pass --history with the file");
        } catch (JsonProcessingException e) {
            throw new ReportException(file + " is not valid JSON", "run history again");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static Sampling sampling(Path file, JsonNode tree) {
        final String period = optionalText(tree.path(PERIOD));
        if (period != null) {
            return byPeriod(file, tree, period);
        }
        return tree.has(EVERY) || tree.has(WINDOW) ? everyChanges(file, tree) : null;
    }

    private static Sampling.EveryChanges everyChanges(Path file, JsonNode tree) {
        if (!wholeAtLeastOne(tree.path(EVERY)) || !wholeAtLeastOne(tree.path(WINDOW))) {
            throw new ReportException("%s has an invalid every or window".formatted(file), SAME_VERSION);
        }
        return new Sampling.EveryChanges(tree.path(EVERY).asInt(), tree.path(WINDOW).asInt());
    }

    private static boolean wholeAtLeastOne(JsonNode node) {
        return node.isInt() && node.asInt() >= 1;
    }

    private static Sampling.ByPeriod byPeriod(Path file, JsonNode tree, String period) {
        final Sampling.ByPeriod byPeriod;
        try {
            byPeriod = new Sampling.ByPeriod(Period.named(period));
        } catch (IllegalArgumentException e) {
            throw new ReportException("%s names an unknown period: %s".formatted(file, period), SAME_VERSION);
        }
        if (tree.has(EVERY) || tree.has(WINDOW)) {
            throw new ReportException("%s names both a period and every/window".formatted(file), SAME_VERSION);
        }
        return byPeriod;
    }

    private static <T> List<T> list(JsonNode array, Function<JsonNode, T> read) {
        return StreamSupport.stream(array.spliterator(), false).map(read).toList();
    }

    private Sample sample(String repository, JsonNode sample) {
        return Sample.of(repository, sample.path(ORDINAL).asInt(), sample.path(COMMIT).asText(),
                optionalText(sample.path(PERIOD)), SampleStatus.named(sample.path("status").asText()),
                text(sample.path("reason")), sample.path(RELIABLE).isNull() ? null : sample.path(RELIABLE).asBoolean(),
                sample.path(SCORE).isNull() ? null : score(sample.path(SCORE)),
                list(sample.path(COMPONENTS), this::component));
    }

    private ComponentMeasures component(JsonNode component) {
        try {
            return mapper.treeToValue(component, ComponentMeasures.class);
        } catch (JsonProcessingException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static ProjectScore score(JsonNode score) {
        return new ProjectScore(ScoreMode.named(score.path("mode").asText()), number(score.path("value")),
                number(score.path("worst")), text(score.path("worst_component")), text(score.path("worst_measure")),
                number(score.path("mean")), list(score.path(COMPONENTS), component -> new ComponentScore(
                        component.path(COMPONENT).asText(), number(component.path(SCORE)),
                        text(component.path("measure")))));
    }

    private static Migration migration(String repository, JsonNode migration) {
        return Migration.of(repository, migration.path("patience").asInt(), migration.path(COMPONENT).asText(),
                migration.path(CONCERN).asText(), migration.path(FAMILY).asText(),
                MigrationState.named(migration.path("state").asText()),
                migration.path(SINCE_ORDINAL).isNull() ? null : migration.path(SINCE_ORDINAL).asInt(),
                text(migration.path("since_commit")), list(migration.path("shares"), JsonNode::asDouble));
    }

    private static SpreadWindow window(JsonNode window) {
        return new SpreadWindow(window.path("from_ordinal").asInt(), window.path("to_ordinal").asInt(),
                optionalText(window.path(PERIOD)), whole(window.path("median")), whole(window.path("p90")),
                window.path("churn").asInt(), window.path("partial").asBoolean(), window.path("outliers").asInt());
    }

    private static Integer whole(JsonNode node) {
        return node.isNull() ? null : node.asInt();
    }

    private static String text(JsonNode node) {
        return node.isNull() ? null : node.asText();
    }

    private static String optionalText(JsonNode node) {
        return node.isMissingNode() || node.isNull() ? null : node.asText();
    }

    private static Double number(JsonNode node) {
        return node.isNull() ? null : node.asDouble();
    }
}
