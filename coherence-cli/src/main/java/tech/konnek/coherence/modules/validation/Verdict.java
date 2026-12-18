package tech.konnek.coherence.modules.validation;

import java.util.List;

/** What a measure comes to: how it stands against the proxies for costly change. */
public record Verdict(Outcome outcome, boolean basedOnOneProxy) {

    private static final double MIN_RHO = 0.3;

    private static final int MIN_N = 8;

    /** The verdict on a measure with {@code n} values, from how each proxy goes with it. */
    public static Verdict of(int n, List<ProxyResult> proxies) {
        final List<ProxyResult> available = proxies.stream().filter(proxy -> proxy.unavailableReason() == null)
                .toList();
        if (n < MIN_N || available.isEmpty()) {
            return new Verdict(Outcome.INSUFFICIENT_DATA, false);
        }
        return fromAvailable(available);
    }

    private static Verdict fromAvailable(List<ProxyResult> available) {
        final long rising = available.stream().filter(Verdict::rises).count();
        final long falling = available.stream().filter(Verdict::falls).count();
        if (rising == available.size()) {
            return new Verdict(Outcome.SUPPORTED, available.size() == 1);
        }
        if (falling == available.size()) {
            return new Verdict(Outcome.CONTRADICTED, false);
        }
        return new Verdict(rising + falling > 0 ? Outcome.WEAK : Outcome.UNSUPPORTED, false);
    }

    /** The words the files use: the outcome, and "based on 1 proxy" when only one proxy could speak. */
    public String label() {
        return basedOnOneProxy ? outcome.label() + ", based on 1 proxy" : outcome.label();
    }

    /** A proxy with no interval misses the bar, however high its rho. */
    private static boolean rises(ProxyResult proxy) {
        return proxy.ciLow() != null && proxy.partialRho() >= MIN_RHO && proxy.ciLow() > 0;
    }

    private static boolean falls(ProxyResult proxy) {
        return proxy.ciHigh() != null && proxy.partialRho() <= -MIN_RHO && proxy.ciHigh() < 0;
    }

    /** The outcomes, as the files word them. */
    public enum Outcome {
        SUPPORTED("supported"),
        CONTRADICTED("contradicted"),
        WEAK("weak"),
        UNSUPPORTED("unsupported"),
        INSUFFICIENT_DATA("insufficient data");

        private final String label;

        Outcome(String label) {
            this.label = label;
        }

        /** The word the files use. */
        public String label() {
            return label;
        }
    }
}
