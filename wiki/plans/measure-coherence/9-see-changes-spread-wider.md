# Slice 9 -- See whether changes touch more of the codebase over time

Part of [Measure the coherence of a Java codebase](../measure-coherence.md).

The essay says decoherence grows with change. The maintainer sees, along the change history, how many components a
typical change had to touch, window by window. This shows whether recent work spreads wider than earlier work did.

## The change

- **Profile.** `Profile` gains `int outlierComponents`, from `outlier_components`; absent means 20.
- `modules.change`, which depends on `git` and `snapshot` only:
  - **Spread.** For each change unit from `changeUnits`, it maps each changed in-scope main Java path to its component
    with `ComponentLocator`, using the tree listing at that commit, cached and updated per change, with no parsing.
  - **Churn** is added plus deleted lines in in-scope main Java files. A binary file counts 0, and a rename counts
    only its line changes.
  - **Out-of-scope changes.** A change touching no in-scope main source keeps its ordinal, but is left out of the
    window statistics.
  - **Outliers.** A change touching more than `outlier_components` components is flagged `outlier` and still counted.
- **Windows** are tumbling by ordinal (1-W, W+1-2W, ...), with `--window` defaulting to 100.
  - Each window reports the median and p90 spread, and its churn.
  - A trailing partial window is marked `partial: true`.
- `HistoryResult` gains `spread`. `history.json` gains `change_spread: [{from_ordinal, to_ordinal, median, p90,
  churn, partial, outliers}]` and `history.html` a "Change spread" table, one row per window.
- `--window` is added to `history`; a value of 0 or less is refused with exit 2.

Signatures:

```java
// modules.change
public interface ChangeSpread { List<SpreadWindow> windows(List<ChangeUnit> units, Profile profile, int window); }
public record ChangeTouch(int ordinal, Set<String> components, int churn, boolean inScope, boolean outlier) {}
public record SpreadWindow(int fromOrdinal, int toOrdinal, Integer median, Integer p90, int churn, boolean partial,
                           int outliers) {}
public final class ChangeFactory { public static ChangeSpread spread(GitRepository git) {...} }
// modules.history
public record HistoryOptions(int every, int window, boolean strict) {}
```

```diff
  HistoryCommand.run(HistoryOptions)
    History.sample(git, head, profile, options)
+     ChangeSpread.windows(units, profile, options.window()) -> List<SpreadWindow>
    Reports.write(historyResult, out)
```

Files:

```diff
+ modules/change/{ChangeSpread,ChangeTouch,SpreadWindow,ChangeFactory}.java
+ modules/change/internal/{DefaultChangeSpread,TreeListingCache}.java
~ modules/profile/Profile.java  modules/history/{HistoryOptions,HistoryResult}.java
~ modules/history/internal/DefaultHistory.java  modules/cli/internal/HistoryCommand.java
~ modules/reports/internal/{HistoryJson,HistoryHtml}.java  golden/history.json, history.html
```

What the user sees in `history.html`:

```text
| Change spread (components a change touched; higher means wider)   |
| Changes     | Median | p90 | Churn  | Outliers                     |
| 3301-3400   |      1 |   3 |  4,210 | 0                            |
| 3901-3964   |      3 |   7 |  6,880 | 1   (partial)                |
```

## The tests that prove it

- **`ChangeSpreadTest`**, on `FixtureRepo`:
  - A change touching components a and b: spread 2.
  - A change adding 10 and deleting 4 lines in a main source, with 100 lines in a test, a Markdown file and a binary
    file: spread 1, churn 14.
  - A test-only change: spread 0 and churn 0. It keeps its ordinal but is left out of the windows.
  - A merged branch touching a, b and c: one change with spread 3.
  - Renaming `a/X.java` to `b/X.java` without other edits: spread 2, churn 0, renames 1.
  - Changes touching 20 and 21 components with limit 20: only the second is an outlier, and both count.
- **`SpreadWindowTest`:**
  - 25 changes (ten of spread 1, ten of 3, five of 2) with window 10 give:
    - window 1: median 1, p90 1;
    - window 2: median 3, p90 3;
    - window 3: median 2, partial.
  - 5 changes give 1 partial window.
- **`HistoryTest`:** 35 changes, each touching 1 component, with `--every 10 --window 10`. Windows 1-10, 11-20 and
  21-30 have median 1, and window 31-35 is partial.
- **`ModuleRulesTest`:** `change` names neither `measure` nor `history`.
- **`CommandRunTest`:** rows for `--window 0` and `--window -1` (exit 2).

## How a human sees it working

1. The maintainer runs `java -jar coherence-cli-<version>-all.jar history --repo . --profile coherence.json
   --out ../history --every 100 --window 100`.
2. The "Change spread" table in `history.html` shows the median number of components a change touched in each block
   of 100 changes. For example, it went from 1 to 3 over the last 600 changes.
3. They now know that recent work spreads wider than it used to, and which window it started in.

## Depends on

Slice 8: this slice reuses its change axis, `history` command and history report.
