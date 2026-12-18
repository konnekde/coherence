# Test list -- Slice 10 -- Learn which measures go with costly change in my codebase

The walking rules (one line per cycle, `(likely green)`, `(changes)`, `(gap)`) are in [test-list.md](test-list.md)
(written by another agent). The scenarios are in
[10-learn-which-measures-matter.feature](10-learn-which-measures-matter.feature); every line cites the scenario it pins
by its exact title. Test classes are under `coherence-cli/src/test/java/tech/konnek/coherence/`. A line marked
`(gap)` pins a behaviour the plan states but the slice's "The tests that prove it" does not name. The arithmetic of
`StatsTest` sits below the boundary, so its lines cite no scenario unless the boundary shows the result.

## Slice 10 -- Learn which measures go with costly change in my codebase

[`10-learn-which-measures-matter.feature`](10-learn-which-measures-matter.feature)

### Tracer bullet: one verdict, from Spearman to `validation.html`

- [x] StatsTest: `spearman` of [1,2,2,3] against [1,3,2,4] is 0.9487 (average ranks) -- "Spearman and partial Spearman give the documented coefficients"; fails: no `Stats.spearman`
- [x] StatsTest: `partialSpearman` of x=[1..8], y=[2,1,4,3,6,5,8,7] controlling z=[1,3,2,5,4,7,6,8] is 0.9819 while plain is 0.9048 -- "Spearman and partial Spearman give the documented coefficients"; fails: no `partialSpearman`
- [x] StatsTest: the same seed gives the same `bootstrap` interval, and it contains the estimate -- "The same seed gives the same interval on every run"; fails: no `bootstrap`
- [x] ProxiesTest: component a (12 touching changes, churn 600 over 1500 lines, 4 fix subjects) has churn per 1000 lines per change 33.3333 and fix share 0.3333 -- "A component with 12 touching changes gets churn per 1000 lines per change 33.3333 and fix share 0.3333"; fails: no `Proxies`
- [x] VerdictsTest row: rho 0.90 and 0.90, both intervals exclude 0, n 8 is "supported" -- "The verdict follows the partial rho and the interval of each available proxy"; fails: no `Verdicts`
- [x] ReportsTest: the golden `validation.html` of one supported measure has the heading "Which measures go with costly change here (exploratory)" and a row with n, both rhos with intervals, "Across" and "Over time" -- "validation.html shows the table of verdicts and says it is exploratory"; fails: no `ValidationHtml`
- [x] CommandRunTest: after `history`, `validate --history ...` on a fixture exits 0, writes `validation.json` and `validation.html` listing every measure with its n, rho, interval and the rule, and ends stdout with the verdict count line, whose four counts equal the verdicts in `validation.json` and add up to 8 -- "validate writes validation.json and validation.html and sums up the verdicts"; fails: unknown command `validate` (end-to-end, closes the tracer; "validation.json and validation.html list all eight measures with their n, rho, interval and rule" is pinned by the same run)

### Statistics

- [x] StatsTest: +1 on sorted input and -1 on reversed input, and no coefficient for n 3 with 1 control -- "Spearman and partial Spearman give the documented coefficients"
- [x] StatsTest: `null` for a constant input and for n <= controls + 2 -- "A measure that is the same in every component has no variance"; fails: NaN or an exception
- [x] StatsTest: zero-variance resamples are skipped and counted; fewer than 100 usable resamples give `null` (D28: unit level, cannot be arranged from a repository) -- "Fewer than 100 usable resamples give no interval"; fails: the skipped ones are counted as rho 0

### The proxies

