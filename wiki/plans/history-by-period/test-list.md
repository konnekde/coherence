# Test list -- Sample the history by day, week or month

Built from [the plan](../history-by-period.md), phase 3 "Tests". One behaviour per line, tracer bullet first.
`(likely green)` means existing code probably already passes. Where the review decisions below differ from the plan
text, the decisions win.

## Review decisions (2026-12-24)

Plan gaps the two test-list reviews found, decided by the user:

| Gap | Decision |
|---|---|
| G1 Sort key of a period cell in history.html | The highest change number (ordinal) of its period, so sorting keeps main-line order. |
| G2 Day and month texts | Same pattern as week: `one per day` / `one per month`; `sampled: the last change of every day` / `... every month`. |
| G3 `next:` of an invalid every/window in history.json | `next: run history again with the same tool version`. |
| G4 history.json with both `period` and `every`/`window` | Refused, exit 4: `cause: <file> names both a period and every/window` / `next: run history again with the same tool version`. |
| G5 `every`/`window` that is not a JSON whole number of at least 1 (`1.5`, `"100"`, `true`, `0`) | Refused as `cause: <file> has an invalid every or window`, exit 4. |
| G6 Week labels below 10 | Zero-padded: `2026-W01`. |
| G7 Maven `-Dcoherence.period=` (empty) | Refused as a bad value, same lines as `weekly`. If Maven hands the plugin null for an empty property, the IT pins what happens and the deviation is reported. |
| G8 "A label is taken in UTC" | Real: the label cases also run under the JVM default zone `Pacific/Kiritimati` (+14), set and restored by the test. |
| C13 Sampling of `HistoryFixtures.history` | `EveryChanges(100, 100)`: the golden history.json gains `"every": 100, "window": 100`, history.html the `sampled: every 100 changes` line. |

## Build

### Tracer bullet

- [x] `CommandRunTest`: a repository whose four commits each add a Java type under the profile's source root
      (`FixtureRepo.write(...).commit(message, Instant)`), committed 2026-03-02, 2026-03-04, 2026-03-17 and
      2026-03-18 at 10:00 UTC: `coherence history --repo <repo> --profile <profile> --out <out> --period week` exits
      0 and history.json holds two samples, labelled `2026-W10` and `2026-W12`.

### Period labels and grouping (`PeriodTest`)

- [x] `DAY.label(2026-03-30T10:00Z)` is `2026-03-30`; `WEEK.label` of it is `2026-W14`; `MONTH.label` of it is
      `2026-03`.
- [x] `WEEK.label(2027-01-01T00:00Z)` and `WEEK.label(2026-12-28T00:00Z)` are `2026-W53`.
- [x] `WEEK.label(2025-12-29T00:00Z)` is `2026-W01` and `WEEK.label(2026-01-05T00:00Z)` is `2026-W02` (padded, G6).
- [x] `DAY.label(2027-01-01T00:00Z)` is `2027-01-01` and `MONTH.label(2027-01-01T00:00Z)` is `2027-01` (calendar
      year, not week-based year).
- [x] `WEEK.label` of Sunday 2026-03-08T23:59:59Z is `2026-W10` and of Monday 2026-03-09T00:00:00Z is `2026-W11`.
- [x] Under the JVM default zone `Pacific/Kiritimati`, set and restored by the test, Sunday 2026-03-08T23:30Z is
      still `2026-W10`, `2026-03-08` and `2026-03` (G8).
- [x] `named("day")`, `named("week")`, `named("month")` give the three periods; `key()` gives the text back.
- [x] `named` throws `IllegalArgumentException` for `Week`, `weekly`, the empty text and null.
- [x] `groups` puts each unit under its label, each group in ordinal order, groups ordered by their highest ordinal.
- [x] `groups` keeps a label once when dates go backwards: units 1 (W10), 2 (W12), 3 (W10) give groups W12 [2],
      then W10 [1, 3].

### Commit dates from git (`GitRepositoryTest`)

- [x] `changeUnits` carries the committer date, not the author date: a commit with author date 2026-03-01T10:00Z
      and committer date 2026-03-09T10:00Z has `committed` 2026-03-09T10:00Z (`FixtureRepo.commit(message,
      Instant)` sets only the committer date).
