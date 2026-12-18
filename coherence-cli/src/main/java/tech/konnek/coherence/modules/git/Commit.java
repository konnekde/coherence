package tech.konnek.coherence.modules.git;

/** A resolved commit of the named repository; {@code sha} is the full object name. */
public record Commit(String repository, String sha) {
}
