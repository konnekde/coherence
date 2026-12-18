package tech.konnek.coherence.modules.reports.internal;

import tech.konnek.coherence.modules.validation.*;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectWriter;

import java.util.*;

/** {@code validation.json}: every object lists its keys in sorted order, and no time is written. */
public final class ValidationJson implements ValidationFile {

    static final int SCHEMA_VERSION = 1;

    private final ObjectWriter writer = JsonReport.sortedWriter();

    @Override
    public String name() {
        return "validation.json";
    }

    @Override
    public String render(ValidationResult validation) {
        final Map<String, Object> json = new LinkedHashMap<>();
        json.put("schema_version", SCHEMA_VERSION);
        json.put("repository", validation.repository());
        json.put("profile_hash", validation.profileHash());
        json.put("measures", validation.measures().stream().map(ValidationJson::measure).toList());
        try {
            return writer.writeValueAsString(json) + "\n";
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("cannot write validation.json", e);
        }
    }

    private static Map<String, Object> measure(MeasureVerdict measure) {
        final Map<String, Object> json = new LinkedHashMap<>();
        json.put("measure", measure.measure());
        json.put("n", measure.n());
        json.put("proxies", measure.proxies().stream().map(ValidationJson::proxy).toList());
        json.put("cross_sectional", measure.crossSectional().label());
        json.put("longitudinal", measure.longitudinal() == null ? null : measure.longitudinal().label());
        return json;
    }

    private static Map<String, Object> proxy(ProxyResult proxy) {
        final Map<String, Object> json = new LinkedHashMap<>();
        json.put("proxy", proxy.proxy());
        json.put("partial_rho", JsonReport.rounded(proxy.partialRho()));
        json.put("ci_low", JsonReport.rounded(proxy.ciLow()));
        json.put("ci_high", JsonReport.rounded(proxy.ciHigh()));
        json.put("unavailable_reason", proxy.unavailableReason());
        return json;
    }
}
