package tech.konnek.coherence;

import java.util.List;

/** The text of coherence.json files: a valid one and the mistakes the tool refuses. */
public final class ProfileFixtures {

    public static final String JPA = """
            {"matchers": [{"import_prefix": "jakarta.persistence"}], "allowed_roles": ["db"],
             "rationale": "our standard"}""";

    public static final String JDBC = """
            {"matchers": [{"import_prefix": "java.sql"}], "rationale": "the old way"}""";

    public static final String MINIMAL = profile(JPA, JDBC);

    private ProfileFixtures() {
    }

    /** The minimal profile with this maxima section, written as JSON. */
    public static String withMaxima(String maxima) {
        return MINIMAL.replace("\"roles\"", "\"maxima\": %s, \"roles\"".formatted(maxima));
    }

    /** The profile with this outlier limit, written as it should stand in the JSON. */
    public static String withOutlierComponents(String profile, String limit) {
        return profile.replace("\"roles\"", "\"outlier_components\": %s, \"roles\"".formatted(limit));
    }

    /** The profile with this score mode, written as a quoted string. */
    public static String withScore(String profile, String mode) {
        return profile.replace("\"roles\"", "\"score\": \"%s\", \"roles\"".formatted(mode));
    }

    /** The profile with the job http added: rest (the Spring web client) and jdk (java.net.http). */
    public static String withHttpJob(String profile) {
        return profile.replace("\"families\": {", """
                "families": {"http": {"rest": {"matchers": [{"import_prefix": "org.springframework.web.client"}],
                                               "rationale": "the framework way"},
                                      "jdk": {"matchers": [{"import_prefix": "java.net.http"}],
                                              "rationale": "the plain way"}},
                             """);
    }

    /** A profile with the two ways of the job database. */
    public static String profile(String jpa, String jdbc) {
        return """
                {"schema_version": 1,
                 "scan": {"source_roots": ["src/main/java"], "exclude": ["**/generated/**"],
                          "exclude_modules": ["api-client"]},
                 "components": {"rules": [{"prefix": "com.acme.shop.modules", "depth": 1}], "fold": ["internal"],
                                "groups": {"com.acme.shop.legacy": "LEGACY"}},
                 "roles": {"db": ["db", "persistence"]},
                 "families": {"database": {"jpa": %s,
                                           "jdbc": %s}}}
                """.formatted(jpa, jdbc);
    }

    /** A profile the tool refuses; {@code cause} holds {@code {file}} where the profile's path is named. */
    public record Mistake(String name, String json, String cause, String next) {

        public String causeIn(String file) {
            return cause.replace("{file}", file);
        }

        @Override
        public String toString() {
            return name;
        }
    }

    private static Mistake maximumMistake(String name, String measure, String value) {
        return new Mistake(name, withMaxima("{\"%s\": %s}".formatted(measure, value)),
                "{file}: maximum \"%s\" must be a number above 0 or off".formatted(measure),
                "write a number above 0 or off");
    }

    private static Mistake outlierMistake(String value) {
        return new Mistake("an outlier limit of " + value, withOutlierComponents(MINIMAL, value),
                "{file}: outlier_components must be a whole number of at least 1",
                "write a number such as 20 or remove the field");
    }

    public static List<Mistake> mistakes() {
        return List.of(outlierMistake("0"), outlierMistake("-3"), outlierMistake("2.5"), outlierMistake("\"x\""),
                new Mistake("malformed JSON", MINIMAL.replace("""
                        "exclude_modules": ["api-client"]},
                         "components\"""", """
                        "exclude_modules": ["api-client"]}
                              "components\""""),
                        "{file} line 4 column 7: malformed JSON", "fix the JSON at that place"),
                new Mistake("unknown section", MINIMAL.replace("\"roles\"", "\"colours\": {}, \"roles\""),
                        "{file}: unknown section \"colours\"",
                        "remove the section or use one the profile format knows"),
                new Mistake("unknown field in a way",
                        profile(JPA.replace("\"rationale\"", "\"colour\": \"red\", \"rationale\""), JDBC),
                        "{file}: way \"jpa\" has the unknown field \"colour\"", "remove the field"),
                new Mistake("empty import_prefix", profile(JPA.replace("jakarta.persistence", ""), JDBC),
                        "{file}: way \"jpa\" has an empty import_prefix", "give it a prefix or remove the matcher"),
                new Mistake("one import_prefix in two ways of one job",
                        profile(JPA, JDBC.replace("java.sql", "jakarta.persistence")),
                        "{file}: job \"database\" has the import_prefix \"jakarta.persistence\" in the ways "
                                + "\"jpa\" and \"jdbc\"",
                        "keep the prefix in one way of the job"),
                new Mistake("job whose ways have no matcher",
                        profile(JPA.replace("[{\"import_prefix\": \"jakarta.persistence\"}]", "[]"),
                                JDBC.replace("[{\"import_prefix\": \"java.sql\"}]", "[]")),
                        "{file}: no way of job \"database\" has a matcher",
                        "give at least one way of the job a matcher"),
                new Mistake("way without a rationale",
                        profile(JPA.replace(",\n \"rationale\": \"our standard\"", ""), JDBC),
                        "{file}: way \"jpa\" has no rationale", "write why the way exists"),
                new Mistake("unknown measure under maxima", withMaxima("{\"entropy_of_everything\": 0.5}"),
                        "{file}: unknown measure \"entropy_of_everything\" under maxima",
                        "use a measure name the report knows or remove the entry"),
                new Mistake("unknown score mode", withScore(MINIMAL, "median"),
                        "{file}: score \"median\" must be worst or mean", "write worst or mean"),
                maximumMistake("a maximum that is text", "normalized_entropy", "\"x\""),
                maximumMistake("a maximum of 0", "normalized_entropy", "0"),
                maximumMistake("a negative maximum", "normalized_entropy", "-1"),
                maximumMistake("a fan-out maximum of 0", "fan_out_p90", "0"),
                maximumMistake("a fan-in maximum that is text", "fan_in_p90", "\"x\""),
                maximumMistake("a reach maximum of 0", "reach_p90_normalized", "0"),
                new Mistake("empty marker in the suppressions list",
                        MINIMAL.replace("\"roles\"", "\"suppressions\": [\"SuppressWarnings\", \"\"], \"roles\""),
                        "{file}: the suppressions list has an empty marker", "remove the marker or give it a name"));
    }
}
