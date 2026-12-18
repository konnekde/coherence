package tech.konnek.coherence.modules.measure;

import java.util.*;

/**
 * The suppressions of one component: {@code perKloc} is their number per 1000 lines, null when the component has no
 * lines; {@code byKind} counts each kind that occurs, in the order of the profile's list.
 */
public record Suppressions(Double perKloc, Map<String, Integer> byKind) {

    public Suppressions {
        byKind = Collections.unmodifiableMap(new LinkedHashMap<>(byKind));
    }
}
