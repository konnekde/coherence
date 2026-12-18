package tech.konnek.coherence.modules.history;

import java.util.Arrays;

/** What became of one sample: measured, without any Java source, or not measurable at all. */
public enum SampleStatus {

    OK("ok"),
    EMPTY("empty"),
    FAILED("failed");

    private final String label;

    SampleStatus(String label) {
        this.label = label;
    }

    /**
     * The status written with this word.
     *
     * @throws IllegalArgumentException when no status has it
     */
    public static SampleStatus named(String label) {
        return Arrays.stream(values()).filter(status -> status.label.equals(label)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("a sample is ok, empty or failed: " + label));
    }

    /** The word the history files use. */
    public String label() {
        return label;
    }
}
