package tech.konnek.coherence.modules.reports.internal;

import tech.konnek.coherence.modules.measure.*;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** The "Class map" part of {@code index.html}: the picture in a viewer that zooms and pans, with no library. */
final class ClassMapSection {

    private static final String RESOURCE = "class-map.html";

    private static final String ALT = "{alt}";

    private final String template;

    ClassMapSection() {
        try (InputStream stream = ClassMapSection.class.getResourceAsStream(RESOURCE)) {
            this.template = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    List<String> of(TypeMap typeMap) {
        return template.replace(ALT, describe(typeMap)).lines().toList();
    }

    private static String describe(TypeMap typeMap) {
        final long interfaces = typeMap.types().stream().filter(TypeNode::isInterface).count();
        final long packages = typeMap.types().stream().map(TypeNode::packageName).distinct().count();
        return "Class map: %d classes, %d interfaces, %d packages, %d usages".formatted(
                typeMap.types().size() - interfaces, interfaces, packages, typeMap.usages().size());
    }
}
