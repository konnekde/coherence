package tech.konnek.coherence.modules.profile;

import java.util.*;

/** The layers: each role is named by the folder segments that mean it. */
public record Roles(Map<String, List<String>> segmentsByRole) {

    public Roles {
        segmentsByRole = Map.copyOf(segmentsByRole);
    }
}
