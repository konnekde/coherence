package tech.konnek.coherence;

/**
 * Changes to the shop, one commit each: a change adds one type to the component orders (and the first one the pom),
 * the numbering of the types goes on across the changes of one history.
 */
public final class ShopChanges {

    private static final String ORDERS = "com.acme.shop.modules.orders";

    private final FixtureRepo repo;

    private int added;

    public ShopChanges(FixtureRepo repo) {
        this.repo = repo.write("pom.xml", "<project/>");
    }

    /** This many changes, each adding one type. */
    public ShopChanges changes(int count) {
        for (int change = 0; change < count; change++) {
            added++;
            repo.write("src/main/java/%s/Orders%d.java".formatted(ORDERS.replace('.', '/'), added),
                    "package %s;\npublic class Orders%d {}\n".formatted(ORDERS, added)).commit("change " + added);
        }
        return this;
    }

    /** One change that deletes every Java source. */
    public ShopChanges withoutJava() {
        repo.git("rm", "--quiet", "-r", "src");
        repo.commit("no Java left");
        return this;
    }

    public FixtureRepo repo() {
        return repo;
    }
}
