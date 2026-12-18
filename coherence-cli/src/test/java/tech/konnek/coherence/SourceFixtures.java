package tech.konnek.coherence;

import java.util.*;
import java.util.stream.*;

/** Java sources of the shop of the plan, as path to content. */
public final class SourceFixtures {

    public static final String ORDERS = "src/main/java/com/acme/shop/modules/orders/Orders.java";

    public static final String INVOICE = "src/main/java/com/acme/shop/modules/orders/Invoice.java";

    /** A type with two values of the annotation, one comment marker and one off-and-on pair: 4 suppressions. */
    public static final String SUPPRESSED = """
            %s({"unchecked", "rawtypes"})
            public class Orders {
                int f; // %s
                // %s
                int g;
                // CHECKSTYLE:ON
            }""".formatted(SuppressionWords.ANNOTATION, SuppressionWords.NO_PMD, SuppressionWords.CHECKSTYLE_OFF);

    private SourceFixtures() {
    }

    /** A pom and two top-level types of the component orders, one with a nested class: 25 and 15 lines. */
    public static Map<String, String> ordersWithTwoTypes() {
        final Map<String, String> files = new LinkedHashMap<>();
        files.put("pom.xml", "<project/>");
        files.put(ORDERS, padded("""
                package com.acme.shop.modules.orders;
                public class Orders {
                    static class Line {}
                }
                """, 25));
        files.put(INVOICE, padded("""
                package com.acme.shop.modules.orders;
                public class Invoice {}
                """, 15));
        return files;
    }

    /**
     * The shop of the check scenarios: orders holds these numbers of types using jpa and jdbc in its layer db (6 and 2
     * give shares of 75% and 25%, entropy 0.81); billing has 2000 lines and this many suppressions (15 give 7.50 per
     * 1000 lines).
     */
    public static Map<String, String> checkShop(int jpaTypes, int jdbcTypes, int billingSuppressions) {
        final Map<String, String> files = new LinkedHashMap<>();
        files.put("pom.xml", "<project/>");
        orderType(files, "Jpa", jpaTypes, "jakarta.persistence.Entity");
        orderType(files, "Jdbc", jdbcTypes, "java.sql.Connection");
        final String values = IntStream.rangeClosed(1, billingSuppressions).mapToObj("\"rule%d\""::formatted)
                .collect(Collectors.joining(", "));
        files.put("src/main/java/com/acme/shop/modules/billing/Billing.java", padded(
                "package com.acme.shop.modules.billing;\n%s({%s})\npublic class Billing {}\n"
                        .formatted(SuppressionWords.ANNOTATION, values), 2000));
        return files;
    }

    /**
     * The check shop of the score scenarios: orders has 4000 lines (entropy 0.81), billing 2000 lines and 15
     * suppressions (7.50 per 1000 lines), catalog 7350 lines and none. Against the maxima 0.50 and 5.00 the worst
     * component is orders at 1.62 and the mean is 0.71; against 0.90 and 8.00 they are 0.94 (billing) and 0.41.
     */
    public static Map<String, String> scoredShop() {
        final Map<String, String> files = checkShop(6, 2, 15);
        files.put("src/main/java/com/acme/shop/modules/orders/db/Jpa1.java", padded(
                "package com.acme.shop.modules.orders.db;\nimport jakarta.persistence.Entity;\npublic class Jpa1 {}\n",
                3979));
        files.put("src/main/java/com/acme/shop/modules/catalog/Catalog.java",
                padded("package com.acme.shop.modules.catalog;\npublic class Catalog {}\n", 7350));
        return files;
    }

    /**
     * The shop of the cross-family scenarios, all in the layer db of orders. The job database: A{jpa} uses N, which
     * uses B{jdbc}, and C{jpa} uses D{jpa}: share 0.25 and edge share 0.0. The job http: H1, H3 and H5 {rest} use
     * H2 and H4 {jdk}: share 0.60 and edge share 1.0.
     */
    public static Map<String, String> crossFamilyShop() {
        final Map<String, String> files = new LinkedHashMap<>();
        files.put("pom.xml", "<project/>");
        final String jpa = "jakarta.persistence.Entity";
        final String jdbc = "java.sql.Connection";
        final String rest = "org.springframework.web.client.RestClient";
        final String jdk = "java.net.http.HttpClient";
        crossFamilyType(files, "A", jpa, "N");
        crossFamilyType(files, "N", null, "B");
        crossFamilyType(files, "B", jdbc, null);
        crossFamilyType(files, "C", jpa, "D");
        crossFamilyType(files, "D", jpa, null);
        crossFamilyType(files, "H1", rest, "H2");
        crossFamilyType(files, "H2", jdk, null);
        crossFamilyType(files, "H3", rest, "H4");
        crossFamilyType(files, "H4", jdk, null);
        crossFamilyType(files, "H5", rest, "H2");
        return files;
    }

    /** Orders with the magnet Json, which A, B and C use: its fan-in is 3, so is the fan-in p90 of orders. */
    public static Map<String, String> magnetShop() {
        final Map<String, String> files = new LinkedHashMap<>();
        files.put("pom.xml", "<project/>");
        files.put("src/main/java/com/acme/shop/modules/orders/Json.java",
                "package com.acme.shop.modules.orders;\npublic class Json {}\n");
        Stream.of("A", "B", "C").forEach(name -> files.put(
                "src/main/java/com/acme/shop/modules/orders/%s.java".formatted(name),
                "package com.acme.shop.modules.orders;\npublic class %s { Json json; }\n".formatted(name)));
        return files;
    }

    private static void crossFamilyType(Map<String, String> files, String name, String imported, String uses) {
        files.put("src/main/java/com/acme/shop/modules/orders/db/%s.java".formatted(name),
                "package com.acme.shop.modules.orders.db;\n%spublic class %s {%s }\n".formatted(
                        imported == null ? "" : "import %s;\n".formatted(imported), name,
                        uses == null ? "" : " %s used;".formatted(uses)));
    }

    private static void orderType(Map<String, String> files, String prefix, int count, String imported) {
        for (int number = 1; number <= count; number++) {
            files.put("src/main/java/com/acme/shop/modules/orders/db/%s%d.java".formatted(prefix, number),
                    "package com.acme.shop.modules.orders.db;\nimport %s;\npublic class %s%d {}\n"
                            .formatted(imported, prefix, number));
        }
    }

    /** A pom and one file of the component orders: what it holds below its package, padded to this many lines. */
    public static InMemorySourceTree ordersFile(String afterPackage, int lines) {
        return new InMemorySourceTree().with("pom.xml", "<project/>").with(ORDERS,
                padded("package com.acme.shop.modules.orders;\n" + afterPackage + "\n", lines));
    }

    /** The source padded with blank lines to exactly this many physical lines. */
    public static String padded(String source, int lines) {
        return source + "\n".repeat(lines - (int) source.lines().count());
    }
}