- [x] A commit dated 2040-01-01T00:00:00Z has `committed` 2040-01-01T00:00:00Z (past the 32-bit seconds limit).
- [x] Adjusted: the existing `changeUnits` equality asserts gain `committed` 2026-12-17T00:00:00Z.

### Unreadable commit time (`CommandRunTest`)

- [x] A fake git that passes `rev-parse` to the real git and, on `log`, prints a committer time that is not a
      number makes `history` exit 1: `cause: cannot read the output of <git> -C <repo> log ...` / `next: check
      that the git on the PATH is a regular git`; nothing written.

### Sampling by period (`HistoryTest`)

- [x] By week, one sample per week that has a change: the change with the highest ordinal of each week
      (`InMemoryGitRepository.committed(int ordinal, Instant at)`, other changes at 2026-12-17T00:00:00Z).
- [x] A week with no change has no sample.
- [x] HEAD is the sample of its own week and is not sampled twice.
- [x] Dates going backwards: units 1 (W10), 2 (W12), 3 (W10) by week give samples with ordinals [2, 3] labelled
      [`2026-W12`, `2026-W10`]; HEAD (3) is sampled once.
- [x] A single change by week is one sample. (likely green)
- [x] Each sample carries its label; a history sampled by changes carries none (null).
- [x] The progress hears each sample's label; by changes it hears null.
- [x] `HistoryResult.sampling()` is the sampling the history was run with.
- [x] `new EveryChanges(0, 100)` and `new EveryChanges(100, 0)` throw `IllegalArgumentException` (moved from
      `HistoryOptions`); `new ByPeriod(null)` throws `NullPointerException`.
- [x] By changes, sampling is exactly as today: every 100th change and HEAD. (likely green)

### Change spread by period (`ChangeSpreadTest`)

- [x] By week, one window per week that has a change, holding exactly that week's changes, labelled with the week.
- [x] A window's from and to are the lowest and highest ordinal of its week's changes.
- [x] Only the last window is partial; a single change by week is one partial window.
- [x] A week with no change has no window.
- [x] Dates going backwards: the windows follow `groups` -- W12 then W10, W10 from 1 to 3.
- [x] By changes, windows are exactly as today and carry no label. (likely green)
- [x] Adjusted: `SpreadWindowTest.change()` and its equality assert gain the new arguments.

### history.json and its reader (`ReportsTest`)

- [x] By week, history.json has top-level `"period": "week"`, and each sample and window a `"period"` label.
- [x] By changes, history.json has top-level `"every": 100, "window": 100` and no `period` key anywhere; the golden
      history.json gains those two keys (C13).
- [x] Reading a by-week file back gives `ByPeriod(WEEK)` and the same sample and window labels.
- [x] Reading a by-changes file back gives `EveryChanges(100, 100)` and null labels.
- [x] A file with neither `period` nor `every`/`window`, or with `"period": null`, reads with `sampling` null and
      null labels.
- [x] `readHistory` of a file whose `period` is `weekly` throws a `ReportException` with cause `<file> names an
      unknown period: weekly` and next `run history again with the same tool version`.
- [x] `readHistory` refuses `every` without `window`, `window` without `every`, and `every` of `0`, `1.5`, `"100"`
      or `true`: cause `<file> has an invalid every or window`, next `run history again with the same tool
      version` (G3, G5).
- [x] `readHistory` refuses a file with both `period` and `every`: cause `<file> names both a period and
      every/window`, same next (G4).

### validate on a bad history file (`ValidateCommandTest`)

- [x] New rows in `validate_refuses_a_history_file_it_cannot_trust_and_writes_nothing` (via `spoilHistory`): an
      unknown period, every without window, window without every, every 0, every 1.5, every as text, both period
      and every. Each exits 4 with its cause/next lines, empty stdout, no validation.json or validation.html.

### history.html (`ReportsTest`)

- [x] By week, trend columns read `2026-W10`, `2026-W12` where they read `#100` by changes.
- [x] By week, spread rows read `2026-W10` under the column head `Period`; by changes `1-100` under `Changes`.
- [x] A period cell's sort key is the highest ordinal of its period, so sorting a period column keeps main-line
      order (G1).
