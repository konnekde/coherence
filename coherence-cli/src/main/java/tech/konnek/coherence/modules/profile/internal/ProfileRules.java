package tech.konnek.coherence.modules.profile.internal;

import tech.konnek.coherence.modules.profile.*;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.*;

/** What a profile must satisfy beyond its shape; the first fault found is refused, in the order of the file. */
final class ProfileRules {

    private ProfileRules() {
    }

    static void check(ProfileDto profile, String file) {
        profile.families().forEach((job, ways) -> checkJob(job, ways, file));
        if (profile.suppressions().contains("")) {
            throw new ProfileException("%s: the suppressions list has an empty marker".formatted(file),
                    "remove the marker or give it a name");
        }
        profile.maxima().forEach((measure, text) -> checkMaximum(measure, text, file));
        checkScore(profile.score(), file);
        checkOutlierComponents(profile.outlierComponents(), file);
    }

    private static void checkOutlierComponents(JsonNode limit, String file) {
        if (limit != null && !(limit.isInt() && limit.intValue() >= 1)) {
            throw new ProfileException("%s: outlier_components must be a whole number of at least 1".formatted(file),
                    "write a number such as 20 or remove the field");
        }
    }

    private static void checkScore(String score, String file) {
        try {
            ScoreMode.named(score);
        } catch (IllegalArgumentException e) {
            throw new ProfileException("%s: score \"%s\" must be worst or mean".formatted(file, score),
                    "write worst or mean");
        }
    }

    private static void checkMaximum(String measure, String text, String file) {
        if (!Profile.MAXIMUM_MEASURES.contains(measure)) {
            throw new ProfileException("%s: unknown measure \"%s\" under maxima".formatted(file, measure),
                    "use a measure name the report knows or remove the entry");
        }
        try {
            Profile.parseMaximum(text);
        } catch (IllegalArgumentException e) {
            throw new ProfileException("%s: maximum \"%s\" must be a number above 0 or off".formatted(file, measure),
                    "write a number above 0 or off");
        }
    }

    private static void checkJob(String job, Map<String, ProfileDto.WayDto> ways, String file) {
        final Map<String, String> wayOfPrefix = new HashMap<>();
        ways.forEach((name, way) -> checkWay(job, name, way, wayOfPrefix, file));
        if (ways.values().stream().allMatch(way -> way.matchers().isEmpty())) {
            throw new ProfileException("%s: no way of job \"%s\" has a matcher".formatted(file, job),
                    "give at least one way of the job a matcher");
        }
    }

    private static void checkWay(String job, String name, ProfileDto.WayDto way, Map<String, String> wayOfPrefix,
                                 String file) {
        if (way.rationale() == null) {
            throw new ProfileException("%s: way \"%s\" has no rationale".formatted(file, name),
                    "write why the way exists");
        }
        if (way.matchers().stream().anyMatch(matcher -> matcher.kinds() != 1)) {
            throw new ProfileException(("%s: way \"%s\" has a matcher that is not exactly one of import_prefix, "
                    + "annotation, method_call and path_glob").formatted(file, name),
                    "give each matcher exactly one of them");
        }
        way.matchers().stream().map(ProfileDto.MatcherDto::importPrefix).filter(Objects::nonNull).distinct()
                .forEach(prefix -> checkImportPrefix(job, name, prefix, wayOfPrefix, file));
    }

    private static void checkImportPrefix(String job, String name, String prefix, Map<String, String> wayOfPrefix,
                                          String file) {
        if (prefix.isEmpty()) {
            throw new ProfileException("%s: way \"%s\" has an empty import_prefix".formatted(file, name),
                    "give it a prefix or remove the matcher");
        }
        final String other = wayOfPrefix.putIfAbsent(prefix, name);
        if (other != null) {
            throw new ProfileException(("%s: job \"%s\" has the import_prefix \"%s\" in the ways \"%s\" "
                    + "and \"%s\"").formatted(file, job, prefix, other, name),
                    "keep the prefix in one way of the job");
        }
    }
}
