package tech.konnek.coherence.modules.measure.internal;

import tech.konnek.coherence.modules.measure.MixRow;
import tech.konnek.coherence.modules.profile.*;
import tech.konnek.coherence.modules.snapshot.*;
import tech.konnek.coherence.utils.Stats;

import java.nio.file.*;
import java.util.*;
import java.util.stream.Collectors;

/** How the jobs of the profile are done in each layer of one component. */
final class ParadigmMix {

    /** A way counts from 1 in 20 of the classified types: types times this divisor must reach the classified. */
    private static final int FLOOR_DIVISOR = 20;

    private ParadigmMix() {
    }

    /** A top-level type with the path of the file that holds it. */
    private record Member(String path, ParsedType type) {
    }

    /** What the types of one layer use for one job, before the floor is applied. */
    private record Tally(Map<String, Long> typesPerWay, List<String> mixingPoints, Set<String> outOfRole,
                         long classified) {
    }

    static List<MixRow> of(String component, List<ParsedFile> files, Profile profile) {
        final Map<String, List<Member>> membersByLayer = new TreeMap<>();
        for (final ParsedFile file : files) {
            final List<Member> members = membersByLayer.computeIfAbsent(file.location().layer(),
                    layer -> new ArrayList<>());
            file.types().forEach(type -> members.add(new Member(file.path(), type)));
        }
        final List<MixRow> rows = new ArrayList<>();
        new TreeMap<>(profile.families().waysByJob()).forEach((job, ways) -> {
            final List<Intentional> intended = intendedFor(component, job, profile);
            membersByLayer.forEach((layer, members) -> rows.add(row(layer, job, ways, members, intended)));
        });
        return rows;
    }

    private static List<Intentional> intendedFor(String component, String job, Profile profile) {
        return profile.intentional().stream()
                .filter(mix -> mix.component().equals(component) && mix.concern().equals(job)).toList();
    }

    /** Whether the type uses two or more ways of one job, unless the profile names that mix as intended. */
    static boolean mixesWays(String component, String type, Map<String, Map<String, Set<String>>> waysByJob,
                             Profile profile) {
        return waysByJob.entrySet().stream().anyMatch(job -> {
            final Set<String> ways = job.getValue().getOrDefault(type, Set.of());
            return ways.size() > 1 && !isIntentional(ways, intendedFor(component, job.getKey(), profile));
        });
    }

    /**
     * For each job, the ways each type of the files uses where its layer allows them; a type that uses none is left
     * out.
     */
    static Map<String, Map<String, Set<String>>> waysByJob(List<ParsedFile> files, Profile profile) {
        final Map<String, Map<String, Set<String>>> byJob = new TreeMap<>();
        profile.families().waysByJob().forEach((job, ways) -> byJob.put(job, waysByType(files, ways)));
        return byJob;
    }

    private static Map<String, Set<String>> waysByType(List<ParsedFile> files, Map<String, Family> ways) {
        final Map<String, Set<String>> byType = new HashMap<>();
        for (final ParsedFile file : files) {
            for (final ParsedType type : file.types()) {
                final Set<String> used = waysUsedBy(new Member(file.path(), type), ways);
                removeOutOfRole(used, file.location().layer(), ways);
                if (!used.isEmpty()) {
                    byType.put(type.name(), used);
                }
            }
        }
        return byType;
    }

    private static MixRow row(String layer, String job, Map<String, Family> ways, List<Member> members,
                              List<Intentional> intended) {
        final Tally tally = tally(layer, ways, members);
        final Map<Boolean, List<Map.Entry<String, Long>>> byPresence = tally.typesPerWay().entrySet().stream()
                .collect(Collectors.partitioningBy(count -> isPresent(count.getValue(), tally.classified())));
        final List<Map.Entry<String, Long>> present = byPresence.get(true);
        final double total = present.stream().mapToLong(Map.Entry::getValue).sum();
        final Map<String, Double> shares = present.stream()
                .collect(Collectors.toMap(Map.Entry::getKey, count -> count.getValue() / total));
        final boolean hasData = !shares.isEmpty();
        final double entropy = Stats.entropyBits(shares.values().stream().mapToDouble(Double::doubleValue).toArray());
        return new MixRow(layer, job, members.size(), shares, hasData ? entropy : null,
                hasData ? Math.pow(2, entropy) : null,
                normalizedEntropy(shares, entropy),
                tally.classified() / (double) members.size(),
                byPresence.get(false).stream().map(Map.Entry::getKey).toList(),
                tally.mixingPoints().stream().sorted().toList(), List.copyOf(tally.outOfRole()),
                isIntentional(shares.keySet(), intended));
    }

