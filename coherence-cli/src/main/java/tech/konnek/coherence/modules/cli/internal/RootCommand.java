package tech.konnek.coherence.modules.cli.internal;

import picocli.CommandLine.Command;

@Command(name = "coherence", mixinStandardHelpOptions = true,
        description = "Measures where a Java codebase does one job in competing ways.")
final class RootCommand {
}
