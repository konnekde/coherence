package tech.konnek.coherence.modules.cli.internal;

import tech.konnek.coherence.modules.check.*;
import tech.konnek.coherence.modules.measure.Measurement;

import picocli.CommandLine.*;

import java.io.PrintStream;
import java.util.concurrent.Callable;

@Command(name = "check", mixinStandardHelpOptions = true,
        description = "Measures like measure, then exits 7 when the project score is above 1.00.")
final class CheckCommand implements Callable<Integer> {

    private static final int FAILED = 7;

    private final PrintStream out;

    private final PrintStream err;

    private final Environment env;

    @Mixin
    private MeasureOptions options;

    CheckCommand(PrintStream out, PrintStream err, Environment env) {
        this.out = out;
        this.err = err;
        this.env = env;
    }

    @Override
    public Integer call() {
        return new MeasureRun(options, out, err, env).run(this::judge);
    }

    private int judge(Measurement measurement, Maxima maxima, ProjectScore score) {
        out.println(CheckMessage.of(score, Breaches.of(measurement, maxima), maxima));
        return score.failed() ? FAILED : 0;
    }
}
