package tech.konnek.coherence.modules.snapshot;

import java.util.List;

/**
 * The parsed files of one commit, and the files that could not be parsed. {@code excluded} are the types of the files
 * the scan section leaves out: known by name, never measured.
 */
public record Snapshot(List<ParsedFile> files, List<SkippedFile> skipped, List<ParsedType> excluded) {

    public Snapshot {
        files = List.copyOf(files);
        skipped = List.copyOf(skipped);
        excluded = List.copyOf(excluded);
    }
}
