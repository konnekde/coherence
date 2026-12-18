package tech.konnek.coherence;

import tech.konnek.coherence.modules.measure.*;

import java.util.*;

/** Types by qualified name, each using the types named after it, measured as one project. */
public final class TypeFixtures {

    private final InMemorySourceTree tree = new InMemorySourceTree().with("pom.xml", "<project/>");

    private String module = "";

    /** The types declared from now on sit in this module, a folder with its own pom. */
    public TypeFixtures inModule(String folder) {
        tree.with(folder + "/pom.xml", "<project/>");
        module = folder + "/";
        return this;
    }

    public TypeFixtures aClass(String qualifiedName, String... used) {
        return declare("class", qualifiedName, used);
    }

    public TypeFixtures anInterface(String qualifiedName, String... used) {
        return declare("interface", qualifiedName, used);
    }

    private TypeFixtures declare(String kind, String qualifiedName, String... used) {
        final int dot = qualifiedName.lastIndexOf('.');
        final String packageName = qualifiedName.substring(0, dot);
        final StringBuilder members = new StringBuilder();
        for (int index = 0; index < used.length; index++) {
            members.append("%s f%d;".formatted(used[index], index));
        }
        tree.with(module + "src/main/java/" + qualifiedName.replace('.', '/') + ".java",
                "package %s;\n%s %s { %s }\n".formatted(packageName, kind, qualifiedName.substring(dot + 1),
                        members));
        return this;
    }

    public Measurement measurement() {
        return MeasureFactory.coherence().measure(tree, Profiles.minimal());
    }
}
