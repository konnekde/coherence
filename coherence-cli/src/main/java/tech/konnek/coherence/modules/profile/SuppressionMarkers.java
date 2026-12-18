package tech.konnek.coherence.modules.profile;

import java.util.List;

/**
 * The marks of a suppressed lint rule the maintainer counts: {@code SuppressWarnings} names the annotation of that
 * name, every other marker is text in a comment.
 */
public record SuppressionMarkers(List<String> markers) {

    public static final String SUPPRESS_WARNINGS = "SuppressWarnings";

    public SuppressionMarkers {
        markers = List.copyOf(markers);
    }
}
