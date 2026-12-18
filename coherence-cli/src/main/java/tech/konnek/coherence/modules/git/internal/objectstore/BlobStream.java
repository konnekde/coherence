package tech.konnek.coherence.modules.git.internal.objectstore;

import java.nio.charset.StandardCharsets;
import java.util.*;

/** The answer of {@code git cat-file --batch}: per object {@code <sha> SP <type> SP <size> LF <bytes> LF}. */
record BlobStream(byte[] answer) {

    List<byte[]> read(int count) {
        final List<byte[]> blobs = new ArrayList<>();
        int position = 0;
        for (int index = 0; index < count; index++) {
            int lineEnd = position;
            while (answer[lineEnd] != '\n') {
                lineEnd++;
            }
            final String[] header = new String(answer, position, lineEnd - position, StandardCharsets.UTF_8)
                    .split(" ");
            final int size = Integer.parseInt(header[2]);
            blobs.add(Arrays.copyOfRange(answer, lineEnd + 1, lineEnd + 1 + size));
            position = lineEnd + 1 + size + 1;
        }
        return blobs;
    }
}
