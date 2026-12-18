package tech.konnek.coherence.modules.measure.internal;

import java.util.Optional;

/** What a type name written in a source file means: a project type, or a name that is not one. */
sealed interface Resolution {

    /** The project type the name is, measured or not; empty for a name that is none. */
    Optional<String> known();

    /** The name is the measured project type with this qualified name. */
    record Project(String type) implements Resolution {

        @Override
        public Optional<String> known() {
            return Optional.of(type);
        }
    }

    /** The name is the project type with this qualified name, which the scan leaves out: no edge goes to it. */
    record Excluded(String type) implements Resolution {

        @Override
        public Optional<String> known() {
            return Optional.of(type);
        }
    }

    /** A name that is no own type: a library or JDK name (external), or one that two or more own types fit. */
    enum Other implements Resolution {
        EXTERNAL, UNRESOLVED;

        @Override
        public Optional<String> known() {
            return Optional.empty();
        }
    }
}
