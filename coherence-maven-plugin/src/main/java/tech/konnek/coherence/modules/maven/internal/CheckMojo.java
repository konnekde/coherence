package tech.konnek.coherence.modules.maven.internal;

import tech.konnek.coherence.modules.check.*;
import tech.konnek.coherence.modules.measure.Measurement;
import tech.konnek.coherence.modules.profile.*;
import tech.konnek.coherence.modules.reports.*;

import org.apache.maven.plugin.MojoFailureException;
import org.apache.maven.plugins.annotations.*;

import java.nio.file.Path;
import java.time.Clock;
import java.util.List;

/** Fails the build when the project score in the report.json that the report goal wrote is above 1.00. */
@Mojo(name = "check", defaultPhase = LifecyclePhase.VERIFY, aggregator = true, threadSafe = true)
public class CheckMojo extends CoherenceMojo {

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

    @Parameter(property = PluginSettings.SCORE_PARAMETER)
    private String score;

    @Parameter(property = "coherence.skip", defaultValue = "false")
    private boolean skip;

    @Override
    public void execute() throws MojoFailureException {
        if (skip) {
            return;
        }
        final PluginSettings settings = new PluginSettings(profilePath(), outputPath(), skip, false,
                PluginSettings.maximaOf(maxNormalizedEntropy, maxSuppressionsPerKloc, maxFanOutP90, maxFanInP90,
                        maxReachP90Normalized, maxCrossFamilyReach), score);
        final Profile loaded = PluginRun.profile(session(), settings);
        final Maxima maxima = PluginRun.maxima(loaded, settings);
        final ScoreMode mode = PluginRun.mode(loaded, settings);
        final Measurement measurement = report(settings, maxima);
        final ProjectScore projectScore = Score.of(measurement, maxima, mode);
        final List<Breach> breaches = Breaches.of(measurement, maxima);
        final String message = CheckMessage.of(projectScore, breaches, maxima);
        if (projectScore.failed()) {
            throw new MojoFailureException(message);
        }
        message.lines().forEach(breaches.isEmpty() ? getLog()::info : getLog()::warn);
    }

    private Measurement report(PluginSettings settings, Maxima maxima) throws MojoFailureException {
        final Path file = settings.outputDirectory().resolve("report.json");
        try {
            return ReportsFactory.reports(Clock.systemUTC(), PluginRun.version(), maxima).readReport(file);
        } catch (ReportException e) {
            throw PluginRun.failure(e.getMessage().replace(file.toString(), PluginRun.shown(session(), file)),
                    e.next());
        }
    }
}
