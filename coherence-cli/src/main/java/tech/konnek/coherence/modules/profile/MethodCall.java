package tech.konnek.coherence.modules.profile;

/** A call written as {@code Receiver.method}, with the receiver as written or as the type it was declared with. */
public record MethodCall(String call) implements Matcher {
}
