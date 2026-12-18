package tech.konnek.coherence;

import tech.konnek.coherence.modules.git.*;

import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * A source tree held in memory, in the order the files were added; adding a path again replaces its file. It lists
 * every {@code .java} file whatever the roots, so a test names the roots it cares about in the profile.
 */
public final class InMemorySourceTree implements SourceTree {

    public static final String REPOSITORY = "shop-backend";

    public static final String SHA = "4f2a9c1" + "0".repeat(33);

    private final Map<String, SourceFile> files = new LinkedHashMap<>();

    public static InMemorySourceTree of(Map<String, String> contentByPath) {
        final InMemorySourceTree tree = new InMemorySourceTree();
        contentByPath.forEach(tree::with);
        return tree;
    }

    public InMemorySourceTree with(String path, String content) {
        return with(path, "blob-" + Integer.toHexString(content.hashCode()), content);
    }

    public InMemorySourceTree with(String path, String blobSha, String content) {
        files.put(path, new SourceFile(path, blobSha, content.getBytes(StandardCharsets.UTF_8)));
        return this;
    }

    @Override
    public Commit commit() {
        return new Commit(REPOSITORY, SHA);
    }

    @Override
    public List<String> pomPaths() {
        return files.keySet().stream().filter(path -> path.equals("pom.xml") || path.endsWith("/pom.xml")).toList();
    }

    @Override
    public List<SourceFile> javaFiles(List<String> roots) {
        return files.values().stream().filter(file -> file.path().endsWith(".java")).toList();
    }
}
