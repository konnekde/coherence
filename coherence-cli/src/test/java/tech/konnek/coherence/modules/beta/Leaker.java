package tech.konnek.coherence.modules.beta;

import tech.konnek.coherence.modules.alpha.internal.Hidden;

public final class Leaker {

    public String leak() {
        return new Hidden().secret();
    }
}
