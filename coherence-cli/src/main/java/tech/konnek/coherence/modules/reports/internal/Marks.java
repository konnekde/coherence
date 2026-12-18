package tech.konnek.coherence.modules.reports.internal;

import tech.konnek.coherence.modules.check.Standing;

/** The markup of a line, row or cell that stands near or over its maximum: a class to colour it, and the words. */
final class Marks {

    private Marks() {
    }

    static String attribute(Standing standing) {
        return standing == Standing.WITHIN ? "" : " class=\"%s\"".formatted(standing.key());
    }

    /** Hidden from the eye and read aloud, so that the colour is not the only signal. */
    static String notice(Standing standing) {
        return standing == Standing.WITHIN ? ""
                : "<span class=\"visually-hidden\"> (%s)</span>".formatted(standing.notice());
    }
}
