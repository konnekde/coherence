package tech.konnek.coherence.modules.cli;

import tech.konnek.coherence.modules.cli.internal.*;

import java.time.Clock;
import java.util.concurrent.*;

public final class CoherenceCommand {

    private static final int WAIT_FOR_THE_RUN_SECONDS = 10;

    private CoherenceCommand() {
    }

    public static void main(String[] args) {
        final CancelSignal cancel = new CancelSignal();
        final CompletableFuture<Integer> finished = new CompletableFuture<>();
        Runtime.getRuntime().addShutdownHook(new Thread(() -> stop(cancel, finished)));
        final int exitCode = CommandRun.run(args, System.out, System.err,
                new Environment("git", System.console() != null, Clock.systemUTC(), cancel));
        finished.complete(exitCode);
        System.exit(exitCode);
    }

    private static void stop(CancelSignal cancel, CompletableFuture<Integer> finished) {
        cancel.cancel();
        try {
            finished.get(WAIT_FOR_THE_RUN_SECONDS, TimeUnit.SECONDS);
        } catch (InterruptedException | ExecutionException | TimeoutException e) {
            Thread.currentThread().interrupt();
        }
    }
}
