package tech.konnek.coherence;

import java.util.*;

/**
 * The Java files of types that use each other, each type alone in a component of its own: type {@code A} is in the
 * component {@code com.acme.shop.modules.a}, so a figure of that component is the figure of the type.
 */
public final class TypeGraph {

    public static final String MODULES = "com.acme.shop.modules.";

    private TypeGraph() {
    }

    /**
     * A pom, and for each edge {@code A->B} the types A and B, A holding a field of the type B; a lone {@code C} is
     * a type without edges.
     */
    public static Map<String, String> files(String... edges) {
        return files(Map.of(), edges);
    }

    /**
     * As {@link #files(String...)}, and each type named in {@code importsByType} also imports these names; a type
     * named only there is a type without edges.
     */
    public static Map<String, String> files(Map<String, List<String>> importsByType, String... edges) {
        final Map<String, List<String>> uses = new LinkedHashMap<>();
        for (final String edge : edges) {
            final String[] ends = edge.split("->");
            uses.computeIfAbsent(ends[0], type -> new ArrayList<>());
            if (ends.length > 1) {
                uses.get(ends[0]).add(ends[1]);
                uses.computeIfAbsent(ends[1], type -> new ArrayList<>());
            }
        }
        importsByType.keySet().forEach(type -> uses.computeIfAbsent(type, name -> new ArrayList<>()));
        final Map<String, String> files = new LinkedHashMap<>();
        files.put("pom.xml", "<project/>");
        uses.forEach((type, used) -> files.put(path(type),
                source(type, used, importsByType.getOrDefault(type, List.of()))));
        return files;
    }

    /** The component a type of this graph is in. */
    public static String component(String type) {
        return MODULES + type.toLowerCase(Locale.ROOT);
    }

    private static String path(String type) {
        return "src/main/java/" + component(type).replace('.', '/') + "/" + type + ".java";
    }

    private static String source(String type, List<String> used, List<String> imports) {
        final StringBuilder source = new StringBuilder("package " + component(type) + ";\n");
        imports.forEach(imported -> source.append("import ").append(imported).append(";\n"));
        used.forEach(other -> source.append("import ").append(component(other)).append('.').append(other)
                .append(";\n"));
        source.append("public class ").append(type).append(" {");
        used.forEach(other -> source.append(' ').append(other).append(" f").append(other).append(';'));
        return source.append(" }\n").toString();
    }
}
