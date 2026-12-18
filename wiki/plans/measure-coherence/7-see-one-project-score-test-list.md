# Test list -- Slice 7 -- See one coherence score for the whole project

Part of the TDD walk for [Measure the coherence of a Java codebase](../measure-coherence.md); how to walk it:
[`test-list.md`](test-list.md#how-to-walk-it) (written by another agent).

[`7-see-one-project-score.feature`](7-see-one-project-score.feature)

Test classes: `ScoreTest`, `CheckMessageTest`, `ProfileFactoryTest`, `CommandRunTest` and `ReportsTest` under
`coherence-cli/src/test/java/tech/konnek/coherence/modules/`; the invoker cases `check-mean-passes` and
`check-mean-bad` under `coherence-maven-plugin/src/it/`. Every line cites the scenario it pins.

Two changes reach into earlier slices. Slice 4's check header `Coherence check failed: <n> components above a
maximum` is replaced by the score line, so slice 4's `CheckMessageTest`, `CommandRunTest` and invoker `check-fails`
rows change (`(changes)`). `Reports.write(Measurement, Path)` becomes `write(Measurement, ProjectScore, Path)`, so
every `ReportsTest` caller and fixture of slices 1 to 6 changes with it.

## Tracer bullet: the worst component, from the ratios to the summary line

- [x] ScoreTest: the D26 fixture, orders (1000 lines) at 0.81/0.50 and 4.0/5.0, billing (1000) at 0.25/0.50 and 7.50/5.00, catalog (5000) at 0.185/0.50: worst 1.62 (orders, normalized entropy) -- "Mira's measure summary ends with the project score, worst and mean"; fails: no `Score`
- [x] ScoreTest: the same fixture gives mean (1620 + 1500 + 1850) / 7000 = 0.71 -- "The mean weighs each component by its lines"; fails: the mean is not weighted
- [x] ReportsTest (changes): `write(Measurement, ProjectScore, Path)` replaces `write(Measurement, Path)`; the expected `report.json` gains `score` with `mode`, `value`, `worst`, `worst_component`, `worst_measure` and `mean`, and each component its `score` -- "report.json holds the project score and each component's score"; fails today: the old signature and the old golden file
- [x] CommandRunTest (changes): `measure` on the fixture ends its summary with `, reliable, score 1.62 (worst; mean 0.71)` -- "Mira's measure summary ends with the project score, worst and mean"; fails: the summary ends with `reliable`
- [x] ReportsTest: the expected `index.html` has the header `Score 1.62 (worst: orders, normalized entropy)   mean 0.71   mode: worst` and the "Score" column (1.62, 1.50, 0.37) -- "index.html shows the score in its header and a score for every component"; fails: the golden file differs

## Scoring rules

- [x] ScoreTest: with suppressions `off`, orders still scores 1.62, billing 0.50, and the suppressions ratio is not listed -- "A component's score is its highest ratio, and the ratio of an off measure is left out"; fails: an off measure is divided by zero or listed
- [x] ScoreTest: a component whose only measure is `null`, and one whose only mix is intended, have score `null` and do not change the mean -- "A component with no data, or only an intended mix, has no score and does not change the mean"; fails: a null score counts as 0 in the mean
- [x] CheckMessageTest (gap, D11): with suppressions `off` the breach lines are followed by `no maximum: suppressions per 1000 lines`, and `index.html` shows `no maximum` in that measure's maximum cell (`ReportsTest`) -- "A measure with no maximum is left out of the score and named in the check output"; fails: no such line
- [x] ScoreTest: no maximum anywhere gives worst and mean `null` -- "Without any maximum the check passes and the output says no maximum is set"; fails: NaN
- [x] ScoreTest: ties at 1.62 in orders and billing: worst names billing -- "Equal worst scores name the component that comes first by name"; fails: the first in input order wins

## The check follows the score

- [x] CheckMessageTest (changes): the slice 4 header test now expects `Coherence check failed: score 1.62 > 1.00 (worst; mean 0.71)` above the two aligned lines, with the jobs named `(database, layer db)` (D10); `CheckMessage.of(ProjectScore, List<Breach>)` replaces `of(List<Breach>)` -- "Mira's check command in worst mode fails with the score line, then each component over a maximum"; fails today: the old header and signature
- [x] CommandRunTest (changes): slice 4's `check` over a maximum still exits 7, now with the score line as stdout's header and stderr empty (D9) -- "Mira's check command in worst mode fails with the score line, then each component over a maximum"; fails today: the old header
- [x] CommandRunTest: `check` in worst mode with maxima 0.90 and 8.00 exits 0 and ends with `Coherence check passed: score 0.94 <= 1.00 (worst; mean 0.41)` -- "Mira's check command in worst mode passes when no component is over a maximum"; fails: no passed header in worst mode
- [x] CommandRunTest (gap): `check` with every maximum `off` exits 0 and prints `Coherence check passed: no maximum set` (D11) -- "Without any maximum the check passes and the output says no maximum is set"; the plan words the phrase only; no slice test names the output
- [x] CheckMessageTest: mean mode with mean 0.71 prints `Coherence check passed: score 0.71 <= 1.00 (mean; worst 1.62)` and the aligned breach lines (D13) -- "In mean mode a mean within 1.00 passes and prints the components over a maximum as warnings"; fails: no passed header
- [x] CheckMessageTest: mean mode with orders 1.62 and billing 1.20 at 1000 lines each: mean 1.41, failed -- "In mean mode a mean above 1.00 fails even though it is lower than the worst component"; fails: the check fails on any breach
- [x] CommandRunTest: `check` in mean mode under 1.00 with two components over a maximum exits 0, prints the passed header and the two lines, stderr empty -- "In mean mode a mean within 1.00 passes and prints the components over a maximum as warnings"; fails: exit 7 on a breach
- [x] CommandRunTest (gap): `check` in mean mode with a mean above 1.00 exits 7, stderr empty -- "In mean mode a mean above 1.00 fails even though it is lower than the worst component"; the slice's command-level row is the passing one only
- [x] CheckMessageTest (gap): a mean of exactly 1.00 passes (`score 1.00 <= 1.00`) -- "A mean of exactly 1.00 passes in mean mode"; fails: the comparison is `<`
- [x] ReportsTest (gap): mean mode writes the header ending `mode: mean` -- "In mean mode index.html names the mode in its header"; fails: the mode is hard-coded

## Refusals

- [x] ProfileFactoryTest: `"score": "mean"` and `"worst"` load, absent gives `worst`; `"score": "median"` is refused, exit 4 -- "Mira's profile with an unknown score mode is refused with exit 4"; fails: unknown field `score`, then accepted
- [x] CommandRunTest (gap): the refused score mode exits 4 with `cause: <file>: score "median" must be worst or mean` and `next: write worst or mean`, and no file -- "Mira's profile with an unknown score mode is refused with exit 4"; no slice test asserts the boundary text

## The plugin

- [x] Invoker `check-mean-passes`: `-Dcoherence.score=mean` on the `check-fails` project (mean 0.71, D26) passes, with the passed header and both breach lines in `build.log` -- "The build server's mean mode passes with warnings in the build log"; fails: `coherence.score` is unknown
- [x] Invoker `check-mean-bad`: `-Dcoherence.score=x` fails the build with `cause: coherence.score must be worst or mean` and `next: set worst or mean, or remove the parameter` -- "The build server's score parameter with an unknown mode fails the build naming the parameter"; fails: `x` falls back to `worst`
- [x] Invoker `check-fails` (changes): its `build.log` assertion `Coherence check failed: 2 components above a maximum` becomes the score line plus both component lines -- "Mira's check command in worst mode fails with the score line, then each component over a maximum"; fails today: the old header
- [x] Invoker (gap, new case `report-scores-with-parameters`): `report` alone with `-Dcoherence.maxNormalizedEntropy=0.90 -Dcoherence.maxSuppressionsPerKloc=8.0` writes a `report.json` score of at most 1.00 -- "The report goal scores against the pom's maximum parameters"; the plan states that the `report` goal scores against its parameters, no slice test names it
- [x] Invoker (gap, rows of `check-mean-passes`): `-Dcoherence.score=mean` beats a profile `"score": "worst"` and `-Dcoherence.score=worst` beats a profile `"score": "mean"` -- "The pom's coherence.score beats the profile's score mode"; fails: the profile wins
