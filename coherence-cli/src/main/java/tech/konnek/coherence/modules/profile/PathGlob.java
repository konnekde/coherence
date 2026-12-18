package tech.konnek.coherence.modules.profile;

/** A glob over the path of the file that holds the type, as in {@code **}{@code /db/**}. */
public record PathGlob(String glob) implements Matcher {
}
