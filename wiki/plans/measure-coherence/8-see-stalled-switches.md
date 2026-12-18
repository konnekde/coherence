# Slice 8 -- See which switches between ways stalled half-way

Part of [Measure the coherence of a Java codebase](../measure-coherence.md).

The maintainer runs the `history` command. It measures the repository at every N-th change along the main line and
shows, per component and job, how each way's share moved. It names each switch as one of the following:

- **still moving** (open);
- **stalled half-way;**
- **a stable intended plurality.**

The maintainer learns which switch to finish first. "Migration" is the report's word for such a switch.

## The change

- **The change axis.** `GitRepository.changeUnits(head)` reads
  `git log --first-parent -m --numstat -M -z` in one process into a `List<ChangeUnit>` before it returns.
  - Ordinal 1 is the oldest change on the first-parent line, and a merge is one change.
  - A shallow clone gives a warning and `shallow: true`.
- `modules.history`, `History.sample(...)`:
  - It measures ordinals N, 2N, ... and always HEAD, never the same ordinal twice.
  - Each sample has status `ok`, `empty` (no Java sources), or `failed` with a reason. `ok` samples also carry
    `reliable`.
  - Empty, failed and unreliable samples are left out of migration windows, and the windows bridge them.
  - Parse results are reused across samples by blob sha.
  - Progress goes to stderr when it is a terminal: first `<n> samples, every <N> changes`, then
    `[i/n] <sha> (change #<ordinal>) <phase> <elapsed>`.
- **Migrations,** in the plain class `history.internal.Migrations`, with fixed constants: band 10-90 exclusive,
  epsilon 5 points, window k = 3. A delta is the change from one sample to the next.
  - **Open** at a sample: some delta within the last k samples is >= epsilon, and the share is inside the band.
  - **Stalled:** the way was open earlier, its last `patience` deltas are all below epsilon, and those samples are
    inside the band. "Since" names the first of those samples.
  - **Stable plurality:** the share is inside the band and the way was never open.
  - **Birth:** the first sample in which a way appears in a component.
  - Results are reported at patience 2, 3 and 5.
