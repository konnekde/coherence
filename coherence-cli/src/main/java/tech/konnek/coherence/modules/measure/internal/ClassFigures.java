package tech.konnek.coherence.modules.measure.internal;

import tech.konnek.coherence.modules.measure.ClassMeasures;
import tech.konnek.coherence.modules.profile.Profile;
import tech.konnek.coherence.modules.snapshot.*;

import java.util.*;

/** What is measured of each type of one component, from the graph and the ways the component is measured with. */
final class ClassFigures {

    private ClassFigures() {
    }

    static List<ClassMeasures> ofComponent(String component, List<ParsedFile> files, DependencyGraph graph,
                                           Map<String, Map<String, Set<String>>> waysByJob, Profile profile) {
        final int types = files.stream().mapToInt(file -> file.types().size()).sum();
        return files.stream().flatMap(file -> file.types().stream())
                .map(type -> new ClassMeasures(type.name(), component, type.lines(), graph.fanOut(type.name()),
                        graph.fanIn(type.name()), graph.reachCount(type.name()) / (double) types,
                        SuppressionDensity.perKloc(type, profile.suppressions()),
                        ParadigmMix.mixesWays(component, type.name(), waysByJob, profile),
                        CrossFamilyReach.crossesWays(graph, waysByJob, type.name())))
                .toList();
    }
}
