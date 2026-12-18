package tech.konnek.coherence.modules.validation;

import java.util.List;

/** Which measures go with costly change in one repository, as far as one history of it shows. */
public record ValidationResult(String repository, String profileHash, List<MeasureVerdict> measures) {

    public ValidationResult {
        measures = List.copyOf(measures);
    }

    /** The last line of a run: how many measures got each verdict across components. */
    public String summary() {
        final long contradicted = count(Verdict.Outcome.CONTRADICTED);
        return "%d measures: %d supported, %d weak, %d unsupported, %d insufficient data%s".formatted(measures.size(),
                count(Verdict.Outcome.SUPPORTED), count(Verdict.Outcome.WEAK), count(Verdict.Outcome.UNSUPPORTED),
                count(Verdict.Outcome.INSUFFICIENT_DATA),
                contradicted == 0 ? "" : ", %d contradicted".formatted(contradicted));
    }

    private long count(Verdict.Outcome outcome) {
        return measures.stream().filter(measure -> measure.crossSectional().outcome() == outcome).count();
    }
}
