package tech.konnek.coherence.modules.measure.internal;

import tech.konnek.coherence.modules.snapshot.ParsedType;

import java.util.*;
import java.util.stream.*;

/**
 * Reads a type name the way Java scoping does: a member type of a supertype, an explicit import, the type's own
 * package, then the wildcard-imported packages. Only own code is told apart: the name is the one own type that the
 * package or one wildcard-imported package declares, or it is unresolved when two imported packages do, or it is
 * external, a library or JDK name. Qualified names are read as written, or by their first segment. A type the scan
 * leaves out is known by name, so a name for it is read; it is no measured type, and no edge goes to it.
 */
final class TypeResolver {

    private static final String WILDCARD = ".*";

    private final Set<String> measured;

    private final Map<String, ParsedType> known;

    /** The simple names each own package, and each own type with member types, declares directly. */
    private final Map<String, Set<String>> declared;

    TypeResolver(List<ParsedType> measured, List<ParsedType> excluded) {
        this.measured = measured.stream().map(ParsedType::name).collect(Collectors.toSet());
        this.known = Stream.concat(measured.stream(), excluded.stream())
                .collect(Collectors.toMap(ParsedType::name, type -> type, (first, second) -> first));
        this.declared = declarationsOf(known.values());
    }

    private static Map<String, Set<String>> declarationsOf(Collection<ParsedType> types) {
        final Map<String, Set<String>> declarations = new HashMap<>();
        types.forEach(type -> {
            declarations.computeIfAbsent(packageOf(type.name()), scope -> new HashSet<>())
                    .add(type.name().substring(type.name().lastIndexOf('.') + 1));
            declarations.computeIfAbsent(type.name(), scope -> new HashSet<>()).addAll(type.memberTypes());
        });
        return declarations;
    }

    Resolution resolve(ParsedType from, String name) {
        return name.contains(".") ? qualified(from, name) : simple(from, name);
    }

    private Resolution qualified(ParsedType from, String name) {
        final Optional<String> written = enclosingKnownType(name);
        if (written.isPresent()) {
            return resolutionOf(written.get());
        }
        return Character.isLowerCase(name.charAt(0)) ? Resolution.Other.EXTERNAL
                : scoped(from, name.substring(0, name.indexOf('.')));
    }

    private Resolution simple(ParsedType from, String name) {
        return memberOwner(from, name).<Resolution>map(this::resolutionOf).orElseGet(() -> scoped(from, name));
    }

    private Resolution scoped(ParsedType from, String name) {
        final Optional<String> explicit = from.imports().stream()
                .filter(imported -> !imported.endsWith(WILDCARD) && imported.endsWith("." + name)).findFirst();
        if (explicit.isPresent()) {
            return enclosingKnownType(explicit.get()).map(this::resolutionOf).orElse(Resolution.Other.EXTERNAL);
        }
        final String ownPackage = packageOf(from.name());
        if (declares(ownPackage, name)) {
            return resolutionOf(holderIn(ownPackage, name));
        }
        final List<String> holders = wildcardScopes(from)
                .filter(scope -> declares(scope, name)).map(scope -> holderIn(scope, name)).distinct().toList();
        if (holders.size() > 1) {
            return Resolution.Other.UNRESOLVED;
        }
        return holders.isEmpty() ? Resolution.Other.EXTERNAL : resolutionOf(holders.get(0));
    }

    private static Stream<String> wildcardScopes(ParsedType from) {
        return from.imports().stream().filter(imported -> imported.endsWith(WILDCARD))
                .map(imported -> imported.substring(0, imported.length() - WILDCARD.length()));
    }

    private boolean declares(String scope, String name) {
        return declared.getOrDefault(scope, Set.of()).contains(name);
    }

    /** The own type that declares the name in the scope: the type the scope is, or the type the package holds. */
    private String holderIn(String scope, String name) {
        return known.containsKey(scope) ? scope : scope + "." + name;
    }

    private static String packageOf(String type) {
        return type.substring(0, type.lastIndexOf('.'));
    }

    /** The own type, of the type and its supertypes, that declares a member type of this name. */
    private Optional<String> memberOwner(ParsedType type, String name) {
        return Stream.concat(Stream.of(type.name()), supertypesOf(type).stream())
                .filter(owner -> declares(owner, name)).findFirst();
    }

    /** The project types the type extends or implements, directly or through each other. */
    private Set<String> supertypesOf(ParsedType start) {
        final Set<String> reached = new LinkedHashSet<>();
        final Deque<ParsedType> pending = new ArrayDeque<>(List.of(start));
        while (!pending.isEmpty()) {
            final ParsedType next = pending.remove();
            next.supertypes().stream().map(name -> supertypeNamed(next, name)).flatMap(Optional::stream)
                    .filter(reached::add).map(known::get).forEach(pending::add);
        }
        return reached;
    }

    private Optional<String> supertypeNamed(ParsedType from, String name) {
        return (name.contains(".") ? qualified(from, name) : scoped(from, name)).known();
    }

    private Resolution resolutionOf(String type) {
        return measured.contains(type) ? new Resolution.Project(type) : new Resolution.Excluded(type);
    }

    /** The measured type the name is or is a member of, if any: {@code p.Q.m} and {@code p.Q.Inner} give p.Q. */
    Optional<String> enclosingProjectType(String name) {
        return enclosingKnownType(name).filter(measured::contains);
    }

    private Optional<String> enclosingKnownType(String name) {
        String candidate = name;
        while (!known.containsKey(candidate)) {
            final int dot = candidate.lastIndexOf('.');
            if (dot < 0) {
                return Optional.empty();
            }
            candidate = candidate.substring(0, dot);
        }
        return Optional.of(candidate);
    }
}
