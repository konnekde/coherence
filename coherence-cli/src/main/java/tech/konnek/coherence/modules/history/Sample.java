package tech.konnek.coherence.modules.history;

import tech.konnek.coherence.modules.check.ProjectScore;
import tech.konnek.coherence.modules.git.Commit;
import tech.konnek.coherence.modules.measure.ComponentMeasures;

import java.util.List;

/**
 * The measurement of one change. {@code reason} says why a failed sample failed; {@code reliable}, {@code score}
 * and {@code components} are set for a measured sample only.
 */
public record Sample(int ordinal, Commit commit, String period, SampleStatus status, String reason, Boolean reliable,
                     ProjectScore score, List<ComponentMeasures> components) {

    public Sample {
        components = List.copyOf(components);
    }

    /**
     * The sample of the change that {@code sha} names in {@code repository}, as a file names it; {@code period} is
     * the sample's label, null when sampled by changes.
     */
    public static Sample of(String repository, int ordinal, String sha, String period, SampleStatus status,
                            String reason, Boolean reliable, ProjectScore score, List<ComponentMeasures> components) {
        return new Sample(ordinal, new Commit(repository, sha), period, status, reason, reliable, score, components);
    }

    /** The full object name of the sampled change. */
    public String sha() {
        return commit.sha();
    }
}
