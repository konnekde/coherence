package tech.konnek.coherence.modules.maven.internal;

import tech.konnek.coherence.modules.change.Period;
import tech.konnek.coherence.modules.check.*;
import tech.konnek.coherence.modules.git.*;
import tech.konnek.coherence.modules.history.*;
import tech.konnek.coherence.modules.measure.*;
import tech.konnek.coherence.modules.profile.*;
import tech.konnek.coherence.modules.reports.*;
import tech.konnek.coherence.modules.validation.*;
import tech.konnek.coherence.utils.Progress;

import org.apache.maven.execution.MavenSession;
import org.apache.maven.plugin.MojoFailureException;
import org.apache.maven.plugin.logging.Log;

import java.io.UncheckedIOException;
import java.nio.file.*;
import java.time.Clock;
import java.util.*;
import java.util.function.Supplier;

final class PluginRun {

    private static final String GIT = "git";

    private static final String HEAD = "HEAD";

    private static final String DEV_VERSION = "dev";

    private static final String UNREADABLE_NEXT =
            "fix or exclude the unreadable files, or run without -Dcoherence.strict=true";

    private PluginRun() {
    }

    static Profile profile(MavenSession session, PluginSettings settings) throws MojoFailureException {
        final String shown = shown(session, settings.profile());
        if (Files.notExists(settings.profile())) {
            throw failure("profile file %s not found".formatted(shown),
                    "put coherence.json at the project root or set coherence.profile");
        }
        return load(settings.profile(), shown);
    }

    static Measurement measure(MavenSession session, PluginSettings settings, Profile profile)
            throws MojoFailureException {
        final Measurement measurement = committed(root(session), profile);
        final DataQuality quality = measurement.quality();
        if (settings.strict() && !quality.reliable()) {
            throw failure("%d of %d files cannot be read and --strict is set".formatted(quality.skipped().size(),
                    quality.files()), UNREADABLE_NEXT);
        }
        return measurement;
    }

    /** The history of the main line up to HEAD, sampled as {@code settings} say: every N changes or by period. */
    static HistoryResult history(MavenSession session, PluginSettings settings, Profile profile, Log log)
            throws MojoFailureException {
        final Sampling sampling = sampling(settings);
        final GitRepository git = GitFactory.open(root(session), GIT);
        final HistoryProgress progress = (index, total, unit, period) -> {
            if (index == 1) {
                log.info(new HistoryHeader(total, sampling).toString());
            }
            return Progress.NONE;
        };
        final HistoryResult result;
        try {
            result = HistoryFactory.history(MeasureFactory.coherence(), progress)
                    .sample(git, git.resolve(HEAD), profile, new HistoryOptions(sampling, settings.strict()));
        } catch (RepositoryException e) {
            throw repositoryFailure(root(session), e);
        } catch (HistoryException e) {
            throw failure(e.getMessage(), switch (e.reason()) {
                case UNRELIABLE -> UNREADABLE_NEXT;
                case NO_JAVA, ALL_FAILED -> e.next();
            });
        }
        if (result.shallow()) {
            log.warn("warning: shallow clone; history sees only the last %d changes".formatted(
                    result.samples().getLast().ordinal()));
        }
        return result;
    }

    /** The reports of the history and validation goals, which show no maxima of their own. */
    static Reports reports(Profile profile) {
        return ReportsFactory.reports(Clock.systemUTC(), version(), Maxima.of(profile, Map.of()));
    }

    /** The history the history goal wrote to {@code file}. */
    static HistoryResult readHistory(MavenSession session, Reports reports, Path file) throws MojoFailureException {
        if (Files.notExists(file)) {
            throw failure("%s not found".formatted(shown(session, file)),
                    "add the history goal before validate, or set coherence.historyFile");
        }
        try {
            return reports.readHistory(file);
        } catch (ReportException e) {
            throw failure(e.getMessage().replace(file.toString(), shown(session, file)), e.next());
        }
    }

    /** Which measures go with costly change, from the history and the changes up to its newest sample. */
    static ValidationResult validation(MavenSession session, PluginSettings settings, HistoryResult history,
                                       Profile profile) throws MojoFailureException {
        final GitRepository git = GitFactory.open(root(session), GIT);
        try {
            if (!history.repository().equals(git.resolve(HEAD).repository())) {
                throw failure("%s was made from another repository".formatted(shown(session, settings.historyFile())),
                        "run history again on this repository");
            }
            if (!history.profileHash().equals(profile.hash())) {
                throw failure("%s was made with another profile".formatted(shown(session, settings.historyFile())),
                        "run history again with this profile");
            }
            return ValidationFactory.validation(git)
                    .validate(history, git.changeUnits(history.samples().getLast().commit()), profile);
        } catch (RepositoryException e) {
            throw repositoryFailure(root(session), e);
        }
    }

