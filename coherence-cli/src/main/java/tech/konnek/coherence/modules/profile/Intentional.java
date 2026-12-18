package tech.konnek.coherence.modules.profile;

import java.util.List;

/** A mix of ways the maintainer wants: reported, but not ranked. */
public record Intentional(String component, String concern, List<String> families) {

    public Intentional {
        families = List.copyOf(families);
    }
}
