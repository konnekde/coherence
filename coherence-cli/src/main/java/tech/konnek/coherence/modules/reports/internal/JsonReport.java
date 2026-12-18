package tech.konnek.coherence.modules.reports.internal;

import tech.konnek.coherence.modules.check.*;
import tech.konnek.coherence.modules.measure.*;
import tech.konnek.coherence.utils.Stats;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.util.*;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.*;
import java.util.stream.*;

/** {@code report.json}: every object lists its keys in sorted order. */
public final class JsonReport implements ReportFile {

    private static final String TYPES = "types";

    private static final String CONCERN = "concern";

    private static final String SCORE = "score";

    private static final String NAME = "name";

    private static final String VALUE = "value";

    private static final String UNRESOLVED_REFERENCES = "unresolved_references";

    static final int SCHEMA_VERSION = 1;

    private final String toolVersion;

    private final Maxima maxima;

    private final ObjectWriter writer;

    public JsonReport(String toolVersion, Maxima maxima) {
        this.toolVersion = toolVersion;
        this.maxima = maxima;
        this.writer = sortedWriter();
    }

    /** A writer that indents by 2 and lists the keys of every object in sorted order. */
    static ObjectWriter sortedWriter() {
        final DefaultIndenter indenter = new DefaultIndenter("  ", "\n");
        final DefaultPrettyPrinter printer = new DefaultPrettyPrinter()
                .withSeparators(Separators.createDefaultInstance()
                        .withObjectFieldValueSpacing(Separators.Spacing.AFTER))
                .withObjectIndenter(indenter)
                .withArrayIndenter(indenter);
        return JsonMapper.builder().enable(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS).build()
                .writer(printer);
    }

    @Override
    public String name() {
        return "report.json";
    }

    @Override
    public String render(Measurement measurement, ProjectScore score, Instant generatedAt) {
        final Map<String, Object> report = new LinkedHashMap<>();
        report.put("schema_version", SCHEMA_VERSION);
        report.put("tool_version", toolVersion);
        report.put("generated_at", generatedAt.toString());
        report.put("repository", measurement.provenance().repository());
        report.put("commit", measurement.provenance().commit());
        report.put("profile_hash", measurement.provenance().profileHash());
        report.put("profile_name", measurement.provenance().profileName());
        report.put("excluded", measurement.provenance().excluded());
        report.put("files", measurement.quality().files());
        report.put("skipped", measurement.quality().skipped());
        report.put("skipped_ratio", rounded(measurement.quality().skippedRatio()));
        report.put("reliable", measurement.quality().reliable());
        report.put("components", IntStream.range(0, measurement.components().size())
                .mapToObj(index -> component(measurement.components().get(index), score.components().get(index)))
                .toList());
        report.put(SCORE, score(score));
        report.put("most_using", ClassUse.mostUsing(measurement, maxima).stream().map(JsonReport::classUse).toList());
        report.put("most_used", ClassUse.mostUsed(measurement, maxima).stream().map(JsonReport::classUse).toList());
        report.put("data_quality", Map.of(
                UNRESOLVED_REFERENCES, rounded(measurement.quality().unresolvedReferences()),
                "largest_scc_share", rounded(measurement.quality().largestSccShare())));
        try {
            return writer.writeValueAsString(report) + "\n";
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("cannot write report.json", e);
        }
    }

    private static Map<String, Object> classUse(ClassUse use) {
        final Map<String, Object> json = new LinkedHashMap<>();
        json.put(NAME, use.name());
        json.put("component", use.component());
        json.put("count", use.count());
        json.put("maximum", rounded(use.maximum()));
        json.put(SCORE, rounded(use.score()));
        json.put("mixes_ways", use.mixesWays());
        json.put("crosses_ways", use.crossesWays());
        return json;
    }

    static Map<String, Object> score(ProjectScore score) {
        final Map<String, Object> json = new LinkedHashMap<>();
        json.put("mode", score.mode().key());
        json.put(VALUE, rounded(score.value()));
        json.put("worst", rounded(score.worst()));
        json.put("worst_component", score.worstComponent());
        json.put("worst_measure", score.worstMeasure());
        json.put("mean", rounded(score.mean()));
        return json;
    }

    private static Map<String, Object> component(ComponentMeasures component, ComponentScore score) {
        final Map<String, Object> json = component(component);
        json.put(SCORE, rounded(score.score()));
        return json;
    }

    /** The measures of a component, without its score. */
    static Map<String, Object> component(ComponentMeasures component) {
        final Map<String, Object> json = new LinkedHashMap<>();
        json.put(NAME, component.name());
        json.put("group", component.group());
        json.put("module", component.module());
        json.put("size", Map.of("lines", component.size().lines(), TYPES, component.size().types()));
        json.put("paradigm_mix", component.paradigmMix().stream().map(JsonReport::mix).toList());
        json.put("suppressions", suppressions(component.suppressions()));
        json.put("degree", degree(component.degree()));
        json.put("reach", reach(component.reach()));
        json.put(UNRESOLVED_REFERENCES, rounded(component.unresolvedReferences()));
        json.put("cross_family_reach", component.crossFamilyReach().stream().map(JsonReport::crossFamily).toList());
        return json;
    }

    private static Map<String, Object> crossFamily(CrossFamily crossFamily) {
        final Map<String, Object> json = new LinkedHashMap<>();
        json.put(CONCERN, crossFamily.concern());
        json.put("share", rounded(crossFamily.share()));
        json.put("edge_share", rounded(crossFamily.edgeShare()));
        return json;
    }

    private static Map<String, Object> degree(Degree degree) {
        final Map<String, Object> json = new LinkedHashMap<>();
        json.put("fan_out_p90", degree.fanOutP90());
        json.put("fan_out_max", degree.fanOutMax());
        json.put("fan_in_p90", degree.fanInP90());
        json.put("hub_candidates", degree.hubCandidates());
        return json;
    }

    private static Map<String, Object> reach(Reach reach) {
        final Map<String, Object> json = new LinkedHashMap<>();
        json.put("p90", reach.p90());
        json.put("p90_normalized", rounded(reach.p90Normalized()));
        return json;
    }

    private static Map<String, Object> suppressions(Suppressions suppressions) {
        final Map<String, Object> json = new LinkedHashMap<>();
        json.put("per_kloc", rounded(suppressions.perKloc()));
        json.put("by_kind", suppressions.byKind());
        return json;
    }

    private static Map<String, Object> mix(MixRow row) {
        final Map<String, Object> json = new LinkedHashMap<>();
        json.put("role", row.role());
        json.put(CONCERN, row.concern());
        json.put(TYPES, row.types());
        json.put("shares", row.shares().entrySet().stream()
                .collect(Collectors.toMap(Map.Entry::getKey, share -> rounded(share.getValue()))));
        json.put("entropy_bits", rounded(row.entropyBits()));
        json.put("effective_families", rounded(row.effectiveFamilies()));
        json.put("normalized_entropy", rounded(row.normalizedEntropy()));
        json.put("coverage", rounded(row.coverage()));
        json.put("below_floor", row.belowFloor());
        json.put("mixing_points", row.mixingPoints());
        json.put("out_of_role_usage", row.outOfRoleUsage());
        json.put("intentional", row.intentional());
        return json;
    }

    /** A figure rounded half-even to 4 decimals; null stays null. */
    static Double rounded(Double figure) {
        return figure == null ? null : Stats.rounded(figure);
    }
}
