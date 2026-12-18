package tech.konnek.coherence.modules.check;

import tech.konnek.coherence.modules.measure.*;

import java.util.*;

/**
 * The components over a maximum, one entry per component and measure, the furthest over first. Values are compared
 * after rounding to the 4 decimals report.json keeps, so a check on the report reads the same as one in memory.
 */
public final class Breaches {

    private static final Comparator<Breach> FURTHEST_OVER_FIRST = Comparator
            .comparingDouble((Breach breach) -> breach.value() / breach.maximum()).reversed()
            .thenComparing(Breach::component);

    private Breaches() {
    }

    public static List<Breach> of(Measurement measurement, Maxima maxima) {
        return measurement.components().stream().flatMap(component -> Reading.forComponent(component).stream())
                .flatMap(reading -> breach(reading, maxima).stream())
                .sorted(FURTHEST_OVER_FIRST).toList();
    }

    private static Optional<Breach> breach(Reading reading, Maxima maxima) {
        return maxima.maximum(reading.measure().key()).stream().boxed().findFirst()
                .filter(maximum -> reading.value() > maximum)
                .map(maximum -> new Breach(reading.component(), reading.measure().key(), reading.value(), maximum,
                        reading.where()));
    }
}
