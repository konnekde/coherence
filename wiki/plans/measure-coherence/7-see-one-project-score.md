# Slice 7 -- See one coherence score for the whole project

Part of [Measure the coherence of a Java codebase](../measure-coherence.md).

The maintainer wants one number for the whole project, to put on a dashboard and to fail the build on. Every measure
is divided by its maximum, so 1.00 means "exactly at the limit". By default the project score is its worst
component, so the worst offender breaks the build. The line-weighted mean is always shown beside it, and the
maintainer can choose it instead.

## The change

- **Ratios,** in `check.Score`:
  - For each component and each measure that has a maximum (not `off`, not absent) and a value (not `null`), the
    ratio is value / maximum. Intended mixes are left out, as in `Breaches`.
  - A component's score is its highest ratio, together with the measure that gave it. A component with no ratio has
    score `null` and is left out of both project figures.
  - **worst:** the highest component score; ties go by component name. It names the component and the measure.
  - **mean:** the mean of the component scores weighted by lines.
  - With no component score at all, both are `null`, the check passes, and the output says "no maximum set".
- **Mode.** The profile gains `"score": "worst" | "mean"`, default `worst`; the plugin gains `coherence.score`,
  which overrides it. Any other value is refused (exit 4; in the plugin, a build failure naming the parameter).
- **Check.** The `check` command and goal now fail when the selected score is above 1.00 (exit 7 for the command).
  - In `worst` mode this happens exactly when a component is over a maximum.
  - In `mean` mode, components over a maximum while the mean stays within 1.00 are printed as warnings and the check
    passes.
  - `CheckMessage` gains the score line as its header:
    `Coherence check failed: score 1.62 > 1.00 (worst; mean 0.71)`, or on a pass with warnings
    `Coherence check passed: score 0.71 <= 1.00 (mean; worst 1.62)`.
- **Report.** `measure` and `check` compute the score against `Maxima.of(profile, Map.of())`; the plugin's `report`
  goal against its parameters.
  - `report.json` gains `"score": {"mode": "worst", "value": 1.62, "worst": 1.62, "worst_component": "...orders",
    "worst_measure": "normalized_entropy", "mean": 0.71}`, and each component `"score": 1.62`.
  - `index.html` gains the score line in the header and a "Score" column; the summary line on stdout ends with
    `score 1.62 (worst; mean 0.71)`.

Signatures:

```java
// modules.check
public enum ScoreMode { WORST, MEAN }
public record ComponentScore(String component, Double score, String measure) {}
public record ProjectScore(ScoreMode mode, Double value, Double worst, String worstComponent, String worstMeasure,
                           Double mean, List<ComponentScore> components) {}
public final class Score { public static ProjectScore of(Measurement m, Maxima maxima, ScoreMode mode) {...} }
public final class CheckMessage { public static String of(ProjectScore score, List<Breach> breaches) {...} }
// modules.reports
List<Path> write(Measurement m, ProjectScore score, Path out);   // replaces write(Measurement, Path)
```

```diff
  MeasureCommand.run / CheckCommand.run
    Coherence.measure(tree, profile) -> Measurement
+   Score.of(measurement, Maxima.of(profile, Map.of()), profile.score()) -> ProjectScore
-   Reports.write(measurement, out)
+   Reports.write(measurement, score, out)
  CheckCommand / CheckMojo
-   fail when breaches is not empty
+   fail when score.value() > 1.00; print CheckMessage.of(score, breaches)
```

Files:

```diff
+ coherence-cli/.../modules/check/{ScoreMode,ComponentScore,ProjectScore,Score}.java
~ coherence-cli/.../modules/check/CheckMessage.java  modules/profile/{Profile,ProfileFactory}.java
~ coherence-cli/.../modules/reports/{Reports.java,internal/JsonReport.java,internal/HtmlReport.java}
~ coherence-cli/.../modules/cli/internal/{MeasureCommand,CheckCommand}.java  golden/report.json, index.html
~ coherence-maven-plugin/.../maven/internal/{ReportMojo,CheckMojo,PluginSettings}.java
+ coherence-cli/src/test/java/.../modules/check/ScoreTest.java
+ coherence-maven-plugin/src/it/check-mean-*/
```

What the user sees in `index.html`:

```text
| Score 1.62 (worst: orders, normalized entropy)   mean 0.71   mode: worst            |
| Component | Lines | ... | Score |                                                   |
| orders    |  1.0k | ... |  1.62 |                                                   |
| billing   |  1.0k | ... |  0.50 |                                                   |
| catalog   |  2.0k | ... |  0.36 |                                                   |
```

## The tests that prove it

- **`ScoreTest`:**
  - orders (1000 lines): normalized entropy 0.81 against 0.50 (1.62) and suppressions 4.0 against 5.0 (0.80) gives
    1.62 by normalized entropy. billing (1000 lines): 0.25 against 0.50 gives 0.50. catalog (2000 lines): 0.18
    against 0.50 gives 0.36. Worst 1.62 (orders, normalized entropy); mean (1620 + 500 + 720) / 4000 = 0.71.
  - The same with suppressions `off`: orders still 1.62, and its suppressions ratio is not listed.
  - A component whose only measure is `null`, and one whose only mix is intended, have score `null` and do not
    change the mean.
  - No maximum anywhere: worst and mean `null`.
  - Ties at 1.62 in orders and billing: worst names billing.
- **`CheckMessageTest`:**
  - worst mode, orders 1.62 and billing 1.50 over: the header `Coherence check failed: score 1.62 > 1.00 (worst; mean
    0.71)` and the two aligned lines.
  - mean mode with mean 0.71: `Coherence check passed: score 0.71 <= 1.00 (mean; worst 1.62)` and the warning lines.
  - mean mode with orders 1.62 and billing 1.20 at 1000 lines each: mean 1.41, failed.
- **`ProfileFactoryTest`:** `"score": "median"` is refused (exit 4).
- **`CommandRunTest`:** `check` in mean mode under 1.00 with one component over a maximum exits 0 and prints the
  warning; `measure` prints the score in its summary.
- **`ReportsTest`:** the expected files gain `score`.
- **Invoker integration tests:** `check-mean-passes` (`-Dcoherence.score=mean` on the `check-fails` project passes
  with warnings in `build.log`) and `check-mean-bad` (`-Dcoherence.score=x` fails naming `coherence.score`).

## How a human sees it working

1. The maintainer reruns `java -jar coherence-cli-<version>-all.jar measure --repo . --profile coherence.json
   --out ../coherence-out`. The summary ends with `score 1.62 (worst; mean 0.71)`.
2. `index.html` shows the score in its header, naming orders and normalized entropy as the cause.
3. They add `"score": "mean"` to `coherence.json` and run `mvn verify`. The build passes, and `build.log` warns about
   orders. They now have one number to track and can choose how strict it is.

## Depends on

- Slice 4: this slice reuses `Maxima`, `Breaches`, `CheckMessage`, the `check` command and the `check` goal.
- The score covers whatever measures with maxima slices 2, 5 and 6 have added by then.
