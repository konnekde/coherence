package tech.konnek.coherence.modules.git.internal.objectstore;

import tech.konnek.coherence.modules.git.*;
import tech.konnek.coherence.modules.git.internal.ProcessRunner;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.stream.*;

public final class ObjectStoreTree implements SourceTree {

    private static final String JAVA_SUFFIX = ".java";

    private static final String POM = "pom.xml";

    private final Commit commit;

    private final ProcessRunner runner;

    public ObjectStoreTree(Commit commit, ProcessRunner runner) {
        this.commit = commit;
        this.runner = runner;
    }

    @Override
    public Commit commit() {
        return commit;
    }

    @Override
    public List<String> pomPaths() {
        return listed().stream().map(TreeEntry::path)
                .filter(path -> path.equals(POM) || path.endsWith("/" + POM)).toList();
    }

    private List<TreeEntry> listed() {
        return TreeEntry.parse(runner.run(new byte[0], "ls-tree", "-r", "-z", "--full-tree", commit.sha()));
    }

    @Override
    public List<SourceFile> javaFiles(List<String> roots) {
        final List<TreeEntry> wanted = listed().stream()
                .filter(entry -> entry.path().endsWith(JAVA_SUFFIX) && underARoot(entry.path(), roots))
                .toList();
        final byte[] request = wanted.stream().map(entry -> entry.blobSha() + "\n")
                .collect(Collectors.joining()).getBytes(StandardCharsets.UTF_8);
        final List<byte[]> contents = new BlobStream(runner.run(request, "cat-file", "--batch")).read(wanted.size());
        return IntStream.range(0, wanted.size())
                .mapToObj(index -> new SourceFile(wanted.get(index).path(), wanted.get(index).blobSha(),
                        contents.get(index)))
                .toList();
    }

    private static boolean underARoot(String path, List<String> roots) {
        return roots.stream().anyMatch(root -> path.startsWith(root + "/") || path.contains("/" + root + "/"));
    }
}
