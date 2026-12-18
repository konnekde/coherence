package tech.konnek.coherence.modules.measure;

import java.util.*;

/**
 * How one job is done in one layer of one component, over the {@code types} the layer holds: the share of each way
 * that is present and the figures that follow from the shares. A figure is null when there is no data for it.
 * {@code belowFloor} are the ways too few types use to count; {@code mixingPoints} are the types that use more than
 * one way; {@code outOfRoleUsage} are the ways used in a layer they are not allowed in, which the shares leave out;
 * {@code intentional} says the profile names this mix of ways as wanted.
 */
public record MixRow(String role, String concern, int types, Map<String, Double> shares, Double entropyBits,
                     Double effectiveFamilies, Double normalizedEntropy, double coverage,
                     List<String> belowFloor, List<String> mixingPoints, List<String> outOfRoleUsage,
                     boolean intentional) {

    public MixRow {
        shares = Map.copyOf(shares);
        belowFloor = List.copyOf(belowFloor);
        mixingPoints = List.copyOf(mixingPoints);
        outOfRoleUsage = List.copyOf(outOfRoleUsage);
    }
}
