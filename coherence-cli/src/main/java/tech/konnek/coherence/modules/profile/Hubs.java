package tech.konnek.coherence.modules.profile;

import java.util.Set;

/** The qualified names of the types the maintainer declares as hubs: reached by many on purpose, not walked through. */
public record Hubs(Set<String> types) {

    public Hubs {
        types = Set.copyOf(types);
    }
}
