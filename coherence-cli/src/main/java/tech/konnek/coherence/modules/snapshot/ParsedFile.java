package tech.konnek.coherence.modules.snapshot;

import java.util.List;

/** One Java file: where it sits, its physical lines and its top-level types. */
public record ParsedFile(String path, Location location, int lines, List<ParsedType> types) {

    public ParsedFile {
        types = List.copyOf(types);
    }
}
