package tech.konnek.coherence.modules.reports.internal;

import tech.konnek.coherence.modules.change.SpreadWindow;
import tech.konnek.coherence.modules.check.ProjectScore;
import tech.konnek.coherence.modules.history.*;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectWriter;

import java.util.*;

/** {@code history.json}: every object lists its keys in sorted order, and no time is written. */
public final class HistoryJson implements HistoryFile {

    static final int SCHEMA_VERSION = 1;

    private static final String COMMIT = "commit";

    private static final String COMPONENT = "component";

    private static final String COMPONENTS = "components";

    private static final String SCORE = "score";

    private static final String CONCERN = "concern";

    private static final String FAMILY = "family";

    private static final String ORDINAL = "ordinal";

    private static final String PERIOD = "period";

    private final ObjectWriter writer = JsonReport.sortedWriter();

    @Override
    public String name() {
        return "history.json";
    }

    @Override
    public String render(HistoryResult history) {
        final Map<String, Object> json = new LinkedHashMap<>();
        json.put("schema_version", SCHEMA_VERSION);
        json.put("repository", history.repository());
        json.put("profile_hash", history.profileHash());
        json.put("shallow", history.shallow());
        putSampling(json, history.sampling());
        json.put("samples", history.samples().stream().map(HistoryJson::sample).toList());
        json.put("migrations", history.migrations().stream().map(HistoryJson::migration).toList());
        json.put("births", history.births().stream().map(HistoryJson::birth).toList());
        json.put("change_spread", history.spread().stream().map(HistoryJson::window).toList());
        try {
            return writer.writeValueAsString(json) + "\n";
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("cannot write history.json", e);
        }
    }

    private static void putSampling(Map<String, Object> json, Sampling sampling) {
        switch (sampling) {
            case null -> {
            }
            case Sampling.EveryChanges changes -> {
                json.put("every", changes.every());
                json.put("window", changes.window());
            }
            case Sampling.ByPeriod byPeriod -> json.put(PERIOD, byPeriod.period().key());
        }
    }

    private static Map<String, Object> sample(Sample sample) {
        final Map<String, Object> json = new LinkedHashMap<>();
        json.put(ORDINAL, sample.ordinal());
        json.put(COMMIT, sample.sha());
        if (sample.period() != null) {
            json.put(PERIOD, sample.period());
        }
        json.put("status", sample.status().label());
        json.put("reason", sample.reason());
        json.put("reliable", sample.reliable());
        json.put(SCORE, sample.score() == null ? null : score(sample.score()));
        json.put(COMPONENTS, sample.components().stream().map(JsonReport::component).toList());
        return json;
    }

    private static Map<String, Object> score(ProjectScore score) {
        final Map<String, Object> json = JsonReport.score(score);
        json.put(COMPONENTS, score.components().stream().map(component -> {
            final Map<String, Object> entry = new LinkedHashMap<>();
            entry.put(COMPONENT, component.component());
            entry.put("measure", component.measure());
            entry.put(SCORE, JsonReport.rounded(component.score()));
            return entry;
        }).toList());
        return json;
    }

    private static Map<String, Object> migration(Migration migration) {
        final Map<String, Object> json = new LinkedHashMap<>();
        json.put("patience", migration.patience());
        json.put(COMPONENT, migration.component());
        json.put(CONCERN, migration.concern());
        json.put(FAMILY, migration.family());
        json.put("state", migration.state().label());
        json.put("since_ordinal", migration.sinceOrdinal());
        json.put("since_commit", migration.sinceSha());
        json.put("shares", migration.shares());
        return json;
    }

    private static Map<String, Object> window(SpreadWindow window) {
        final Map<String, Object> json = new LinkedHashMap<>();
        json.put("from_ordinal", window.fromOrdinal());
        json.put("to_ordinal", window.toOrdinal());
        if (window.period() != null) {
            json.put(PERIOD, window.period());
        }
        json.put("median", window.median());
        json.put("p90", window.p90());
        json.put("churn", window.churn());
        json.put("partial", window.partial());
        json.put("outliers", window.outliers());
        return json;
    }

    private static Map<String, Object> birth(Birth birth) {
        final Map<String, Object> json = new LinkedHashMap<>();
        json.put(COMPONENT, birth.component());
        json.put(CONCERN, birth.concern());
        json.put(FAMILY, birth.family());
        json.put(ORDINAL, birth.ordinal());
        json.put(COMMIT, birth.sha());
        return json;
    }
}
