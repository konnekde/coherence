# Slice 4 -- Stop a build that pushes a component over a maximum

Part of [Measure the coherence of a Java codebase](../measure-coherence.md).

The maintainer adds the `check` goal after `report`, or runs the `check` command. A change that pushes a component
past a maximum now fails the build, with each offending component named, worst first. The change stops before it
lands, instead of being found in a later review.

## The change

- **Profile.** `Profile` gains `Map<String, String> maxima` from `"maxima": {"normalized_entropy": 0.5,
  "suppressions_per_kloc": "off"}`. An unknown measure name or a value that is neither a number above 0 nor
  `off` is refused (exit 4).
- `modules.reports` gains `Reports.readReport(Path)`. It reads a `report.json` back into a `Measurement` and refuses
  a missing file, malformed JSON or another `schema_version` with a cause.
- `modules.check` (new, depends on `profile` and `measure`):
  - `Maxima` covers the measures that exist when this slice ships: `normalized_entropy` (the worst (layer, job) row
    of a component) and `suppressions_per_kloc`.
  - Precedence: an override (plugin parameter) beats the profile, which beats the built-in value. Each is a number
    or `off`. A measure with no value from any of them is not checked, and the output says "no maximum".
  - `Breaches.of(Measurement, Maxima)` lists every component whose measure is above its maximum, sorted by
    value / maximum, worst first; ties go by name. A `null` measure, an intended mix, and a value equal to the
    maximum never breach.
  - `CheckMessage.of(breaches)` renders the header `Coherence check failed: <n> components above a maximum`, then per
    breach two spaces, the component padded to the longest name plus two spaces, `<measure> <value> > <maximum>`, two
    spaces, `(<where>)`. Slice 7 replaces the header with the score line.
- **Built-in values.** Each is the 90th percentile of that measure across the components of the gated codebase,
  rounded to 2 decimals, written into the main plan with the date when this slice ships. By construction about 10%
  of that codebase's components are above them on day one.
- **`check` command** (`cli.internal.CheckCommand`): the `measure` options; it measures and writes the report as
  `measure` does, then prints `CheckMessage` to stdout and exits 7 when any breach is listed.
- `maven.internal.CheckMojo`:
  - `@Mojo(name = "check", defaultPhase = VERIFY, aggregator = true, threadSafe = true)`, declared after `report`.
  - It reads `<coherence.outputDirectory>/report.json`. Missing, it fails with
    `cause: target/coherence/report.json not found` and `next: add the report goal before check`.
  - Parameters `coherence.maxNormalizedEntropy` and `coherence.maxSuppressionsPerKloc` override the profile. Any
    value other than a number or `off` fails the build with `cause:` naming the parameter.
  - When any breach is listed, it throws `MojoFailureException` with `CheckMessage.of(breaches)`.

Signatures:

```java
// modules.reports
Measurement readReport(Path file);
// modules.check
public record Breach(String component, String measure, double value, double maximum, String where) {}
public final class Maxima {
    public static Maxima of(Profile profile, Map<String, String> overrides);   // "0.5", "off" or absent
    public OptionalDouble maximum(String measure);                             // empty: off or none
}
public final class Breaches { public static List<Breach> of(Measurement m, Maxima maxima) {...} }
public final class CheckMessage { public static String of(List<Breach> breaches) {...} }
// cli.internal
final class CheckCommand { int run(MeasureOptions options, PrintStream out, PrintStream err) {...} }
```

```diff
+ CommandRun.run -> CheckCommand.run(MeasureOptions)
+   MeasureCommand steps (resolve, load, measure, write report)
+   Breaches.of(measurement, Maxima.of(profile, Map.of())) -> List<Breach>
+   print CheckMessage.of(breaches); exit 7 when not empty, else 0
+ CheckMojo.execute()
+   Reports.readReport(outputDirectory/report.json)
+   Breaches.of(measurement, Maxima.of(profile, parameters))
+   throw new MojoFailureException(CheckMessage.of(breaches)) when not empty
```

