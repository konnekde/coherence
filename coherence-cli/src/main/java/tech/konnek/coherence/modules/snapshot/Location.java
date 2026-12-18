package tech.konnek.coherence.modules.snapshot;

/**
 * Where a file sits in the codebase: the module (the folder of its pom, "." for the root), the component, the
 * group of the component (null when it has none) and the layer, which is a role of the profile or {@code unmapped}.
 */
public record Location(String module, String component, String group, String layer) {
}
