package tech.konnek.coherence.modules.history;

import java.util.Locale;

/** What a history comes to, in the line a run ends with: the samples by status and the switches at patience 3. */
public record HistorySummary(int samples, int ok, int empty, int stalled, int open) {

    public static HistorySummary of(HistoryResult history) {
        return new HistorySummary(history.samples().size(), count(history, SampleStatus.OK),
                count(history, SampleStatus.EMPTY), count(history, MigrationState.STALLED),
                count(history, MigrationState.OPEN));
    }

    private static int count(HistoryResult history, SampleStatus status) {
        return (int) history.samples().stream().filter(sample -> sample.status() == status).count();
    }

    private static int count(HistoryResult history, MigrationState state) {
        return (int) history.migrations().stream()
                .filter(migration -> migration.patience() == Migration.HEADLINE_PATIENCE && migration.state() == state)
                .count();
    }

    @Override
    public String toString() {
        return String.format(Locale.ROOT, "%d samples (%d ok, %d empty), %d stalled, %d open", samples, ok, empty,
                stalled, open);
    }
}
