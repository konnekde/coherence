package tech.konnek.coherence.modules.maven.internal;

import tech.konnek.coherence.modules.profile.Profile;
import tech.konnek.coherence.modules.reports.Reports;
import tech.konnek.coherence.modules.validation.ValidationResult;

import org.apache.maven.plugin.MojoFailureException;
import org.apache.maven.plugins.annotations.*;

import java.io.File;
import java.util.*;

/**
 * Reads the history the history goal wrote and writes validation.json and validation.html; it is a goal, not the
 * lifecycle phase of the same name, and has no phase of its own, so it runs only when named.
 */
@Mojo(name = "validate", aggregator = true, threadSafe = true)
public class ValidateMojo extends CoherenceMojo {

    @Parameter(property = "coherence.historyFile")
    private File historyFile;

    @Override
    public void execute() throws MojoFailureException {
        final PluginSettings settings = new PluginSettings(profilePath(), outputPath(), false, false, Map.of(), null,
                PluginSettings.DEFAULT_CHANGES, PluginSettings.DEFAULT_CHANGES,
                Optional.ofNullable(historyFile).map(File::toPath).orElse(null));
        final Profile loaded = PluginRun.profile(session(), settings);
        final Reports reports = PluginRun.reports(loaded);
        final ValidationResult result = PluginRun.validation(session(), settings,
                PluginRun.readHistory(session(), reports, settings.historyFile()), loaded);
        PluginRun.write(session(), settings.outputDirectory(),
                () -> reports.write(result, settings.outputDirectory()), getLog());
        getLog().info(result.summary());
    }
}