    /** Writes the files into {@code out} and logs each; a folder that cannot be written to fails the build. */
    static void write(MavenSession session, Path out, Supplier<List<Path>> writing, Log log)
            throws MojoFailureException {
        final List<Path> files;
        try {
            files = writing.get();
        } catch (UncheckedIOException e) {
            throw failure("cannot write to %s".formatted(shown(session, out)),
                    "choose an output folder you can write to");
        }
        files.forEach(file -> log.info("wrote %s".formatted(shown(session, file))));
    }

    /** The maxima of the profile, replaced by those the pom sets. */
    static Maxima maxima(Profile loaded, PluginSettings settings) throws MojoFailureException {
        try {
            return Maxima.of(loaded, settings.maxima());
        } catch (InvalidMaximumException e) {
            throw failure("%s must be a number above 0 or off".formatted(
                    PluginSettings.parameterOf(Measure.named(e.measure()))),
                    "set a number above 0 or off, or remove the parameter");
        }
    }

    /** The score mode the pom sets, or else the profile's. */
    static ScoreMode mode(Profile loaded, PluginSettings settings) throws MojoFailureException {
        if (settings.score() == null) {
            return loaded.score();
        }
        try {
            return ScoreMode.named(settings.score());
        } catch (IllegalArgumentException e) {
            throw failure("%s must be worst or mean".formatted(PluginSettings.SCORE_PARAMETER),
                    "set worst or mean, or remove the parameter");
        }
    }

    /** The path as the build log shows it: relative to the root project. */
    static String shown(MavenSession session, Path file) {
        return root(session).relativize(file).toString();
    }

    static String version() {
        return Optional.ofNullable(PluginRun.class.getPackage().getImplementationVersion()).orElse(DEV_VERSION);
    }

    static MojoFailureException failure(String cause, String next) {
        return new MojoFailureException("cause: %s%nnext: %s".formatted(cause, next));
    }

    private static Sampling sampling(PluginSettings settings) throws MojoFailureException {
        if (settings.period() == null) {
            wholeNumber(PluginSettings.EVERY_PARAMETER, settings.every());
            wholeNumber(PluginSettings.WINDOW_PARAMETER, settings.window());
            return new Sampling.EveryChanges(orDefault(settings.every()), orDefault(settings.window()));
        }
        final Period period = period(settings.period());
        if (settings.every() != null || settings.window() != null) {
            throw failure("%s cannot be combined with %s or %s".formatted(PluginSettings.PERIOD_PARAMETER,
                    PluginSettings.EVERY_PARAMETER, PluginSettings.WINDOW_PARAMETER),
                    "set %s alone, or %s and %s".formatted(PluginSettings.PERIOD_PARAMETER,
                            PluginSettings.EVERY_PARAMETER, PluginSettings.WINDOW_PARAMETER));
        }
        return new Sampling.ByPeriod(period);
    }

    private static Period period(String text) throws MojoFailureException {
        try {
            return Period.named(text);
        } catch (IllegalArgumentException e) {
            throw failure("%s must be day, week or month".formatted(PluginSettings.PERIOD_PARAMETER),
                    "set %s to day, week or month".formatted(PluginSettings.PERIOD_PARAMETER));
        }
    }

    private static int orDefault(Integer value) {
        return Optional.ofNullable(value).orElse(Sampling.EveryChanges.DEFAULT_CHANGES);
    }

    private static void wholeNumber(String parameter, Integer value) throws MojoFailureException {
        if (value != null && value < 1) {
            throw failure("%s must be a whole number of at least 1".formatted(parameter),
                    "set %s to a number such as 100".formatted(parameter));
        }
    }

    private static Path root(MavenSession session) {
        return session.getTopLevelProject().getBasedir().toPath();
    }

    private static Measurement committed(Path root, Profile profile) throws MojoFailureException {
        final GitRepository git = GitFactory.open(root, GIT);
        try {
            return MeasureFactory.coherence().measure(git.sourceTree(git.resolve(HEAD)), profile);
        } catch (RepositoryException e) {
            throw repositoryFailure(root, e);
        }
    }

    private static MojoFailureException repositoryFailure(Path root, RepositoryException problem) {
        if (problem.reason() != RepositoryException.Reason.NOT_A_REPOSITORY) {
            throw problem;
        }
        return failure("%s is not a git repository".formatted(root), "run the build inside a git repository");
    }

    private static Profile load(Path file, String shown) throws MojoFailureException {
        try {
            return ProfileFactory.load(file);
        } catch (ProfileException e) {
            throw failure(e.getMessage().replace(file.toString(), shown), e.next());
        }
    }
}
