# Test list -- Slice 11 -- Run history and validation from Maven

The walking rules (one line per cycle, `(likely green)`, `(changes)`, `(gap)`) are in [test-list.md](test-list.md)
(written by another agent). The scenarios are in [11-run-history-in-maven.feature](11-run-history-in-maven.feature);
every line cites the scenario it pins by its exact title. The only tests of the mojos and of `PluginRun` are the
maven-invoker integration tests under `coherence-maven-plugin/src/it/<case>/` (each `setup.groovy` builds a git
history of 25 commits with a second database way that grows and then stops; checks are in `verify.groovy`, results
in `build.log`). A line marked `(gap)` pins a behaviour the plan states but the slice's "The tests that prove it" does
not name.

## Slice 11 -- Run history and validation from Maven

[`11-run-history-in-maven.feature`](11-run-history-in-maven.feature)

### Tracer bullet: `mvn coherence:history` from the settings to the files in `target/coherence/`

- [x] (setup, changes) `PluginSettings` gains `every`, `window`, `historyFile`; the existing `report-*` and `check-*` ITs stay green with the longer record; no scenario (signature change); fails: compile error in the mojos that build `PluginSettings`
- [x] `history-writes-files` (one IT, built in three steps: `PluginRun.history(session, settings)` opening git at the reactor root and returning the `HistoryResult` of `History.sample`; then `HistoryMojo` with `@Mojo(name = "history", aggregator = true, threadSafe = true)` and no default phase; then the output): `-Dcoherence.every=10` writes `target/coherence/history.json` with samples 10, 20, 25 and `history.html` at the root only, none in the modules -- "mvn coherence:history writes history.json and history.html at the root only"; fails: no goal prefix `history`, then files missing or written once per module

### History

- [x] `history-writes-files`: the build log has a line matching `[INFO] --- coherence:[^:]+:history (default-cli) @ shop ---` (the version is a SNAPSHOT, D7), `[INFO] 3 samples, every 10 changes`, the two `[INFO] wrote ...` lines and the summary line (gap; the slice shows them in "What the user sees" and tests none) -- "mvn coherence:history prints the same progress and summary as the command, as INFO lines"; fails: the mojo prints with `System.out`
- [x] `history-default-every` (gap, new IT): without `-Dcoherence.every` the samples are 100, 200, 250 of 250 commits -- "mvn coherence:history samples every 100 changes when coherence.every is not given"; fails: default 0
- [x] `history-window` (gap, new IT; only when slice 9 has shipped): `-Dcoherence.every=10 -Dcoherence.window=10` gives the windows 1-10, 11-20, 21-25 in `change_spread` -- "mvn coherence:history passes coherence.window on and groups the changes in windows of that size"; fails: `window` not passed on
- [x] `history-output-directory` (gap, new IT): `-Dcoherence.outputDirectory=target/out` writes there and not in `target/coherence` -- "mvn coherence:history writes into coherence.outputDirectory"; fails: the mojo ignores the parameter
- [x] `history-not-in-verify` (gap, new IT; the slice says "runs only when named" and tests it for `validate` alone): `mvn verify` with report and check bound writes no `history.json` -- "Neither history nor validate runs during mvn verify"; fails: the mojo has a default phase
- [x] `history-bad-every`: `-Dcoherence.every=0` fails the build with `cause: coherence.every must be a whole number of at least 1` and `next: set coherence.every to a number such as 100`, and writes nothing -- "history with coherence.every=0 fails the build and names the parameter"; fails: the build passes with no samples
- [x] `history-bad-window` (gap, new IT; slice 9 only): `-Dcoherence.window=0` fails with `cause: coherence.window must be a whole number of at least 1` and `next: set coherence.window to a number such as 100`, writing nothing -- "history with coherence.window=0 fails the build and names the parameter"; fails: the value reaches `History` unchecked
- [x] `history-shallow`: a `file://` clone with `--depth 5` (D6) passes, `build.log` has `[WARNING] warning: shallow clone; history sees only the last 5 changes`, and `history.json` has `shallow: true` -- "A shallow clone of five commits passes and the build log carries the shallow warning"; fails: the warning is an error or is not logged
- [x] `history-failures` (gap, new IT, rows): no git repository (the IT sets `GIT_CEILING_DIRECTORIES`, D5) gives `cause: target/it/no-git is not a git repository`, a missing profile `cause: profile file coherence.json not found`, all samples failing `cause: all 3 samples failed to measure`, and `coherence.strict` with 2 of 3 unreliable samples `cause: 2 of 3 samples are not reliable and --strict is set`, each with its `next:` of the decisions table; nothing written -- "history fails the build with the command's text where the command exits 3, 4 or 6"; fails: the mojo lets `CliException` through as a stack trace

### Validate

- [x] `validate-after-history`: `mvn coherence:history coherence:validate` writes `validation.json` listing every measure and `validation.html` beside `history.html`, and logs both `[INFO] wrote` lines and the `[INFO] 8 measures: ` line -- "mvn coherence:validate writes validation.json and validation.html beside the history"; fails: no `ValidateMojo`
- [x] `validate-history-file` (gap, new IT): `-Dcoherence.historyFile=target/shop-history/history.json` is read when `target/coherence` has none -- "mvn coherence:validate reads the history file named by coherence.historyFile"; fails: the parameter is ignored
- [x] `validate-without-history`: no `history.json` fails the build with `cause: target/coherence/history.json not found` and `next: add the history goal before validate, or set coherence.historyFile` -- "validate without a history file fails and names the missing history.json"; fails: stack trace instead of the two lines
- [x] `validate-bad-history` (gap, new IT, rows): a malformed history, one of another `schema_version`, repository or profile hash fails with the command's pair, quoted with the file `target/coherence/history.json` -- "validate fails the build with the command's text for a history it cannot trust"; fails: only the missing file is mapped
- [x] `validate-not-in-lifecycle` (likely green: `ValidateMojo` has no default phase from its first commit): `mvn validate` on a project with the plugin writes no `validation.json` and runs no `coherence:validate` -- "mvn validate never runs the coherence validate goal"
- [x] `history-validate-cannot-write` (gap, new IT, rows `coherence:history` and `coherence:validate`; D4): `-Dcoherence.outputDirectory=target/blocker/out` with `blocker` a regular file fails with `cause: cannot write to target/blocker/out` and `next: choose an output folder you can write to`, no file and no temporary file -- "A Maven goal fails the build with exit 5's text when the output directory cannot be written"; fails: a stack trace or a partial file
