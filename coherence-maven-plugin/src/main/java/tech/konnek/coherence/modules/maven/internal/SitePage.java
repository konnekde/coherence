package tech.konnek.coherence.modules.maven.internal;

import tech.konnek.coherence.modules.measure.*;

import org.apache.maven.doxia.sink.Sink;

import java.util.*;
import java.util.stream.*;

/** The Coherence page of the Maven site: the figures of one measurement written to a sink. */
final class SitePage {

    private static final int SHORT_SHA = 7;

    private static final int PERCENT = 100;

    private static final int MIN_TYPES = 5;

    private static final String NO_DATA = "n/a";

    private static final String TITLE = "Coherence";

    private static final String COMPONENT = "Component";

    private static final String SUPPRESSIONS_PER_KLOC = "Suppr/kLOC";

    private final Sink sink;

    SitePage(Sink sink) {
        this.sink = sink;
    }

    void render(Measurement measurement) {
        sink.head();
        sink.title();
        sink.text(TITLE);
        sink.title_();
        sink.head_();
        sink.body();
        section(TITLE, () -> {
            paragraph(header(measurement));
            table(List.of(COMPONENT, "Types", "Lines", "Mixed", "Worst mix", SUPPRESSIONS_PER_KLOC),
                    measurement.components().stream().map(SitePage::componentRow).toList());
        });
        section("Where competing ways mix (worst first)", () -> ranked(measurement));
        section("Suppressions", () -> table(List.of(COMPONENT, SUPPRESSIONS_PER_KLOC),
                measurement.components().stream().map(component -> List.of(component.name(),
                        decimal(component.suppressions().perKloc()))).toList()));
        sink.body_();
    }

    private void section(String title, Runnable body) {
        sink.section1();
        sink.sectionTitle1();
        sink.text(title);
        sink.sectionTitle1_();
        body.run();
        sink.section1_();
    }

    private void paragraph(String text) {
        sink.paragraph();
        sink.text(text);
        sink.paragraph_();
    }

    private void table(List<String> header, List<List<String>> rows) {
        sink.table();
        sink.tableRows(null, false);
        sink.tableRow();
        header.forEach(this::headerCell);
        sink.tableRow_();
        rows.forEach(row -> {
            sink.tableRow();
            row.forEach(this::cell);
            sink.tableRow_();
        });
        sink.tableRows_();
        sink.table_();
    }

    private void headerCell(String text) {
        sink.tableHeaderCell();
        sink.text(text);
        sink.tableHeaderCell_();
    }

    private void cell(String text) {
        sink.tableCell();
        sink.text(text);
        sink.tableCell_();
    }

    private void ranked(Measurement measurement) {
        sink.numberedList(Sink.NUMBERING_DECIMAL);
        places(measurement).forEach(place -> {
            sink.numberedListItem();
            sink.text("%s / %s / %s  %s  %s".formatted(place.component().name(), place.mix().role(),
                    place.mix().concern(), shares(place.mix().shares()), decimal(place.mix().normalizedEntropy())));
            sink.numberedListItem_();
        });
        sink.numberedList_();
    }

    private static String header(Measurement measurement) {
        final DataQuality quality = measurement.quality();
        return "commit %s, profile %s, skipped files: %d (%s%%)%s".formatted(
                measurement.provenance().commit().substring(0, SHORT_SHA), measurement.provenance().profileName(),
                quality.skipped().size(), String.format(Locale.ROOT, "%.1f", quality.skippedRatio() * PERCENT),
                quality.reliable() ? "" : ", not reliable");
    }

    private static List<String> componentRow(ComponentMeasures component) {
        final List<MixRow> mixed = component.paradigmMix().stream()
                .filter(mix -> mix.normalizedEntropy() != null).toList();
        return List.of(component.name(), String.valueOf(component.size().types()),
                String.valueOf(component.size().lines()), String.valueOf(mixed.size()),
                mixed.stream().max(Comparator.comparing(MixRow::normalizedEntropy))
                        .map(mix -> "%s %s, %s".formatted(decimal(mix.normalizedEntropy()), mix.concern(),
                                mix.role()))
                        .orElse(NO_DATA),
                decimal(component.suppressions().perKloc()));
    }

    private record Place(ComponentMeasures component, MixRow mix) {
    }

    private static Stream<Place> places(Measurement measurement) {
        return measurement.components().stream()
                .flatMap(component -> component.paradigmMix().stream().map(mix -> new Place(component, mix)))
                .filter(place -> place.mix().types() >= MIN_TYPES && place.mix().normalizedEntropy() != null
                        && !place.mix().intentional())
                .sorted(Comparator.comparing((Place place) -> place.mix().normalizedEntropy()).reversed()
                        .thenComparing(place -> place.component().name()));
    }

    private static String shares(Map<String, Double> shares) {
        return shares.entrySet().stream()
                .sorted(Map.Entry.<String, Double>comparingByValue().reversed()
                        .thenComparing(Map.Entry.comparingByKey()))
                .map(share -> "%s %d%%".formatted(share.getKey(), Math.round(share.getValue() * PERCENT)))
                .collect(Collectors.joining(" "));
    }

    private static String decimal(Double figure) {
        return Optional.ofNullable(figure).map(value -> String.format(Locale.ROOT, "%.2f", value)).orElse(NO_DATA);
    }
}
