package tech.konnek.coherence.utils;

/**
 * The 95% interval of a bootstrap and how many resamples it skipped for having no variance; the bounds are null when
 * fewer than 100 resamples were usable.
 */
public record Interval(Double low, Double high, int skipped) {
}
