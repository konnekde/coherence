package tech.konnek.coherence.modules.cli.internal;

import tech.konnek.coherence.modules.check.ProjectScore;
import tech.konnek.coherence.modules.measure.*;

import picocli.CommandLine.*;

import java.io.PrintStream;
import java.util.Locale;
import java.util.concurrent.Callable;

@Command(name = "measure", mixinStandardHelpOptions = true,
        description = "Measures the committed HEAD and writes report.json and index.html.")
final class MeasureCommand implements Callable<Integer> {

    private static final int PERCENT = 100;

    private final PrintStream out;

    private final PrintStream err;

    private final Environment env;

    @Mixin
    private MeasureOptions options;

    MeasureCommand(PrintStream out, PrintStream err, Environment env) {
        this.out = out;
        this.err = err;
        this.env = env;
    }

    @Override
    public Integer call() {
        return new MeasureRun(options, out, err, env).run((measurement, maxima, score) -> {
            out.println(summary(measurement, score));
            return 0;
        });
    }

    private static String summary(Measurement measurement, ProjectScore score) {
        final DataQuality quality = measurement.quality();
        return String.format(Locale.ROOT, "%d components, %d files, %d skipped (%.1f%%), %s, score %s",
                measurement.components().size(), quality.files(), quality.skipped().size(),
                quality.skippedRatio() * PERCENT, quality.reliable() ? "reliable" : "not reliable", score.summary());
    }
}
