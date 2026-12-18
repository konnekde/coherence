package tech.konnek.coherence.modules.git;

import java.util.List;

public interface GitRepository {

    /** Resolves a branch, tag, short sha or relative revision to the commit it names. */
    Commit resolve(String rev);

    SourceTree sourceTree(Commit commit);

    /** Every change on the first-parent line up to {@code head}, oldest first, fully read before this returns. */
    List<ChangeUnit> changeUnits(Commit head);

    /** Whether the repository holds only the last changes of its history. */
    boolean isShallow();
}
