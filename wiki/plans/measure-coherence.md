# Measure the coherence of a Java codebase

Phases filled in this plan: 1, 2, 3, 4.

Coherence follows [Decoherence](https://maevyn.codes/decoherence): "the accumulation of locally valid but mutually
incompatible or redundant models", which grows with change, not time. The essay gives no formula, so each measure is
reported on its own. One project score sums them up against their maxima: the worst component, or a mean.

## 1. Product requirements

### The problem

"My Java codebase does some jobs two or three ways at once: two ways to reach the database, two JSON libraries,
blocking and reactive calls side by side. I cannot see where that mix sits, or whether a switch from the old way to
the new one ever finished. I also cannot tell whether my last changes made it worse. Code review finds it one file at
a time, and only when someone happens to look."

### Who has it

- The maintainer of a Java codebase built with Maven and kept in git. They run tools from the terminal and read
  reports in a browser or on the project's Maven site.
- Their build server, which runs `mvn verify` on every change.

### What the user does, step by step

1. The maintainer writes `coherence.json` at the repository root. It names:
   - the jobs to watch, such as reaching the database;
   - each job's competing ways, and how to recognise them (an import, an annotation, a method call, a path);
   - how packages group into components and layers;
   - which mixes are intended, and optionally maxima and the score mode.
2. They run `java -jar coherence-cli-<version>-all.jar measure --repo . --profile coherence.json
   --out ../coherence-out`. It measures the committed HEAD, shows progress and a summary, and writes `report.json`
   and `index.html`, replacing those of the last run.
3. `index.html` shows, from top to bottom:
   - a header: repository, commit, profile, excluded paths, the count of unreadable files, the share of unresolved
     references, and the project score;
   - one row per component: types, lines, mixed jobs, worst normalized entropy, suppressions per 1000 lines, fan-out
     p90, reach p90 normalized, worst cross-family reach, score;
   - one section per measure, with a one-line definition and its reading direction ("higher means more mixed");
   - the places where competing ways mix, worst first.
4. They add the plugin's `report` goal to the root `pom.xml`. `mvn verify` writes the same report to
   `target/coherence/`; `mvn site` shows a "Coherence" page
   ([slice 3](measure-coherence/3-read-report-in-maven-build.md)).
5. They add the `check` goal after `report`, or run the `check` command. It fails when the project score is above
   1.00 and lists every component over a maximum, worst first. Each measure has a built-in maximum; the profile or
   the pom overrides it or sets it `off`. On day one about 10% of the components of the codebase the maxima came from
   are above them; the maintainer raises that maximum or marks the mix as intended.
6. The score ([slice 7](measure-coherence/7-see-one-project-score.md)) divides each measure by its maximum; a
   component scores its highest ratio. The project score is the worst component, or with `"score": "mean"` the
   line-weighted mean. Both are always shown.
7. They run `history --every 100`, from the jar or as `mvn coherence:history`: each measure and the score along the
   change history, switches still moving or stalled half-way, and whether changes spread wider
   ([slice 8](measure-coherence/8-see-stalled-switches.md), [slice 9](measure-coherence/9-see-changes-spread-wider.md)).
8. They run `validate`, from the jar or as `mvn coherence:validate`: which measures go with costly change here
   ([slice 10](measure-coherence/10-learn-which-measures-matter.md)).

Exit codes, the same for every command: 0 done, 1 internal error, 2 wrong usage, 3 repository or commit problem,
4 profile or input file problem, 5 an output file cannot be written, 6 the data is too poor to trust, 7 the check
failed, 130 interrupted.

Every error prints two lines, `cause:` and `next:`:

```text
cause: --out lies inside the measured repository
next: choose a directory outside it
```

A failed check prints the score, then one line per component over a maximum, worst first. The component name is
padded to the longest name plus two spaces, then `<measure> <value> > <maximum>`, two spaces, `(<where>)`:

```text
Coherence check failed: score 1.62 > 1.00 (worst; mean 0.71)
  orders   normalized entropy 0.81 > 0.50  (reaching the database, layer db)
  billing  suppressions per 1000 lines 7.50 > 5.00  (whole component)
```

What the user can reach that goes wrong:

| Situation | What happens |
|---|---|
| No `--profile`, or `--out` inside the repository | Exit 2, naming the option |
| Not a git repository, an unknown commit, no Java sources | Exit 3, naming it (or the roots searched) |
| A broken profile, or a job with no way to recognise it | Exit 4, naming the line, job or way at fault |
| Some files cannot be read | Listed; over 2% marked "not reliable"; `--strict` exits 6, writing nothing |
| Every `history` sample failed | Exit 6, nothing written |
| `validate` given another repository's or profile's history | Exit 4, nothing written |
| The `check` goal with no `report` before it | Fails: `cause: target/coherence/report.json not found` |
| Mean mode, mean within 1.00, a component over a maximum | Passes, with a warning |
| A shallow clone | `history` warns that it sees only some commits |
| A measure with no data (an empty component) | "n/a", never 0, and left out of rankings and the score |
| A measure with no maximum yet | Not checked or scored; the report says "no maximum" |

### What is different afterwards

- The maintainer sees where and how their code mixes competing ways, summed up in one project score.
- Their build, or a command-line check, stops a change that pushes the score over 1.00.
- They see stalled switches, wider-spreading changes, and which measures predict costly change, from jar or Maven.

### Out of scope

- Sources other than Java; Gradle; an IDE plugin; automatic fixes; uncommitted changes.
- Finding the same concept modelled twice (entity, transfer object, generated model). A candidate follow-up.
- More matcher kinds (return type, throws clause, supertype, referenced type). A candidate follow-up.
- Releasing to Maven Central, once the maintainer has verified the tool.
- Adopting the tool in a particular codebase; that profile and pom change live in that codebase's repository.

### Mock-up

```text
$ java -jar coherence-cli-0.1.0-all.jar measure --repo . --profile coherence.json --out ../coherence-out
[read]  4f2a9c1  0.4s
[parse] 1000 files  6.2s
[measure] 12 components  0.9s
wrote ../coherence-out/report.json
wrote ../coherence-out/index.html
12 components, 1000 files, 3 skipped (0.3%), reliable, score 1.62 (worst; mean 0.71)
```

```text
+--------------------------------------------------------------------------------------+
| Coherence  repo: shop-backend  commit 4f2a9c1  profile coherence.json                |
| excluded: **/generated/**, module api-client   skipped files: 3 (0.3%)               |
| unresolved references: 3.1%                                                          |
| Score 1.62 (worst: orders, normalized entropy)   mean 0.71                           |
| Component | Lines | Mixed | Worst mix         | Suppr | Fan-out | Reach | Cross | Score |
| orders    |  7.9k |     2 | 0.81 database, db |   4.0 |       7 |  0.64 |  0.25 |  1.62 |
| Where competing ways mix (worst first)                                               |
|  1. orders / db / reaching the database   jpa 80% jdbc 20%   0.81                    |
+--------------------------------------------------------------------------------------+
```

## 2. System architecture

### Flow

```mermaid
sequenceDiagram
  participant U as Maintainer
  participant C as coherence CLI
  participant G as git
  participant F as Output folder
  U->>C: measure (or check) --repo --profile --out
  C->>G: rev-parse --verify --end-of-options rev^{commit}
  C->>G: ls-tree -r -z sha / cat-file --batch
  G-->>C: file list and blobs (no checkout)
  C->>F: report.json, index.html (temp name, then rename)
  C-->>U: summary (stdout), progress (stderr); check: exit 7 when failed
```

The plugin flow is drawn in slice 3, the `history` flow in slice 8.

### Contracts

Command line (`coherence <command>`):

| Option | measure, check | history | validate | Default |
|---|---|---|---|---|
| `--repo`, `--profile`, `--out` | yes | yes | yes | `.`, required, required outside `--repo` |
| `--rev` | yes | yes | no | HEAD |
| `--strict` | yes | yes | no | off |
| `--every`, `--window` | no | yes | no | 100, 100 |
| `--history` | no | no | yes | `<out>/history.json` |

Fixed: the 2% limit of unreadable files; the migration band 10-90 exclusive, epsilon 5 points, window
k = 3, patience reported at 2, 3 and 5. Progress goes to stderr only on a terminal.

Plugin `tech.konnek.coherence:coherence-maven-plugin`; every goal runs once, at the reactor root:

- `report` (bound to `verify`) writes into `coherence.outputDirectory`; also a site report.
- `check` (bound to `verify`, after `report`) reads the `report.json` that `report` wrote.
- `history` and `validate` (no phase) work as the commands do.

| Parameter | Default |
|---|---|
| `coherence.profile` | `coherence.json` in the reactor root |
| `coherence.outputDirectory` | `target/coherence` of the root |
| `coherence.skip`, `coherence.strict` | false, false |
| `coherence.max<Measure>` | The profile's `maxima`, else the built-in maximum; a number or `off` |
| `coherence.score` | The profile's `score`, else `worst`; or `mean` |
| `coherence.every`, `coherence.window` | 100, 100 |

The profile and `report.json` are written out in slice 1, later fields in their slices; `history.json` in slices 8
and 9, `validation.json` in slice 10. JSON keys are snake_case; `report.json` has sorted
keys, numbers rounded HALF_EVEN to 4 decimals, and `null` for no data. Two runs on one commit and profile differ
only in `generated_at`.

Matcher kinds: `import_prefix` (dotted segments, the longest match wins), `annotation`, `method_call` (the receiver
as written, or its declared type) and `path_glob`.

### Data

No database. The tool reads the profile and git objects and writes only in `--out`, each
file to a temporary name, then renamed; other files stay.

### External systems

| System | Failure | What happens |
|---|---|---|
| git | Not on the PATH | Exit 3, `cause: git not found` |
| git | Fails, or odd output | Exit 3 or 1, with the git command and stderr |
| git | Shallow clone | Warning, and `shallow: true` |
| File system | Cannot write | Exit 5 |
| File system | Interrupted | Exit 130, and no file is left |
| Maven | Plugin in a project without git | The build fails with `cause: not a git repository` |

## 3. Program design

### Signatures

Base package `tech.konnek.coherence`. Each module publishes interfaces, records and a factory; everything else is in
its `internal` package. Signatures used by one slice only are in that slice.

```java
// modules.git
public interface GitRepository {
    Commit resolve(String rev);
    SourceTree sourceTree(Commit commit);
    List<ChangeUnit> changeUnits(Commit head);                      // slice 8
}
public interface SourceTree { Commit commit(); List<SourceFile> javaFiles(List<String> roots); }
public record SourceFile(String path, String blobSha, byte[] content) {}
public final class GitFactory { public static GitRepository open(Path repo) {...} }
// modules.profile
public record Profile(Scan scan, Components components, Roles roles, Families families,
                      List<Intentional> intentional) {}  // later: suppressions, maxima, hubs, score, outliers
public sealed interface Matcher permits ImportPrefix, AnnotationName, MethodCall, PathGlob {}
public final class ProfileFactory { public static Profile load(Path file) {...} }
// modules.snapshot
public interface Snapshots { Snapshot take(SourceTree tree, Profile profile); }
public record ParsedType(String name, boolean isInterface, int lines, List<String> imports, Set<String> annotations,
                         Set<String> calls, Set<String> referencedNames, Set<String> supertypes,
                         Set<String> memberTypes, Set<String> staticImportOwners, int warningsSuppressed,
                         List<String> comments) {}
public interface ComponentLocator { Location locate(String path); }
// modules.measure
public interface Coherence { Measurement measure(SourceTree tree, Profile profile); }
public record Measurement(Provenance provenance, List<ComponentMeasures> components, DataQuality quality) {}
// modules.check (slice 4; Score in slice 7)
public record Breach(String component, String measure, double value, double maximum, String where) {}
public final class Maxima { public static Maxima of(Profile p, Map<String, String> overrides) {...} }
public final class Breaches { public static List<Breach> of(Measurement m, Maxima x) {...} }
// modules.reports
public interface Reports {
    List<Path> write(Measurement m, Path out);
    Measurement readReport(Path file);                              // slice 4
}
```

### Call stack

```diff
+ CoherenceCommand.main(args)
+   CommandRun.run(args, out, err) -> exit code
+     MeasureCommand.run(MeasureOptions)            (CheckCommand: the same, then the check below)
+       GitFactory.open(repo).resolve(rev) -> Commit
+       ProfileFactory.load(profile) -> Profile
+       Coherence.measure(git.sourceTree(commit), profile) -> Measurement
+         Snapshots.take(tree, profile) -> Snapshot
+         ParadigmMix.of(snapshot, families, intentional)   (measure.internal, slice 1)
+         SuppressionDensity.of(snapshot, markers)          (slice 2)
+         DependencyGraph.of(snapshot, hubs)                (slice 5)
+         CrossFamilyReach.of(graph, mix)                   (slice 6)
+       strict and not reliable -> exit 6, nothing written
+       Reports.write(measurement, out) -> List<Path>
+ ReportMojo.execute()   (aggregator, verify)
+   PluginRun.measure(session, settings) -> Measurement; Reports.write(measurement, outputDirectory)
+ CheckMojo.execute()    (aggregator, verify, after report)
+   Reports.readReport(outputDirectory/report.json) -> Measurement
+   Score.of(measurement, maxima, mode); Breaches.of(measurement, maxima)
+   throw new MojoFailureException(CheckMessage.of(score, breaches)) when the score is above 1.00
```

### File tree

Each slice lists the files it adds or changes.

```diff
+ pom.xml                     (parent, modules coherence-cli and coherence-maven-plugin)
+ coherence-cli/src/main/java/tech/konnek/coherence/
+   utils/Stats.java          (slices 1, 5 and 10 add measures)
+   modules/git/  modules/profile/  modules/snapshot/  modules/measure/  modules/check/  modules/change/
+   modules/history/  modules/validation/  modules/reports/  modules/cli/   (each: public files + internal/)
+ coherence-cli/src/test/java/tech/konnek/coherence/ModuleRulesTest.java, FixtureRepo.java, GoldenFile.java
+ coherence-maven-plugin/src/main/java/tech/konnek/coherence/modules/maven/internal/   (slices 3, 4 and 11)
+ coherence-maven-plugin/src/it/<case>/pom.xml, verify.groovy, invoker.properties
+ CLAUDE.md  agents/*.md  checkstyle.xml  pmd-ruleset.xml  pmd-ruleset-tests.xml  spotbugs-exclude.xml
+ scripts/check-wiki-docs.py  .githooks/pre-commit  .githooks/commit-msg  .github/workflows/ci.yml
```

### Seams

- **One-way dependencies:** `git`, `profile` -> `snapshot` -> `measure` -> `check`; `git`, `snapshot` -> `change`;
  `check`, `change` -> `history` -> `validation`. `reports` depends on `measure`, `check`, `history` and
  `validation`, and none of them names `reports`. `cli` and `maven` compose modules through their factories only.
- **`SourceTree`** has one adapter, the git object store. It is a public interface because `measure` and `history`
  take it from `git`; tests pass an `InMemorySourceTree`.
- **Measures are plain classes** in `measure.internal`. `Maxima`, `Breaches` and `Score` are public in
  `modules.check`, because the CLI and the plugin both use them. No interface stands in front of one implementation.
- **Where checks happen:** input shape in the CLI and the mojos, profile validity in `ProfileFactory.load`,
  invariants in records (shares sum to 1).
- **Mojos live in `maven.internal`:** a public package carries no framework annotation.
- **The plugin jar** names only the CLI jar's public packages; the CLI also ships an `-all` jar.

### Alternatives considered

| Alternative | Why not (decided 2026-12-17) |
|---|---|
| Bytecode analysis, as fast-crap does | It needs a build per past commit. |
| A baseline ratchet for `check` | Fixed maxima won. |
| A weighted score | Ratios to the maxima need no weights. |
| Refusing to replace output | Every run replaces its files. |
| Reading the working tree | A report names one commit. |
| The `check` goal measuring again | One build measures once. |
| Markdown output | HTML won. |
| jdeps, code-maat or ArchUnit | None knows competing ways of a job. |

## 4. Vertical slices

These decisions were made on 2026-12-17:

- **Usefulness gate after slice 1.** The maintainer runs slice 1 on a codebase of their own and classifies the top
  10 ranked places as *real*, *intended* or *noise*. Three random component rows are mixed in, unlabelled, as a
  control.
  - Pass: at least 50% of the ranked places are real (5 of 10), and the controls have a lower real share.
  - Fewer than 6 ranked places: insufficient, so the gate fails.
  - Fail: stop. The maintainer may revise the profile and re-run slice 1's measure once.
  - The result is recorded here, under "Decided during slice 1", with its date.
- **Built-in maxima.** Each is the 90th percentile of that measure across the components of the gated codebase,
  rounded to 2 decimals, taken when the measure's slice ships and recorded here with its date. Until then the measure
  is not checked. A maximum set to `off` is switched off.
- **Score.** The worst component is the default, so the worst offender fails the build.
- **Numbers.** The floor, band, epsilon, window, patience, outlier limit, the 2% limit and the validation rule are
  confirmed as written in the slices. JaCoCo LINE 0.90 and BRANCH 0.85, and the exit codes, follow fast-crap.

Open question: the artifact name at public release (Oracle Coherence clash). Options: keep / rename. Decided by: maintainer.

1. [See where my code does one job in competing ways](measure-coherence/1-see-competing-ways.md)
2. [See where rule suppressions pile up](measure-coherence/2-see-suppressions-pile-up.md)
3. [Read the coherence report on every Maven build and in the site](measure-coherence/3-read-report-in-maven-build.md)
4. [Stop a build that pushes a component over a maximum](measure-coherence/4-stop-build-over-maximum.md)
5. [See how far a change in a component has to read](measure-coherence/5-see-how-far-a-change-reads.md)
6. [See where code reaches across competing ways](measure-coherence/6-see-code-reaching-across-ways.md)
7. [See one coherence score for the whole project](measure-coherence/7-see-one-project-score.md)
8. [See which switches between ways stalled half-way](measure-coherence/8-see-stalled-switches.md)
9. [See whether changes touch more of the codebase over time](measure-coherence/9-see-changes-spread-wider.md)
10. [Learn which measures go with costly change in my codebase](measure-coherence/10-learn-which-measures-matter.md)
11. [Run history and validation from Maven](measure-coherence/11-run-history-in-maven.md)
12. [Class map](measure-coherence/12-see-the-class-map.md)
13. [Least coherent classes](measure-coherence/13-see-the-least-coherent-classes.md)
14. [Dependency magnets](measure-coherence/14-see-dependency-magnets.md)
