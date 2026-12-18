# Slice 1 -- See where my code does one job in competing ways

Part of [Measure the coherence of a Java codebase](../measure-coherence.md).

The maintainer writes a profile, runs the `measure` command on their repository, and opens a report that ranks the
places where one job is done in competing ways. This is the smallest whole feature: one command, the paradigm mix
and component size, JSON and HTML output. The usefulness gate in the main plan runs on this slice's report.

## The change

Project setup:

- **Build.** The parent `pom.xml` (`tech.konnek.coherence:coherence-parent`, Java 21) has one module,
  `coherence-cli`. Slice 3 adds `coherence-maven-plugin`.
- **Versions.** Every plugin and dependency is pinned to one exact version, as in fast-crap's root pom:
  - JavaParser, at language level JAVA_21;
  - Jackson, picocli, JUnit 5, ArchUnit 1.4.1;
  - the enforcer with `banDynamicVersions`.
- **Gates in `mvn verify`:**
  - Checkstyle, PMD (main and tests rulesets), SpotBugs and CPD on tests, with configs copied from fast-crap.
  - JaCoCo `check`: LINE >= 0.90 and BRANCH >= 0.85.
  - A `pitest` profile with no threshold.
- **Shaded jar.** `coherence-cli` builds a shaded `-all` jar whose main class is
  `tech.konnek.coherence.modules.cli.CoherenceCommand`.
- **Instruction files** are taken from fast-crap's set and adapted, with detector ids prefixed `COH-`:
  `CLAUDE.md`, `agents/PLANNING_RULES.md`, `WORKFLOW.md`, `CODE_STYLE.md`, `STYLE_GUIDELINES.md`, `SOLID.md`,
  `MODULES.md`, `UNIT_TEST.md`, `TEST_CONDENSING.md`, `MUTATION.md`, `PROCESS.md`, `RELEASE.md`.
- **Scripts and hooks.**
  - `scripts/check-wiki-docs.py` comes with its tests.
  - `.githooks/pre-commit` (wiki check, pom validate) and `.githooks/commit-msg` (strips Claude attribution).
  - `.github/workflows/ci.yml` runs `mvn -B -ntp verify`, the wiki check and `java -jar ...-all.jar --help`.
  - `.gitignore` covers `target/`, `.local/` and `wiki/open-topics/`.
- **`ModuleRulesTest`** checks the layout from the first commit.

Behaviour, by module:

- `modules.git`:
  - `GitRepository.resolve` runs `git rev-parse --verify --end-of-options <rev>^{commit}`. Only the resolved sha
    reaches later git calls.
  - `GitRepository.sourceTree` gives the one `SourceTree` adapter, `internal.objectstore`. `javaFiles` reads the
    whole list with `ls-tree -r -z` and `cat-file --batch` before it returns. No checkout, no temporary files.
  - One process runner serves every git call. A git failure throws a `GitException`, mapped to exit 3; output it
    cannot read throws `IllegalStateException`, mapped to exit 1.
- `modules.profile`:
  - `ProfileFactory.load` reads the JSON with internal DTOs and rejects unknown fields.
  - `Matcher` is a sealed record hierarchy with four kinds: `import_prefix`, `annotation`, `method_call`,
    `path_glob`.
  - The load rejects: malformed JSON (naming line and column); an unknown section; an empty `import_prefix`; one
    `import_prefix` in two ways of one job; a job whose ways have no matcher; a way without a `rationale`.
  - The same prefix in two different jobs is allowed.
- `modules.snapshot`:
  - `Snapshots.take` builds a `Snapshot` of parsed `files`, `skipped` files and `excluded` types. A `ParsedType` holds
    imports, static imports, annotations and calls; later slices add fields.
  - **Module:** the nearest `pom.xml` above a source root at that commit.
  - **Component:** the profile's prefix rule, with `fold` segments such as `internal` folded in.
  - **Layer (role):** the last segment after the fold segments, mapped through `roles`; any other gives `unmapped`.
  - Exclusions come from `scan`. An excluded file is known, not measured: `Snapshot.excluded` holds its parsed types
    so that slice 5 can read their names, and nothing else counts them. An unreadable excluded file is never
    skipped. Unreadable files that are not excluded are listed in `skipped` with a reason.
  - Parse results are cached by blob sha. **Lines** are physical lines; **types** are top-level declarations.
