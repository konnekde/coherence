# Slice 10 -- Learn which measures go with costly change in my codebase

Part of [Measure the coherence of a Java codebase](../measure-coherence.md).

The maintainer runs the `validate` command. For each measure, it shows whether components that score worse also
change at a higher cost in this codebase. It checks this in two ways:

- **across components,** at HEAD;
- **over time,** by asking whether a measure rising comes before costlier change.

The maintainer learns which measures are worth a maximum in `check`, and which are noise here. The output is
exploratory evidence; the decision stays with the maintainer.

## The change

- `utils.Stats` gains Spearman with average ranks, partial Spearman, and a seeded bootstrap. Each returns `null` for
  zero variance.
- `modules.validation`, `Validation.validate(history, units)`. There are two proxies per component:
  - **(a)** churn per 1000 lines per change touching the component;
  - **(b)** the share of touching changes whose subject matches `^(fix|bugfix|hotfix)(\(.+\))?!?:`,
    case-insensitive. It needs at least 10 touching changes. It is reported as unavailable when fewer than 60% of all
    subjects follow Conventional Commits.
- **One value per measure per component:**

  | Measure | Value |
  |---|---|
  | Size | lines |
  | Degree | `fan_out_p90` |
  | Mix | the highest `normalized_entropy` over (layer, job) rows with >= 10 classified types |
  | Cross-family reach | the highest `share` over jobs with >= 10 classified types |
  | Reach | `p90_normalized` |
  | Change spread | the mean spread of the in-scope changes touching the component |
  | Suppressions | `per_kloc` |
  | Migrations | open plus stalled at HEAD |

- **Statistics.**
  - Partial Spearman controls for log lines and the number of touching changes; size controls only for the latter.
  - A bootstrap gives the 95% interval, with 1000 resamples and a fixed seed. Zero-variance resamples are skipped
    and counted; fewer than 100 usable resamples give `null`.
- **Verdict.** The expected sign is positive: worse goes with costlier.
  - **supported:** n >= 8, and every available proxy has rho >= 0.3 with an interval excluding 0. With only one
    proxy available it is marked "based on 1 proxy".
  - **contradicted:** the same, with rho <= -0.3.
  - **weak:** some proxies meet the bar and some do not, or the signs differ.
  - **unsupported:** none meets the bar.
  - **insufficient data:** n < 8, or no variance.
- **Over time,** each component's change between samples k and k+1 is paired with the proxy over the changes after
  k+1 up to k+2. The pairs are pooled, and the same rule applies.
- **Change spread caveat:** it shares its input changes with the proxies, and `validation.html` says so.
- **`validation.json`** holds `schema_version`, `repository`, `profile_hash`, and `measures: [{measure, n,
  proxies: [{proxy, partial_rho, ci_low, ci_high}], cross_sectional, longitudinal}]`.
- **`validation.html`** is labelled exploratory, states the rule word for word, explains partial rho in one plain
  sentence, and leaves keep, gate or drop to the maintainer.
- **`validate` command** with `--repo`, `--profile`, `--out` and `--history`:
  - The history is read through `Reports.readHistory`. It refuses (exit 4, nothing written) a history file that is
    missing, malformed, of the wrong `schema_version`, or made from another repository or profile hash.

Signatures:

```java
// utils
public static Double spearman(double[] x, double[] y);
public static Double partialSpearman(double[] x, double[] y, double[][] controls);
public static Interval bootstrap(double[] x, double[] y, double[][] controls, int resamples, long seed);
// modules.validation
public interface Validation { ValidationResult validate(HistoryResult history, List<ChangeUnit> units); }
public record ValidationResult(String repository, String profileHash, List<MeasureVerdict> measures) {}
public record MeasureVerdict(String measure, int n, List<ProxyResult> proxies, Verdict crossSectional,
                             Verdict longitudinal) {}
public record ProxyResult(String proxy, Double partialRho, Double ciLow, Double ciHigh, String unavailableReason) {}
public final class ValidationFactory { public static Validation validation() {...} }
// modules.reports
List<Path> write(ValidationResult v, Path out);
// cli.internal
record ValidateOptions(Path repo, Path profile, Path out, Path history) {}
```

```diff
+ CommandRun.run -> ValidateCommand.run(ValidateOptions)
+   Reports.readHistory(history) -> HistoryResult      (exit 4 on refusal)
+   GitFactory.open(repo).changeUnits(head) -> List<ChangeUnit>
+   Validation.validate(historyResult, units) -> ValidationResult
+     Proxies.of(units, samples); Verdicts.of(...) using Stats
+   Reports.write(validationResult, out)
```

