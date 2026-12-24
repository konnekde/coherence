package tech.konnek.coherence;

import tech.konnek.coherence.modules.change.SpreadWindow;
import tech.konnek.coherence.modules.check.*;
import tech.konnek.coherence.modules.history.*;
import tech.konnek.coherence.modules.measure.ComponentMeasures;
import tech.konnek.coherence.modules.profile.ScoreMode;

import java.util.*;

/** Histories for tests, built from the samples a test cares about; a change's commit is the in-memory one. */
public final class HistoryFixtures {

    public static final String ORDERS = "com.acme.shop.modules.orders";

    private HistoryFixtures() {
    }

    /** A measured sample with a worst-mode score of this worst and mean, and a score of {@code worst} for orders. */
    public static Sample ok(int ordinal, boolean reliable, double worst, double mean, ComponentMeasures... components) {
        final List<ComponentScore> scores = Arrays.stream(components)
                .map(component -> new ComponentScore(component.name(), worst, "normalized_entropy")).toList();
        return new Sample(ordinal, InMemoryGitRepository.commit(ordinal), null, SampleStatus.OK, null, reliable,
                new ProjectScore(ScoreMode.WORST, worst, worst, ORDERS, "normalized_entropy", mean, scores),
                List.of(components));
    }

    public static Sample empty(int ordinal) {
        return new Sample(ordinal, InMemoryGitRepository.commit(ordinal), null, SampleStatus.EMPTY, null, null, null,
                List.of());
    }

    public static Sample failed(int ordinal, String reason) {
        return new Sample(ordinal, InMemoryGitRepository.commit(ordinal), null, SampleStatus.FAILED, reason, null, null,
                List.of());
    }

    public static HistoryResult history(List<Sample> samples, List<Migration> migrations, List<Birth> births) {
        return history(samples, migrations, births, List.of());
    }

    public static HistoryResult history(List<Sample> samples, List<Migration> migrations, List<Birth> births,
                                        List<SpreadWindow> spread) {
        return history(new Sampling.EveryChanges(Sampling.EveryChanges.DEFAULT_CHANGES,
                Sampling.EveryChanges.DEFAULT_CHANGES), samples, migrations, births, spread);
    }

    /** A history that says it was sampled this way; null for a file written before the sampling was recorded. */
    public static HistoryResult history(Sampling sampling, List<Sample> samples, List<Migration> migrations,
                                        List<Birth> births, List<SpreadWindow> spread) {
        return new HistoryResult(InMemorySourceTree.REPOSITORY, Profiles.HASH, false, sampling, samples, migrations,
                births, spread);
    }

    /** The sample, labelled with the period it stands for. */
    public static Sample labelled(Sample sample, String period) {
        return new Sample(sample.ordinal(), sample.commit(), period, sample.status(), sample.reason(),
                sample.reliable(), sample.score(), sample.components());
    }
}
