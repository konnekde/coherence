package tech.konnek.coherence.modules.measure;

import tech.konnek.coherence.modules.measure.internal.DefaultCoherence;
import tech.konnek.coherence.modules.snapshot.SnapshotsFactory;

public final class MeasureFactory {

    private MeasureFactory() {
    }

    public static Coherence coherence() {
        return new DefaultCoherence(SnapshotsFactory.snapshots());
    }
}
