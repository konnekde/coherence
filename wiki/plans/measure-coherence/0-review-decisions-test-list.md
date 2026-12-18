# Test list -- decisions of the test-list review, 2026-12-17

Two `dev-team:gherkin-quality-critic` reviews (coverage; negative paths and observability) read all eleven
features and test lists. The maintainer asked for no further questions (2026-12-17), so the main session decided
each finding; the decisions below **win over the slice text** where they differ, and the plan is corrected in
`/dev-slice-progress` (open topics K14). The walking rules are in [test-list.md](test-list.md).

## Test seams and determinism

- **D1 Environment seam.** `CommandRun.run(String[] args, PrintStream out, PrintStream err, Environment env)` with
  `record Environment(String gitExecutable, boolean stderrIsTerminal, Clock clock, CancelSignal cancel)`.
  `CoherenceCommand.main` passes `git`, `System.console() != null`, the system clock and a signal set by a shutdown
  hook. Tests pass a missing path (git not found, exit 3), a script that prints garbage (odd output, exit 1, the git
  command on stderr), a fixed clock, and a signal they set themselves (exit 130). Slice 1's tracer introduces it.
- **D2 Time.** `index.html` shows the generation time; `report.json` has `generated_at`. Both come from the clock.
  Golden files use the fixed clock `2026-12-17T00:00:00Z`; two runs with the same clock are byte-identical.
- **D3 Maxima in fixtures.** Every CLI and invoker fixture sets every maximum it relies on in its `coherence.json`
  (a number or `off`). Built-in values are tested only in `MaximaTest`, against the recorded constants; until a value
  is recorded the built-in table has no entry for it.
- **D4 Writing.** All files of a run go to temporary names first and are renamed at the end. A failure while writing
  any file exits 5, removes this run's temporary files and leaves the previous run's files untouched. Tests arrange
  "cannot write" with an `--out` whose parent is a regular file, never with chmod.
- **D5 Not a git repository.** Invoker ITs that need "no git" set `invoker.environmentVariables.GIT_CEILING_DIRECTORIES`
  to the IT's parent folder, so git does not find the coherence checkout above it.
- **D6 Shallow clones.** Fixtures clone with a `file://` URL so `--depth` applies. The warning is
  `warning: shallow clone; history sees only the last <n> changes` (stderr; in Maven at WARN).
- **D7 Versions, paths, timing.** ITs match `coherence:[^:]+:history`; scenario paths live under the IT's `target/`.
  The 1000-type graph bound is 10 seconds. Site ITs use the invoker's local repository; a first run may need network.

## Messages (they become binding; the features quote them)

- **D8 Errors.** Every exit other than 0 and 7 prints `cause: <what happened>` and `next: <what to do>` on stderr. The
  fixer words each missing pair after the plan's `--out` example and lists the final pairs in the table at the end of
  this file; implementation uses those texts.
- **D9 Check output.** Exit 7 prints the check message on stdout and nothing on stderr. One breach reads
  `1 component above a maximum`; the header counts components, not lines. A component over two maxima gets one
  line per measure; lines are ordered by
  value / maximum descending, then component, then measure. Values are compared after rounding HALF_EVEN to 4
  decimals, in the CLI and in `CheckMojo` alike (0.50004 against 0.50 passes).
- **D10 Job names.** A job is named by its profile key: `(database, layer db)`. The plan's "reaching the database"
  is a wording error (K14). Entropy 0.81 comes from shares 75/25; the plan's mock-ups "jpa 80% jdbc 20%  0.81" are
  wrong (80/20 gives 0.72).
- **D11 No maximum.** `index.html` shows `no maximum` in a measure's maximum cell. When any measure has no maximum,
  the check output adds the line `no maximum: <measure>, <measure>` after the breach lines. With no ratio at all,
  slice 7 prints `Coherence check passed: no maximum set` and exits 0. Scenarios reach this state by setting every
  maximum `off`.
- **D12 Summary line.** `<c> components, <f> files, <s> skipped (<p>%), reliable` or `..., not reliable`, the
  percentage with one decimal; slice 7 appends `, score <v> (<mode>; <other mode> <v>)`.
- **D13 Mean mode.** Failed: `Coherence check failed: score 1.41 > 1.00 (mean; worst 1.62)`. Passed with breaches:
  `Coherence check passed: score 0.71 <= 1.00 (mean; worst 1.62)` followed by the same aligned breach lines (in Maven
  at WARN). A score of exactly 1.00 passes.

## Rules the plan left open

- **D14** `check --strict` on unreliable data: exit 6 wins over 7, nothing written.
- **D15** The `check` goal with `coherence.skip=true` does nothing and never reads a stale report. `CheckMojo` with a
  missing or broken profile fails with the profile's cause.
