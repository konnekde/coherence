package tech.konnek.coherence.modules.maven.internal;

import tech.konnek.coherence.modules.check.*;
import tech.konnek.coherence.modules.measure.Measurement;
import tech.konnek.coherence.modules.profile.*;
import tech.konnek.coherence.modules.reports.ReportsFactory;

import org.apache.maven.execution.MavenSession;
import org.apache.maven.plugin.MojoFailureException;
import org.apache.maven.plugins.annotations.*;
import org.apache.maven.reporting.*;

import java.io.File;
import java.time.Clock;
import java.util.*;

@Mojo(name = "report", defaultPhase = LifecyclePhase.VERIFY, aggregator = true, threadSafe = true)
public class ReportMojo extends AbstractMavenReport {

    @Parameter(defaultValue = "${session}", readonly = true, required = true)
    private MavenSession session;

    @Parameter(property = "coherence.profile", defaultValue = "${session.topLevelProject.basedir}/coherence.json")
    private File profile;

    @Parameter(property = "coherence.outputDirectory",
            defaultValue = "${session.topLevelProject.build.directory}/coherence")
    private File coherenceOutputDirectory;

    @Parameter(property = PluginSettings.SCORE_PARAMETER)
    private String score;

    @Parameter(property = PluginSettings.ENTROPY_PARAMETER)
    private String maxNormalizedEntropy;

    @Parameter(property = PluginSettings.SUPPRESSIONS_PARAMETER)
    private String maxSuppressionsPerKloc;

    @Parameter(property = PluginSettings.FAN_OUT_PARAMETER)
    private String maxFanOutP90;

    @Parameter(property = PluginSettings.FAN_IN_PARAMETER)
    private String maxFanInP90;

    @Parameter(property = PluginSettings.REACH_PARAMETER)
    private String maxReachP90Normalized;

    @Parameter(property = PluginSettings.CROSS_FAMILY_PARAMETER)
    private String maxCrossFamilyReach;

    @Parameter(property = "coherence.skip", defaultValue = "false")
    private boolean skip;

    @Parameter(property = PluginSettings.STRICT_PARAMETER, defaultValue = "false")
    private boolean strict;

    @Override
    public String getOutputName() {
        return "coherence";
    }

    @Override
    public String getName(Locale locale) {
        return "Coherence";
    }

    @Override
    public String getDescription(Locale locale) {
        return "Where the code does one job in competing ways";
    }

    @Override
    public boolean canGenerateReport() {
        return project.isExecutionRoot() && !settings().skip();
    }

    @Override
    protected void executeReport(Locale locale) throws MavenReportException {
        final PluginSettings settings = settings();
        final Profile loaded = profile(settings);
        final Measurement measurement = measured(settings, loaded);
        final Maxima maxima = maxima(loaded, settings);
        ReportsFactory.reports(Clock.systemUTC(), PluginRun.version(), maxima)
                .write(measurement, Score.of(measurement, maxima, mode(loaded, settings)),
                        settings.outputDirectory())
                .forEach(file -> getLog().info("wrote " + file));
        new SitePage(getSink()).render(measurement);
    }

    private Maxima maxima(Profile loaded, PluginSettings settings) throws MavenReportException {
        try {
            return PluginRun.maxima(loaded, settings);
        } catch (MojoFailureException e) {
            throw new MavenReportException(e.getMessage(), e);
        }
    }

    private ScoreMode mode(Profile loaded, PluginSettings settings) throws MavenReportException {
        try {
            return PluginRun.mode(loaded, settings);
        } catch (MojoFailureException e) {
            throw new MavenReportException(e.getMessage(), e);
        }
    }

    private Profile profile(PluginSettings settings) throws MavenReportException {
        try {
            return PluginRun.profile(session, settings);
        } catch (MojoFailureException e) {
            throw new MavenReportException(e.getMessage(), e);
        }
    }

    private Measurement measured(PluginSettings settings, Profile loaded) throws MavenReportException {
        try {
            return PluginRun.measure(session, settings, loaded);
        } catch (MojoFailureException e) {
            throw new MavenReportException(e.getMessage(), e);
        }
    }

    private PluginSettings settings() {
        return new PluginSettings(profile.toPath(), coherenceOutputDirectory.toPath(), skip, strict,
                PluginSettings.maximaOf(maxNormalizedEntropy, maxSuppressionsPerKloc, maxFanOutP90, maxFanInP90,
                        maxReachP90Normalized, maxCrossFamilyReach), score);
    }
}
