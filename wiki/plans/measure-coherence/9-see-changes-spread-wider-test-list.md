# Test list -- Slice 9 -- See whether changes touch more of the codebase over time

The walking rules (one line per cycle, `(likely green)`, `(changes)`, `(gap)`) are in [test-list.md](test-list.md)
(written by another agent). The scenarios are in [9-see-changes-spread-wider.feature](9-see-changes-spread-wider.feature);
every line cites the scenario it pins by its exact title. Test classes are under
`coherence-cli/src/test/java/tech/konnek/coherence/`. A line marked `(gap)` pins a behaviour the plan states but the
slice's "The tests that prove it" does not name.

## Slice 9 -- See whether changes touch more of the codebase over time

[`9-see-changes-spread-wider.feature`](9-see-changes-spread-wider.feature)

### Tracer bullet: a spread number per window, from one change to the "Change spread" table

- [x] HistoryTest (changes): every `new HistoryOptions(every, strict)` of slice 8's tests becomes `new HistoryOptions(every, window, strict)` with window 100 and the tests stay green -- (no scenario: signature change); fails: compile error until `window` exists
- [x] ChangeSpreadTest: on `FixtureRepo`, a change creating one main source in component a and one in b (creation commits are changes, D22) has spread 2 -- "A change touching two components has a change spread of 2"; fails: no `modules.change`, no `ChangeSpread`
- [x] SpreadWindowTest: 25 changes (ten of spread 1, ten of 3, five of 2) with window 10 give median 1 / p90 1, median 3 / p90 3, and median 2 partial -- "Windows of ten changes report the median and p90 spread and a partial last window"; fails: no window statistics
- [x] HistoryTest: 35 changes, each touching 1 component, with `--every 10 --window 10`: windows 1-10, 11-20, 21-30 have median 1 and 31-35 is partial -- "Thirty-five one-component changes give three whole windows of median 1 and a partial one"; fails: `HistoryResult` has no `spread`
- [x] ReportsTest: the golden `history.json` gains `change_spread` records and `history.html` the "Change spread" table with a row per window, e.g. "3901-3964  3  7  6,880  1 (partial)" -- "history.html shows a \"Change spread\" table with one row per window"; fails: no table
- [x] CommandRunTest (gap; slice 9 names only the refusal rows): `history --every 10 --window 10` on a fixture exits 0 and writes `change_spread` in `history.json` -- "history.json holds change_spread with a record per window"; fails: `--window` unknown (end-to-end, closes the tracer)

### How wide one change is

- [x] ChangeSpreadTest: a change adding 10 and deleting 4 lines in a main source, after a creating change of 20 lines, with 100 lines in a test, a Markdown file and a binary file, has spread 1 and churn 14 (the creating change has churn 20) -- "Only lines in main Java sources count as the churn of a change"; fails: tests, Markdown or the binary file counted
- [x] ChangeSpreadTest: a change touching only an excluded `**/generated/**` source has spread 0 and churn 0, keeps its ordinal and is left out of the window statistics -- "A change touching only excluded generated sources keeps its ordinal but is left out of the windows"; fails: excluded paths still count
- [x] ChangeSpreadTest: a test-only change has spread 0 and churn 0, keeps its ordinal and is left out of the window statistics -- "A change touching only tests keeps its ordinal but is left out of the windows"; fails: it counts as spread 0 in the median
- [x] ChangeSpreadTest: a merge of a 2-commit branch editing a and creating b and c is one change with spread 3 -- "A merged branch that touches three components is one change with a spread of 3"; fails: the branch commits count separately (likely green if slice 8's `changeUnits` already merges them)
- [x] ChangeSpreadTest: renaming `a/X.java` to `b/X.java` has spread 2 and churn 0 (and "renames 1", see the TODO in the feature) -- "Renaming a source from one component to another counts both components and no churn"; fails: only the new path is mapped, or the rename counts its whole file as churn
- [x] ChangeSpreadTest (gap; the plan states a rename's churn only for the pure rename): a rename with 3 added and 2 deleted lines has spread 2 and churn 5 -- "Renaming a source with edits counts the edited lines as churn"; fails: the rename counts its whole file or nothing
- [x] ChangeSpreadTest (gap; "tree listing at that commit, cached and updated per change" has no test): a source added in change 3 maps to its component from change 3 on, and one deleted in change 5 still maps at change 5 -- (no scenario: internal to `TreeListingCache`)
- [x] ChangeSpreadTest: a creating change of 21 components, then changes of 20 and 1 components, with limit 20: only the first is an outlier, and all count in the window (median 20, nearest-rank p90 21) -- "A change touching more components than the outlier limit is flagged and still counted"; fails: outliers dropped from the statistics
- [x] ProfileFactoryTest (gap; the slice adds `outlier_components` and names no profile test): absent means 20 and a value of 5 is read -- "Without outlier_components in the profile the limit is 20 components"; fails: no `outlierComponents`
- [x] ProfileFactoryTest (gap): `outlier_components` of 0 and of "x" (and -3 and 2.5) are refused with the cause and next of the decisions table (exit 4, D20) -- "A profile with an unusable outlier_components is refused"; fails: accepted

### Windows

- [x] SpreadWindowTest: 5 changes give 1 partial window -- "A repository of five changes has one partial window of ten"; fails: the partial window is dropped or not marked
- [x] SpreadWindowTest (gap; `median` and `p90` are `Integer`, nothing says when they are null): a window of only test changes has null median and p90 and churn 0, shown as "n/a" in the HTML and `null` in the JSON (the slice-1 rule, no TODO left) -- "A window in which no change touches main sources has no median"; fails: division by zero or 0 shown
- [x] CommandRunTest (gap; the default is in the main plan's options table): `history` without `--window` uses windows of 100 -- "The window is 100 changes when --window is not given"; fails: default 0
- [x] ReportsTest: the golden `history.json` has `from_ordinal`, `to_ordinal`, `median`, `p90`, `churn`, `partial` and `outliers` per window, and only the last has `partial: true` -- "history.json holds change_spread with a record per window"; fails: keys not snake_case
- [x] ReportsTest: windows with medians 1, 1, 2, 2, 3, 3 render as six rows in order, the first row with a median above 1 being "201-300" (likely green after the table line above) -- "Mira sees that recent work spreads wider than earlier work"

### The ways it fails

- [x] CommandRunTest rows: `--window 0`, `--window -1` and `--window abc` exit 2 with "cause: option --window must be a whole number of at least 1" and its `next:` line, nothing written -- "history refuses a window that is not a whole number of at least 1"; fails: the option accepts any int
- [x] ModuleRulesTest: `change` names neither `measure` nor `history` -- (no scenario: structural rule); fails: `change` imports a `measure` type
