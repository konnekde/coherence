package tech.konnek.coherence.modules.profile;

/** An annotation on the type or on one of its members, by its simple name or as written with its package. */
public record AnnotationName(String name) implements Matcher {
}
