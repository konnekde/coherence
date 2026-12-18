package tech.konnek.coherence.modules.measure.internal;

import java.util.*;

/** Finds the strongly connected sets of a graph (Tarjan, with an explicit stack so a deep graph cannot overflow). */
final class StronglyConnectedSets {

    private final Map<String, Set<String>> edges;

    private final Map<String, Integer> index = new HashMap<>();

    private final Map<String, Integer> low = new HashMap<>();

    private final Deque<String> open = new ArrayDeque<>();

    private final Set<String> onOpen = new HashSet<>();

    private int largest;

    private StronglyConnectedSets(Map<String, Set<String>> edges) {
        this.edges = edges;
    }

    /** The number of types in the largest set; a type that is not on a cycle is a set of one. */
    static int largestSize(Map<String, Set<String>> edges) {
        final StronglyConnectedSets sets = new StronglyConnectedSets(edges);
        edges.keySet().stream().filter(type -> !sets.index.containsKey(type)).forEach(sets::walkFrom);
        return sets.largest;
    }

    private record Step(String type, Iterator<String> targets) {
    }

    private void walkFrom(String root) {
        final Deque<Step> path = new ArrayDeque<>();
        enter(root, path);
        while (!path.isEmpty()) {
            final Step step = path.peek();
            if (step.targets().hasNext()) {
                visit(step.type(), step.targets().next(), path);
            } else {
                path.pop();
                leave(step.type());
                path.stream().findFirst().ifPresent(parent -> low.merge(parent.type(), low.get(step.type()),
                        Math::min));
            }
        }
    }

    private void visit(String from, String to, Deque<Step> path) {
        if (!index.containsKey(to)) {
            enter(to, path);
        } else if (onOpen.contains(to)) {
            low.merge(from, index.get(to), Math::min);
        }
    }

    private void enter(String type, Deque<Step> path) {
        index.put(type, index.size());
        low.put(type, index.get(type));
        open.push(type);
        onOpen.add(type);
        path.push(new Step(type, edges.getOrDefault(type, Set.of()).iterator()));
    }

    private void leave(String type) {
        if (!low.get(type).equals(index.get(type))) {
            return;
        }
        int size = 0;
        String member;
        do {
            member = open.pop();
            onOpen.remove(member);
            size++;
        } while (!member.equals(type));
        largest = Math.max(largest, size);
    }
}