- `modules.measure`, `Coherence.measure`, with the plain class `internal.ParadigmMix`:
  - **Matching.** Each matcher kind is evaluated against `ParsedType`; the longest prefix wins.
  - **Mix,** within one layer of one component:
    - a way is present when at least `max(2 types, 5% of the layer's classified types)` use it; otherwise it goes in
      `below_floor`;
    - a type using two ways is a mixing point and counts toward both;
    - a way outside its `allowed_roles` goes to `out_of_role_usage`;
    - `coverage` is the classified share.
  - **Intended mixes** are reported but not ranked.
  - **Figures:** `entropy_bits`, `effective_families` (2^H) and `normalized_entropy` (H/log2 k for k >= 2), with
    `null` when there is no data.
- `utils.Stats`: entropy in bits.
- `modules.reports`, `Reports.write`:
  - **Files.** `report.json` follows the Phase 2 shape, with `size` and `paradigm_mix`. `index.html` has the header,
    the component table, one section per measure, and the ranking.
  - **Ranking.** It ranks (component, layer, job) rows with at least 2 present ways and at least 5 types, by
    `normalized_entropy` descending; ties go by name.
  - **Writing.** Each file goes to a temporary name in the output folder and is then renamed. An existing file of
    the same name is replaced; other files in the folder stay, and a stale temporary file is removed.
- `modules.cli`:
  - `measure` with `--repo`, `--profile`, `--out`, `--rev`, `--strict`. Options are checked before
    any slow work.
  - Progress (phase and elapsed time) goes to stderr when it is a terminal; the summary goes to stdout.
  - It maps the exit codes and prints `cause:` and `next:` lines. SIGINT removes temporary files and exits 130.
- `examples/sample.coherence.json` uses invented names (`com.acme.shop`). The README gets a section per measure,
  covering the options, the exit codes and the profile format.

The profile file, as of this slice (slices 2, 4, 5, 7 and 9 add `suppressions`, `maxima`, `hubs`, `score` and
`outlier_components`):

```json
{"schema_version": 1,
 "scan": {"source_roots": ["src/main/java"], "exclude": ["**/generated/**"], "exclude_modules": ["api-client"]},
 "components": {"rules": [{"prefix": "com.acme.shop.modules", "depth": 1}], "fold": ["internal"],
                "groups": {"com.acme.shop.legacy": "LEGACY"}},
 "roles": {"db": ["db", "persistence"], "http": ["http", "web"]},
 "families": {"database": {"jpa": {"matchers": [{"import_prefix": "jakarta.persistence"}],
                                   "allowed_roles": ["db"], "rationale": "our standard"}}},
 "intentional": [{"component": "com.acme.shop.modules.reports", "concern": "database", "families": ["jpa", "jdbc"]}]}
```

`report.json`, as of this slice (slices 2, 5, 6 and 7 add `suppressions`, `degree`, `reach`, `unresolved_references`,
`data_quality`, `cross_family_reach` and `score`):

```json
{"schema_version": 1, "tool_version": "0.1.0", "generated_at": "...", "repository": "shop-backend",
 "commit": "4f2a9c1...", "profile_hash": "sha256:...", "skipped": [{"path": "...", "reason": "..."}],
 "skipped_ratio": 0.0032, "reliable": true,
 "components": [{"name": "com.acme.shop.modules.orders", "group": null,
   "size": {"lines": 7900, "types": 64},
   "paradigm_mix": [{"role": "db", "concern": "database", "shares": {"jdbc": 0.2, "jpa": 0.8},
     "entropy_bits": 0.7219, "effective_families": 1.6494, "normalized_entropy": 0.7219,
     "coverage": 0.25, "below_floor": [], "mixing_points": [], "out_of_role_usage": [], "intentional": false}]}]}
```

