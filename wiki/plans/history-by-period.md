# Sample the history by day, week or month

Phases filled in this plan: 3.

`history` today measures every N-th change of the main line (`--every`, default 100) and reads the change spread in
windows of N changes (`--window`, default 100). This plan adds
`--period day|week|month` (Maven: `coherence.period`): one sample per calendar period that has a change, and one
change-spread window per period.

## 1. Product requirements

Not requested.

## 2. System architecture

Not requested.

## 3. Program design

### Decisions this design carries

These came from the user; the signatures below exist to carry them.

| Topic | Decision |
|---|---|
| Option | `--period day`, `--period week` or `--period month` on `history`. Maven: `-Dcoherence.period=week` on `coherence:history`. No default: without it, `history` samples by changes as today. |
| Bad value | Exit 2. `cause: option --period must be day, week or month` / `next: pass --period day, week or month`. Maven fails the goal: `cause: coherence.period must be day, week or month` / `next: set coherence.period to day, week or month`. |
| Combined | `--period` with `--every` or with `--window` is exit 2: `cause: option --period cannot be combined with --every or --window` / `next: pass --period alone, or --every and --window`. Maven: `cause: coherence.period cannot be combined with coherence.every or coherence.window` / `next: set coherence.period alone, or coherence.every and coherence.window`. |
| Help text | `history` description: `Measures every N-th change of the main line, or the last change of every day, week or month, and writes history.json and history.html.` |
| Which change | The last main-line change (highest ordinal) whose committer date, in UTC, falls in the period. Weeks run Monday to Sunday (ISO). |
| Empty period | A period with no main-line change gets no sample and no window. |
| HEAD | Still always sampled. It is the last change of its own period, so it is that period's sample, not an extra one. |
| Labels | Day `2026-03-30`, week `2026-W14` (ISO week-based year, so 2027-01-01 is `2026-W53`), month `2026-03`. |
| history.html | Trend columns read `2026-W14` where they read `#100` today; spread rows read `2026-W14` where they read `1-100`, under the column head `Period` instead of `Changes`; the skipped list reads `2026-W14 (change 1234): <reason>`. The header list gains `<li>sampled: the last change of every week</li>` or `<li>sampled: every 100 changes</li>`. "stalled since change #1234" in Migrations stays as it is. |
| Progress | Header `55 samples, one per week`; line `[3/55]  a1b2c3d (change #212, 2026-W14)  measure  1.2s`. Without `--period` header and lines stay exactly as today (`40 samples, every 100 changes`, `[1/40]  9c01b2e (change #100)  measure  3.1s`). The Maven log uses the same header. |
| Change spread | With `--period`, one window per period that has a change, covering exactly that period's changes. |
| Out of order dates | Committer dates on the first-parent line can go backwards after a rebase. A label is still used once; its changes may then not be contiguous. |
| Unknown period in a file | `validate` (and any reader of history.json) refuses a file whose `period` is not day, week or month: exit 4, `cause: <file> names an unknown period: weekly` / `next: run history again with the same tool version`. |

### Signatures

New, `coherence-cli/.../modules/change/Period.java`:

```java
package tech.konnek.coherence.modules.change;

/** A calendar stretch, in UTC, that a history samples once and reads one change-spread window over. */
public enum Period {
    DAY, WEEK, MONTH;

    /** The period that {@code key} names, "day", "week" or "month", as its siblings' named() do.
     *  @throws IllegalArgumentException for any other text, null included */
    public static Period named(String key);

    /** "day", "week" or "month". */
    public String key();

    /** The name of the period {@code instant} falls in: "2026-03-30", "2026-W14" or "2026-03". */
    public String label(Instant instant);

    /** {@code units} grouped by the label of their committer date, each group in ordinal order; the groups
     *  ordered by their highest ordinal, so the last group holds the last unit. */
    public SequencedMap<String, List<ChangeUnit>> groups(List<ChangeUnit> units);
}
```

`groups` is the one place that groups changes by period: `DefaultHistory` samples the last unit of each group,
`DefaultChangeSpread` makes one window per group. A sample and its window therefore share label, membership and
order.

New, `coherence-cli/.../modules/history/Sampling.java`:

```java
package tech.konnek.coherence.modules.history;

/** Which changes of the main line a history measures, and how it groups changes for the change spread. */
public sealed interface Sampling permits Sampling.EveryChanges, Sampling.ByPeriod {

    /** Every {@code every}-th change and HEAD; the spread in tumbling windows of {@code window} changes. */
    record EveryChanges(int every, int window) implements Sampling {
        /** The default of --every, --window, coherence.every and coherence.window. */
        public static final int DEFAULT_CHANGES = 100;
        /** @throws IllegalArgumentException when {@code every} or {@code window} is below 1 */
        public EveryChanges { }
    }

    /** The last change of each {@code period} that has one; the spread in one window per such period. */
    record ByPeriod(Period period) implements Sampling {
        /** @throws NullPointerException when {@code period} is null */
        public ByPeriod { }
    }
}
```