- [x] ProxiesTest rows: component b with 3 touching changes has fix share `null`; 9 touching is `null`; 10 is available -- "The fix share needs at least 10 changes touching the component"; fails: the minimum is not applied or is off by one
- [x] ProxiesTest: proxy (b) is unavailable, with a reason, at a 59% Conventional Commits share, and used at 60% -- "The fix share is available only when 60% of all subjects follow Conventional Commits"; fails: no share check
- [x] ProxiesTest (gap; the slice gives the regex but no test row): `fix:`, `Bugfix(orders)!:` and `hotfix:` match, `feat: add fixtures` and `fixture:` do not -- "A fix subject is recognised by its Conventional Commits type"; fails: a prefix match without the colon
- [x] ProxiesTest (gap; "one value per measure per component" has no test): a component with no layer-and-job row of >= 10 classified types has no Mix value and is not counted in n -- "A component with no mix row of at least 10 classified types is left out of the mix measure"; fails: the component counts as 0 (the scenario's boundary row: `validation.json` shows n 11 for Mix and 12 for Size)
- [x] ProxiesTest (gap; the table of values has no test): job x with 12 classified types at 0.40 and job y with 9 at 0.70 give Cross-family reach 0.40 -- "Cross-family reach is the highest share over jobs with at least 10 classified types"; fails: the 9-type job counts
- [x] ProxiesTest (gap): 1 open and 2 stalled switches at HEAD give Migrations 3 -- "Migrations are the open plus the stalled switches at HEAD"; fails: only open ones count
- [x] ValidationTest (gap; the slice states the controls, no test): Size is controlled for the number of touching changes only, every other measure for log lines and that number -- "Size is controlled only for the number of touching changes"; fails: Size is controlled for its own log lines

### The verdicts

- [x] VerdictsTest rows: 0.45 / 0.10 and 0.45 / -0.40 are "weak" -- "The verdict follows the partial rho and the interval of each available proxy"; fails: only the first proxy is read
- [x] VerdictsTest row: -0.45 / -0.40 with both intervals excluding 0 is "contradicted" -- "The verdict follows the partial rho and the interval of each available proxy"; fails: negative rho reads as unsupported
- [x] VerdictsTest row: 0.10 / 0.05 with intervals including 0 is "unsupported" -- "The verdict follows the partial rho and the interval of each available proxy"; fails: rho alone decides
- [x] VerdictsTest rows: n 7 is "insufficient data" and n 8 "supported" with the same rhos -- "The verdict follows the partial rho and the interval of each available proxy"; fails: the floor is n > 8
- [x] VerdictsTest row: proxy (b) unavailable, 0.45 excludes 0, n 12 is "supported, based on 1 proxy" -- "The verdict follows the partial rho and the interval of each available proxy"; fails: an unavailable proxy counts as not meeting the bar
- [x] VerdictsTest rows: a missing interval (`null`) misses the bar: 0.45 with no interval and 0.40 excluding 0 is "weak", 0.90 and 0.90 both without interval is "unsupported" (D18) -- "The verdict follows the partial rho and the interval of each available proxy"; fails: a `null` interval gives "insufficient data" or an exception
- [x] VerdictsTest (D18, D28): churn proxy with 99 usable resamples and rho 0.45, fix share 0.40 excluding 0, n 12 gives "weak", not "insufficient data" -- "Fewer than 100 usable resamples give no interval"; fails: no interval reads as insufficient data
- [x] VerdictsTest: a constant measure gives `null` with the reason "no variance" and the verdict "insufficient data" -- "A measure that is the same in every component has no variance"; fails: a verdict from NaN
- [x] LongitudinalTest: samples 10, 20, 30 with the mix of a, b, c, d at 10/20 as 0.2/0.5, 0.4/0.4, 0.1/0.3, 0.6/0.5 and proxy (a) 50, 20, 40, 10 give the pairs (0.3, 50), (0.0, 20), (0.2, 40), (-0.1, 10) and "insufficient data" at n 4 -- "Over time, a rise in a measure is paired with the change cost after it, and four pairs are too few"; fails: no `Longitudinal` (unit level, D27: the pairs are in no file)
- [x] CommandRunTest (boundary row of the pairs; the fixture has 3 samples and 4 components): `validation.json` gives Mix the verdict "insufficient data" over time -- "validation.json gives no verdict over time for a measure with four components and three samples"; fails: a verdict from 4 pairs

### The files

- [x] ReportsTest (gap; the slice shows the line, no row): a verdict set of 2 supported, 1 weak, 4 unsupported and 1 insufficient data gives the last line "8 measures: 2 supported, 1 weak, 4 unsupported, 1 insufficient data" -- "The summary line counts each verdict"; fails: no summary line
- [x] ReportsTest: the golden `validation.json` has `schema_version`, `repository`, `profile_hash` and, per measure, `measure`, `n`, proxies (`proxy`, `partial_rho`, `ci_low`, `ci_high`), `cross_sectional`, `longitudinal` -- "validation.json holds a verdict for each measure across components and over time"; fails: no `ValidationJson`
- [x] ReportsTest: `validation.html` states the rule word for word, explains partial rho in one sentence and leaves keep, gate or drop to Mira -- "validation.html states the rule, explains partial rho and leaves the decision to Mira"; fails: texts missing (wording is a TODO in the feature; the rule text is not in the plan)
- [x] ReportsTest (gap; "says so" in the slice, no test): `validation.html` notes next to Change spread that it shares its input changes with the proxies -- "validation.html warns that change spread shares its changes with the proxies"; fails: no caveat
- [x] ReportsTest: two writes of one `ValidationResult` are byte-identical -- "Two validate runs on one history write the same files"; fails: a timestamp leaks in

### The command and its refusals

- [x] CommandRunTest (gap; `--history` is in the contract, no row): without `--history` the file is `<out>/history.json`, with it the named file -- "validate reads history.json from the output folder unless --history names another file"; fails: the default ignores `--out`
- [x] CommandRunTest: a second run replaces `validation.json` -- "A second validate run replaces validation.json and validation.html"; fails: the writer refuses an existing file
- [x] CommandRunTest rows: a history file that is missing, malformed, of the wrong `schema_version`, from another repository, or from another profile hash exits 4, prints the pair of the decisions table (D8) and writes nothing -- "validate refuses a history file it cannot trust and writes nothing"; fails: `Reports.readHistory` does not compare repository and profile hash
- [x] CommandRunTest (gap; the slice says "nothing written", not "earlier file kept"): after a refusal (with its `cause:` and `next:` lines) an earlier `validation.json` and the repository are unchanged -- "validate leaves the repository and an earlier validation untouched when it refuses"; fails: the old file is removed first
- [x] CommandRunTest (likely green: option check shared with `measure`): `--out` inside the repository exits 2 with the twin message -- "validate refuses an output folder inside the measured repository"
- [x] CommandRunTest (gap; the plan gives exit 5, no slice test names it for `validate`; D4): `--out blocker/out` with `blocker` a regular file exits 5 with `cause: cannot write to blocker/out`, `next:` and no file or temporary file -- "validate ends with exit 5 when the output folder cannot be written and leaves no file"; fails: exit 1 or a temporary file stays
- [x] CommandRunTest (gap; the plan is silent, the rule is D19): after 20 more commits `validate` on the same history writes byte-identical files -- "validate reads the changes up to the newest commit of its history, not a repository that moved on"; fails: the changes of the 20 later commits enter the proxies