    /** The entropy as a fraction of the most the present ways could have; null when fewer than two are present. */
    private static Double normalizedEntropy(Map<String, Double> shares, double entropy) {
        return shares.size() > 1 ? entropy / (Math.log(shares.size()) / Math.log(2)) : null;
    }

    /** A mix of at least two ways is intentional when the profile names a mix that holds all of them. */
    private static boolean isIntentional(Set<String> ways, List<Intentional> intended) {
        return ways.size() > 1 && intended.stream().anyMatch(mix -> mix.families().containsAll(ways));
    }

    private static Tally tally(String layer, Map<String, Family> ways, List<Member> members) {
        final Map<String, Long> typesPerWay = new TreeMap<>();
        final List<String> mixingPoints = new ArrayList<>();
        final Set<String> outOfRole = new TreeSet<>();
        long classified = 0;
        for (final Member member : members) {
            final Set<String> used = waysUsedBy(member, ways);
            outOfRole.addAll(removeOutOfRole(used, layer, ways));
            used.forEach(way -> typesPerWay.merge(way, 1L, Long::sum));
            classified += used.isEmpty() ? 0 : 1;
            if (used.size() > 1) {
                mixingPoints.add(member.type().name());
            }
        }
        return new Tally(typesPerWay, mixingPoints, outOfRole, classified);
    }

    /** Takes the ways out of {@code used} that are not allowed in the layer, and returns them. */
    private static Set<String> removeOutOfRole(Set<String> used, String layer, Map<String, Family> ways) {
        final Set<String> notAllowed = used.stream()
                .filter(way -> !ways.get(way).allowedRoles().isEmpty() && !ways.get(way).allowedRoles().contains(layer))
                .collect(Collectors.toSet());
        used.removeAll(notAllowed);
        return notAllowed;
    }

    /** A way counts when at least 2 types use it and at least 5% of the classified types do. */
    private static boolean isPresent(long typesUsingIt, long classifiedTypes) {
        return typesUsingIt >= 2 && typesUsingIt * FLOOR_DIVISOR >= classifiedTypes;
    }

    private static Set<String> waysUsedBy(Member member, Map<String, Family> ways) {
        final Set<String> used = new TreeSet<>();
        ways.forEach((way, family) -> {
            if (family.matchers().stream().anyMatch(matcher -> matches(matcher, member))) {
                used.add(way);
            }
        });
        member.type().imports().forEach(imported -> wayOfLongestPrefix(imported, ways).ifPresent(used::add));
        return used;
    }

    /** The way of the job whose import prefix matches the import with the most characters. */
    private static Optional<String> wayOfLongestPrefix(String imported, Map<String, Family> ways) {
        String best = null;
        int bestLength = -1;
        for (final Map.Entry<String, Family> way : ways.entrySet()) {
            for (final Matcher matcher : way.getValue().matchers()) {
                if (matcher instanceof ImportPrefix importPrefix && imported.startsWith(importPrefix.prefix() + ".")
                        && importPrefix.prefix().length() > bestLength) {
                    best = way.getKey();
                    bestLength = importPrefix.prefix().length();
                }
            }
        }
        return Optional.ofNullable(best);
    }

    /** Whether a matcher other than an import prefix recognises the type; import prefixes compete per import. */
    private static boolean matches(Matcher matcher, Member member) {
        final ParsedType type = member.type();
        return switch (matcher) {
            case ImportPrefix importPrefix -> false;
            case AnnotationName annotation -> type.annotations().stream()
                    .anyMatch(written -> written.equals(annotation.name())
                            || written.endsWith("." + annotation.name()));
            case MethodCall methodCall -> type.calls().contains(methodCall.call());
            case PathGlob pathGlob -> FileSystems.getDefault().getPathMatcher("glob:" + pathGlob.glob())
                    .matches(Path.of(member.path()));
        };
    }
}
