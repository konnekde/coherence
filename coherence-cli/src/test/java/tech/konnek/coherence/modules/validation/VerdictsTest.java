package tech.konnek.coherence.modules.validation;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;

import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.params.provider.Arguments.arguments;

class VerdictsTest {

    private static ProxyResult excludingZero(double rho) {
        return new ProxyResult("proxy", rho, rho - 0.2, rho + 0.2, null);
    }

    private static ProxyResult includingZero(double rho) {
        return new ProxyResult("proxy", rho, -0.3, 0.6, null);
    }

    private static ProxyResult withoutInterval(double rho) {
        return new ProxyResult("proxy", rho, null, null, null);
    }

    private static ProxyResult unavailable() {
        return new ProxyResult("proxy", null, null, null, "fewer than 60% of the subjects follow Conventional Commits");
    }

    private static Verdict verdict(Verdict.Outcome outcome) {
        return new Verdict(outcome, false);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource
    void the_verdict_follows_the_partial_rho_and_the_interval_of_each_available_proxy(String label, int n,
            List<ProxyResult> proxies, Verdict expected) {
        assertEquals(expected, Verdict.of(n, proxies));
    }

    static Stream<Arguments> the_verdict_follows_the_partial_rho_and_the_interval_of_each_available_proxy() {
        return Stream.of(
                arguments("both 0.90 with intervals excluding 0 at n 8: supported", 8,
                        List.of(excludingZero(0.9), excludingZero(0.9)), verdict(Verdict.Outcome.SUPPORTED)),
                arguments("0.45 and 0.10, the second with an interval including 0: weak", 12,
                        List.of(excludingZero(0.45), includingZero(0.10)), verdict(Verdict.Outcome.WEAK)),
                arguments("0.45 and -0.40, both intervals excluding 0: weak, the signs differ", 12,
                        List.of(excludingZero(0.45), excludingZero(-0.40)), verdict(Verdict.Outcome.WEAK)),
                arguments("-0.45 and -0.40, both intervals excluding 0: contradicted", 12,
                        List.of(excludingZero(-0.45), excludingZero(-0.40)), verdict(Verdict.Outcome.CONTRADICTED)),
                arguments("0.10 and 0.05, both intervals including 0: unsupported", 12,
                        List.of(includingZero(0.10), includingZero(0.05)), verdict(Verdict.Outcome.UNSUPPORTED)),
                arguments("0.90 and 0.90 at n 7: insufficient data", 7,
                        List.of(excludingZero(0.9), excludingZero(0.9)), verdict(Verdict.Outcome.INSUFFICIENT_DATA)),
                arguments("0.45 and an unavailable proxy: supported, based on 1 proxy", 12,
                        List.of(excludingZero(0.45), unavailable()), new Verdict(Verdict.Outcome.SUPPORTED, true)),
                arguments("0.45 without an interval and 0.40 excluding 0: weak, a missing interval misses the bar",
                        12, List.of(withoutInterval(0.45), excludingZero(0.40)), verdict(Verdict.Outcome.WEAK)),
                arguments("0.90 and 0.90 without an interval: unsupported", 12,
                        List.of(withoutInterval(0.9), withoutInterval(0.9)), verdict(Verdict.Outcome.UNSUPPORTED)),
                arguments("no proxy available because the measure has no variance: insufficient data", 12,
                        List.of(unavailable(), unavailable()), verdict(Verdict.Outcome.INSUFFICIENT_DATA)));
    }

    @Test
    void a_verdict_based_on_one_proxy_says_so_in_its_label() {
        assertEquals("supported, based on 1 proxy", new Verdict(Verdict.Outcome.SUPPORTED, true).label());
        assertEquals("weak", new Verdict(Verdict.Outcome.WEAK, false).label());
    }
}
