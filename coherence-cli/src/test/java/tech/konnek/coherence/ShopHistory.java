package tech.konnek.coherence;

import tech.konnek.coherence.modules.profile.*;

import java.util.*;

/**
 * A history of the shop, one change after another: each change holds the component orders with its types spread over
 * the ways of the job database in the shares the test gives (the types of the ways it names first, the rest on the
 * last way). The ways are jdbc and jpa unless the test names others.
 */
public final class ShopHistory {

    private static final String BROKEN_FILE = "public class Broken { void f( { }";

    private final Profile profile;

    private final int types;

    private final Map<String, String> importOfWay;

    private final InMemoryGitRepository repository;

    private ShopHistory(Profile profile, int types, Map<String, String> importOfWay, int changes) {
        this.profile = profile;
        this.types = types;
        this.importOfWay = importOfWay;
        this.repository = new InMemoryGitRepository(changes);
    }

    /** Changes of 100 types each on the ways jdbc and jpa, {@code changes} of them in all. */
    public static ShopHistory ofJdbcAndJpa(int changes) {
        return ofJdbcAndJpa(changes, 100);
    }

    public static ShopHistory ofJdbcAndJpa(int changes, int types) {
        final Map<String, String> imports = new LinkedHashMap<>();
        imports.put("jdbc", "java.sql.Connection");
        imports.put("jpa", "jakarta.persistence.Entity");
        return new ShopHistory(Profiles.database(), types, imports, changes);
    }

    /** Changes of 100 types each on these ways of the job database, each recognised by the package of the import. */
    public static ShopHistory ofWays(int changes, Map<String, String> importOfWay) {
        final Map<String, Family> families = new LinkedHashMap<>();
        importOfWay.forEach((way, imported) -> families.put(way,
                Profiles.way(Set.of("db"), new ImportPrefix(imported.substring(0, imported.lastIndexOf('.'))))));
        final int types = 100;
        return new ShopHistory(Profiles.database(families), types, importOfWay, changes);
    }

    public InMemoryGitRepository repository() {
        return repository;
    }

    public Profile profile() {
        return profile;
    }

    /** The change with this ordinal holds types in these percent of the ways, in the order of the ways. */
    public ShopHistory at(int ordinal, double... percent) {
        repository.tree(ordinal, tree(percent, 0));
        return this;
    }

    /** As {@link #at}, and a twentieth of the files cannot be parsed, so the change is not reliable. */
    public ShopHistory unreliableAt(int ordinal, double... percent) {
        repository.tree(ordinal, tree(percent, types / 20));
        return this;
    }

    private InMemorySourceTree tree(double[] percent, int broken) {
        final OrdersTree orders = new OrdersTree();
        final List<String> ways = new ArrayList<>(importOfWay.keySet());
        int placed = 0;
        for (int index = 0; index < ways.size(); index++) {
            final int count = index < percent.length ? (int) Math.round(types * percent[index] / 100)
                    : types - placed;
            orders.types(count, "db", ways.get(index), importOfWay.get(ways.get(index)));
            placed += count;
        }
        for (int index = 1; index <= broken; index++) {
            orders.source("db", "Broken" + index, BROKEN_FILE);
        }
        return orders.tree();
    }
}
