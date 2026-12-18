package tech.konnek.coherence.modules.change;

/**
 * The change spread of the changes {@code fromOrdinal} to {@code toOrdinal}: the median and nearest-rank 90th
 * percentile of the components a change touched (null when no change of the window touched a main source), the lines
 * added and deleted in main sources, whether the window is the shorter last one, and how many changes touched more
 * components than the profile's limit.
 */
public record SpreadWindow(int fromOrdinal, int toOrdinal, Integer median, Integer p90, int churn, boolean partial,
                           int outliers) {
}
