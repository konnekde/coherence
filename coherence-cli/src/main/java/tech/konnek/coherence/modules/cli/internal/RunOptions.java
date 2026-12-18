package tech.konnek.coherence.modules.cli.internal;

import java.nio.file.Path;

/** What the options of every command that reads a repository and a profile and writes a folder have in common. */
interface RunOptions {

    Path repo();

    Path profile();

    Path reports();
}