Signatures this slice adds, besides those in the main plan:

```java
// modules.measure
public record ComponentMeasures(String name, String group, Size size, List<MixRow> paradigmMix) {}
public record MixRow(String role, String concern, Map<String, Double> shares, Double entropyBits,
                     Double effectiveFamilies, Double normalizedEntropy, double coverage, List<String> belowFloor,
                     List<String> mixingPoints, List<String> outOfRoleUsage, boolean intentional) {}
public final class MeasureFactory { public static Coherence coherence() {...} }
// measure.internal
final class ParadigmMix { static List<MixRow> of(Snapshot s, Families f, List<Intentional> intended) {...} }
// modules.reports
public final class ReportsFactory { public static Reports reports() {...} }
// cli.internal
final class CommandRun { static int run(String[] args, PrintStream out, PrintStream err) {...} }
record MeasureOptions(Path repo, Path profile, Path out, String rev, boolean strict) {}
```

The call stack is the `CoherenceCommand.main` part of the main plan, without slices 2, 5 and 6.

Files:

```diff
+ pom.xml  coherence-cli/pom.xml  examples/sample.coherence.json  README.md
+ coherence-cli/src/main/java/tech/konnek/coherence/
+   utils/Stats.java
+   modules/git/{GitRepository,SourceTree,SourceFile,Commit,GitFactory,GitException}.java
+   modules/git/internal/{ProcessRunner,CliGitRepository}.java  modules/git/internal/objectstore/ObjectStoreTree.java
+   modules/profile/{Profile,Matcher,ProfileFactory,...}.java  modules/profile/internal/{ProfileDto,ProfileRules}.java
+   modules/snapshot/{Snapshots,Snapshot,ParsedType,Location,ComponentLocator,...}.java
+   modules/snapshot/internal/{JavaParserSnapshots,PathComponentLocator,ParseCache}.java
+   modules/measure/{Coherence,Measurement,ComponentMeasures,MixRow,MeasureFactory}.java
+   modules/measure/internal/{DefaultCoherence,ParadigmMix,MatcherEvaluation}.java
+   modules/reports/{Reports,ReportsFactory}.java
+   modules/reports/internal/{JsonReport,HtmlReport,AtomicWriter}.java
+   modules/cli/CoherenceCommand.java  modules/cli/internal/{CommandRun,MeasureOptions,ExitCode,Progress}.java
+ coherence-cli/src/test/java/tech/konnek/coherence/{ModuleRulesTest,FixtureRepo,GoldenFile}.java
+ coherence-cli/src/test/java/tech/konnek/coherence/modules/**/<Name>Test.java  (one per test list below)
+ coherence-cli/src/test/resources/golden/report.json, index.html
```

## The tests that prove it

- **`ModuleRulesTest`:** the layout rules from `agents/MODULES.md`. A probe class breaking `internal` access fails
  it.
- **`GitRepositoryTest`**, on `FixtureRepo` (temp repo, pinned dates and identity, hooks off, no gpgsign):
  - HEAD with 3 types, plus an uncommitted extra type, an untracked type and an ignored folder, reads 3 types.
    `git status --porcelain --ignored` and HEAD are unchanged, and no temporary directory exists.
  - An export-ignored file is still read.
  - These revision forms resolve: `HEAD~1`, a tag, a short sha.
  - These revision forms are refused: `does-not-exist`, `--output=<tmp>/x` (the file is not created) and
    `HEAD^{tree}`.
  - A git process exiting non-zero throws `GitException` with the command and stderr.
- **`SnapshotsTest`:**
  - Size: 2 top-level types (one with a nested class) in files of 25 and 15 lines give types 2 and lines 40.
  - A record, a sealed interface, a pattern switch and a text block all parse.
  - A syntax error and a 0-byte file are both skipped with a reason.
  - The nearest pom wins. A file with no pom above it is skipped with "no module".
  - Package `c` in modules m1 and m2 gives two rows.
  - Exclusion globs and excluded modules leave out exactly the named files; their types are in `excluded`, and an
    excluded file that does not parse is not in `skipped`.
  - The parse model lists imports, static imports, annotations and calls.
  - Location: `.../orders/db/internal/Repo.java` gives component orders and layer db; `.../orders/web/Ctl.java`
    gives layer unmapped.
