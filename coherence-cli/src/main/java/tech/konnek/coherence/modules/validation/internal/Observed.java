package tech.konnek.coherence.modules.validation.internal;

import tech.konnek.coherence.modules.measure.ComponentMeasures;

/**
 * A component as the validation sees it: what was measured of it, the switches that were not finished in it, and how
 * many components the in-scope changes that touched it touched on average (null when none did).
 */
record Observed(ComponentMeasures measured, int migrations, Double meanSpread) {
}
