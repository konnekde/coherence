package tech.konnek.coherence.modules.validation;

import tech.konnek.coherence.modules.change.ChangeFactory;
import tech.konnek.coherence.modules.git.GitRepository;
import tech.konnek.coherence.modules.validation.internal.DefaultValidation;

public final class ValidationFactory {

    private ValidationFactory() {
    }

    /** The validation reads the files each change touched from {@code git}. */
    public static Validation validation(GitRepository git) {
        return new DefaultValidation(ChangeFactory.spread(git));
    }
}
