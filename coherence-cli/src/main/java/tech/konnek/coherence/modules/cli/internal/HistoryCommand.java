package tech.konnek.coherence.modules.cli.internal;

import picocli.CommandLine.*;

import java.io.PrintStream;
import java.util.concurrent.Callable;

@Command(name = "history", mixinStandardHelpOptions = true,
        description = "Measures every N-th change of the main line, or the last change of every day, week or month, "
                + "and writes history.json and history.html.")
final class HistoryCommand implements Callable<Integer> {

    private final PrintStream out;

    private final PrintStream err;

    private final Environment env;

    @Mixin
    private MeasureOptions options;

    @Option(names = "--every", description = "Measure every N-th change of the main line (default 100).")
    private String every;

    @Option(names = "--window", description = "Read the change spread over windows of N changes (default 100).")
    private String window;

    @Option(names = "--period", description = "Measure the last change of every day, week or month instead.")
    private String period;

    HistoryCommand(PrintStream out, PrintStream err, Environment env) {
        this.out = out;
        this.err = err;
        this.env = env;
    }

    @Override
    public Integer call() {
        return new HistoryRun(options, every, window, period, out, err, env).run();
    }
}
