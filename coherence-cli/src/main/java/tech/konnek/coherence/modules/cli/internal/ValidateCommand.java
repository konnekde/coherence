package tech.konnek.coherence.modules.cli.internal;

import picocli.CommandLine.*;

import java.io.PrintStream;
import java.util.concurrent.Callable;

@Command(name = "validate", mixinStandardHelpOptions = true,
        description = "Reads history.json and writes validation.json and validation.html: which measures go with "
                + "costly change.")
final class ValidateCommand implements Callable<Integer> {

    private final PrintStream out;

    private final PrintStream err;

    private final Environment env;

    @Mixin
    private ValidateOptions options;

    ValidateCommand(PrintStream out, PrintStream err, Environment env) {
        this.out = out;
        this.err = err;
        this.env = env;
    }

    @Override
    public Integer call() {
        return new ValidateRun(options, out, err, env).run();
    }
}
