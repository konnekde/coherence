package tech.konnek.coherence.modules.measure;

/** One type the measure counts: its qualified {@code name}, the package that declares it, and its kind. */
public record TypeNode(String name, String packageName, boolean isInterface) {
}
