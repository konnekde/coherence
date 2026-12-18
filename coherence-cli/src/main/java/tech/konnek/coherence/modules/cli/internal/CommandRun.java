package tech.konnek.coherence.modules.cli.internal;

import picocli.CommandLine;
import picocli.CommandLine.UnmatchedArgumentException;

import java.io.*;
import java.nio.charset.StandardCharsets;

public final class CommandRun {

    private static final int USAGE = 2;

    private CommandRun() {
    }

    public static int run(String[] args, PrintStream out, PrintStream err, Environment env) {
        final CommandLine line = new CommandLine(new RootCommand());
        line.addSubcommand(new MeasureCommand(out, err, env));
        line.addSubcommand(new CheckCommand(out, err, env));
        line.addSubcommand(new HistoryCommand(out, err, env));
        line.addSubcommand(new ValidateCommand(out, err, env));
        line.setOut(new PrintWriter(out, true, StandardCharsets.UTF_8));
        line.setErr(new PrintWriter(err, true, StandardCharsets.UTF_8));
        line.setParameterExceptionHandler((exception, arguments) -> {
            err.print(usageProblem(exception));
            return USAGE;
        });
        line.setExecutionExceptionHandler((exception, command, parseResult) -> {
            err.print(problem(exception.getMessage(), "report the problem with the cause above"));
            return 1;
        });
        return line.execute(args);
    }

    private static String usageProblem(CommandLine.ParameterException exception) {
        if (exception instanceof UnmatchedArgumentException unmatched) {
            final String token = unmatched.getUnmatched().get(0);
            final String kind = token.startsWith("-") ? "option" : "command";
            return problem("unknown " + kind + " " + token, "run --help to list the " + kind + "s");
        }
        return problem(exception.getMessage(), "run --help to list the options");
    }

    private static String problem(String cause, String next) {
        return "cause: " + cause + "\nnext: " + next + "\n";
    }
}
