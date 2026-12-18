package tech.konnek.coherence;

/** A source tree of the shop: types written one by one into the layers of one component below the modules. */
public final class OrdersTree {

    private final InMemorySourceTree tree = new InMemorySourceTree().with("pom.xml", "<project/>");

    private String component = "orders";

    /** The component the next types go to. */
    public OrdersTree component(String name) {
        this.component = name;
        return this;
    }

    /** One type in the layer, importing these names. */
    public OrdersTree type(String layer, String name, String... imports) {
        final String packageName = "com.acme.shop.modules." + component + "." + layer;
        final StringBuilder source = new StringBuilder("package " + packageName + ";\n");
        for (final String imported : imports) {
            source.append("import ").append(imported).append(";\n");
        }
        source.append("public class ").append(name).append(" {}\n");
        tree.with("src/main/java/" + packageName.replace('.', '/') + "/" + name + ".java", source.toString());
        return this;
    }

    /** One type in the layer, written out: {@code afterPackage} is everything the file holds below its package. */
    public OrdersTree source(String layer, String name, String afterPackage) {
        final String packageName = "com.acme.shop.modules." + component + "." + layer;
        tree.with("src/main/java/" + packageName.replace('.', '/') + "/" + name + ".java",
                "package " + packageName + ";\n" + afterPackage + "\n");
        return this;
    }

    /** Several types, named {@code <prefix>1} to {@code <prefix>count}, each importing these names. */
    public OrdersTree types(int count, String layer, String prefix, String... imports) {
        for (int number = 1; number <= count; number++) {
            type(layer, prefix + number, imports);
        }
        return this;
    }

    public InMemorySourceTree tree() {
        return tree;
    }
}
