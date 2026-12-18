package tech.konnek.coherence.modules.profile;

/** How one way is recognised in a type. */
public sealed interface Matcher permits ImportPrefix, AnnotationName, PathGlob, MethodCall {
}
