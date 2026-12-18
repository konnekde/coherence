package tech.konnek.coherence.modules.profile;

/** An import whose dotted segments start with {@code prefix}; the longest matching prefix wins. */
public record ImportPrefix(String prefix) implements Matcher {
}
