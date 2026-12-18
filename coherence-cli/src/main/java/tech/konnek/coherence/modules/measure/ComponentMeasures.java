package tech.konnek.coherence.modules.measure;

import java.util.List;

/**
 * What is measured of one component; the same package name in two modules is two components. {@code group} is
 * null when the profile puts the component in none. {@code unresolvedReferences} is the share of the type names its
 * types use that could not be told apart; null when they use none.
 */
public record ComponentMeasures(String name, String module, String group, Size size, List<MixRow> paradigmMix,
                                Suppressions suppressions, Degree degree, Reach reach, Double unresolvedReferences,
                                List<CrossFamily> crossFamilyReach) {

    public ComponentMeasures {
        paradigmMix = List.copyOf(paradigmMix);
        crossFamilyReach = List.copyOf(crossFamilyReach);
    }
}
