# Slice 11 -- Run history and validation from Maven

Part of [Measure the coherence of a Java codebase](../measure-coherence.md).

The maintainer already has the plugin in their pom. Instead of downloading the jar, they run `mvn coherence:history`
and `mvn coherence:validate` at the reactor root and find `history.html` and `validation.html` beside the report in
`target/coherence/`.

## The change

- `maven.internal.HistoryMojo`:
  - `@Mojo(name = "history", aggregator = true, threadSafe = true)`, with no default phase: it runs only when named.
  - Parameters: `coherence.profile`, `coherence.outputDirectory`, `coherence.strict`, `coherence.every` (default 100),
    `coherence.window` (default 100, when slice 9 has shipped).
  - It opens git at the reactor root, reads the change axis from HEAD, and calls `History.sample` and
    `Reports.write` exactly as the `history` command does.
  - Every case the command maps to exit 2, 3, 4, 5 or 6 becomes a `MojoFailureException` with the same `cause:` and
    `next:` lines. A shallow clone logs the warning at `WARN` and continues.
- `maven.internal.ValidateMojo`:
  - `@Mojo(name = "validate", aggregator = true, threadSafe = true)`, with no default phase. It is a goal, not the
    lifecycle phase of the same name, so `mvn validate` never runs it.
  - Parameter `coherence.historyFile`, default `<coherence.outputDirectory>/history.json`.
  - It reads the history with `Reports.readHistory`, the change axis from git, and writes `validation.json` and
    `validation.html` into the output directory. The history refusals fail the build with the command's text.
- `maven.internal.PluginSettings` gains `every`, `window` and `historyFile`.

Signatures and call stack:

```java
// maven.internal
record PluginSettings(Path profile, Path outputDirectory, boolean skip, boolean strict, int every, int window,
                      Path historyFile) {}
@Mojo(name = "history", aggregator = true, threadSafe = true)
public class HistoryMojo extends AbstractMojo { public void execute() throws MojoFailureException {...} }
@Mojo(name = "validate", aggregator = true, threadSafe = true)
public class ValidateMojo extends AbstractMojo { public void execute() throws MojoFailureException {...} }
```

```diff
+ HistoryMojo.execute()
+   PluginRun.history(session, settings) -> HistoryResult
+     GitFactory.open(root); git.changeUnits(head); History.sample(git, head, profile, options)
+   Reports.write(historyResult, outputDirectory)
+ ValidateMojo.execute()
+   Reports.readHistory(historyFile); git.changeUnits(head)
+   Validation.validate(history, units) -> ValidationResult
+   Reports.write(validationResult, outputDirectory)
```

Files:

```diff
+ coherence-maven-plugin/src/main/java/tech/konnek/coherence/modules/maven/internal/{HistoryMojo,ValidateMojo}.java
~ coherence-maven-plugin/src/main/java/tech/konnek/coherence/modules/maven/internal/{PluginRun,PluginSettings}.java
+ coherence-maven-plugin/src/it/history-*/  coherence-maven-plugin/src/it/validate-*/
```

What the user sees:

```text
$ mvn coherence:history -Dcoherence.every=100
[INFO] --- coherence:0.1.0:history (default-cli) @ shop ---
[INFO] 40 samples, every 100 changes
[INFO] wrote target/coherence/history.json
[INFO] wrote target/coherence/history.html
[INFO] 40 samples (39 ok, 1 empty), 3 stalled, 2 open
$ mvn coherence:validate
[INFO] wrote target/coherence/validation.html
[INFO] 8 measures: 2 supported, 1 weak, 4 unsupported, 1 insufficient data
```

## The tests that prove it

- **Invoker integration tests** (each `setup.groovy` builds a git history of 25 commits with a second database way
  growing and then stopping):
  - `history-writes-files`: `-Dcoherence.every=10` writes `target/coherence/history.json` with samples 10, 20, 25
    and `history.html`, at the root only.
  - `history-bad-every`: `-Dcoherence.every=0` fails with a `cause:` naming `coherence.every`.
  - `history-shallow`: a clone with `--depth 5` passes and `build.log` contains the shallow warning.
  - `validate-after-history`: `mvn coherence:history coherence:validate` writes `validation.json` listing every
    measure.
  - `validate-without-history`: fails with `cause:` naming the missing `history.json` and a `next:` line.
  - `validate-not-in-lifecycle`: `mvn validate` writes no `validation.json`.

## How a human sees it working

1. With the plugin from slice 3 in their root pom, the maintainer runs `mvn coherence:history -Dcoherence.every=100`.
2. They run `mvn coherence:validate`.
3. They open `target/coherence/history.html` and `validation.html` and see the same migrations and verdicts the jar
   gave, without leaving Maven.

## Depends on

- Slice 3: this slice reuses the plugin module and `PluginRun`.
- Slice 8: it reuses `History` and the history report; slice 10: `Validation` and its report.
- Slice 9's `coherence.window` is honoured when that slice has shipped.
