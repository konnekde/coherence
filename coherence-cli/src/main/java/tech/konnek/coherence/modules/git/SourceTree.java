package tech.konnek.coherence.modules.git;

import java.util.List;

/** The files of one commit, read from the object store; the working tree is never read. */
public interface SourceTree {

    Commit commit();

    /** The path of every {@code pom.xml} in the commit, in path order. */
    List<String> pomPaths();

    /** Every {@code .java} file under one of the source roots, fully read before this returns. */
    List<SourceFile> javaFiles(List<String> roots);
}
