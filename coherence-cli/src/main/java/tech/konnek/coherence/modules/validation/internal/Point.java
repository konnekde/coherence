package tech.konnek.coherence.modules.validation.internal;

/**
 * One component over one stretch of history as the statistics see it: the figure of the measure, the lines and the
 * number of changes that are taken out of it, and the two proxies, null when the stretch gives none.
 */
record Point(Double value, double lines, int touching, Double churnPerKloc, Double fixShare) {

    /** The component as the changes of {@code window} touched it; {@code lines} are the lines it had at the end. */
    static Point of(Double value, Proxies window, String component, int lines) {
        return new Point(value, lines, window.touching(component), window.churnPerKloc(component, lines),
                window.fixShare(component));
    }
}
