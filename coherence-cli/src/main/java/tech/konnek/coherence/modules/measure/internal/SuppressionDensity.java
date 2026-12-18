package tech.konnek.coherence.modules.measure.internal;

import tech.konnek.coherence.modules.measure.Suppressions;
import tech.konnek.coherence.modules.profile.SuppressionMarkers;
import tech.konnek.coherence.modules.snapshot.*;

import java.util.*;

/** How many suppressed lint rules one component holds, per 1000 lines and by kind. */
final class SuppressionDensity {

    private static final double KLOC = 1000.0;

    private SuppressionDensity() {
    }

    static Suppressions of(List<ParsedFile> files, SuppressionMarkers markers) {
        final List<ParsedType> types = files.stream().flatMap(file -> file.types().stream()).toList();
        final Map<String, Integer> byKind = byKind(types, markers);
        return new Suppressions(perKloc(total(byKind), files.stream().mapToInt(ParsedFile::lines).sum()), byKind);
    }

    /** One type's suppressions per 1000 of the lines of its own declaration. */
    static Double perKloc(ParsedType type, SuppressionMarkers markers) {
        return perKloc(total(byKind(List.of(type), markers)), type.lines());
    }

    private static Map<String, Integer> byKind(List<ParsedType> types, SuppressionMarkers markers) {
        final Map<String, Integer> byKind = new LinkedHashMap<>();
        for (final String marker : markers.markers()) {
            final int count = SuppressionMarkers.SUPPRESS_WARNINGS.equals(marker)
                    ? types.stream().mapToInt(ParsedType::warningsSuppressed).sum()
                    : (int) types.stream().flatMap(type -> type.comments().stream())
                            .filter(comment -> comment.contains(marker)).count();
            if (count > 0) {
                byKind.put(kind(marker), count);
            }
        }
        return byKind;
    }

    private static int total(Map<String, Integer> byKind) {
        return byKind.values().stream().mapToInt(Integer::intValue).sum();
    }

    private static Double perKloc(int total, int lines) {
        return lines == 0 ? null : total * KLOC / lines;
    }

    /** A marker as a key of the report: camel case and punctuation become snake case, as in suppress_warnings. */
    private static String kind(String marker) {
        return marker.replaceAll("([a-z])([A-Z])", "$1_$2").replaceAll("[^A-Za-z0-9]+", "_").toLowerCase(Locale.ROOT);
    }
}
