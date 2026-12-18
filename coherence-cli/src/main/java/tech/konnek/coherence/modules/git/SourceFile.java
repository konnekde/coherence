package tech.konnek.coherence.modules.git;

/** One file of a commit: its path in the repository, its blob sha and its bytes. */
public record SourceFile(String path, String blobSha, byte[] content) {

    public SourceFile {
        content = content.clone();
    }

    @Override
    public byte[] content() {
        return content.clone();
    }
}