- **`ProfileFactoryTest`:** one row per rejection listed above, plus the allowed same-prefix case.
- **`ParadigmMixTest`:**
  - 8 types using jpa and 2 using jdbc give shares 0.8 and 0.2, `entropy_bits` 0.7219, `effective_families` 1.6494
    and `normalized_entropy` 0.7219 (+/- 0.0005).
  - Mixing point: 7 jpa, 2 jdbc and 1 using both give counts 8 and 3, shares 8/11 and 3/11.
  - Floor rows:

    | jpa | jdbc | jdbc is | normalized entropy |
    |---|---|---|---|
    | 40 | 1 | below floor | null |
    | 18 | 2 | present | 0.4690 |
    | 39 | 2 | below floor | null |
    | 38 | 2 | present | 0.2864 |

  - Out-of-layer use is reported and not mixed.
  - No classified type gives 0 ways and `entropy_bits` null.
  - 5 of 20 types classified gives coverage 0.25.
  - Matcher rows:
    - an import prefix and its dotted-segment miss (`jakarta.persistenceX`);
    - a wildcard import `jakarta.persistence.*`;
    - an annotation, a path glob;
    - a method call as written (`Thread.ofVirtual`) and through its declared receiver type;
    - the longest prefix winning across ways;
    - the unmapped layer.
  - An intended mix is reported but not ranked.
  - Adding a second way raises entropy.
- **`StatsTest`:** entropy of [0.8, 0.2] is 0.7219 bits; of [1.0] is 0; of [0.5, 0.5] is 1.
- **`ReportsTest`:**
  - The expected `report.json` and `index.html` are checked against files.
  - Two runs are byte-identical apart from `generated_at`.
  - Ranking: b (5 types, 0.8), a (6, 0.8), c (5, 0.4) and d (4, 0.9) rank as a, b, c, and d is left out.
  - A second run replaces `report.json` and `index.html` and leaves an unrelated file in the folder alone.
  - A failure after the first file leaves no file and no temporary file.
  - A stale temporary file is removed.
- **`CommandRunTest`:**
  - One error row per case, each asserting the exit code, the `cause:` and `next:` lines, and that no file is left:
    - missing `--profile` (2), and `--out` inside the repo (2);
    - a missing repo (3) and a plain folder (3);
    - an unknown revision (3) and an empty repository (3);
    - a missing profile (4) and a broken profile (4);
    - no Java sources (3), with the roots listed.
  - Skipped files: 2 of 100 is reliable; 3 of 100 is not reliable; 3 of 100 with `--strict` exits 6 and writes
    nothing.
  - An injected failure exits 1. With stderr not a terminal, no progress line is written.
  - The repository is unchanged after a run.
  - The README examples run.
- **CI:** `java -jar coherence-cli/target/coherence-cli-*-all.jar --help` exits 0.

## How a human sees it working

1. In a Java repository of their own, the maintainer writes `coherence.json` with two ways for one job. For example:
   - jpa, matched by `import_prefix` `jakarta.persistence`;
   - jdbc, matched by `import_prefix` `java.sql`.
2. They run:

   ```text
   java -jar coherence-cli/target/coherence-cli-0.1.0-SNAPSHOT-all.jar measure --repo ~/src/shop \
     --profile ~/src/shop/coherence.json --out /tmp/shop-coherence
   ```

3. The terminal ends with `12 components, 1000 files, 3 skipped (0.3%), reliable`.
4. They open `/tmp/shop-coherence/index.html`. The "Where competing ways mix" list names the component and layer
   where jpa and jdbc sit side by side, with their shares (the mock-up is in the main plan). Now they know where the
   mix is, without reading file by file.

## Depends on

Nothing. This is the first slice.