Changed types (old -> new):

```diff
- public record HistoryOptions(int every, int window, boolean strict)
+ public record HistoryOptions(Sampling sampling, boolean strict)

- public record ChangeUnit(int ordinal, Commit commit, String subject, List<FileChange> files)
+ public record ChangeUnit(int ordinal, Commit commit, Instant committed, String subject, List<FileChange> files)

- public record Sample(int ordinal, Commit commit, SampleStatus status, ...)
+ public record Sample(int ordinal, Commit commit, String period, SampleStatus status, ...)
- public static Sample of(String repository, int ordinal, String sha, SampleStatus status, ...)
+ public static Sample of(String repository, int ordinal, String sha, String period, SampleStatus status, ...)
  // period: the sample's label; null when sampled by changes

- public record SpreadWindow(int fromOrdinal, int toOrdinal, Integer median, ...)
+ public record SpreadWindow(int fromOrdinal, int toOrdinal, String period, Integer median, ...)
  // period: the window's label, null for a window of N changes. For a period window fromOrdinal and toOrdinal
  // are the lowest and highest ordinal of its group; partial is true for the last window only.

- public record HistoryResult(String repository, String profileHash, boolean shallow, List<Sample> samples,
-                             List<Migration> migrations, List<Birth> births, List<SpreadWindow> spread)
+ public record HistoryResult(String repository, String profileHash, boolean shallow, Sampling sampling,
+                             List<Sample> samples, List<Migration> migrations, List<Birth> births,
+                             List<SpreadWindow> spread)
  // sampling: null only for a file written before this change; the writers then write no sampling keys and no
  // "sampled:" line (each switch has a case null).

  public interface HistoryProgress {
-     HistoryProgress NONE = (index, total, unit) -> Progress.NONE;
-     Progress sample(int index, int total, ChangeUnit unit);
+     HistoryProgress NONE = (index, total, unit, period) -> Progress.NONE;
+     /** {@code period} is the sample's label, null when sampled by changes. */
+     Progress sample(int index, int total, ChangeUnit unit, String period);
  }
```

`ChangeSpread` gains one method; `windows(units, profile, int window)` stays:

```java
/** One window per group of {@link Period#groups}, in that order. */
List<SpreadWindow> windows(List<ChangeUnit> units, Profile profile, Period period);
```

`LogParser.FORMAT` becomes `--format=%x01%H%x02%ct%x02%s` (committer time, seconds since the epoch). The class
Javadoc names the new format; the header split becomes a three-way split on the subject mark; a time that is not a
whole number is a `GitOutputException`, as a bad header is today.

CLI, `HistoryCommand`: the `defaultValue` of `--every` and `--window` goes (description says "default 100"); new
`@Option(names = "--period", description = "Measure the last change of every day, week or month instead.")
private String period;`.

`HistoryRun(MeasureOptions options, String every, String window, String period, PrintStream out, PrintStream err,
Environment env)`. `run()` keeps today's sequence of early returns, each `return refusals.fail(...)` or
`return notWhole(...)`:

```text
1. optionProblem()                                     (as today)
2. period != null && unknown(period)                   -> bad-value refusal, exit 2
3. period != null && (every != null || window != null) -> combined refusal, exit 2
4. period == null: wholeNumber(every or "100"), wholeNumber(window or "100") -> notWhole, exit 2
5. refusals.guard(() -> sample(sampling(...)))         private Sampling sampling(...) builds the value
```

New, `history/HistoryHeader.java`, the one place for the progress header (as `HistorySummary` is for the last line):

```java
/** The first progress line: "40 samples, every 100 changes" or "55 samples, one per week". */
public record HistoryHeader(int samples, Sampling sampling) {
    @Override public String toString();   // the only switch over sampling for this text
}
```

`HistoryProgressLines(PrintStream target, Clock clock, CancelSignal cancel, Sampling sampling)` replaces the
`int every` parameter and prints `new HistoryHeader(total, sampling)`; the line adds `, <period>` inside the
parentheses when `period` is not null. The Maven lambda logs the same `HistoryHeader`.

Maven:

