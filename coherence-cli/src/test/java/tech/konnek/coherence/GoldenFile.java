package tech.konnek.coherence;

import java.io.*;
import java.nio.charset.StandardCharsets;

/** Reads an expected output from {@code src/test/resources/golden}. */
public final class GoldenFile {

    private GoldenFile() {
    }

    public static String read(String name) {
        try (InputStream stream = GoldenFile.class.getResourceAsStream("/golden/" + name)) {
            if (stream == null) {
                throw new IllegalArgumentException("no golden file " + name);
            }
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
