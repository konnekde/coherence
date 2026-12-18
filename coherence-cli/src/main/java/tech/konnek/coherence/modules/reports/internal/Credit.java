package tech.konnek.coherence.modules.reports.internal;

import java.util.List;

/** The credit line every report page carries once in its header and once in its footer. */
final class Credit {

    private static final String LINE = "<p class=\"credit\">made by <a href=\"https://konnek.de\">konnek.de</a>"
            + " with love, published on <a href=\"https://konnek.tech\">konnek.tech</a></p>";

    /** The lines a page carries right after its opening body tag. */
    static final List<String> HEADER = List.of("<header>", LINE, "</header>");

    /** The lines a page carries before its sort script. */
    static final List<String> FOOTER = List.of("<footer>", LINE, "</footer>");

    private Credit() {
    }
}
