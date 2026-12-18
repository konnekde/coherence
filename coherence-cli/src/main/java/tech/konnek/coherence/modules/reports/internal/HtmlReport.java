package tech.konnek.coherence.modules.reports.internal;

import tech.konnek.coherence.modules.check.*;
import tech.konnek.coherence.modules.measure.*;
import tech.konnek.coherence.modules.reports.internal.Tables.Cell;
import tech.konnek.coherence.utils.Stats;

import java.time.Instant;
import java.util.*;
import java.util.stream.*;

/** {@code index.html}: one self-contained page; the time it shows is the one it is given. */
public final class HtmlReport implements ReportFile {

    private static final int SHORT_SHA = 7;

    private static final int PERCENT = 100;

    private static final int MIN_TYPES = 5;

    private static final double TANGLE_ABOVE = 0.4;

    private static final String NEWLINE = "\n";

    private static final String NO_DATA = "n/a";

    private static final String COMPONENT = "Component";

    private static final String NO_MAXIMUM = "no maximum";

    private static final String LIST = "<ol>";

    private static final String END_LIST = "</ol>";

    private static final String TABLE = "<table>";

    private static final String END_TABLE = "</table>";

    private final Maxima maxima;

    private final ClassMapSection classMap = new ClassMapSection();

    private final ClassListsSection classLists = new ClassListsSection();

    private final SortScript sortScript;

    public HtmlReport(Maxima maxima, SortScript sortScript) {
        this.maxima = maxima;
        this.sortScript = sortScript;
    }

    @Override
    public String name() {
        return "index.html";
    }

    @Override
    public String render(Measurement measurement, ProjectScore score, Instant generatedAt) {
        final List<String> page = new ArrayList<>(List.of(
                "<!DOCTYPE html>",
                "<html lang=\"en\">",
                "<head>",
                "<meta charset=\"utf-8\">",
                "<title>Coherence " + measurement.provenance().repository() + "</title>",
                StyleSheet.LINK,
                "</head>",
                "<body>"));
        page.addAll(Credit.HEADER);
        page.add("<h1>Coherence</h1>");
        page.addAll(header(measurement, generatedAt));
        page.add(scoreLine(score));
        page.addAll(classLists.of(ClassUse.mostUsing(measurement, maxima), ClassUse.mostUsed(measurement, maxima)));
        page.addAll(classMap.of(measurement.typeMap()));
        page.addAll(List.of(TABLE, Tables.head(COMPONENT, "Module", "Types", "Lines", "Mixed jobs",
                "Worst normalized entropy", "Suppr/kLOC", "Fan-out", "Reach", "Cross", "Score")));
        IntStream.range(0, measurement.components().size())
                .mapToObj(index -> row(measurement.components().get(index), score.components().get(index)))
                .forEach(page::add);
        page.addAll(List.of(END_TABLE, "<h2>Paradigm mix</h2>",
                "<p>How evenly the ways of doing one job are spread over the types of a layer, as normalized"
                        + " entropy from 0 to 1; higher means more mixed.</p>",
                LIST));
        ranking(measurement).map(this::place).forEach(page::add);
        page.addAll(List.of(END_LIST, "<h2>Suppressions</h2>",
                "<p>Suppressions per 1000 lines (higher means more exceptions to the codebase's own rules)</p>",
                LIST));
        suppressionRanking(measurement).map(this::suppressed).forEach(page::add);
        page.addAll(List.of(END_LIST, "<h2>Reach (higher means a change there has to read more)</h2>"));
        page.addAll(tangleNote(measurement.quality()));
        page.addAll(List.of(TABLE,
                Tables.head(COMPONENT, "Reach p90", "normalized", "Fan-out p90", "Unresolved")));
        reachRanking(measurement).map(this::reachRow).forEach(page::add);
        page.addAll(List.of(END_TABLE,
                "<h2>Cross-family reach (higher means more readers meet two ways of one job)</h2>", TABLE,
                Tables.head(COMPONENT, "Job", "Share", "Edge share")));
        crossFamilyRanking(measurement).map(this::crossFamilyRow).forEach(page::add);
        page.addAll(List.of(END_TABLE, "<h2>Maxima</h2>", TABLE, Tables.head("Measure", "Maximum")));
        Arrays.stream(Measure.values()).map(this::maximumRow).forEach(page::add);
        page.add(END_TABLE);
        page.addAll(Credit.FOOTER);
        page.addAll(sortScript.lines());
        page.addAll(List.of("</body>", "</html>"));
        return String.join(NEWLINE, page) + NEWLINE;
    }

