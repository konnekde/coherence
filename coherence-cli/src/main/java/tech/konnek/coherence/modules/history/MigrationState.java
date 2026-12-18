package tech.konnek.coherence.modules.history;

import java.util.Arrays;

/** Where a switch between ways stands, in the order the page lists them: the one to finish first leads. */
public enum MigrationState {

    STALLED("stalled"),
    OPEN("open"),
    STABLE_PLURALITY("stable plurality");

    private final String label;

    MigrationState(String label) {
        this.label = label;
    }

    /**
     * The state written with this word.
     *
     * @throws IllegalArgumentException when no state has it
     */
    public static MigrationState named(String label) {
        return Arrays.stream(values()).filter(state -> state.label.equals(label)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("a migration is stalled, open or stable plurality: "
                        + label));
    }

    /** The word the history files use. */
    public String label() {
        return label;
    }
}
