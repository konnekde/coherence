package tech.konnek.coherence.modules.git.internal.objectstore;

import java.nio.charset.StandardCharsets;
import java.util.*;

/** One blob of {@code git ls-tree -r -z}: {@code <mode> SP <type> SP <sha> TAB <path> NUL}. */
record TreeEntry(String blobSha, String path) {

    static List<TreeEntry> parse(byte[] lsTree) {
        return Arrays.stream(new String(lsTree, StandardCharsets.UTF_8).split("\0"))
                .filter(record -> !record.isEmpty())
                .map(TreeEntry::of)
                .toList();
    }

    private static TreeEntry of(String record) {
        final int tab = record.indexOf('\t');
        final String[] header = record.substring(0, tab).split(" ");
        return new TreeEntry(header[2], record.substring(tab + 1));
    }
}
