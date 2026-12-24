package tech.konnek.coherence.modules.cli.internal;

import tech.konnek.coherence.modules.change.Period;
import tech.konnek.coherence.modules.check.Maxima;
import tech.konnek.coherence.modules.git.*;
import tech.konnek.coherence.modules.history.*;
import tech.konnek.coherence.modules.measure.MeasureFactory;
import tech.konnek.coherence.modules.profile.*;
import tech.konnek.coherence.modules.reports.ReportsFactory;

import java.io.*;
import java.util.*;

/** The run of the history command: refuse what is wrong, sample the main line, write both files, print the summary. */
final class HistoryRun {

    private final MeasureOptions options;

    private final String every;

    private final String window;

    private final String period;

    private final PrintStream out;

    private final PrintStream err;

    private final Environment env;

    private final Refusals refusals;

    HistoryRun(MeasureOptions options, String every, String window, String period, PrintStream out,
               PrintStream err, Environment env) {
        this.options = options;
        this.every = every;
        this.window = window;
        this.period = period;
        this.out = out;
        this.err = err;
        this.env = env;
        this.refusals = new Refusals(options, err);
    }

    int run() {
        final OptionalInt refused = refusals.optionProblem();
        if (refused.isPresent()) {
            return refused.getAsInt();
        }
        return period == null ? sampleByChanges() : sampleByPeriod();
    }

    private int sampleByPeriod() {
        if (unknown(period)) {
            return refusals.fail(Refusals.USAGE, "option --period must be day, week or month",
                    "pass --period day, week or month");
        }
        if (every != null || window != null) {
            return refusals.fail(Refusals.USAGE, "option --period cannot be combined with --every or --window",
                    "pass --period alone, or --every and --window");
        }
        return refusals.guard(() -> sample(new Sampling.ByPeriod(Period.named(period))));
    }

    private int sampleByChanges() {
        final OptionalInt wholeEvery = wholeNumber(orDefault(every));
        if (wholeEvery.isEmpty()) {
            return notWhole("--every");
        }
        final OptionalInt wholeWindow = wholeNumber(orDefault(window));
        if (wholeWindow.isEmpty()) {
            return notWhole("--window");
        }
        return refusals.guard(() -> sample(
                new Sampling.EveryChanges(wholeEvery.getAsInt(), wholeWindow.getAsInt())));
    }

    private static String orDefault(String option) {
        return option == null ? String.valueOf(Sampling.EveryChanges.DEFAULT_CHANGES) : option;
    }

    private static boolean unknown(String period) {
        try {
            Period.named(period);
            return false;
        } catch (IllegalArgumentException e) {
            return true;
        }
    }

    private int notWhole(String option) {
        return refusals.fail(Refusals.USAGE, "option %s must be a whole number of at least 1".formatted(option),
                "pass %s with a number such as 100".formatted(option));
    }

    private static OptionalInt wholeNumber(String text) {
        try {
            final int number = Integer.parseInt(text);
            return number < 1 ? OptionalInt.empty() : OptionalInt.of(number);
        } catch (NumberFormatException e) {
            return OptionalInt.empty();
        }
    }

    private int sample(Sampling sampling) {
        final Profile profile = ProfileFactory.load(options.profile());
        final HistoryProgressLines progress = new HistoryProgressLines(
                env.stderrIsTerminal() ? err : new PrintStream(OutputStream.nullOutputStream()), env.clock(),
                env.cancel(), sampling);
        final GitRepository git = GitFactory.open(options.repo(), env.gitExecutable());
        final Commit head = git.resolve(options.rev());
        final HistoryResult result = HistoryFactory.history(MeasureFactory.coherence(), progress)
                .sample(git, head, profile, new HistoryOptions(sampling, options.strict()));
        progress.finish();
        if (result.shallow()) {
            err.print("warning: shallow clone; history sees only the last "
                    + result.samples().get(result.samples().size() - 1).ordinal() + " changes\n");
        }
        try {
            ReportsFactory.reports(env.clock(), ToolVersion.current(), Maxima.of(profile, Map.of()))
                    .write(result, options.reports()).forEach(file -> out.println("wrote " + file));
        } catch (UncheckedIOException e) {
            return refusals.writeProblem();
        }
        out.println(HistorySummary.of(result));
        return 0;
    }
}
