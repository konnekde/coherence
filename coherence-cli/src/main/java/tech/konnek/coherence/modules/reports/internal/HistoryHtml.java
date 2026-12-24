package tech.konnek.coherence.modules.reports.internal;

import tech.konnek.coherence.modules.change.SpreadWindow;
import tech.konnek.coherence.modules.check.ComponentScore;
import tech.konnek.coherence.modules.history.*;
import tech.konnek.coherence.modules.reports.internal.Tables.Cell;

import java.util.*;
import java.util.stream.*;

/** {@code history.html}: one self-contained page with no time on it, so that one history gives one page. */
public final class HistoryHtml implements HistoryFile {

    private static final String NO_DATA = "n/a";

    private static final String CHANGES = "Changes";

    private static final String NEWLINE = "\n";

    private static final String LIST = "<ul>";

    private static final String LIST_END = "</ul>";

    private static final String TABLE = "<table>";

    private static final String TABLE_END = "</table>";

    private static final String ITEM_END = "</li>";

    private final SortScript sortScript;

    public HistoryHtml(SortScript sortScript) {
        this.sortScript = sortScript;
    }

    @Override
    public String name() {
        return "history.html";
    }

    @Override
    public String render(HistoryResult history) {
        final List<String> page = new ArrayList<>(List.of(
                "<!DOCTYPE html>",
                "<html lang=\"en\">",
                "<head>",
                "<meta charset=\"utf-8\">",
                "<title>Coherence history " + history.repository() + "</title>",
                StyleSheet.LINK,
                "</head>",
                "<body>"));
        page.addAll(Credit.HEADER);
        page.addAll(List.of("<h1>Coherence history</h1>",
                LIST,
                "<li>repository: " + history.repository() + ITEM_END,
                "<li>profile hash: " + history.profileHash() + ITEM_END));
        sampledLine(history.sampling()).ifPresent(page::add);
        page.addAll(List.of(LIST_END,
                "<h2>Trend</h2>",
                TABLE));
        page.add(Tables.head(Stream.concat(Stream.of("Score"), history.samples().stream()
                .map(HistoryHtml::column)).toArray(String[]::new)));
        page.add(row("Project (worst / mean)", history.samples().stream().map(HistoryHtml::projectScore)));
        components(history).forEach(component -> page.add(row(Tables.name(component), history.samples().stream()
                .map(sample -> componentScore(sample, component)))));
        page.addAll(List.of(TABLE_END, "<h2>Migrations (patience %d)</h2>".formatted(Migration.HEADLINE_PATIENCE),
                LIST));
        headline(history).map(migration -> "<li>" + migrationText(history, migration) + ITEM_END).forEach(page::add);
        page.addAll(List.of(LIST_END,
                "<h2>Change spread (components a change touched; higher means wider)</h2>", TABLE,
                Tables.head(spreadHead(history.sampling()), "Median", "p90", "Churn", "Outliers")));
        history.spread().stream().map(HistoryHtml::spreadRow).forEach(page::add);
        page.addAll(List.of(TABLE_END, "<h2>Skipped samples</h2>", LIST));
        history.samples().stream().filter(sample -> skippedBecause(sample) != null)
                .map(sample -> "<li>%s: %s</li>".formatted(skipped(sample), skippedBecause(sample)))
                .forEach(page::add);
        page.add(LIST_END);
        page.addAll(Credit.FOOTER);
        page.addAll(sortScript.lines());
        page.addAll(List.of("</body>", "</html>"));
        return String.join(NEWLINE, page) + NEWLINE;
    }

    private static String spreadHead(Sampling sampling) {
        return switch (sampling) {
            case null -> CHANGES;
            case Sampling.EveryChanges changes -> CHANGES;
            case Sampling.ByPeriod byPeriod -> "Period";
        };
    }

    private static String skipped(Sample sample) {
        return sample.period() == null ? "change %d".formatted(sample.ordinal())
                : "%s (change %d)".formatted(sample.period(), sample.ordinal());
    }

    private static String column(Sample sample) {
        return sample.period() == null ? "#%d".formatted(sample.ordinal()) : sample.period();
    }

    private static Optional<String> sampledLine(Sampling sampling) {
        return switch (sampling) {
            case null -> Optional.empty();
            case Sampling.EveryChanges changes -> Optional.of("<li>sampled: every %d changes</li>".formatted(
                    changes.every()));
            case Sampling.ByPeriod byPeriod -> Optional.of("<li>sampled: the last change of every %s</li>".formatted(
                    byPeriod.period().key()));
        };
    }

    private static String row(String label, Stream<String> cells) {
        return Tables.row(Stream.concat(Stream.of(label), cells).toArray(String[]::new));
    }

    private static String spreadRow(SpreadWindow window) {
        return Tables.row(rowLabel(window), Cell.of(Objects.toString(window.median(), NO_DATA)),
                Cell.of(Objects.toString(window.p90(), NO_DATA)),
                Cell.of(String.format(Locale.ROOT, "%,d", window.churn())),
                Cell.of("%d%s".formatted(window.outliers(), window.partial() ? " (partial)" : "")));
    }

    private static Cell rowLabel(SpreadWindow window) {
        return window.period() == null ? Cell.of("%d-%d".formatted(window.fromOrdinal(), window.toOrdinal()))
                : Cell.sortedBy(String.valueOf(window.toOrdinal()), window.period());
    }

    private static String projectScore(Sample sample) {
        return sample.score() == null || sample.score().worst() == null ? NO_DATA
                : "%s / %s".formatted(decimal(sample.score().worst()), decimal(sample.score().mean()));
    }

    private static String componentScore(Sample sample, String component) {
        return sample.score() == null ? NO_DATA : sample.score().components().stream()
                .filter(score -> score.component().equals(component)).map(ComponentScore::score)
                .filter(Objects::nonNull).findFirst().map(HistoryHtml::decimal).orElse(NO_DATA);
    }

    private static List<String> components(HistoryResult history) {
        return history.samples().stream().flatMap(sample -> sample.components().stream())
                .map(component -> component.name()).distinct().sorted().toList();
    }

    private static Stream<Migration> headline(HistoryResult history) {
        return history.migrations().stream().filter(migration -> migration.patience() == Migration.HEADLINE_PATIENCE
                && migration.state() != MigrationState.STABLE_PLURALITY)
                .sorted(Comparator.comparing(Migration::state));
    }

    private static String migrationText(HistoryResult history, Migration migration) {
        final String state = migration.state() == MigrationState.STALLED
                ? "stalled since change #%d".formatted(migration.sinceOrdinal()) : migration.state().label();
        final String also = history.migrations().stream()
                .filter(other -> other.patience() != migration.patience() && other.state() == migration.state()
                        && other.component().equals(migration.component())
                        && other.concern().equals(migration.concern()) && other.family().equals(migration.family()))
                .map(other -> String.valueOf(other.patience())).collect(Collectors.joining(", "));
        return "%s / %s / %s   %s   %d%%%s".formatted(migration.component(), migration.concern(), migration.family(),
                state, Math.round(migration.shares().get(migration.shares().size() - 1)),
                also.isEmpty() ? "" : "  also at " + also);
    }

    private static String skippedBecause(Sample sample) {
        return switch (sample.status()) {
            case EMPTY -> "empty";
            case FAILED -> "failed: " + sample.reason();
            case OK -> sample.reliable() ? null : "not reliable";
        };
    }

    private static String decimal(Double figure) {
        return String.format(Locale.ROOT, "%.2f", figure);
    }
}
