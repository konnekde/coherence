package tech.konnek.coherence.modules.git;

import java.time.Instant;
import java.util.List;

/**
 * One change on the first-parent line: {@code ordinal} 1 is the oldest, {@code committed} is its committer date, and
 * a merge is one change whose {@code files} are those it brought in against its first parent.
 */
public record ChangeUnit(int ordinal, Commit commit, Instant committed, String subject, List<FileChange> files) {

    public ChangeUnit {
        files = List.copyOf(files);
    }
}
