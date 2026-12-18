package tech.konnek.coherence.modules.reports.internal;

import java.io.*;
import java.nio.charset.StandardCharsets;

/** {@code coherence.css}: the one stylesheet every report page links, read from the jar. */
public final class StyleSheet {

    private static final String RESOURCE = "coherence.css";

    /** The line a page carries in its head to use the stylesheet written next to it. */
    static final String LINK = "<link rel=\"stylesheet\" href=\"%s\">".formatted(RESOURCE);

    private final String text;

    public StyleSheet() {
        try (InputStream stream = StyleSheet.class.getResourceAsStream(RESOURCE)) {
            this.text = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    String name() {
        return RESOURCE;
    }

    String text() {
        return text;
    }
}
