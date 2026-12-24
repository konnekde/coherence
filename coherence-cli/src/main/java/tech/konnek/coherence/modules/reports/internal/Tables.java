package tech.konnek.coherence.modules.reports.internal;

import tech.konnek.coherence.modules.check.Standing;

import java.util.*;
import java.util.regex.*;
import java.util.stream.*;

/**
 * The rows of the tables of the report pages. Every header is a button the page sorts its column with; a cell that
 * holds a number or says n/a carries the key it sorts by, so that the rule is written here and not in the script. A
 * cell that stands near or over its maximum is marked, and its row takes the worst mark of its cells.
 */
final class Tables {

    private static final Set<String> NO_DATA = Set.of("n/a", "-");

    /** A number a text starts with, thousands commas allowed: 0.81 in "0.81 [0.12, 0.65]", 4,210 in "4,210". */
    private static final Pattern FIRST_NUMBER = Pattern.compile("^-?\\d[\\d,]*(\\.\\d+)?");

    private Tables() {
    }

    /** The text of a cell, where it stands against its maximum, and the key it sorts by (null: its first number). */
    record Cell(String text, Standing standing, String key) {

        Cell(String text, Standing standing) {
            this(text, standing, null);
        }

        static Cell of(String text) {
            return new Cell(text, Standing.WITHIN);
        }

        static Cell sortedBy(String key, String text) {
            return new Cell(text, Standing.WITHIN, key);
        }
    }

    /** A qualified name that may break the line after each dot, so that a long one wraps between its parts. */
    static String name(String qualified) {
        return qualified.replace(".", ".<wbr>");
    }

    static String head(String... labels) {
        return rowOf("<tr>", Arrays.stream(labels).map("<th><button type=\"button\">%s</button></th>"::formatted));
    }

    static String row(String... cells) {
        return row(Arrays.stream(cells).map(Cell::of).toArray(Cell[]::new));
    }

    static String row(Cell... cells) {
        final Standing worst = Arrays.stream(cells).map(Cell::standing).max(Comparator.naturalOrder())
                .orElse(Standing.WITHIN);
        return rowOf("<tr%s>".formatted(Marks.attribute(worst)), Arrays.stream(cells).map(Tables::cell));
    }

    private static String rowOf(String open, Stream<String> cells) {
        return cells.collect(Collectors.joining("", open, "</tr>"));
    }

    private static String cell(Cell cell) {
        return "<td%s%s>%s%s</td>".formatted(Optional.ofNullable(cell.key()).or(() -> sortKey(cell.text()))
                .map(" data-sort=\"%s\""::formatted).orElse(""), Marks.attribute(cell.standing()), cell.text(),
                Marks.notice(cell.standing()));
    }

    /** The number the text starts with, the empty key for n/a and -, which sort last, and none for other text. */
    private static Optional<String> sortKey(String text) {
        if (NO_DATA.contains(text)) {
            return Optional.of("");
        }
        final Matcher number = FIRST_NUMBER.matcher(text);
        return number.find() ? Optional.of(number.group().replace(",", "")) : Optional.empty();
    }
}