Files:

```diff
~ utils/Stats.java  modules/reports/Reports.java
+ modules/validation/{Validation,ValidationResult,MeasureVerdict,ProxyResult,Verdict,ValidationFactory}.java
+ modules/validation/internal/{DefaultValidation,Proxies,Verdicts,Longitudinal}.java
+ modules/cli/internal/{ValidateCommand,ValidateOptions}.java
+ modules/reports/internal/{ValidationJson,ValidationHtml}.java  golden/validation.json, validation.html
```

What the user sees:

```text
$ java -jar coherence-cli-0.1.0-all.jar validate --repo . --profile coherence.json --out ../history
wrote ../history/validation.json
wrote ../history/validation.html
8 measures: 2 supported, 1 weak, 4 unsupported, 1 insufficient data
```

```text
| Which measures go with costly change here (exploratory)                             |
| Measure | n  | churn/kLOC rho [95%] | fix share rho [95%] | Across      | Over time |
| mix     | 34 | 0.41 [0.12, 0.65]    | 0.36 [0.05, 0.61]   | supported   | weak      |
| reach   | 34 | 0.08 [-0.25, 0.39]   | 0.02 [-0.31, 0.33]  | unsupported | -         |
```

## The tests that prove it

- **`StatsTest`:**
  - rho 0.9487 for [1,2,2,3] against [1,3,2,4];
  - partial rho 0.9819 for x=[1..8], y=[2,1,4,3,6,5,8,7] and z=[1,3,2,5,4,7,6,8] (plain 0.9048);
  - +1 and -1 on sorted and reversed input;
  - `null` for a constant input and for n <= controls + 2;
  - the same seed gives the same bootstrap interval, which contains the estimate;
  - zero-variance resamples are skipped and counted; fewer than 100 usable resamples give `null`.
- **`ProxiesTest`:**
  - Component a has 12 touching changes, churn 600 over 1500 lines, and 4 fix subjects. It gives churn per 1000 lines
    per change 33.3333 and fix share 0.3333.
  - Component b has 3 touching changes, so its fix share is `null`.
  - Rows at 9 and 10 touching changes.
  - Proxy (b) is unavailable at a 59% Conventional Commits share.
- **`VerdictsTest`**, one row per case:

  | (a) | (b) | Interval (a) | Interval (b) | n | Verdict |
  |---|---|---|---|---|---|
  | 0.45 | 0.10 | excludes 0 | includes 0 | 12 | weak |
  | 0.45 | -0.40 | excludes 0 | excludes 0 | 12 | weak |
  | -0.45 | -0.40 | excludes 0 | excludes 0 | 12 | contradicted |
  | 0.10 | 0.05 | includes 0 | includes 0 | 12 | unsupported |
  | 0.90 | 0.90 | excludes 0 | excludes 0 | 7 | insufficient data |
  | 0.90 | 0.90 | excludes 0 | excludes 0 | 8 | supported |
  | 0.45 | unavailable | excludes 0 | -- | 12 | supported, based on 1 proxy |

  - A constant measure gives `null` with the reason "no variance".
- **`LongitudinalTest`:**
  - Samples 10, 20 and 30.
  - The mix for components a, b, c and d at samples 10/20 is 0.2/0.5, 0.4/0.4, 0.1/0.3 and 0.6/0.5.
  - Proxy (a) over changes 21-30 is 50, 20, 40 and 10.
  - The pairs are (0.3, 50), (0.0, 20), (0.2, 40), (-0.1, 10). With n 4 the verdict is "insufficient data".
- **`CommandRunTest`:**
  - The history refusals above (exit 4); a second run replaces `validation.json`.
  - A full run on a fixture writes `validation.json` and `validation.html`, listing every measure with its n, rho,
    interval and rule.
- **`ReportsTest`:** the expected `validation.json` and `validation.html`, and a determinism check.

## How a human sees it working

1. After `history` (slice 8), the maintainer runs:

   ```text
   java -jar coherence-cli-<version>-all.jar validate --repo ~/src/shop --profile ~/src/shop/coherence.json \
     --out /tmp/shop-history
   ```

2. `validation.html` shows that, for example, "mix: supported (n 34, rho 0.41 and 0.36)" and "reach: unsupported".
3. They keep the mix maximum in `check`, set `coherence.maxReachP90Normalized` to `off` in their pom, and now know
   which numbers to trust for this codebase.

## Depends on

- Slice 8: this slice reuses its history samples, change axis and history reader.
- Slice 9: it reuses its change spread values.
