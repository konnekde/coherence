package tech.konnek.coherence.modules.cli.internal;

import picocli.CommandLine.Option;

import java.nio.file.Path;

/** The options of the validate command: the repository and profile the history was made from, and where it is. */
final class ValidateOptions implements RunOptions {

    @Option(names = "--repo", description = "The git repository the history was made from.", defaultValue = ".")
    private Path repo;

    @Option(names = "--profile", description = "The profile file, coherence.json.")
    private Path profile;

    @Option(names = "--out", description = "The folder for validation.json and validation.html.")
    private Path reports;

    @Option(names = "--history", description = "The history.json to read; by default the one in the --out folder.")
    private Path history;

    @Override
    public Path repo() {
        return repo;
    }

    @Override
    public Path profile() {
        return profile;
    }

    @Override
    public Path reports() {
        return reports;
    }

    /** The history file: the one named, or history.json in the output folder. */
    Path history() {
        return history == null ? reports.resolve("history.json") : history;
    }
}
