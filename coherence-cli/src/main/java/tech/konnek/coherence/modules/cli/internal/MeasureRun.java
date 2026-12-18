package tech.konnek.coherence.modules.cli.internal;

import tech.konnek.coherence.modules.check.*;
import tech.konnek.coherence.modules.git.*;
import tech.konnek.coherence.modules.measure.*;
import tech.konnek.coherence.modules.profile.*;
import tech.konnek.coherence.modules.reports.ReportsFactory;

import java.io.*;
import java.util.*;

/**
 * The run that measure and check share: refuse what is wrong with the options, the repository or the profile,
 * measure the commit and write the report. What the command says and exits with afterwards is the {@link Verdict}.
 */
final class MeasureRun {

    /** What a command does once the report is written: prints its own lines and answers the exit code. */
    interface Verdict {

        int after(Measurement measurement, Maxima maxima, ProjectScore score);
    }

    private final MeasureOptions options;

    private final PrintStream out;

    private final PrintStream err;

    private final Environment env;

    private final Refusals refusals;

    MeasureRun(MeasureOptions options, PrintStream out, PrintStream err, Environment env) {
        this.options = options;
        this.out = out;
        this.err = err;
        this.env = env;
        this.refusals = new Refusals(options, err);
    }

    int run(Verdict verdict) {
        final OptionalInt refused = refusals.optionProblem();
        if (refused.isPresent()) {
            return refused.getAsInt();
        }
        return refusals.guard(() -> measure(verdict));
    }

    private int measure(Verdict verdict) {
        final Profile loaded = ProfileFactory.load(options.profile());
        final ProgressLines progress = new ProgressLines(
                env.stderrIsTerminal() ? err : new PrintStream(OutputStream.nullOutputStream()), env.clock(),
                env.cancel());
        progress.started("read");
        final GitRepository git = GitFactory.open(options.repo(), env.gitExecutable());
        final Commit commit = git.resolve(options.rev());
        final Measurement measurement = MeasureFactory.coherence().measure(git.sourceTree(commit), loaded, progress);
        progress.finish();
        if (measurement.quality().files() == 0) {
            return refusals.fail(Refusals.REPOSITORY_PROBLEM, "no Java sources under the source roots "
                    + String.join(", ", loaded.scan().sourceRoots()),
                    "name the folders that hold your code in the scan section of the profile");
        }
        if (options.strict() && !measurement.quality().reliable()) {
            return refusals.fail(Refusals.UNRELIABLE, "%d of %d files cannot be read and --strict is set".formatted(
                    measurement.quality().skipped().size(), measurement.quality().files()),
                    "fix or exclude the unreadable files, or run without --strict");
        }
        final Maxima maxima = Maxima.of(loaded, Map.of());
        final ProjectScore score = Score.of(measurement, maxima, loaded.score());
        try {
            ReportsFactory.reports(env.clock(), ToolVersion.current(), maxima)
                    .write(measurement, score, options.reports()).forEach(file -> out.println("wrote " + file));
        } catch (UncheckedIOException e) {
            return refusals.writeProblem();
        }
        return verdict.after(measurement, maxima, score);
    }
}
