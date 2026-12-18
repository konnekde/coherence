package tech.konnek.coherence.modules.reports.internal;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.List;

/** {@code sort-tables.js}: the one script, read from the jar, that every report page carries to sort its tables. */
public final class SortScript {

    private static final String RESOURCE = "sort-tables.js";

    private final List<String> lines;

    public SortScript() {
        try (InputStream stream = SortScript.class.getResourceAsStream(RESOURCE)) {
            final String text = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
            this.lines = List.of("<script id=\"sort-tables\">", text.stripTrailing(), "</script>");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** The lines a page carries before its closing body tag. */
    List<String> lines() {
        return lines;
    }
}
