package tech.konnek.coherence.modules.check;

import java.math.BigDecimal;
import java.util.*;
import java.util.function.DoubleFunction;

/** A measure that can have a maximum: its key in coherence.json, how the output calls it and writes its figures. */
public enum Measure {

    NORMALIZED_ENTROPY("normalized_entropy", "normalized entropy", Measure::twoDecimals),
    SUPPRESSIONS_PER_KLOC("suppressions_per_kloc", "suppressions per 1000 lines", Measure::twoDecimals),
    FAN_OUT_P90("fan_out_p90", "fan-out p90", Measure::plain),
    FAN_IN_P90("fan_in_p90", "fan-in p90", Measure::plain),
    REACH_P90_NORMALIZED("reach_p90_normalized", "reach p90 normalized", Measure::twoDecimals),
    CROSS_FAMILY_REACH("cross_family_reach", "cross-family reach", Measure::twoDecimals);

    private final String key;

    private final String label;

    private final DoubleFunction<String> format;

    Measure(String key, String label, DoubleFunction<String> format) {
        this.key = key;
        this.label = label;
        this.format = format;
    }

    public String key() {
        return key;
    }

    public String label() {
        return label;
    }

    /** A value or maximum of this measure as the output writes it. */
    public String show(double figure) {
        return format.apply(figure);
    }

    /** The measure with this key in coherence.json. */
    public static Measure named(String key) {
        return Arrays.stream(values()).filter(measure -> measure.key.equals(key)).findFirst().orElseThrow();
    }

    private static String twoDecimals(double figure) {
        return String.format(Locale.ROOT, "%.2f", figure);
    }

    private static String plain(double figure) {
        return BigDecimal.valueOf(figure).stripTrailingZeros().toPlainString();
    }
}
