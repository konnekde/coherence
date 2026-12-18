package tech.konnek.coherence.modules.profile;

import java.util.*;

/** How packages group into components: prefix rules, segments folded away, and named groups of prefixes. */
public record Components(List<ComponentRule> rules, List<String> fold, Map<String, String> groups) {

    public Components {
        rules = List.copyOf(rules);
        fold = List.copyOf(fold);
        groups = Map.copyOf(groups);
    }
}
