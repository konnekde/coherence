package tech.konnek.coherence.modules.change;

/**
 * The change spread of the changes {@code fromOrdinal} to {@code toOrdinal}: the median and nearest-rank 90th
 * percentile of the components a change touched (null when no change of the window touched a main source), the lines
 * added and deleted in main sources, whether the window is the shorter last one, and how many changes touched more
 * components than the profile's limit. {@code period} is the window's label, null for a window of N changes; a period
 * window runs from the lowest to the highest ordinal of its changes, and only the last one is partial.
 */
public record SpreadWindow(int fromOrdinal, int toOrdinal, String period, Integer median, Integer p90, int churn,
                           boolean partial, int outliers) {
}
