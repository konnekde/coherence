package tech.konnek.coherence.modules.git.internal;

import tech.konnek.coherence.modules.git.*;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.CompletableFuture;

public final class ProcessRunner {

    private final String executable;

    private final Path repo;

    public ProcessRunner(String executable, Path repo) {
        this.executable = executable;
        this.repo = repo;
    }

    /** The command line that {@link #run} runs for these arguments, as it is shown to the user. */
    public String describe(String... arguments) {
        return String.join(" ", command(arguments));
    }

    private List<String> command(String... arguments) {
        final List<String> command = new ArrayList<>(List.of(executable, "-C", repo.toString()));
        command.addAll(List.of(arguments));
        return command;
    }

    /** Runs git in the repository, feeds it {@code input} and returns what it printed. */
    public byte[] run(byte[] input, String... arguments) {
        final List<String> command = command(arguments);
        try {
            final Process process = start(command);
            final CompletableFuture<byte[]> errors = CompletableFuture.supplyAsync(() -> readAll(process));
            final CompletableFuture<Void> feeding = CompletableFuture.runAsync(() -> feed(process, input));
            final byte[] output = process.getInputStream().readAllBytes();
            final int exit = process.waitFor();
            feeding.join();
            final String stderr = new String(errors.join(), StandardCharsets.UTF_8).strip();
            if (exit != 0) {
                throw new GitException(String.join(" ", command), stderr);
            }
            return output;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("interrupted while waiting for git", e);
        }
    }

    private static Process start(List<String> command) {
        try {
            return new ProcessBuilder(command).start();
        } catch (IOException e) {
            throw new RepositoryException(RepositoryException.Reason.GIT_NOT_FOUND);
        }
    }

    private static byte[] readAll(Process process) {
        try {
            return process.getErrorStream().readAllBytes();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void feed(Process process, byte[] input) {
        try (OutputStream stdin = process.getOutputStream()) {
            stdin.write(input);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
