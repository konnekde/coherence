package tech.konnek.coherence.modules.measure;

import java.util.List;

/**
 * Every type the measure counts and which of them use which, both sorted by name. A use in both directions is two
 * usages; a type using itself is no usage. {@code report.json} does not carry it.
 */
public record TypeMap(List<TypeNode> types, List<Usage> usages) {

    public static final TypeMap EMPTY = new TypeMap(List.of(), List.of());

    public TypeMap {
        types = List.copyOf(types);
        usages = List.copyOf(usages);
    }
}