```diff
- record PluginSettings(..., String score, int every, int window, Path historyFile)
+ record PluginSettings(..., String score, Integer every, Integer window, String period, Path historyFile)
+ static final String PERIOD_PARAMETER = "coherence.period";
- static final String DEFAULT_CHANGES_TEXT = ...;   // deleted: no user left
- static final int DEFAULT_CHANGES = ...;           // deleted: Sampling.EveryChanges.DEFAULT_CHANGES owns the 100
```

The six-argument constructor (CheckMojo, ReportMojo) passes `null, null, null` for every, window, period;
`ValidateMojo` passes `null, null, null` too; the record Javadoc names period. `HistoryMojo`: `every` and `window`
become `Integer` without `defaultValue`; new `@Parameter(property = PluginSettings.PERIOD_PARAMETER) private String
period;`. `PluginRun.history` runs the same checks 2-4 as `HistoryRun` (Maven names the parameters
`coherence.period`, `coherence.every`, `coherence.window`) and throws `MojoFailureException` with the cause and
next lines. Its progress lambda becomes `(index, total, unit, period) -> ...` and logs the same header as the CLI.

JSON, `history.json`, `schema_version` stays 1 (the reader ignores unknown fields already, and every new field is
optional):

```text
top level  "period": "week"                  when ByPeriod
top level  "every": 100, "window": 100        when EveryChanges
sample     "period": "2026-W14"              when ByPeriod
window     "period": "2026-W14"              when ByPeriod
```

`HistoryJson` puts each of these keys only when it has a value. `HistoryReader` reads them with a new `optionalText(JsonNode)` that treats a missing or null node as
null -- the existing `text()` turns a missing node into "" and must not be used here. Top level: `period` ->
`ByPeriod(Period.named(...))`, an `IllegalArgumentException` becomes the unknown-period `ReportException` (exit 4);
`every` and `window` both present and whole numbers of at least 1 -> `EveryChanges`; only one of them, or a value below 1, is the same exit-4 `ReportException` (`cause: <file> has an invalid every or window`); neither key -> `sampling` null.

### Call stack

```diff
  CommandRun.run(args, out, err)
    HistoryCommand.call()
-     new HistoryRun(options, every, window, out, err, env).run()
+     new HistoryRun(options, every, window, period, out, err, env).run()   checks 1-5 above
        DefaultHistory.sample(git, head, profile, new HistoryOptions(sampling, strict))
          CliGitRepository.changeUnits(head)       git log ... --format=%x01%H%x02%ct%x02%s
            LogParser.parse(...)                   + committed
-         units.filter(ordinal % every == 0 || last)
+         switch (sampling)
+           EveryChanges e -> units.filter(ordinal % e.every() == 0 || last), label null
+           ByPeriod p     -> p.period().groups(units): last unit of each group, label = group key
          progress.sample(index, total, unit, label)
          DefaultHistory.sample(git, unit, ...)    -> Sample with period = label
-         spread.windows(units, profile, window)
+         EveryChanges e -> spread.windows(units, profile, e.window())
+         ByPeriod p     -> spread.windows(units, profile, p.period())
            DefaultChangeSpread                    one SpreadWindow per p.period().groups(units) entry
      HistoryJson.write(result), HistoryHtml.write(result)
+       HistoryHtml: private helpers column(sample), rowLabel(window), skipped(sample), sampledLine(sampling)
```

```diff
  HistoryMojo.execute()
-   new PluginSettings(..., every, window, null)
+   new PluginSettings(..., every, window, period, null)
    PluginRun.history(settings)              checks 2-4, MojoFailureException
      DefaultHistory.sample(..., new HistoryOptions(sampling, strict))
```

`validate` needs no change: `DefaultValidation`, `Longitudinal` and `Proxies` use only sample and change ordinals
and re-read the units through git; they never read `history.spread()`.

### File tree

