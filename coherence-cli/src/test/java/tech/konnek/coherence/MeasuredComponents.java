package tech.konnek.coherence;

import tech.konnek.coherence.modules.measure.*;

import java.util.*;

/** Measured components for tests, built from the figures a test cares about. */
public final class MeasuredComponents {

    private MeasuredComponents() {
    }

    /** A component of 1000 lines with this suppressions figure per 1000 lines and these mixes. */
    public static ComponentMeasures component(String name, Double suppressionsPerKloc, MixRow... mixes) {
        return component(name, 1000, suppressionsPerKloc, mixes);
    }

    /** A component of this many lines with this suppressions figure per 1000 lines and these mixes. */
    public static ComponentMeasures component(String name, int lines, Double suppressionsPerKloc, MixRow... mixes) {
        return new ComponentMeasures(name, ".", null, new Size(lines, 10), List.of(mixes),
                new Suppressions(suppressionsPerKloc, Map.of()), new Degree(0, 0, 0, List.of()),
                new Reach(0, 0.0), null, List.of());
    }

    /** A component of 1000 lines with this fan-out p90 and this reach p90 normalized (null: no types). */
    public static ComponentMeasures reaching(String name, Integer fanOutP90, Double reachNormalized) {
        return new ComponentMeasures(name, ".", null, new Size(1000, 10), List.of(), new Suppressions(0.0, Map.of()),
                new Degree(fanOutP90, fanOutP90, fanOutP90, List.of()),
                new Reach(reachNormalized == null ? null : 1, reachNormalized), null, List.of());
    }

    /** A component of 1000 lines with this fan-in p90 (null: no types). */
    public static ComponentMeasures used(String name, Integer fanInP90) {
        return new ComponentMeasures(name, ".", null, new Size(1000, 10), List.of(), new Suppressions(0.0, Map.of()),
                new Degree(0, 0, fanInP90, List.of()), new Reach(0, 0.0), null, List.of());
    }

    /** A component of this many lines with this fan-out p90. */
    public static ComponentMeasures sized(String name, int lines, Integer fanOutP90) {
        return new ComponentMeasures(name, ".", null, new Size(lines, 10), List.of(), new Suppressions(0.0, Map.of()),
                new Degree(fanOutP90, fanOutP90, fanOutP90, List.of()), new Reach(0, 0.0), null, List.of());
    }

    /** A component of 1000 lines whose jobs have these cross-family figures. */
    public static ComponentMeasures crossing(String name, CrossFamily... jobs) {
        return new ComponentMeasures(name, ".", null, new Size(1000, 10), List.of(), new Suppressions(0.0, Map.of()),
                new Degree(0, 0, 0, List.of()), new Reach(0, 0.0), null, List.of(jobs));
    }

    /** The job in the layer, as the jpa and jdbc ways share it, with this normalized entropy (null: no data). */
    public static MixRow mix(String layer, String job, Double normalizedEntropy) {
        return mix(layer, job, normalizedEntropy, false);
    }

    /** The job in the layer over this many types, all of them classified, with this normalized entropy. */
    public static MixRow mix(String layer, String job, int types, Double normalizedEntropy) {
        return new MixRow(layer, job, types, Map.of("jpa", 0.75, "jdbc", 0.25), 0.8113, 1.7548, normalizedEntropy, 1.0,
                List.of(), List.of(), List.of(), false);
    }

    /** As {@link #mix(String, String, Double)}; {@code intentional} says the profile names the mix as wanted. */
    public static MixRow mix(String layer, String job, Double normalizedEntropy, boolean intentional) {
        return new MixRow(layer, job, 8, Map.of("jpa", 0.75, "jdbc", 0.25), 0.8113, 1.7548, normalizedEntropy, 1.0,
                List.of(), List.of(), List.of(), intentional);
    }

    /** These components as measured on one commit of the shop. */
    public static Measurement measurement(ComponentMeasures... components) {
        return new Measurement(new Provenance("shop-backend", InMemorySourceTree.SHA, "coherence.json",
                Profiles.HASH, List.of()), List.of(components), List.of(), new DataQuality(10, List.of(), 0.0, 0.0),
                TypeMap.EMPTY);
    }
}
