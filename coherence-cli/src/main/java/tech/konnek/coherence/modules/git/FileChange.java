package tech.konnek.coherence.modules.git;

/**
 * One file a change touched: the lines added and deleted ({@code 0} for a binary file), and the path it had before
 * when the change renamed it (null otherwise).
 */
public record FileChange(String path, String oldPath, int added, int deleted, boolean binary) {
}
