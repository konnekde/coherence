package tech.konnek.coherence.modules.validation;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ValidationResultTest {

    private static MeasureVerdict across(Verdict.Outcome outcome) {
        return new MeasureVerdict("size", 12, List.of(), new Verdict(outcome, false), null);
    }

    @Test
    void the_summary_line_counts_each_verdict_across_components() {
        final List<MeasureVerdict> measures = Stream.of(
                Verdict.Outcome.SUPPORTED, Verdict.Outcome.SUPPORTED, Verdict.Outcome.WEAK,
                Verdict.Outcome.UNSUPPORTED, Verdict.Outcome.UNSUPPORTED, Verdict.Outcome.UNSUPPORTED,
                Verdict.Outcome.UNSUPPORTED, Verdict.Outcome.INSUFFICIENT_DATA).map(ValidationResultTest::across)
                .toList();

        assertEquals("8 measures: 2 supported, 1 weak, 4 unsupported, 1 insufficient data",
                new ValidationResult("shop-backend", "sha256:0", measures).summary());
    }

    @Test
    void the_summary_line_adds_the_contradicted_measures_when_there_are_any_so_that_the_counts_add_up() {
        final List<MeasureVerdict> measures = List.of(across(Verdict.Outcome.CONTRADICTED),
                across(Verdict.Outcome.SUPPORTED));

        assertEquals("2 measures: 1 supported, 0 weak, 0 unsupported, 0 insufficient data, 1 contradicted",
                new ValidationResult("shop-backend", "sha256:0", measures).summary());
    }
}
