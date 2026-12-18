package tech.konnek.coherence.modules.reports.internal;

import tech.konnek.coherence.modules.validation.ValidationResult;

/** One file of the validation report: its name and its content. */
public interface ValidationFile {

    String name();

    String render(ValidationResult validation);
}
