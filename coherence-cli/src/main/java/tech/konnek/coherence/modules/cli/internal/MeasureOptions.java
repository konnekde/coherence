package tech.konnek.coherence.modules.cli.internal;

import picocli.CommandLine.Option;

import java.nio.file.Path;

/** The options of the commands that measure a repository and write its report: measure and check. */
final class MeasureOptions implements RunOptions {

    @Option(names = "--repo", description = "The git repository to measure.", defaultValue = ".")
    private Path repo;

    @Option(names = "--profile", description = "The profile file, coherence.json.")
    private Path profile;

    @Option(names = "--out", description = "The folder for report.json and index.html.")
    private Path reports;

    @Option(names = "--rev", description = "The branch, tag or commit to measure.", defaultValue = "HEAD")
    private String rev;

    @Option(names = "--strict",
            description = "Exit 6 and write nothing when more than 2%% of the files are unreadable.")
    private boolean strict;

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

    String rev() {
        return rev;
    }

    boolean strict() {
        return strict;
    }
}
