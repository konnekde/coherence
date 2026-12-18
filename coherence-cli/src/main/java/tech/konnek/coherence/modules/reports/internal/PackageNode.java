package tech.konnek.coherence.modules.reports.internal;

import tech.konnek.coherence.modules.measure.TypeNode;

import java.util.*;
import java.util.function.Predicate;
import java.util.stream.*;

/**
 * A package that declares types: the types of its own, and the boxes of the packages below it that have a box and
 * no nearer ancestor with one. {@code label} is the name relative to the parent box, or the full name of a top box.
 */
record PackageNode(String name, String label, List<TypeNode> types, List<PackageNode> children) {

    /** The top boxes, in name order: the packages with no ancestor package that declares types. */
    static List<PackageNode> rootsOf(List<TypeNode> types) {
        final Map<String, List<TypeNode>> byPackage = types.stream()
                .collect(Collectors.groupingBy(TypeNode::packageName, TreeMap::new, Collectors.toList()));
        final Map<String, String> parents = new TreeMap<>();
        byPackage.keySet().forEach(name -> nearestAncestor(name, byPackage.keySet())
                .ifPresent(parent -> parents.put(name, parent)));
        final Map<String, List<String>> childrenOf = parents.entrySet().stream().collect(Collectors.groupingBy(
                Map.Entry::getValue, Collectors.mapping(Map.Entry::getKey, Collectors.toList())));
        return byPackage.keySet().stream().filter(Predicate.not(parents::containsKey))
                .map(name -> node(name, name, byPackage, childrenOf)).toList();
    }

    /** The types of this box and of every box inside it. */
    Stream<TypeNode> subtreeTypes() {
        return Stream.concat(types.stream(), children.stream().flatMap(PackageNode::subtreeTypes));
    }

    private static PackageNode node(String name, String label, Map<String, List<TypeNode>> byPackage,
                                    Map<String, List<String>> childrenOf) {
        return new PackageNode(name, label, byPackage.get(name), childrenOf.getOrDefault(name, List.of()).stream()
                .map(child -> node(child, child.substring(name.length() + 1), byPackage, childrenOf)).toList());
    }

    private static Optional<String> nearestAncestor(String name, Set<String> packages) {
        String candidate = name;
        while (candidate.contains(".")) {
            candidate = candidate.substring(0, candidate.lastIndexOf('.'));
            if (packages.contains(candidate)) {
                return Optional.of(candidate);
            }
        }
        return Optional.empty();
    }
}
