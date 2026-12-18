package tech.konnek.coherence.modules.check;

import tech.konnek.coherence.utils.Stats;

import java.math.BigDecimal;

/**
 * Where a value stands against its maximum: within, near (from 80% of it up to it) or over. The {@code key} names it in
 * the output and the {@code notice} says it in words, for the reader who is not helped by a colour.
 */
public enum Standing {

    WITHIN("", ""),
    NEAR("near", "near the maximum"),
    OVER("over", "over the maximum");

    private static final BigDecimal NEAR_FROM = new BigDecimal("0.8");

    private final String key;

    private final String notice;

    Standing(String key, String notice) {
        this.key = key;
        this.notice = notice;
    }

    public String key() {
        return key;
    }

    public String notice() {
        return notice;
    }

    /** Near is judged on the decimals as written, so that 0.56 against 0.7 is exactly 80% whatever the binary. */
    public static Standing of(double value, double maximum) {
        if (value > maximum) {
            return OVER;
        }
        if (BigDecimal.valueOf(value).compareTo(BigDecimal.valueOf(maximum).multiply(NEAR_FROM)) >= 0) {
            return NEAR;
        }
        return WITHIN;
    }

    /** A score is a ratio to a maximum of 1, compared after the 4 decimals report.json keeps. */
    public static Standing ofScore(double score) {
        return of(Stats.rounded(score), 1.0);
    }
}
