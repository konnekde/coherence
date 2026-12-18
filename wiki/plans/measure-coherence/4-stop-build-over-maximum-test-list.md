# Test list -- Slice 4 -- Stop a build that pushes a component over a maximum

Part of the TDD walk for [Measure the coherence of a Java codebase](../measure-coherence.md); how to walk it:
[`test-list.md`](test-list.md#how-to-walk-it) (written by another agent).

[`4-stop-build-over-maximum.feature`](4-stop-build-over-maximum.feature)

Test classes: `ProfileFactoryTest`, `MaximaTest`, `BreachesTest`, `CheckMessageTest`, `ReportsTest` and
`CommandRunTest` under `coherence-cli/src/test/java/tech/konnek/coherence/modules/`; the invoker cases `check-*`
under `coherence-maven-plugin/src/it/`. Every line cites the scenario it pins by its exact title.

## Tracer bullet: the check command, from the profile to exit 7

- [x] ProfileFactoryTest: `"maxima": {"normalized_entropy": 0.5}` loads into `Profile.maxima` -- "A maximum written in coherence.json is applied without any flag"; fails: the unknown field `maxima` is rejected
- [x] MaximaTest: a profile value of 0.5 gives `maximum("normalized_entropy")` 0.5 and an absent value gives empty -- "A maximum written in coherence.json is applied without any flag"; fails: no module `check`
- [x] BreachesTest: `orders` at 0.81 against 0.50 and `billing` at 7.50 suppressions against 5.00 give two `Breach` records, each with its `where` ("database, layer db", "whole component") -- "Mira's check command lists both components over a maximum, worst first, and exits 7"; fails: no `Breaches`
- [x] CheckMessageTest: the two breaches give exactly the header `Coherence check failed: 2 components above a maximum` and two lines, component padded to the longest name plus two spaces, two spaces before `(<where>)` -- "Mira's check command lists both components over a maximum, worst first, and exits 7"; fails: no `CheckMessage`
- [x] CommandRunTest: `check` on a fixture over both maxima exits 7, prints the two `wrote` lines and the message on stdout, and leaves `report.json` and `index.html`, stderr is empty (D9) -- "Mira's check command lists both components over a maximum, worst first, and exits 7"; fails: `check` is an unknown command (exit 2)

## What counts as a breach

- [x] BreachesTest: suppressions at exactly 5.00 against 5.00 do not breach (equality is reached through suppressions, not entropy: whole type counts cannot give exactly 0.50) -- "A component exactly at its maximum does not fail the check"; fails: the comparison is `>=`, if written so
- [x] BreachesTest rows 0.50004 against 0.50 passes and 0.50006 breaches (HALF_EVEN, 4 decimals, D9; the check goal reads the rounded `report.json`, so one rule serves both) -- "A value is compared with its maximum after rounding to 4 decimals"; fails: the in-memory value 0.50004 breaches
- [x] BreachesTest: 0.81/0.50 (1.62), 7.5/5.0 (1.50) and 0.60/0.50 (1.20) are listed in that order, across measures -- "Components over a maximum are ordered by how far over it they are, whatever the measure"; fails: sorted by value or by measure
- [x] BreachesTest (gap, D9): a component over two maxima gives one `Breach` per measure, ordered by ratio descending, then component, then measure; `CheckMessageTest` counts the lines in the header -- "A component over two maxima is listed once per measure"; fails: one record per component
- [x] BreachesTest (gap): two components at the same ratio are listed by name -- "Two components equally far over a maximum are listed in name order"; the plan states the tie rule, no slice test names it
- [x] BreachesTest: a `null` measure never breaches -- "A component with no data for a measure is never listed as over its maximum"; fails: NullPointerException when the `Double` is unboxed in the comparison
- [x] BreachesTest: an intended mix at 0.9 does not breach -- "An intended mix over the maximum is not listed"; fails: intended rows are compared
- [x] CommandRunTest (gap, D14): `check --strict` on 3 of 100 unreadable files with a breach exits 6, not 7, prints the two `--strict` lines (`cause: 3 of 100 files cannot be read and --strict is set`, `next: fix or exclude the unreadable files, or run without --strict`) and writes no file -- "check --strict on unreliable data exits 6 instead of 7 and writes nothing"; fails: the breach is judged first
- [x] CommandRunTest: `check` on a fixture under every maximum exits 0, lists no component and still writes both files -- "Mira's check command exits 0 when every component is under its maximum"; (likely green)

## Where the maxima come from

- [x] MaximaTest: an override of 0.9 beats a profile value of 0.5 -- "A pom parameter beats the maximum in coherence.json"; fails: the profile wins
- [x] MaximaTest: a profile value beats the built-in value -- "A maximum written in coherence.json is applied without any flag"; the built-in numbers are written into the main plan when the slice ships
- [x] MaximaTest (below the boundary, D3): with no override and no profile value the built-in value applies, asserted against the constant recorded in the main plan; until a value is recorded the table has no entry for it -- "The built-in maximum applies when neither coherence.json nor the pom names one"; fails: no built-in table
- [x] MaximaTest rows `off` from the profile and `off` from an override: `maximum` is empty -- "A maximum set to off in coherence.json switches that measure off" and "A pom parameter set to off lets the build pass"; fails: `off` is parsed as a number
- [x] MaximaTest: no value from any source gives empty -- "A measure with no maximum from any source is not checked and the output says no maximum"; (likely green after the `off` line)
- [x] CommandRunTest (gap, D11): `check` with no maximum for suppressions lists only `orders`, then the last line `no maximum: suppressions per 1000 lines`, exit 7 -- "A measure with no maximum from any source is not checked and the output says no maximum"; the plan words "no maximum" only as a phrase and no slice test names the output
- [x] ReportsTest (gap, D11): the maximum cell of a measure with no maximum reads `no maximum` in `index.html` -- "A measure with no maximum from any source is not checked and the output says no maximum"; fails: the cell is empty

## Refusals

- [x] ProfileFactoryTest: an unknown measure in `maxima` is refused, exit 4 -- "An unknown measure name under maxima is refused with exit 4"; fails: accepted
- [x] ProfileFactoryTest rows `"x"`, plus (gap) `0` and `-1`: refused, exit 4 -- "A maximum in coherence.json that is not a positive number or off is refused with exit 4"; the plan's tests name only `"x"`; the rule "a number above 0 or off" names the others
- [x] CommandRunTest (gap): a refused maximum exits 4 with `cause: coherence.json: maximum "normalized_entropy" must be a number above 0 or off` and `next: write a number above 0 or off` (the unknown measure: `cause: coherence.json: unknown measure "entropy_of_everything" under maxima`, `next: use a measure name the report knows or remove the entry`), and writes no file -- "A maximum in coherence.json that is not a positive number or off is refused with exit 4" and "An unknown measure name under maxima is refused with exit 4"; no slice test asserts the boundary text
- [x] MaximaTest rows `abc`, `0`, `-1`: refused, the message names the measure `normalized_entropy` (the Maven parameter name is the invoker's business, `check-bad-parameter` below) -- "The check goal refuses a pom parameter that is not a positive number or off"; fails: `abc` throws a bare number-format error
- [x] CommandRunTest: `check --out ./out` inside the repository exits 2 with `cause: --out lies inside the measured repository` and `next: choose a directory outside it` -- "The check command refuses an output folder inside the repository like measure does"; (likely green: `CheckCommand` takes the `measure` options)

## The report read back, for the check goal

- [x] ReportsTest: `write` then `readReport` gives an equal `Measurement` -- "The build server's check goal fails the build and prints both components"; fails: no `readReport`
- [x] ReportsTest rows missing file, malformed JSON, `schema_version` 2: refused with a cause that names the path (D21), e.g. `cause: target/coherence/report.json is not valid JSON` -- "The check goal refuses a report.json it cannot read back"; fails: a raw parse exception

## The plugin: the check goal

- [x] Invoker `check-fails`: `report` then `check` in the pom; the build fails and `build.log` holds `Coherence check failed: 2 components above a maximum` and both lines (D26: the fixture lifts nothing) -- "The build server's check goal fails the build and prints both components"; fails: no `check` goal
- [x] Invoker `check-passes`: everything under its maximum, the build succeeds -- "The build server's check goal lets a project under every maximum pass"; (likely green once `check-fails` is green)
- [x] Invoker `check-override`: `-Dcoherence.maxNormalizedEntropy=0.9` lets the `check-fails` project pass once billing's suppressions are lifted to 4.00 (D26) -- "A pom parameter beats the maximum in coherence.json"; fails: the parameter is not read
- [x] Invoker `check-off`: `-Dcoherence.maxNormalizedEntropy=off` lets it pass, billing lifted to 4.00 (D26) -- "A pom parameter set to off lets the build pass"; (likely green: `MaximaTest` rows and the parameter wiring are done)
- [x] Invoker `check-profile-maxima`: maxima 0.9 and 8.0 in `coherence.json` apply without a pom parameter -- "The check goal applies a maximum written in coherence.json without a pom parameter"; fails: the mojo ignores the profile
- [x] Invoker `check-without-report`: only `check` in the pom; the build fails with `cause: target/coherence/report.json not found` and `next: add the report goal before check` -- "The check goal without a report goal before it fails the build and says what to add"; fails: a raw I/O error
- [x] Invoker (gap, new case `check-bad-parameter`; rows `coherence.maxNormalizedEntropy` abc, 0, -1 and `coherence.maxSuppressionsPerKloc` abc): the build fails with `cause: <parameter> must be a number above 0 or off` and `next: set a number above 0 or off, or remove the parameter` -- "The check goal refuses a pom parameter that is not a positive number or off"; the plan states it, only `MaximaTest` names it
- [x] Invoker (gap, new case `check-bad-report`): a `report.json` that is not valid JSON, and one with `schema_version` 2, each fail the build with the `cause:` and `next:` lines of the scenario's table -- "The check goal refuses a report.json it cannot read back"; only `ReportsTest` names it
- [x] Invoker (gap, new case `check-suppressions-parameter`): `-Dcoherence.maxSuppressionsPerKloc=8.0` with entropy `off` passes; alone it fails listing only `orders` -- "The suppressions parameter is applied like the entropy parameter"; fails: the parameter is not wired
- [x] Invoker (gap, D15, new case `check-skip`): a stale breaching `report.json`, only `check` bound, `-Dcoherence.skip=true`: the build succeeds and the log has no check message -- "The check goal with coherence.skip does nothing and never reads a stale report"; fails: the goal ignores `skip`
- [x] Invoker (gap, D15, new case `check-bad-profile`; rows coherence.json missing, way `jpa` without a rationale): the build fails with the profile's `cause:` and `next:` of the table -- "The check goal with a missing or broken profile fails with the profile's cause"; fails: the mojo never reads the profile or hides its cause
