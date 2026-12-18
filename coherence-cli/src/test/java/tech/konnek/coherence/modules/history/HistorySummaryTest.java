package tech.konnek.coherence.modules.history;

import tech.konnek.coherence.*;
import tech.konnek.coherence.modules.measure.ComponentMeasures;

import org.junit.jupiter.api.Test;

import java.util.*;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HistorySummaryTest {

    private static final ComponentMeasures ORDERS = MeasuredComponents.component(HistoryFixtures.ORDERS, 1000, 4.0);

    private static Migration migration(int patience, String family, MigrationState state) {
        return new Migration(patience, HistoryFixtures.ORDERS, "database", family, state, 100,
                InMemoryGitRepository.commit(100), List.of(30.0, 30.0));
    }

    @Test
    void forty_samples_with_one_empty_count_39_ok_1_empty_and_the_stalled_and_open_switches_at_patience_3() {
        final List<Sample> samples = new ArrayList<>(IntStream.rangeClosed(1, 40).mapToObj(ordinal -> ordinal == 7
                ? HistoryFixtures.empty(ordinal) : HistoryFixtures.ok(ordinal, true, 1.0, 0.5, ORDERS)).toList());
        final List<Migration> migrations = List.of(migration(3, "a", MigrationState.STALLED),
                migration(3, "b", MigrationState.STALLED), migration(3, "c", MigrationState.STALLED),
                migration(3, "d", MigrationState.OPEN), migration(3, "e", MigrationState.OPEN),
                migration(2, "f", MigrationState.STALLED), migration(5, "g", MigrationState.OPEN));

        final HistoryResult history = HistoryFixtures.history(samples, migrations, List.of());

        assertEquals("40 samples (39 ok, 1 empty), 3 stalled, 2 open", HistorySummary.of(history).toString());
    }
}
