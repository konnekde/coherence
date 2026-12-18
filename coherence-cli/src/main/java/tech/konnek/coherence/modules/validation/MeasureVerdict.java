package tech.konnek.coherence.modules.validation;

import java.util.List;

/**
 * What the history says of one measure: the components it had a value for ({@code n}), how each proxy for costly
 * change goes with it, and the verdict across components and over time. {@code longitudinal} is null where the
 * history cannot show the measure over time.
 */
public record MeasureVerdict(String measure, int n, List<ProxyResult> proxies, Verdict crossSectional,
                             Verdict longitudinal) {

    public MeasureVerdict {
        proxies = List.copyOf(proxies);
    }
}
