package tech.konnek.coherence.modules.reports.internal;

import tech.konnek.coherence.modules.check.*;
import tech.konnek.coherence.modules.reports.internal.Tables.Cell;

import java.util.*;
import java.util.stream.IntStream;

/** The two class lists of {@code index.html}: the classes that use the most and those used by the most. */
final class ClassListsSection {

    private static final String NO_USE = "<p>No class uses another project class</p>";

    List<String> of(List<ClassUse> using, List<ClassUse> used) {
        final List<String> section = new ArrayList<>(list("Uses the most classes", "Fan-out", Measure.FAN_OUT_P90,
                using));
        section.addAll(list("Used by the most classes", "Fan-in", Measure.FAN_IN_P90, used));
        return section;
    }

    private static List<String> list(String heading, String count, Measure measure, List<ClassUse> classes) {
        final String title = "<h2>%s</h2>".formatted(heading);
        if (classes.isEmpty()) {
            return List.of(title, NO_USE);
        }
        final List<String> section = new ArrayList<>(List.of(title, "<table>", Tables.head("Rank", "Class",
                "Component", count, "Value / maximum", "Class score", "Mixes ways", "Crosses ways")));
        IntStream.range(0, classes.size()).mapToObj(index -> row(index + 1, classes.get(index), measure))
                .forEach(section::add);
        section.add("</table>");
        return section;
    }

    private static String row(int rank, ClassUse use, Measure measure) {
        return Tables.row(Cell.of(String.valueOf(rank)), Cell.of(Tables.name(use.name())),
                Cell.of(Tables.name(use.component())), Cell.of(String.valueOf(use.count())),
                valueOverMaximum(use, measure), score(use), Cell.of(yesNo(use.mixesWays())),
                Cell.of(yesNo(use.crossesWays())));
    }

    private static Cell valueOverMaximum(ClassUse use, Measure measure) {
        if (use.maximum() == null) {
            return Cell.of(String.valueOf(use.count()));
        }
        return new Cell("%d %s %s".formatted(use.count(), use.count() > use.maximum() ? "&gt;" : "&lt;=",
                measure.show(use.maximum())), Standing.of(use.count(), use.maximum()));
    }

    private static Cell score(ClassUse use) {
        if (use.score() == null) {
            return Cell.of("n/a");
        }
        return new Cell(String.format(Locale.ROOT, "%.2f", use.score()), Standing.ofScore(use.score()));
    }

    private static String yesNo(boolean flag) {
        return flag ? "yes" : "no";
    }
}
