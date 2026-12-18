package tech.konnek.coherence.modules.profile.internal;

import tech.konnek.coherence.modules.profile.*;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.*;
import java.util.stream.*;

/** The JSON shape of coherence.json. Jackson fills it with snake_case names and refuses unknown fields. */
record ProfileDto(Integer schemaVersion, ScanDto scan, ComponentsDto components, Map<String, List<String>> roles,
                  Map<String, Map<String, WayDto>> families, List<IntentionalDto> intentional,
                  List<String> suppressions, Map<String, String> maxima, List<String> hubs, String score,
                  JsonNode outlierComponents) {

    private static final int DEFAULT_OUTLIER_COMPONENTS = 20;

    ProfileDto {
        score = Objects.requireNonNullElse(score, ScoreMode.WORST.key());
        hubs = Objects.requireNonNullElse(hubs, List.of());
        intentional = Objects.requireNonNullElse(intentional, List.of());
        maxima = Objects.requireNonNullElse(maxima, Map.of());
        suppressions = Objects.requireNonNullElse(suppressions, List.of(SuppressionMarkers.SUPPRESS_WARNINGS));
    }

    Profile toProfile(String name, String hash) {
        return new Profile(name, hash, scan.toScan(), components.toComponents(), new Roles(roles),
                new Families(families.entrySet().stream().collect(Collectors.toMap(Map.Entry::getKey,
                        job -> job.getValue().entrySet().stream().collect(Collectors.toMap(Map.Entry::getKey,
                                way -> way.getValue().toFamily(), (first, second) -> first, LinkedHashMap::new)),
                        (first, second) -> first, LinkedHashMap::new))),
                intentional.stream().map(mix -> new Intentional(mix.component(), mix.concern(), mix.families()))
                        .toList(),
                new SuppressionMarkers(suppressions), maxima, new Hubs(Set.copyOf(hubs)), ScoreMode.named(score),
                outlierComponents == null ? DEFAULT_OUTLIER_COMPONENTS : outlierComponents.intValue());
    }

    record ScanDto(List<String> sourceRoots, List<String> exclude, List<String> excludeModules) {

        ScanDto {
            exclude = Objects.requireNonNullElse(exclude, List.of());
            excludeModules = Objects.requireNonNullElse(excludeModules, List.of());
        }

        Scan toScan() {
            return new Scan(sourceRoots, exclude, excludeModules);
        }
    }

    record ComponentsDto(List<RuleDto> rules, List<String> fold, Map<String, String> groups) {

        ComponentsDto {
            fold = Objects.requireNonNullElse(fold, List.of());
            groups = Objects.requireNonNullElse(groups, Map.of());
        }

        Components toComponents() {
            return new Components(rules.stream().map(rule -> new ComponentRule(rule.prefix(), rule.depth())).toList(),
                    fold, groups);
        }
    }

    record RuleDto(String prefix, int depth) {
    }

    record IntentionalDto(String component, String concern, List<String> families) {
    }

    record WayDto(List<MatcherDto> matchers, List<String> allowedRoles, String rationale) {

        Family toFamily() {
            return new Family(matchers.stream().map(MatcherDto::toMatcher).toList(),
                    allowedRoles == null ? Set.of() : Set.copyOf(allowedRoles), rationale);
        }
    }

    /** One matcher as written: exactly one of the four fields is set in a valid profile. */
    record MatcherDto(String importPrefix, String annotation, String methodCall, String pathGlob) {

        long kinds() {
            return Stream.of(importPrefix, annotation, methodCall, pathGlob).filter(Objects::nonNull).count();
        }

        Matcher toMatcher() {
            if (importPrefix != null) {
                return new ImportPrefix(importPrefix);
            }
            if (annotation != null) {
                return new AnnotationName(annotation);
            }
            return methodCall != null ? new MethodCall(methodCall) : new PathGlob(pathGlob);
        }
    }
}