    private String maximumRow(Measure measure) {
        return Tables.row(measure.label(),
                maxima.maximum(measure.key()).stream().mapToObj(measure::show).findFirst().orElse(NO_MAXIMUM));
    }

    private record Crossing(String component, CrossFamily job) {
    }

    private static Stream<Crossing> crossFamilyRanking(Measurement measurement) {
        return measurement.components().stream()
                .flatMap(component -> component.crossFamilyReach().stream()
                        .map(job -> new Crossing(component.name(), job)))
                .filter(crossing -> crossing.job().share() != null)
                .sorted(Comparator.comparing((Crossing crossing) -> crossing.job().share()).reversed()
                        .thenComparing(Crossing::component).thenComparing(crossing -> crossing.job().concern()));
    }

    private String crossFamilyRow(Crossing crossing) {
        return Tables.row(Cell.of(Tables.name(crossing.component())), Cell.of(crossing.job().concern()),
                measured(Measure.CROSS_FAMILY_REACH, crossing.job().share()),
                Cell.of(decimal(crossing.job().edgeShare())));
    }

    private static Double worstCrossFamilyShare(ComponentMeasures component) {
        return component.crossFamilyReach().stream().map(CrossFamily::share).filter(Objects::nonNull)
                .max(Double::compare).orElse(null);
    }

    private Standing standing(Measure measure, Number figure) {
        if (figure == null) {
            return Standing.WITHIN;
        }
        return maxima.maximum(measure.key()).stream()
                .mapToObj(maximum -> Standing.of(Stats.rounded(figure.doubleValue()), maximum))
                .findFirst().orElse(Standing.WITHIN);
    }

    private Cell measured(Measure measure, Number figure, String text) {
        return new Cell(text, standing(measure, figure));
    }

    private Cell measured(Measure measure, Double figure) {
        return measured(measure, figure, decimal(figure));
    }

    private static List<String> tangleNote(DataQuality quality) {
        final double share = Stats.rounded(quality.largestSccShare());
        return share > TANGLE_ABOVE
                ? List.of("<p>Note: %d%% of types form one tangle; reach there mostly measures it.</p>"
                        .formatted(Math.round(share * PERCENT)))
                : List.of();
    }

    private static Stream<ComponentMeasures> reachRanking(Measurement measurement) {
        return measurement.components().stream().filter(component -> component.reach().p90() != null)
                .sorted(Comparator.comparing((ComponentMeasures component) -> component.reach().p90()).reversed()
                        .thenComparing(ComponentMeasures::name));
    }

    private String reachRow(ComponentMeasures component) {
        return Tables.row(Cell.of(Tables.name(component.name())), Cell.of(String.valueOf(component.reach().p90())),
                measured(Measure.REACH_P90_NORMALIZED, component.reach().p90Normalized()),
                measured(Measure.FAN_OUT_P90, component.degree().fanOutP90(),
                        String.valueOf(component.degree().fanOutP90())),
                Cell.of(share(component.unresolvedReferences())));
    }

    private static String share(Double figure) {
        return figure == null ? NO_DATA : percent(figure) + "%";
    }

    private static String percent(double share) {
        return String.format(Locale.ROOT, "%.1f", share * PERCENT);
    }

    private static Stream<ComponentMeasures> suppressionRanking(Measurement measurement) {
        return measurement.components().stream().filter(component -> component.size().types() >= MIN_TYPES)
                .sorted(Comparator.comparing((ComponentMeasures component) -> component.suppressions().perKloc(),
                        Comparator.nullsLast(Comparator.reverseOrder())));
    }

    private String suppressed(ComponentMeasures component) {
        final String kinds = component.suppressions().byKind().entrySet().stream()
                .map(kind -> kind.getKey() + " " + kind.getValue()).collect(Collectors.joining("  "));
        return listItem(Stream.of(component.name(), decimal(component.suppressions().perKloc()), kinds)
                .filter(part -> !part.isEmpty()).collect(Collectors.joining(" ")),
                standing(Measure.SUPPRESSIONS_PER_KLOC, component.suppressions().perKloc()));
    }

    private static String listItem(String text, Standing standing) {
        return "<li%s>%s%s</li>".formatted(Marks.attribute(standing), text, Marks.notice(standing));
    }

