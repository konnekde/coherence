package tech.konnek.coherence.modules.measure;

import tech.konnek.coherence.modules.snapshot.SkippedFile;

import java.util.List;

/**
 * How much of the source the measurement could read: files seen (skipped ones included) and files skipped; and how
 * well the type names could be read: the share of them that could not be told apart; and how tangled the types are:
 * the share of them in the largest set of types that use each other in a circle.
 */
public record DataQuality(int files, List<SkippedFile> skipped, double unresolvedReferences,
                          double largestSccShare) {

    private static final double RELIABLE_UP_TO = 0.02;

    public DataQuality {
        skipped = List.copyOf(skipped);
    }

    public double skippedRatio() {
        return skipped.size() / (double) files;
    }

    /** True when at most 2% of the files were skipped. */
    public boolean reliable() {
        return skippedRatio() <= RELIABLE_UP_TO;
    }
}
