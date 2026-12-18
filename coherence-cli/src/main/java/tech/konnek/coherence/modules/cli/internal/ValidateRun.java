package tech.konnek.coherence.modules.cli.internal;

import tech.konnek.coherence.modules.check.Maxima;
import tech.konnek.coherence.modules.git.*;
import tech.konnek.coherence.modules.history.HistoryResult;
import tech.konnek.coherence.modules.profile.*;
import tech.konnek.coherence.modules.reports.*;
import tech.konnek.coherence.modules.validation.*;

import java.io.*;
import java.util.*;

/** The run of the validate command: read the history, read the changes up to its newest sample, write both files. */
final class ValidateRun {

    private final ValidateOptions options;

    private final PrintStream out;

    private final Environment env;

    private final Refusals refusals;

    ValidateRun(ValidateOptions options, PrintStream out, PrintStream err, Environment env) {
        this.options = options;
        this.out = out;
        this.env = env;
        this.refusals = new Refusals(options, err);
    }

    int run() {
        final OptionalInt refused = refusals.optionProblem();
        if (refused.isPresent()) {
            return refused.getAsInt();
        }
        return refusals.guard(this::validate);
    }

    private int validate() {
        final Profile profile = ProfileFactory.load(options.profile());
        final Reports reports = ReportsFactory.reports(env.clock(), ToolVersion.current(),
                Maxima.of(profile, Map.of()));
        final HistoryResult history = reports.readHistory(options.history());
        final GitRepository git = GitFactory.open(options.repo(), env.gitExecutable());
        if (!history.repository().equals(git.resolve("HEAD").repository())) {
            return refusals.fail(Refusals.PROFILE_PROBLEM,
                    "%s was made from another repository".formatted(options.history()),
                    "run history again on this repository");
        }
        if (!history.profileHash().equals(profile.hash())) {
            return refusals.fail(Refusals.PROFILE_PROBLEM,
                    "%s was made with another profile".formatted(options.history()),
                    "run history again with this profile");
        }
        final Commit newest = history.samples().getLast().commit();
        final ValidationResult result = ValidationFactory.validation(git)
                .validate(history, git.changeUnits(newest), profile);
        try {
            reports.write(result, options.reports()).forEach(file -> out.println("wrote " + file));
        } catch (UncheckedIOException e) {
            return refusals.writeProblem();
        }
        out.println(result.summary());
        return 0;
    }
}
