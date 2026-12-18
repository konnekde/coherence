package tech.konnek.coherence.modules.profile;

import java.util.*;

/** One way of doing a job: how to recognise it, where it is allowed, and why it exists. */
public record Family(List<Matcher> matchers, Set<String> allowedRoles, String rationale) {

    public Family {
        matchers = List.copyOf(matchers);
        allowedRoles = Set.copyOf(allowedRoles);
    }
}