- **`history.json`** holds `schema_version`, `repository`, `profile_hash`, `shallow`, and:
  - `samples`: `{ordinal, commit, status, reason, reliable, score, <the report.json component fields>}`, with
    `score` as in slice 7 when that slice has shipped (`Score.of` per sample, against the profile's maxima);
  - `migrations`: `{patience, component, concern, family, state, since_ordinal, since_commit, shares}`;
  - `births`: `{component, concern, family, ordinal, commit}`.
- **`history.html`** holds a project-score row (worst and mean), a trend table per component (one column per
  sample), a "Migrations" list at patience 3 with a column "also at patience 2/5", and a "Skipped samples" section.
- **Reports and CLI.**
  - `Reports.write(HistoryResult, ...)` and a versioned `Reports.readHistory` are added.
  - `cli.internal` gains the `history` command with `--repo`, `--profile`, `--out`, `--rev`, `--strict`
    and `--every`.
  - All samples failing gives exit 6 with nothing written; `--strict` with any unreliable sample gives exit 6.

Flow:

```mermaid
sequenceDiagram
  participant U as Maintainer
  participant C as coherence CLI
  participant G as git
  U->>C: history --every N
  C->>G: log --first-parent -m --numstat -M -z (one process, read fully)
  loop every N-th change and HEAD
    C->>G: ls-tree / cat-file at that commit
  end
  C-->>U: history.json, history.html
```

Signatures:

```java
// modules.git
public record ChangeUnit(int ordinal, Commit commit, String subject, List<FileChange> files) {}
public record FileChange(String path, String oldPath, int added, int deleted, boolean binary) {}
// modules.history
public interface History { HistoryResult sample(GitRepository git, Commit head, Profile profile, HistoryOptions o); }
public record HistoryOptions(int every, boolean strict) {}
public record HistoryResult(String repository, String profileHash, boolean shallow, List<Sample> samples,
                            List<Migration> migrations, List<Birth> births) {}
public record Sample(int ordinal, Commit commit, SampleStatus status, String reason, Measurement measurement) {}
public record Migration(int patience, String component, String concern, String family, MigrationState state,
                        Integer sinceOrdinal, Commit sinceCommit, List<Double> shares) {}
public final class HistoryFactory { public static History history(Coherence coherence) {...} }
// modules.reports
List<Path> write(HistoryResult h, Path out);
HistoryResult readHistory(Path file);
```

```diff
+ CommandRun.run -> HistoryCommand.run(HistoryOptions)
+   git.changeUnits(head) -> List<ChangeUnit>
+   History.sample(git, head, profile, options)
+     per sampled ordinal: Coherence.measure(git.sourceTree(commit), profile)
+     Migrations.of(samples) -> migrations, births
+   all failed, or strict and unreliable -> exit 6
+   Reports.write(historyResult, out)
```

Files:

```diff
+ modules/git/{ChangeUnit,FileChange}.java  modules/git/internal/LogParser.java
+ modules/history/{History,HistoryOptions,HistoryResult,Sample,SampleStatus,Migration,MigrationState,Birth,
+   HistoryFactory}.java
+ modules/history/internal/{DefaultHistory,Migrations}.java
+ modules/cli/internal/HistoryCommand.java  modules/reports/internal/{HistoryJson,HistoryHtml}.java
~ modules/git/GitRepository.java  modules/git/internal/CliGitRepository.java  modules/reports/Reports.java
+ golden/history.json, history.html
```

What the user sees:

```text
$ java -jar coherence-cli-0.1.0-all.jar history --repo . --profile coherence.json --out ../history --every 100
40 samples, every 100 changes
[1/40]  9c01b2e (change #100)  measure  3.1s
...
[40/40] 4f2a9c1 (change #3964)  measure  2.4s
wrote ../history/history.json
wrote ../history/history.html
40 samples (39 ok, 1 empty), 3 stalled, 2 open
```

```text
| Migrations (patience 3)                                                    |
| orders / database / jdbc   stalled since change #2100   30%  also at 2, 5  |
| billing / json / jsonp     open                         45%  also at 2     |
```

## The tests that prove it

- **`HistoryTest`**, on `FixtureRepo`:
  - 35 changes with `--every 10` give samples 10, 20, 30, 35, with the fixture's shas.
  - 30 changes give 10, 20, 30. 4 changes give 4.
  - A merged branch of 3 commits is one ordinal.
  - Ordinal 20 with no Java gives `empty`. An injected failure at 30 gives `failed` with its reason. 5% unreadable
    files at 40 give `ok` with `reliable` false.
  - A shallow clone of 5 changes warns and records `shallow` true.
- **`MigrationsTest`:**
  - jdbc 60, 45, 30, 29, 31, 30: samples 2-5 are open, and sample 6 is stalled since sample 4.
  - 40, 38, 41, 40: stable plurality. 40, 50, 60: open. 40, 20, 5: neither open nor stalled at the end.
  - Band edges, each a sequence s1, s2, then e four times:

    | s1 | s2 | e | Stalled at the end? |
    |---|---|---|---|
    | 30 | 20 | 10 | no |
    | 30 | 20 | 10.1 | yes |
    | 70 | 80 | 90 | no |
    | 70 | 80 | 89.9 | yes |

  - 60, 40 with patience 3: nothing stalled.
  - Three ways: jackson 40, 50, 60, 60, 60, 60; jsonp 50, 40, 30, 30, 30, 30; generated 10 throughout. Jackson and
    jsonp are stalled since sample 4; generated is neither.
  - 60, 45, 30, then an empty sample, then 29, 31, 30: stalled since the sample with 29.
  - A way first appearing at sample 3 gives a birth at that ordinal.
- **`GitRepositoryTest`:** `changeUnits` on 3 commits and a merge gives ordinals 1-4 with subjects and line counts;
  a git failure mid-log throws `GitException`.
- **`CommandRunTest`:** rows for `--every 0` and `--every abc` (exit 2). Also: all samples failing (6), `--strict`
  with an unreliable sample (6), Ctrl-C at sample 5 (130, with nothing left behind), and the repository unchanged.
- **`ReportsTest`:** the expected `history.json` and `history.html`, a determinism check, and a write-then-read round
  trip.

## How a human sees it working

1. The maintainer runs:

   ```text
   java -jar coherence-cli-<version>-all.jar history --repo ~/src/shop --profile ~/src/shop/coherence.json \
     --out /tmp/shop-history --every 100
   ```

2. Progress counts up to `[40/40]`.
3. In `/tmp/shop-history/history.html`, the "Migrations" list shows, for example, `orders / database / jdbc  stalled
   since change #2100  30%`.
4. They now know that the switch from jdbc to jpa in orders stopped 2100 changes ago at 30% jdbc, and they put
   finishing it at the top of their list.

## Depends on

- Slice 1: this slice reuses `Coherence.measure`, the git module and the report writer for every sample.
- The history carries whatever measures slices 2, 5, 6 and 7 have added by then, including the project score per sample.
