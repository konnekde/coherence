# Slice 3 -- Read the coherence report on every Maven build and in the site

Part of [Measure the coherence of a Java codebase](../measure-coherence.md).

The maintainer adds the plugin to the root `pom.xml`. From then on, every `mvn verify` writes the report, and
`mvn site` shows a "Coherence" page. Nobody has to remember to run a separate tool.

## The change

- **New module `coherence-maven-plugin`** in the parent pom. It depends on `coherence-cli` and names only its public
  packages. Descriptors come from `maven-plugin-plugin`.
- `maven.internal.ReportMojo`:
  - `@Mojo(name = "report", defaultPhase = VERIFY, aggregator = true, threadSafe = true)`.
  - It is also a Maven site report, built with `maven-reporting-impl`.
  - It runs once at the reactor root and writes `report.json` and `index.html` into `coherence.outputDirectory`,
    always replacing the files from the last build.
- `maven.internal.PluginSettings`: the parameters from the Phase 2 table. The profile defaults to `coherence.json`
  in the reactor root.
- `maven.internal.PluginRun.measure(session, settings)`:
  - It opens git at the reactor root and measures the committed HEAD; uncommitted edits are not measured.
  - With `coherence.strict` and an unreliable measurement, the build fails and nothing is written.
  - It turns the CLI's error causes into `MojoFailureException` messages with the same `cause:` and `next:` text.
- **Integration tests.** `maven-invoker-plugin` runs `src/it` with a shared `src/it/parent/pom.xml`, `verify.groovy`
  and `invoker.properties`, as fast-crap does. JaCoCo collects coverage from the integration-test runs, which are the
  only tests of `PluginRun`.
- **`ModuleRulesTest`** for the plugin module.

Flow:

```mermaid
sequenceDiagram
  participant M as Maven reactor
  participant R as report goal (aggregator)
  participant G as git
  M->>R: verify (or site), once at the reactor root
  R->>G: rev-parse HEAD, ls-tree, cat-file (no checkout)
  R->>M: target/coherence/report.json, index.html (replaced); site page
```

Signatures and call stack:

```java
// maven.internal
record PluginSettings(Path profile, Path outputDirectory, boolean skip, boolean strict) {}
final class PluginRun { static Measurement measure(MavenSession session, PluginSettings settings) {...} }
@Mojo(name = "report", defaultPhase = LifecyclePhase.VERIFY, aggregator = true, threadSafe = true)
public class ReportMojo extends AbstractMavenReport { protected void executeReport(Locale locale) {...} }
```

```diff
+ ReportMojo.execute() / executeReport(locale)
+   skip -> return
+   PluginRun.measure(session, settings)
+     GitFactory.open(root).resolve("HEAD"); ProfileFactory.load(profile); Coherence.measure(tree, profile)
+   Reports.write(measurement, outputDirectory)
+   site: sink renders the same sections as index.html
```

Files:

```diff
~ pom.xml                                   (module coherence-maven-plugin)
+ coherence-maven-plugin/pom.xml
+ coherence-maven-plugin/src/main/java/tech/konnek/coherence/modules/maven/internal/
+   ReportMojo.java  PluginRun.java  PluginSettings.java
+ coherence-maven-plugin/src/test/java/tech/konnek/coherence/ModuleRulesTest.java
+ coherence-maven-plugin/src/it/parent/pom.xml
+ coherence-maven-plugin/src/it/report-*/{pom.xml,verify.groovy,invoker.properties,setup.groovy}
```

What the user sees on the site page:

```text
Project Reports > Coherence
  Coherence  commit 4f2a9c1  profile coherence.json  skipped files: 3 (0.3%)
  Component | Types | Lines | Mixed | Worst mix         | Suppr/kLOC
  orders    |    64 |  7.9k |     2 | 0.81 database, db |        4.0
  Where competing ways mix (worst first)
   1. orders / db / reaching the database   jpa 80% jdbc 20%   0.81
```

## The tests that prove it

- **Invoker integration tests** (each `setup.groovy` commits the project into a fresh git repository):
  - `report-writes-files`: a two-module project. One run writes `target/coherence/report.json` and `index.html` at
    the root only; the modules get none.
  - `report-replaces`: a stale `target/coherence/report.json` is replaced without an option.
  - `report-reads-head`: an uncommitted second database way is not in the report.
  - `report-in-site`: `mvn site` produces `target/site/coherence.html`.
  - `report-skip`: `-Dcoherence.skip=true` writes nothing.
  - `report-missing-profile`: the build fails, and `build.log` contains `cause: profile not found` and a `next:`
    line.
  - `report-no-git`: the build fails with `cause: not a git repository`.
  - `report-strict-poor-data`: with `-Dcoherence.strict=true` and 3% unreadable files, the build fails and nothing is
    written.

## How a human sees it working

1. In the coherence repository, the maintainer runs `mvn install`, so the plugin is in their local repository.
2. They add the plugin with a `report` execution to their own root `pom.xml`, with `coherence.json` beside it.
3. They run `mvn verify` and open `target/coherence/index.html`; it holds the same ranking as the command line gave.
4. They run `mvn site`. `target/site/coherence.html` shows the report among the project's other site pages, where
   the whole team reads it.

## Depends on

Slice 1: this slice reuses `Coherence.measure` and `Reports.write`. Slice 2's section appears automatically.
