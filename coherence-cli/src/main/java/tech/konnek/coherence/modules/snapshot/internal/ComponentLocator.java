package tech.konnek.coherence.modules.snapshot.internal;

import tech.konnek.coherence.modules.profile.*;
import tech.konnek.coherence.modules.snapshot.Location;

import java.util.*;
import java.util.regex.Pattern;

/** Reads the component and the layer of a type from its package, by the rules of the profile. */
final class ComponentLocator {

    private static final String UNMAPPED = "unmapped";

    private static final Pattern DOT = Pattern.compile("\\.");

    private final Components components;

    private final Roles roles;

    ComponentLocator(Components components, Roles roles) {
        this.components = components;
        this.roles = roles;
    }

    Location locate(String module, String packageName) {
        final List<String> segments = List.of(DOT.split(packageName));
        return components.rules().stream()
                .filter(rule -> packageName.startsWith(rule.prefix() + ".")
                        && segments.size() >= prefixSize(rule) + rule.depth())
                .max(Comparator.comparingInt(rule -> rule.prefix().length()))
                .map(rule -> {
                    final int end = prefixSize(rule) + rule.depth();
                    final String component = String.join(".", segments.subList(0, end));
                    return new Location(module, component, groupOf(component),
                            layer(segments.subList(end, segments.size())));
                })
                .orElseGet(() -> new Location(module, packageName, groupOf(packageName), UNMAPPED));
    }

    private String groupOf(String component) {
        return components.groups().entrySet().stream()
                .filter(group -> component.equals(group.getKey()) || component.startsWith(group.getKey() + "."))
                .max(Comparator.comparingInt(group -> group.getKey().length())).map(Map.Entry::getValue)
                .orElse(null);
    }

    private static int prefixSize(ComponentRule rule) {
        return DOT.split(rule.prefix()).length;
    }

    /** The role of the last segment below the component that is not folded away, or unmapped. */
    private String layer(List<String> below) {
        final List<String> named = below.stream().filter(segment -> !components.fold().contains(segment)).toList();
        if (named.isEmpty()) {
            return UNMAPPED;
        }
        final String last = named.get(named.size() - 1);
        return roles.segmentsByRole().entrySet().stream().filter(role -> role.getValue().contains(last))
                .map(Map.Entry::getKey).sorted().findFirst().orElse(UNMAPPED);
    }
}