```diff
  coherence-cli/src/main/java/tech/konnek/coherence/modules/
    change/
+     Period.java
      ChangeSpread.java                    + windows(units, profile, Period)
      SpreadWindow.java                    + period
      internal/DefaultChangeSpread.java    period windows via Period.groups
    git/
      ChangeUnit.java                      + committed
      internal/LogParser.java              + %ct, Javadoc, three-way split
    history/
+     Sampling.java
      HistoryOptions.java                  (sampling, strict)
      HistoryProgress.java                 + period argument, NONE
      HistoryResult.java                   + sampling
      Sample.java                          + period, Sample.of
      internal/DefaultHistory.java         sampling switch, label to progress and Sample
    cli/internal/
      HistoryCommand.java                  + --period, no option defaults
      HistoryRun.java                      checks 2-5
      HistoryProgressLines.java            Sampling parameter, label
    reports/internal/
      HistoryJson.java                     period / every / window keys
      HistoryReader.java                   optionalText, sampling, unknown period
      HistoryHtml.java                     labels, sampled line
  coherence-cli/src/test/java/tech/konnek/coherence/
    FixtureRepo.java                       + commit(String message, Instant committed)
    InMemoryGitRepository.java             + committed(int ordinal, Instant at); others 2026-12-17T00:00:00Z
    HistoryFixtures.java, ValidationShop.java          new record arguments
+   modules/change/PeriodTest.java
    modules/{git/GitRepositoryTest, history/HistoryTest, history/MigrationsTest, change/ChangeSpreadTest,
      change/SpreadWindowTest, reports/ReportsTest, cli/internal/CommandRunTest,
      cli/internal/HistoryProgressLinesTest}.java          new and adjusted cases (table below)
  coherence-maven-plugin/src/main/java/tech/konnek/coherence/modules/maven/internal/
    PluginSettings.java, HistoryMojo.java, ValidateMojo.java, PluginRun.java
  coherence-maven-plugin/src/it/
    parent/fixture.groovy                  + datedHistory(File repository, File module, List<String> isoDates)
+   history-period-week/  history-bad-period/  history-period-with-every/  history-period-with-window/
  README.md                                options table, Maven table, history section, contract examples
```

Tests (through public APIs only, as `MODULES.md` rule 11 asks):

| Test class | Cases |
|---|---|
| `PeriodTest` | day, week and month labels in UTC; `2027-01-01` and `2026-12-28` are `2026-W53`; Sunday 23:59 UTC and the next Monday 00:00 are two weeks; `named` accepts the three keys and throws for `Week`, `weekly`, empty, null; `groups` orders by highest ordinal and keeps a label once when dates go backwards |
| `GitRepositoryTest` | `changeUnits` carries each commit's committer date (FixtureRepo commits at two dates); existing equality asserts get the pinned date |
| `HistoryTest` | by week: one sample per week with a change, the last of each; an empty week has no sample; HEAD is its week's sample; labels on samples; progress hears the label; the at-least-1 cases move to `EveryChanges` |
| `ChangeSpreadTest` | by period: one window per group with exactly its changes, from/to the group's lowest/highest ordinal, only the last partial; dates going backwards |
| `ReportsTest` | JSON keys present only when set and round-tripping through the reader; a file without them reads with `sampling` null; unknown `period` refused; html trend, spread, skipped labels and the sampled line for both samplings |
| `CommandRunTest` | `--period week` writes the history; `--period weekly` exit 2 with the cause line; `--period week --every 50` and `--period week --window 50` exit 2; no option is every 100; a git whose `%ct` is not a number (the fake-git script pattern already in this class) is the git-output failure |
| `HistoryProgressLinesTest` | the by-period header and line; by-changes text unchanged |
| invoker ITs | `history-period-week`: four changes on 2026-03-02, 03-04, 03-17, 03-18 (10:00Z) -> two samples `2026-W10`, `2026-W12`, no `2026-W11`; bad value; with every; with window (the cause/next lines above) |
| README contract | `coherence history ... --period week   # exit 0` and a combined line `# exit 2` |

### Seams

- `Sampling` is a closed set of two ways. Each switch over it asks a different question -- which changes to measure
  (`DefaultHistory`), which spread to read (`DefaultHistory`), the header text (`HistoryHeader` only, shared by CLI
  and Maven), the JSON keys (`HistoryJson`), the sampled line (`HistoryHtml`) -- which is exhaustive switching over a
  closed type, the style `SOLID.md` asks for; no text is switched on twice. `Period` gets no interface.
- Label and grouping rules live only in `Period`. `DefaultHistory` and `DefaultChangeSpread` call `groups`; the label
  reaches progress, samples, JSON and HTML as text, so nothing else computes one.
- Option text is checked in the two adapters (`HistoryRun`, `PluginRun`), as `--every` is today. The "at least 1"
  invariant moves from `HistoryOptions` to `Sampling.EveryChanges`; the default 100 lives only in
  `EveryChanges.DEFAULT_CHANGES`.

### Alternatives considered

- **`HistoryOptions(int every, int window, Period period, boolean strict)`.** Fewer types, but every caller must know
  that `every` and `window` mean nothing when `period` is set; the sealed `Sampling` makes that impossible to get
  wrong.
- **Label in `HistoryProgressLines`.** Keeps `HistoryProgress` unchanged, but then the CLI and the Maven lambda call
  `Period.label` too, and a progress line could name another period than its sample.
- **Keep the picocli and Maven defaults of 100.** Then `--period week --every 100` cannot be told from `--period
  week`, and the combined-option error could not be built.

## 4. Vertical slices

Not requested.
