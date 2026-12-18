package tech.konnek.coherence;

import tech.konnek.coherence.modules.cli.internal.Environment;
import tech.konnek.coherence.modules.maven.Leaker;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.lang.EvaluationResult;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ModuleRulesProbeTest {

    private final JavaClasses probe = new ClassFileImporter().importClasses(Leaker.class, Environment.class);

    @Test
    void a_plugin_class_reaching_into_the_cli_jars_internal_package_is_flagged() {
        final EvaluationResult result = ModuleRulesTest.internal_is_named_only_from_inside_its_module.evaluate(probe);

        assertTrue(result.hasViolation());
        assertTrue(result.getFailureReport().getDetails().stream().anyMatch(line -> line.contains("Leaker")));
    }
}
