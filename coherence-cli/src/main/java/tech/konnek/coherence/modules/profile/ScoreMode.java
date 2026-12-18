package tech.konnek.coherence.modules.profile;

import java.util.Arrays;

/** Which of the two project figures the check holds to 1.00: the worst component or the line-weighted mean. */
public enum ScoreMode {

    WORST("worst"),
    MEAN("mean");

    private final String key;

    ScoreMode(String key) {
        this.key = key;
    }

    /** The word for this mode in coherence.json and in the output. */
    public String key() {
        return key;
    }

    /**
     * The mode written with this key.
     *
     * @throws IllegalArgumentException when no mode has it
     */
    public static ScoreMode named(String key) {
        return Arrays.stream(values()).filter(mode -> mode.key.equals(key)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("a score mode is worst or mean: " + key));
    }
}