Files:

```diff
~ coherence-cli/.../modules/profile/{Profile,ProfileFactory}.java  modules/profile/internal/ProfileDto.java
~ coherence-cli/.../modules/reports/Reports.java  modules/reports/internal/JsonReport.java
+ coherence-cli/.../modules/check/{Breach,Maxima,Breaches,CheckMessage}.java
+ coherence-cli/.../modules/cli/internal/CheckCommand.java
+ coherence-cli/src/test/java/.../modules/check/{MaximaTest,BreachesTest,CheckMessageTest}.java
+ coherence-maven-plugin/src/main/java/tech/konnek/coherence/modules/maven/internal/CheckMojo.java
+ coherence-maven-plugin/src/it/check-*/{pom.xml,verify.groovy,invoker.properties,setup.groovy}
```

What the user sees when the check fails:

```text
$ java -jar coherence-cli-0.1.0-all.jar check --repo . --profile coherence.json --out ../coherence-out
wrote ../coherence-out/report.json
wrote ../coherence-out/index.html
Coherence check failed: 2 components above a maximum
  orders   normalized entropy 0.81 > 0.50  (reaching the database, layer db)
  billing  suppressions per 1000 lines 7.50 > 5.00  (whole component)
$ echo $?
7
```

## The tests that prove it

- **`BreachesTest`:**
  - With maximum 0.50, components at 0.81 and 0.60 breach, worst first, and 0.50 itself passes.
  - A `null` value never breaches. An intended mix at 0.9 does not breach.
  - Suppressions 7.5 against a maximum of 5.0 breach, after normalized entropy 0.81 against 0.50 (1.50 < 1.62).
- **`CheckMessageTest`:** the two breaches above give exactly the text above, padding included.
- **`MaximaTest`:** an override beats the profile, which beats the built-in value; `off` gives empty; no value from
  any source gives empty; `abc`, `0` and `-1` are refused, naming the parameter.
- **`ProfileFactoryTest`:** an unknown measure in `maxima` and `"maxima": {"normalized_entropy": "x"}` are refused
  (exit 4).
- **`ReportsTest`:** write then `readReport` gives an equal `Measurement`; a missing file, malformed JSON and
  `schema_version` 2 are refused.
- **`CommandRunTest`:** `check` on a fixture over a maximum exits 7 with the message on stdout and the report
  written; under all maxima it exits 0.
- **Invoker integration tests** (`report` and `check` both in the pom):
  - `check-passes`: everything is under its maximum, and the build succeeds.
  - `check-fails`: `build.log` contains `Coherence check failed: 2 components above a maximum` and both lines.
  - `check-override`: `-Dcoherence.maxNormalizedEntropy=0.9` lets the same project pass.
  - `check-off`: `-Dcoherence.maxNormalizedEntropy=off` lets it pass too.
  - `check-profile-maxima`: a maximum in `coherence.json` is applied without a pom parameter.
  - `check-without-report`: only `check` in the pom; the build fails with the `cause:` and `next:` lines above.

## How a human sees it working

1. The maintainer adds a `check` execution after `report` to the plugin in their root pom, then runs
   `mvn install` in the coherence repository if the plugin changed.
2. They introduce a second database library in one component's `db` package, commit, and run `mvn verify`.
3. The build fails with `orders  normalized entropy 0.81 > 0.50  (reaching the database, layer db)`. Running
   `java -jar coherence-cli-<version>-all.jar check --repo . --profile coherence.json --out ../coherence-out` gives the
   same lines and exit code 7.
4. They remove the second library, or mark the mix as intended in `coherence.json`. The build passes, and the mix
   never reaches the main branch unnoticed.

## Depends on

- Slice 1: this slice reuses `Measurement`, the `measure` command and the report writer.
- Slice 3: it reuses the plugin module, `PluginSettings` and the `report` goal.
- It checks suppressions only if slice 2 has shipped; otherwise that maximum is simply absent.
