package tech.konnek.coherence.modules.measure.internal;

import tech.konnek.coherence.modules.git.SourceTree;
import tech.konnek.coherence.modules.measure.*;
import tech.konnek.coherence.modules.profile.Profile;
import tech.konnek.coherence.modules.snapshot.*;
import tech.konnek.coherence.utils.Progress;

import java.util.*;
import java.util.stream.*;

public final class DefaultCoherence implements Coherence {

    private final Snapshots snapshots;

    public DefaultCoherence(Snapshots snapshots) {
        this.snapshots = snapshots;
    }

    @Override
    public Measurement measure(SourceTree tree, Profile profile, Progress progress) {
        final Snapshot snapshot = snapshots.take(tree, profile, progress);
        progress.started("measure");
        final Map<Location, List<ParsedFile>> byComponent = snapshot.files().stream()
                .collect(Collectors.groupingBy(ParsedFile::location,
                        () -> new TreeMap<>(Comparator.comparing(Location::component).thenComparing(Location::module)),
                        Collectors.toList()));
        final DependencyGraph graph = DependencyGraph.of(snapshot, profile.hubs());
        final Map<String, Map<String, Set<String>>> waysByJob = ParadigmMix.waysByJob(snapshot.files(), profile);
        return new Measurement(
                new Provenance(tree.commit().repository(), tree.commit().sha(), profile.name(), profile.hash(),
                        Stream.concat(profile.scan().exclude().stream(),
                                profile.scan().excludeModules().stream().map("module %s"::formatted)).toList()),
                byComponent.entrySet().stream()
                        .map(component -> new ComponentMeasures(component.getKey().component(),
                                component.getKey().module(), component.getKey().group(),
                                sizeOf(component.getValue()),
                                ParadigmMix.of(component.getKey().component(), component.getValue(), profile),
                                SuppressionDensity.of(component.getValue(), profile.suppressions()),
                                graph.degreeOf(typesOf(component.getValue())),
                                graph.reachOf(typesOf(component.getValue())),
                                graph.unresolvedShareOf(typesOf(component.getValue())),
                                CrossFamilyReach.of(graph, waysByJob, typesOf(component.getValue()))))
                        .toList(),
                byComponent.entrySet().stream()
                        .flatMap(component -> ClassFigures.ofComponent(component.getKey().component(),
                                component.getValue(), graph, waysByJob, profile).stream())
                        .toList(),
                new DataQuality(snapshot.files().size() + snapshot.skipped().size(), snapshot.skipped(),
                        graph.unresolvedShare(), graph.largestSccShare()),
                new TypeMap(typeNodesOf(snapshot), graph.usages()));
    }

    private static List<TypeNode> typeNodesOf(Snapshot snapshot) {
        return snapshot.files().stream().flatMap(file -> file.types().stream())
                .collect(Collectors.toMap(ParsedType::name,
                        type -> new TypeNode(type.name(), type.name().substring(0, type.name().lastIndexOf('.')),
                                type.isInterface()),
                        (first, second) -> first, TreeMap::new))
                .values().stream().toList();
    }

    private static List<String> typesOf(List<ParsedFile> files) {
        return files.stream().flatMap(file -> file.types().stream()).map(ParsedType::name).toList();
    }

    private static Size sizeOf(List<ParsedFile> files) {
        return new Size(files.stream().mapToInt(ParsedFile::lines).sum(),
                files.stream().mapToInt(file -> file.types().size()).sum());
    }
}
