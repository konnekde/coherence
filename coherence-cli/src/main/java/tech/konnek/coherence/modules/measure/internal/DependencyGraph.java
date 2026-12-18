package tech.konnek.coherence.modules.measure.internal;

import tech.konnek.coherence.modules.measure.*;
import tech.konnek.coherence.modules.profile.Hubs;
import tech.konnek.coherence.modules.snapshot.*;
import tech.konnek.coherence.utils.Stats;

import java.util.*;
import java.util.function.Function;
import java.util.stream.*;

/** Which project type uses which, read from the type names the parsed types carry. */
final class DependencyGraph {

    private static final int P90 = 90;

    private static final int MAX = 100;

    private static final int HUB_PERCENTILE = 99;

    static final int DEPTH = 3;

    private final Map<String, Set<String>> uses;

    private final Map<String, Count> counts;

    private final Hubs hubs;

    private final Map<String, Long> fanIns;

    private DependencyGraph(Map<String, Set<String>> uses, Map<String, Count> counts, Hubs hubs) {
        this.uses = uses;
        this.fanIns = uses.values().stream().flatMap(Set::stream)
                .collect(Collectors.groupingBy(Function.identity(), Collectors.counting()));
        this.counts = counts;
        this.hubs = hubs;
    }

    /** How many type names a type writes and how many of them could not be told apart. */
    private record Count(long references, long unresolved) {

        static final Count NONE = new Count(0, 0);

        Count plus(Count other) {
            return new Count(references + other.references, unresolved + other.unresolved);
        }
    }

    /** What one type uses: the project types, and how many of the names it writes could not be told apart. */
    private record Used(String type, Set<String> projectTypes, long references, long unresolved) {
    }

    static DependencyGraph of(Snapshot snapshot, Hubs hubs) {
        final List<ParsedType> types = snapshot.files().stream().flatMap(file -> file.types().stream()).toList();
        final TypeResolver resolver = new TypeResolver(types, snapshot.excluded());
        final List<Used> used = types.stream().map(type -> usedBy(type, resolver)).toList();
        return new DependencyGraph(used.stream().collect(Collectors.toMap(Used::type, Used::projectTypes,
                (first, second) -> Stream.concat(first.stream(), second.stream()).collect(Collectors.toSet()))),
                used.stream().collect(Collectors.toMap(Used::type,
                        one -> new Count(one.references(), one.unresolved()), Count::plus)),
                hubs);
    }

    private static Used usedBy(ParsedType type, TypeResolver resolver) {
        final List<Resolution> resolutions = type.referencedNames().stream()
                .map(name -> resolver.resolve(type, name)).toList();
        final Set<String> projectTypes = Stream.concat(
                type.staticImportOwners().stream().map(resolver::enclosingProjectType).flatMap(Optional::stream),
                resolutions.stream().filter(Resolution.Project.class::isInstance)
                        .map(resolution -> ((Resolution.Project) resolution).type()))
                .filter(target -> !target.equals(type.name())).collect(Collectors.toSet());
        return new Used(type.name(), projectTypes, resolutions.size(),
                resolutions.stream().filter(Resolution.Other.UNRESOLVED::equals).count());
    }

    /** The share of the type names the types use that two or more own types fit; library and JDK names do not count. */
    double unresolvedShare() {
        return Objects.requireNonNullElse(unresolvedShareOf(counts.keySet()), 0.0);
    }

    /** The same share over the type names these types use; null when they use none. */
    Double unresolvedShareOf(Collection<String> types) {
        final Count total = types.stream().map(counts::get).filter(Objects::nonNull)
                .reduce(Count.NONE, Count::plus);
        return total.references() == 0 ? null : total.unresolved() / (double) total.references();
    }

    /** The share of all the types in the largest set of types that use each other in a circle; 0 with no circle. */
    double largestSccShare() {
        final int largest = StronglyConnectedSets.largestSize(uses);
        return largest < 2 ? 0.0 : largest / (double) uses.size();
    }

    /** Every use between two project types, sorted by the type that uses and then the type used. */
    List<Usage> usages() {
        return uses.entrySet().stream()
                .flatMap(user -> user.getValue().stream().map(used -> new Usage(user.getKey(), used)))
                .sorted(Comparator.comparing(Usage::from).thenComparing(Usage::to)).toList();
    }

    int fanOut(String type) {
        return uses.getOrDefault(type, Set.of()).size();
    }

    int fanIn(String type) {
        return fanIns.getOrDefault(type, 0L).intValue();
    }

    Degree degreeOf(List<String> types) {
        final double hubFanIn = Objects.requireNonNullElse(
                Stats.percentile(uses.keySet().stream().map(this::fanIn).toList(), HUB_PERCENTILE), 0.0);
        return new Degree(whole(Stats.percentile(types.stream().map(this::fanOut).toList(), P90)),
                whole(Stats.percentile(types.stream().map(this::fanOut).toList(), MAX)),
                whole(Stats.percentile(types.stream().map(this::fanIn).toList(), P90)),
                types.stream().filter(type -> fanIn(type) > hubFanIn).sorted().toList());
    }

    Reach reachOf(List<String> types) {
        final Integer p90 = whole(Stats.percentile(types.stream().map(this::reachCount).toList(), P90));
        return new Reach(p90, p90 == null ? null : p90 / (double) types.size());
    }

    /** How many other project types a change of this type may have to read, within {@link #DEPTH} steps. */
    int reachCount(String type) {
        return reachable(type, DEPTH).size();
    }

    /**
     * The types a change of this type may have to read: those used within {@code depth} steps, itself left out. A
     * declared hub is reached, but the walk does not go on through it.
     */
    Set<String> reachable(String type, int depth) {
        final Set<String> reached = new HashSet<>(Set.of(type));
        Set<String> frontier = Set.of(type);
        for (int step = 0; step < depth; step++) {
            frontier = frontier.stream().filter(next -> next.equals(type) || !hubs.types().contains(next))
                    .flatMap(next -> uses.getOrDefault(next, Set.of()).stream())
                    .filter(reached::add).collect(Collectors.toSet());
        }
        reached.remove(type);
        return reached;
    }

    private static Integer whole(Double figure) {
        return figure == null ? null : figure.intValue();
    }
}
