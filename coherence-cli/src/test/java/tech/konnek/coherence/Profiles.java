package tech.konnek.coherence;

import tech.konnek.coherence.modules.profile.*;

import java.util.*;

/** Profiles for tests, built from records. */
public final class Profiles {

    public static final String HASH = "sha256:" + "0".repeat(64);

    private Profiles() {
    }

    private static Profile shop(Scan scan, Components components, Families families, List<Intentional> intentional) {
        return shop(scan, components, families, intentional, SuppressionMarkers.SUPPRESS_WARNINGS);
    }

    private static Profile shop(Scan scan, Components components, Families families, List<Intentional> intentional,
                                String... markers) {
        return new Profile("coherence.json", HASH, scan, components,
                new Roles(Map.of("db", List.of("db"), "http", List.of("http"))), families, intentional,
                new SuppressionMarkers(List.of(markers)), Map.of(), new Hubs(Set.of()), ScoreMode.WORST, 20);
    }

    private static Profile modules(Families families, List<Intentional> intentional) {
        return marking(families, intentional, SuppressionMarkers.SUPPRESS_WARNINGS);
    }

    private static Profile marking(Families families, List<Intentional> intentional, String... markers) {
        return shop(new Scan(List.of("src/main/java"), List.of(), List.of()),
                new Components(List.of(new ComponentRule("com.acme.shop.modules", 1)), List.of("internal"), Map.of()),
                families, intentional, markers);
    }

    /** The profile with these maxima, written as in coherence.json: a number or off per measure. */
    public static Profile withMaxima(Profile profile, Map<String, String> maxima) {
        return new Profile(profile.name(), profile.hash(), profile.scan(), profile.components(), profile.roles(),
                profile.families(), profile.intentional(), profile.suppressions(), maxima, profile.hubs(),
                profile.score(), profile.outlierComponents());
    }

    /** The profile with these types, by qualified name, declared as hubs. */
    public static Profile withHubs(Profile profile, String... hubs) {
        return new Profile(profile.name(), profile.hash(), profile.scan(), profile.components(), profile.roles(),
                profile.families(), profile.intentional(), profile.suppressions(), profile.maxima(),
                new Hubs(Set.of(hubs)), profile.score(), profile.outlierComponents());
    }

    /** The profile with this many components as the most a change may touch before it is an outlier. */
    public static Profile withOutlierLimit(Profile profile, int limit) {
        return new Profile(profile.name(), profile.hash(), profile.scan(), profile.components(), profile.roles(),
                profile.families(), profile.intentional(), profile.suppressions(), profile.maxima(), profile.hubs(),
                profile.score(), limit);
    }

    /** The minimal profile with these suppression markers: SuppressWarnings, or text in a comment. */
    public static Profile suppressing(String... markers) {
        return marking(new Families(Map.of()), List.of(), markers);
    }

    /** One way of a job: recognised by these matchers, allowed in these layers (any layer when none). */
    public static Family way(Set<String> allowedRoles, Matcher... matchers) {
        return new Family(List.of(matchers), allowedRoles, "ours");
    }

    /** The shop of the plan: components below com.acme.shop.modules, layers db and http, no jobs yet. */
    public static Profile minimal() {
        return modules(new Families(Map.of()), List.of());
    }

    /**
     * The shop with the job database: jpa (import prefix jakarta.persistence) and jdbc (java.sql), both allowed in
     * the layer db only.
     */
    public static Profile database() {
        return database(List.of());
    }

    /** The job database of {@link #database()} with these mixes named as intended. */
    public static Profile database(List<Intentional> intentional) {
        return modules(databaseWays(Map.of(
                "jpa", way(Set.of("db"), new ImportPrefix("jakarta.persistence")),
                "jdbc", way(Set.of("db"), new ImportPrefix("java.sql")))), intentional);
    }

    /** The shop with the job database and these ways. */
    public static Profile database(Map<String, Family> ways) {
        return modules(databaseWays(ways), List.of());
    }

    private static Families databaseWays(Map<String, Family> ways) {
        return new Families(Map.of("database", ways));
    }

    /** The shop with one job, database, whose one way, jpa, is recognised by this matcher and allowed anywhere. */
    public static Profile jpaMatchedBy(Matcher matcher) {
        return database(Map.of("jpa", way(Set.of(), matcher)));
    }

    /** Components one level below com.acme.shop, with these prefixes named as groups. */
    public static Profile grouped(Map<String, String> groups) {
        return shop(new Scan(List.of("src/main/java"), List.of(), List.of()),
                new Components(List.of(new ComponentRule("com.acme.shop", 1)), List.of("internal"), groups),
                new Families(Map.of()), List.of());
    }

    /** The minimal profile with these source roots. */
    public static Profile withSourceRoots(String... roots) {
        return shop(new Scan(List.of(roots), List.of(), List.of()),
                new Components(List.of(new ComponentRule("com.acme.shop.modules", 1)), List.of("internal"), Map.of()),
                new Families(Map.of()), List.of());
    }

    /** The minimal profile with these path globs and modules left out of the scan. */
    public static Profile excluding(List<String> globs, List<String> modules) {
        return shop(new Scan(List.of("src/main/java"), globs, modules),
                new Components(List.of(new ComponentRule("com.acme.shop.modules", 1)), List.of("internal"), Map.of()),
                new Families(Map.of()), List.of());
    }
}
