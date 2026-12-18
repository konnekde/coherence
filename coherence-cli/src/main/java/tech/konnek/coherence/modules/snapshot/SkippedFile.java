package tech.konnek.coherence.modules.snapshot;

/** A file that was read but could not be measured, and why. */
public record SkippedFile(String path, String reason) {
}
