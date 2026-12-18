package tech.konnek.coherence.modules.measure;

import java.util.List;

/**
 * Everything measured on one commit. {@code classes} holds every counted type; {@code report.json} does not carry
 * them.
 */
public record Measurement(Provenance provenance, List<ComponentMeasures> components, List<ClassMeasures> classes,
                          DataQuality quality, TypeMap typeMap) {

    public Measurement {
        components = List.copyOf(components);
        classes = List.copyOf(classes);
    }
}