- **D16** `history` where every sample is `empty`: exit 3, `cause: no Java sources in any sample`.
- **D17** `edge_share` with classified types but no eligible edge is `null`.
- **D18** A `null` bootstrap interval means the proxy misses the bar; the verdict follows the rule (unsupported or
  weak), never "insufficient data" for that reason.
- **D19** `validate` reads change units up to the newest sample commit of the history, not past it.
- **D20** `outlier_components` must be an integer >= 1, else exit 4; `--window abc` and `--every -5` exit 2.
- **D21** A refused `report.json` names its path in the cause.
- **D22** Fixture commits that create components are changes and are counted; each Given says so.
- **D23** "Stalled since" is the first sample of the quiet run (consecutive samples inside the band whose deltas are
  below epsilon, ending at the last sample), the same at every patience; stalled needs at least `patience` such
  deltas. The mock-up "since change #2100" holds with this reading.
- **D24** Hub candidates: types whose fan-in is above the nearest-rank 99th percentile over all project types; the
  fixture has at least 100 types.
- **D25** `largest_scc_share` is one figure for the whole project; the tangle note sits in the Reach section header.
- **D26** The `check-fails` fixture: orders 1000 lines (shares 75/25, entropy 0.81, suppressions 4.0), billing 1000
  lines (entropy 0.25, suppressions 7.50), catalog 5000 lines (entropy 0.185), maxima 0.50 and 5.00. It gives exactly
  the main plan's message, worst 1.62 and mean 0.71; `check-mean-passes` reuses it. Override and `off` scenarios also
  lift billing's suppressions.

## Observability

- **D27** A Then names only what an output shows (stdout, stderr, exit code, `report.json`, `history.json`,
  `validation.json`, the HTML, `build.log`). Per-type reach, per-edge crossing, per-sample migration states, proxy
  values and longitudinal pairs are unit facts: their scenario says "below the boundary" in a `#` comment and is cited
  by the unit test only, plus a boundary row on the figure the file does show.
- **D28** Scenarios that cannot be arranged end to end (a 0-line component, fewer than 100 usable resamples) move to
  unit level the same way.

## Final message texts

Filled in by the fixer; each row is a `cause:` / `next:` pair the features quote verbatim.