    private static List<String> header(Measurement measurement, Instant generatedAt) {
        final Provenance provenance = measurement.provenance();
        final DataQuality quality = measurement.quality();
        return List.of(
                "<ul>",
                item("repository", provenance.repository()),
                item("commit", provenance.commit().substring(0, SHORT_SHA)),
                item("profile", provenance.profileName()),
                item("generated", generatedAt.toString()),
                item("excluded", provenance.excluded().isEmpty() ? "none" : String.join(", ", provenance.excluded())),
                item("skipped files", quality.skipped().size() + " ("
                        + percent(quality.skippedRatio()) + "%)"
                        + (quality.reliable() ? "" : " not reliable")),
                item("unresolved references", percent(quality.unresolvedReferences()) + "%"),
                "</ul>");
    }

    private static String item(String label, String value) {
        return "<li>%s: %s</li>".formatted(label, value);
    }

    private record Place(String component, MixRow mix) {
    }

    private static Stream<Place> ranking(Measurement measurement) {
        return measurement.components().stream()
                .flatMap(component -> component.paradigmMix().stream().map(mix -> new Place(component.name(), mix)))
                .filter(place -> place.mix().types() >= MIN_TYPES && place.mix().normalizedEntropy() != null
                        && !place.mix().intentional())
                .sorted(Comparator.comparing((Place place) -> place.mix().normalizedEntropy()).reversed()
                        .thenComparing(Place::component));
    }

    private String place(Place place) {
        return listItem("%s %s %s %s %s".formatted(place.component(), place.mix().role(), place.mix().concern(),
                shares(place.mix().shares()), decimal(place.mix().normalizedEntropy())),
                standing(Measure.NORMALIZED_ENTROPY, place.mix().normalizedEntropy()));
    }

    private static String shares(Map<String, Double> shares) {
        return shares.entrySet().stream()
                .sorted(Map.Entry.<String, Double>comparingByValue().reversed()
                        .thenComparing(Map.Entry.comparingByKey()))
                .map(share -> "%s %d%%".formatted(share.getKey(), Math.round(share.getValue() * PERCENT)))
                .collect(Collectors.joining(" "));
    }

    private static String scoreLine(ProjectScore score) {
        if (score.value() == null) {
            return "<p>Score %s   mode: %s</p>".formatted(NO_DATA, score.mode().key());
        }
        final String cause = "%s, %s".formatted(score.worstComponent(), Measure.named(score.worstMeasure()).label());
        final String line = switch (score.mode()) {
            case WORST -> "Score %s (worst: %s)   mean %s   mode: worst".formatted(decimal(score.value()),
                    cause, decimal(score.mean()));
            case MEAN -> "Score %s (mean)   worst %s (%s)   mode: mean".formatted(decimal(score.value()),
                    decimal(score.worst()), cause);
        };
        final Standing standing = Standing.ofScore(score.value());
        return "<p%s>%s%s</p>".formatted(Marks.attribute(standing), line, Marks.notice(standing));
    }

    private String row(ComponentMeasures component, ComponentScore score) {
        final List<Double> entropies = component.paradigmMix().stream().map(MixRow::normalizedEntropy)
                .filter(Objects::nonNull).toList();
        final Integer fanOut = component.degree().fanOutP90();
        return Tables.row(Cell.of(Tables.name(component.name())), Cell.of(component.module()),
                Cell.of(String.valueOf(component.size().types())), Cell.of(String.valueOf(component.size().lines())),
                Cell.of(String.valueOf(entropies.size())),
                measured(Measure.NORMALIZED_ENTROPY, entropies.stream().max(Double::compare).orElse(null)),
                measured(Measure.SUPPRESSIONS_PER_KLOC, component.suppressions().perKloc()),
                measured(Measure.FAN_OUT_P90, fanOut, whole(fanOut)),
                measured(Measure.REACH_P90_NORMALIZED, component.reach().p90Normalized()),
                measured(Measure.CROSS_FAMILY_REACH, worstCrossFamilyShare(component)),
                scoreCell(score.score()));
    }

    private static Cell scoreCell(Double score) {
        return new Cell(decimal(score), score == null ? Standing.WITHIN : Standing.ofScore(score));
    }

    private static String whole(Integer figure) {
        return figure == null ? NO_DATA : String.valueOf(figure);
    }

    private static String decimal(Double figure) {
        return figure == null ? NO_DATA : String.format(Locale.ROOT, "%.2f", figure);
    }
}
