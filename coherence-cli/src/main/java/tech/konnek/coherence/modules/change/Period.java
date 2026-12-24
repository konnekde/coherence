package tech.konnek.coherence.modules.change;

import tech.konnek.coherence.modules.git.ChangeUnit;

import java.time.*;
import java.time.temporal.IsoFields;
import java.util.*;
import java.util.stream.Collectors;

/** A calendar stretch, in UTC, that a history samples once and reads one change-spread window over. */
public enum Period {

    DAY("day"),
    WEEK("week"),
    MONTH("month");

    private final String key;

    Period(String key) {
        this.key = key;
    }

    /**
     * The period that {@code key} names, "day", "week" or "month".
     *
     * @throws IllegalArgumentException for any other text, null included
     */
    public static Period named(String key) {
        return Arrays.stream(values()).filter(period -> period.key.equals(key)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("a period is day, week or month: " + key));
    }

    /** "day", "week" or "month". */
    public String key() {
        return key;
    }

    /** The name of the period {@code instant} falls in: "2026-03-30", "2026-W14" or "2026-03". */
    public String label(Instant instant) {
        final LocalDate date = instant.atOffset(ZoneOffset.UTC).toLocalDate();
        return switch (this) {
            case DAY -> date.toString();
            case WEEK -> "%04d-W%02d".formatted(date.get(IsoFields.WEEK_BASED_YEAR),
                    date.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR));
            case MONTH -> YearMonth.from(date).toString();
        };
    }

    /**
     * {@code units} grouped by the label of their committer date, each group in ordinal order; the groups ordered
     * by their highest ordinal, so the last group holds the last unit.
     */
    public SequencedMap<String, List<ChangeUnit>> groups(List<ChangeUnit> units) {
        final Map<String, List<ChangeUnit>> byLabel = units.stream()
                .collect(Collectors.groupingBy(unit -> label(unit.committed()), LinkedHashMap::new,
                        Collectors.toList()));
        final SequencedMap<String, List<ChangeUnit>> groups = new LinkedHashMap<>();
        byLabel.entrySet().stream().sorted(Comparator.comparingInt(group -> group.getValue().getLast().ordinal()))
                .forEach(group -> groups.put(group.getKey(), group.getValue()));
        return groups;
    }
}
