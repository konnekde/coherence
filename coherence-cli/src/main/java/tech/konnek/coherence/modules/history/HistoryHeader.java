package tech.konnek.coherence.modules.history;

/** The first progress line: "40 samples, every 100 changes" or "55 samples, one per week". */
public record HistoryHeader(int samples, Sampling sampling) {

    @Override
    public String toString() {
        return switch (sampling) {
            case Sampling.EveryChanges changes -> "%d samples, every %d changes".formatted(samples, changes.every());
            case Sampling.ByPeriod byPeriod -> "%d samples, one per %s".formatted(samples, byPeriod.period().key());
        };
    }
}