- [x] By week, a skipped sample reads `2026-W10 (change 3): <reason>`; by changes `change 3: <reason>`.
- [x] The header list has `sampled: the last change of every day`, `... every week`, `... every month` for the three
      periods, `sampled: every 100 changes` by changes, and no `sampled:` line when `sampling` is null (G2); the
      golden history.html gains the by-changes line (C13).
- [x] `stalled since change #n` in Migrations is unchanged by week. (likely green)

### Progress (`HistoryProgressLinesTest`)

- [x] The header is `55 samples, one per day`, `55 samples, one per week`, `55 samples, one per month` for the three
      periods (G2).
- [x] By week a line is `[3/55]  a1b2c3d (change #212, 2026-W14)  measure  1.2s`.
- [x] By changes header and lines are exactly as today: `40 samples, every 100 changes`,
      `[1/40]  9c01b2e (change #100)  measure  3.1s`. (likely green)
- [x] Adjusted: `HistoryProgressLinesTest.change()` gains `committed`.

### Command line (`CommandRunTest`)

- [x] `--period` of `weekly`, `Week`, `WEEK`, the empty text and ` week` each exit 2: `cause: option --period must
      be day, week or month` / `next: pass --period day, week or month`; stdout empty, nothing written.
- [x] `--period week --every 50` exits 2: `cause: option --period cannot be combined with --every or --window` /
      `next: pass --period alone, or --every and --window`; stdout empty, nothing written.
- [x] `--period week --window 50` exits 2 with the same two lines.
- [x] `--period week --every 100` exits 2 too (a typed default is still a given option).
- [x] Check order: `--period weekly --every 50` gives the bad-value lines; `--period week --every 0` gives the
      combined lines, not the whole-number lines.
- [x] `--period week --period day` exits 2 with `next: run --help to list the options`. (likely green)
- [x] `--period week` on a shallow clone warns as today and samples each visible week. (likely green)
- [x] With no `--period`, `--every` or `--window`, history samples every 100 changes as today. (likely green)
- [x] `--every 0` and `--window x` still exit 2 with today's lines. (likely green)
- [x] `coherence history --help` shows `Measures every N-th change of the main line, or the last change of every
      day, week or month, and writes history.json and history.html.`, lists `--period` with `Measure the last
      change of every day, week or month instead.`, and the `--every` and `--window` descriptions say
      `default 100`.

### Maven plugin (invoker ITs, `coherence-maven-plugin/src/it`)

- [x] `parent/fixture.groovy` gains `datedHistory(File repository, File module, List<String> isoDates)`: one
      commit per date, each adding a Java type, with `GIT_COMMITTER_DATE` set per commit.
- [x] `history-period-week`: four changes on 2026-03-02, 03-04, 03-17, 03-18 (10:00Z), `-Dcoherence.period=week`
      -> history.json has two samples `2026-W10`, `2026-W12`, none `2026-W11`; the log has `2 samples, one per
      week`.
- [x] `history-bad-period`: `-Dcoherence.period=weekly`, `-Dcoherence.period=Week` and `-Dcoherence.period=` (G7)
      each fail the goal with `cause: coherence.period must be day, week or month` / `next: set coherence.period
      to day, week or month`.
- [x] `history-period-with-every`: `-Dcoherence.period=week -Dcoherence.every=100` fails with `cause:
      coherence.period cannot be combined with coherence.every or coherence.window` / `next: set coherence.period
      alone, or coherence.every and coherence.window` (100 proves the Maven default is gone).
- [x] `history-period-with-window`: the same with `-Dcoherence.window=50`.
- [x] The existing `history-default-every`, `history-bad-every`, `history-window` ITs still pass. (likely green)

### README

- [x] The options table lists `--period`, the Maven table lists `coherence.period`, the `history` command
      description and the history section explain it, the exit-code table's exit-2 row names the `--period`
      reasons, and the contract test runs `coherence history ... --period week   # exit 0` and a combined line
      `# exit 2`.
