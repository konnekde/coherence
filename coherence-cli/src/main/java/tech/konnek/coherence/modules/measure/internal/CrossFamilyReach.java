package tech.konnek.coherence.modules.measure.internal;

import tech.konnek.coherence.modules.measure.CrossFamily;

import java.util.*;
import java.util.stream.*;

/** Where the types of a component reach, within three steps of use, more than one way of one job. */
final class CrossFamilyReach {

    private CrossFamilyReach() {
    }

    /**
     * One entry per job of {@code waysByJob}, which holds for each job the ways of every classified type of the
     * project; {@code types} are the types of the component.
     */
    static List<CrossFamily> of(DependencyGraph graph, Map<String, Map<String, Set<String>>> waysByJob,
                                List<String> types) {
        return new TreeMap<>(waysByJob).entrySet().stream()
                .map(job -> crossFamily(graph, job.getKey(), job.getValue(), types)).toList();
    }

    private static CrossFamily crossFamily(DependencyGraph graph, String job, Map<String, Set<String>> waysByType,
                                           List<String> types) {
        final List<String> classified = types.stream().filter(waysByType::containsKey).toList();
        final long crossing = classified.stream().filter(type -> reachesTwoWays(graph, waysByType, type)).count();
        final List<Set<String>> edges = classified.stream()
                .flatMap(type -> graph.reachable(type, 1).stream().filter(waysByType::containsKey)
                        .map(target -> waysOfBoth(waysByType, type, target)))
                .toList();
        return new CrossFamily(job, share(crossing, classified.size()),
                share(edges.stream().filter(ways -> ways.size() > 1).count(), edges.size()));
    }

    /** Whether the type is classified for some job and, within three steps, meets more than one way of that job. */
    static boolean crossesWays(DependencyGraph graph, Map<String, Map<String, Set<String>>> waysByJob, String type) {
        return waysByJob.values().stream()
                .anyMatch(waysByType -> waysByType.containsKey(type) && reachesTwoWays(graph, waysByType, type));
    }

    private static boolean reachesTwoWays(DependencyGraph graph, Map<String, Set<String>> waysByType, String type) {
        return waysReachedFrom(graph, waysByType, type).size() > 1;
    }

    private static Double share(long part, long whole) {
        return whole == 0 ? null : part / (double) whole;
    }

    private static Set<String> waysOfBoth(Map<String, Set<String>> waysByType, String source, String target) {
        return Stream.concat(waysByType.get(source).stream(), waysByType.get(target).stream())
                .collect(Collectors.toSet());
    }

    private static Set<String> waysReachedFrom(DependencyGraph graph, Map<String, Set<String>> waysByType,
                                               String type) {
        return Stream.concat(Stream.of(type), graph.reachable(type, DependencyGraph.DEPTH).stream())
                .flatMap(reached -> waysByType.getOrDefault(reached, Set.of()).stream())
                .collect(Collectors.toSet());
    }
}
