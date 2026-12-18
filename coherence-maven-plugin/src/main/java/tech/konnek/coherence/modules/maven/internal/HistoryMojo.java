package tech.konnek.coherence.modules.maven.internal;

import tech.konnek.coherence.modules.history.*;
import tech.konnek.coherence.modules.profile.Profile;
import tech.konnek.coherence.modules.reports.Reports;

import org.apache.maven.plugin.MojoFailureException;
import org.apache.maven.plugins.annotations.*;

import java.util.Map;

/** Samples the main line and writes history.json and history.html; it has no phase, so it runs only when named. */
@Mojo(name = "history", aggregator = true, threadSafe = true)
public class HistoryMojo extends CoherenceMojo {

    @Parameter(property = PluginSettings.STRICT_PARAMETER, defaultValue = "false")
    private boolean strict;

    @Parameter(property = PluginSettings.EVERY_PARAMETER, defaultValue = PluginSettings.DEFAULT_CHANGES_TEXT)
    private int every;

    @Parameter(property = PluginSettings.WINDOW_PARAMETER, defaultValue = PluginSettings.DEFAULT_CHANGES_TEXT)
    private int window;

    @Override
    public void execute() throws MojoFailureException {
        final PluginSettings settings = new PluginSettings(profilePath(), outputPath(), false, strict, Map.of(), null,
                every, window, null);
        final Profile loaded = PluginRun.profile(session(), settings);
        final HistoryResult result = PluginRun.history(session(), settings, loaded, getLog());
        final Reports reports = PluginRun.reports(loaded);
        PluginRun.write(session(), settings.outputDirectory(),
                () -> reports.write(result, settings.outputDirectory()), getLog());
        getLog().info(HistorySummary.of(result).toString());
    }
}
