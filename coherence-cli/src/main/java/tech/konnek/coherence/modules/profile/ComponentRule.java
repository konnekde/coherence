package tech.konnek.coherence.modules.profile;

/** A package under {@code prefix} belongs to the component named by the prefix and the next {@code depth} segments. */
public record ComponentRule(String prefix, int depth) {
}