| Situation | cause | next |
|---|---|---|
| slice 1: --out inside the repository (exit 2) | cause: --out lies inside the measured repository | next: choose a directory outside it |
| slice 1: option --profile left out (exit 2) | cause: option --profile is missing | next: pass --profile with the path of your coherence.json |
| slice 1: option --out left out (exit 2) | cause: option --out is missing | next: pass --out with a directory outside the repository |
| slice 1: unknown command (exit 2) | cause: unknown command <name> | next: run --help to list the commands |
| slice 1: unknown option (exit 2) | cause: unknown option <option> | next: run --help to list the options |
| slice 1: --repo is a missing folder (exit 3) | cause: repository folder <path> does not exist | next: pass --repo with the folder of a git repository |
| slice 1: --repo is a plain folder (exit 3) | cause: <path> is not a git repository | next: pass --repo with the folder of a git repository |
| slice 1: --repo has no commit (exit 3) | cause: repository <path> has no commit | next: commit something or name another repository |
| slice 1: --rev is no commit (exit 3) | cause: revision <revision> is not a commit in <path> | next: name a branch, tag or commit that exists |
| slice 1: damaged repository (exit 3) | cause: git failed: <command>: <git error output> | next: check the repository with git fsck |
| slice 1: git not on the PATH (exit 3) | cause: git not found | next: install git or add it to the PATH |
| slice 1: no Java sources (exit 3) | cause: no Java sources under the source roots <roots> | next: name the folders that hold your code in the scan section of the profile |
| slice 1: git output unreadable (exit 1) | cause: cannot read the output of <command> | next: check that the git on the PATH is a regular git |
| slice 1: profile file missing (exit 4) | cause: profile file <path> not found | next: pass --profile with an existing file |
| slice 1: profile is malformed JSON (exit 4) | cause: <file> line <line> column <column>: malformed JSON | next: fix the JSON at that place |
| slice 1: profile has an unknown section (exit 4) | cause: <file>: unknown section "<section>" | next: remove the section or use one the profile format knows |
| slice 1: profile has an unknown field in a way (exit 4) | cause: <file>: way "<way>" has the unknown field "<field>" | next: remove the field |
| slice 1: profile has an empty import_prefix (exit 4) | cause: <file>: way "<way>" has an empty import_prefix | next: give it a prefix or remove the matcher |
| slice 1: one import_prefix in two ways of one job (exit 4) | cause: <file>: job "<job>" has the import_prefix "<prefix>" in the ways "<way>" and "<other way>" | next: keep the prefix in one way of the job |
| slice 1: job whose ways have no matcher (exit 4) | cause: <file>: no way of job "<job>" has a matcher | next: give at least one way of the job a matcher |
| slice 1: way without a rationale (exit 4) | cause: <file>: way "<way>" has no rationale | next: write why the way exists |
| slice 1: --strict on unreliable data (exit 6) | cause: <skipped> of <files> files cannot be read and --strict is set | next: fix or exclude the unreadable files, or run without --strict |
| slice 1: output folder cannot be written (exit 5) | cause: cannot write to <out> | next: choose an output folder you can write to |
| slice 1: interrupted (exit 130) | cause: interrupted | next: run the command again |
| slice 2: empty marker in the suppressions list (exit 4) | cause: <file>: the suppressions list has an empty marker | next: remove the marker or give it a name |
| slice 3: Maven build without coherence.json | cause: profile file coherence.json not found | next: put coherence.json at the project root or set coherence.profile |
| slice 3: Maven build outside a git repository | cause: <project folder> is not a git repository | next: run the build inside a git repository |
| slice 3: Maven build with -Dcoherence.strict=true on unreliable data | cause: <skipped> of <files> files cannot be read and --strict is set | next: fix or exclude the unreadable files, or run without -Dcoherence.strict=true |
| slice 4: maximum in the profile is no number above 0 and not off (exit 4) | cause: <file>: maximum "<measure>" must be a number above 0 or off | next: write a number above 0 or off |
| slice 4: unknown measure under maxima (exit 4) | cause: <file>: unknown measure "<name>" under maxima | next: use a measure name the report knows or remove the entry |
| slice 4: pom parameter is no number above 0 and not off | cause: <parameter> must be a number above 0 or off | next: set a number above 0 or off, or remove the parameter |
| slice 4: check goal without a report.json | cause: target/coherence/report.json not found | next: add the report goal before check |
| slice 4: report.json is not valid JSON | cause: target/coherence/report.json is not valid JSON | next: run the report goal again before check |
| slice 4: report.json has another schema_version | cause: target/coherence/report.json has schema_version 2, expected 1 | next: run the report goal of the same plugin version before check |
| slice 8: --every is not a whole number of at least 1 (exit 2) | cause: option --every must be a whole number of at least 1 | next: pass --every with a number such as 100 |
| slice 8: every history sample failed (exit 6) | cause: all <n> samples failed to measure | next: run measure on the newest commit to see the error |
| slice 8: history --strict with an unreliable sample (exit 6) | cause: <k> of <n> samples are not reliable and --strict is set | next: fix or exclude the unreadable files, or run without --strict |
| slice 8: no sample has Java sources (exit 3) | cause: no Java sources in any sample | next: name the folders that hold your code in the scan section of the profile |
| slice 9: --window is not a whole number of at least 1 (exit 2) | cause: option --window must be a whole number of at least 1 | next: pass --window with a number such as 100 |
| slice 9: outlier_components is not a whole number of at least 1 (exit 4) | cause: <file>: outlier_components must be a whole number of at least 1 | next: write a number such as 20 or remove the field |
| slice 7: score mode in the profile is not worst or mean (exit 4) | cause: <file>: score "<value>" must be worst or mean | next: write worst or mean |
| slice 7: pom parameter coherence.score is not worst or mean | cause: coherence.score must be worst or mean | next: set worst or mean, or remove the parameter |
| slice 10: history file missing (exit 4) | cause: <history file> not found | next: run history first, or pass --history with the file |
| slice 10: history file is not valid JSON (exit 4) | cause: <history file> is not valid JSON | next: run history again |
| slice 10: history file has another schema_version (exit 4) | cause: <history file> has schema_version <v>, expected 1 | next: run history again with the same tool version |
| slice 10: history file made from another repository (exit 4) | cause: <history file> was made from another repository | next: run history again on this repository |
| slice 10: history file made with another profile (exit 4) | cause: <history file> was made with another profile | next: run history again with this profile |
| slice 11: validate goal without a history.json | cause: target/coherence/history.json not found | next: add the history goal before validate, or set coherence.historyFile |
| slice 11: coherence.every is not a whole number of at least 1 | cause: coherence.every must be a whole number of at least 1 | next: set coherence.every to a number such as 100 |
| slice 11: coherence.window is not a whole number of at least 1 | cause: coherence.window must be a whole number of at least 1 | next: set coherence.window to a number such as 100 |
| slice 11: history goal with -Dcoherence.strict=true and an unreliable sample | cause: <k> of <n> samples are not reliable and --strict is set | next: fix or exclude the unreadable files, or run without -Dcoherence.strict=true |
