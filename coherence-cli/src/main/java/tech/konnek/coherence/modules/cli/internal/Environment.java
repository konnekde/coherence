package tech.konnek.coherence.modules.cli.internal;

import java.time.Clock;

/** What a run takes from the outside world, so that tests can replace each part. */
public record Environment(String gitExecutable, boolean stderrIsTerminal, Clock clock, CancelSignal cancel) {
}
