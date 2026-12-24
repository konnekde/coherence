# Coherence

Coherence reads the committed code of a Java repository and shows where it does one job in competing ways: some
types talk to the database through JPA, others through plain JDBC, and nobody decided which one wins. It does not
check your code against a rule. It counts how the ways you name in a profile are spread, and shows the spread.

The idea is [Decoherence](https://maevyn.codes/decoherence): code piles up models that are each fine alone but do not
fit together, and the pile grows with change, not with time. The essay gives no formula, so Coherence reports each
measure on its own and sums them up in one score against maxima you choose. The full plan is in
[`wiki/plans/measure-coherence.md`](wiki/plans/measure-coherence.md).

## What it looks like

Coherence measuring itself with the [`coherence.json`](coherence.json) in this repository. The maxima are set low on
purpose, so the report shows values near their maximum in yellow and over it in red.

![The top of index.html: the header, the project score and the classes that use the most classes](docs/images/report.png)

The class map (`graph.svg`): yellow boxes are packages, green circles classes, blue circles interfaces, and lines show
which class uses which. In `index.html` it zooms and pans.

![The class map of Coherence](docs/images/class-map.svg)

## Build and install

You need JDK 21, Maven and `git` on the `PATH`.

```sh
mvn -B -ntp install
java -jar coherence-cli/target/coherence-cli-0.1.0-SNAPSHOT-all.jar --help
```

`install` runs the whole `mvn verify` gate (tests, style and bug checks, coverage, the plugin's integration tests and
a secret scan with `gitleaks` 8.30.1, which must be on the `PATH`; add `-Dgitleaks.skip=true` to skip the scan). It
also puts `tech.konnek.coherence:coherence-maven-plugin` in your local Maven repository. Nothing is released to Maven
Central yet.

## Command line

The examples write `coherence` for the `-all.jar` above. They run against a repository whose Java sources sit in
`src/main/java`, with a profile `coherence.json` (see [The profile](#the-profile)). Every command takes `--help`.

| Command | What it does |
|---|---|
| `measure` | Measures one commit and writes the report. |
| `check` | Measures like `measure`, then exits 7 when the project score is above 1.00. |
| `history` | Measures every N-th change of the main line, or the last change of every day, week or month, and shows how the mix moved. |
| `validate` | Reads a `history` result and shows which measures go with costly change in this repository. |

All commands read git objects, so uncommitted, untracked and ignored files never count and the repository is left as
it was.

| Option | Commands | Meaning |
|---|---|---|
| `--repo <folder>` | all | The git repository. Default: the current folder. |
| `--profile <file>` | all | The profile, `coherence.json`. Required. |
| `--out <folder>` | all | Where the files go. Required; it must lie outside the repository. |
| `--rev <revision>` | `measure`, `check`, `history` | A branch, tag or commit. Default: `HEAD`. |
| `--strict` | `measure`, `check`, `history` | Exit 6 and write nothing when more than 2% of the files cannot be read (`history`: when any sample is not reliable). |
| `--every <n>` | `history` | Measure every n-th change. Default: 100. |
| `--window <n>` | `history` | The number of changes in one window of the change spread. Default: 100. |
| `--period <day\|week\|month>` | `history` | Measure the last change of every day, week or month (UTC) instead of every n-th change. Cannot be combined with `--every` or `--window`. |
| `--history <file>` | `validate` | The `history.json` to read. Default: the one in the `--out` folder. |

### measure

`measure` reads the committed `HEAD` (or the revision you name) and writes `report.json`, `index.html`, `graph.svg`
and `coherence.css` to the folder you name. It prints one `wrote <file>` line per file and ends with a line such as
`2 components, 100 files, 2 skipped (2.0%), reliable, score 1.62 (worst; mean 0.71)`. The score reads `n/a` when no
maximum is set. The examples below use the sample profile in `examples/`; the last three are refused: no `--profile`
(exit 2), a profile that does not exist (exit 4), and an `--out` folder inside the repository (exit 2).

```sh
coherence measure --repo . --profile examples/sample.coherence.json --out ../coherence-report   # exit 0
coherence measure --repo . --profile examples/sample.coherence.json --out ../coherence-report --rev HEAD~1   # exit 0
coherence measure --repo . --out ../coherence-report   # exit 2
coherence measure --repo . --profile examples/missing.json --out ../coherence-report   # exit 4
coherence measure --repo . --profile examples/sample.coherence.json --out ./coherence-report   # exit 2
```

### check

`check` does what `measure` does, then prints the check result and exits 7 when the project score is above 1.00. See
[Check and the score](#check-and-the-score). It takes the maxima and the score mode from the profile only. The sample profile sets no maximum, so it passes.

```sh
coherence check --repo . --profile examples/sample.coherence.json --out ../coherence-report   # exit 0
```

### history

`history` measures the main line (first parent) at every n-th change and at `HEAD`. It writes `history.json`,
`history.html` and `coherence.css`: each measure and the score along the history, switches from one way to another
that are still moving or stalled half-way, and whether changes touch more components over time. It ends with a line
such as `40 samples (39 ok, 1 empty), 3 stalled, 2 open`. A shallow clone gives a warning: the history sees only the
changes it has. `--every` must be a whole number of at least 1, so the second example is refused (exit 2).
`--period day`, `week` or `month` measures the last change of every UTC day, week (ISO, labelled `2026-W10`) or month
instead, and the change spread then has one row per period. A period is not combined with `--every` or `--window`,
so the fourth example is refused (exit 2), as is a value other than `day`, `week` or `month`.

```sh
coherence history --repo . --profile examples/sample.coherence.json --out ../coherence-history --every 100   # exit 0
coherence history --repo . --profile examples/sample.coherence.json --out ../coherence-history --every 0   # exit 2
coherence history --repo . --profile examples/sample.coherence.json --out ../coherence-history --period week   # exit 0
coherence history --repo . --profile examples/sample.coherence.json --out ../coherence-history --period week --every 100   # exit 2
```

### validate

`validate` reads `history.json` from the `--out` folder (or `--history`) and asks, per measure, whether components that
score worse also change at a higher cost here. It writes `validation.json`, `validation.html` and `coherence.css`. The
result is exploratory: it tells you which measures are worth a maximum, and the decision stays with you. It refuses
(exit 4, nothing written) a history that is missing, damaged, or made from another repository or profile, so run
`history` again after you change the profile. The example reads the history the `history` example wrote.

```sh
coherence validate --repo . --profile examples/sample.coherence.json --out ../coherence-history   # exit 0
```

### Exit codes

| Code | Meaning |
|---|---|
| 0 | Done. For `check` this includes a score of at most 1.00 and a profile with no maximum. |
| 1 | An unexpected failure, or a git that prints something the tool cannot read. |
| 2 | The command line is wrong: a missing option, an unknown command or option, `--out` inside the repository, an `--every` or `--window` that is not a whole number of at least 1, a `--period` that is not `day`, `week` or `month`, a `--period` together with `--every` or `--window`. |
| 3 | The repository cannot be measured: missing folder, no git repository, no commit, revision that is no commit, damaged repository, git not found, no Java sources. |
| 4 | The profile is missing or wrong. For `validate` also a history file that is missing, damaged, or from another repository or profile. |
| 5 | The output folder cannot be written. |
| 6 | `--strict` is set and too many files cannot be read, or every sample of a `history` failed. |
| 7 | `check` only: the project score is above 1.00. |
| 130 | The run was interrupted. |

Every failure prints two lines on stderr, `cause:` and `next:`.

## Maven plugin

The plugin is `tech.konnek.coherence:coherence-maven-plugin`. Every goal runs once, at the root of the build, and
measures the committed `HEAD` of the git repository that holds the root `pom.xml`.

| Goal | Default phase | What it does |
|---|---|---|
| `report` | `verify` | Measures and writes `report.json`, `index.html`, `graph.svg` and `coherence.css` to the output folder. Also a "Coherence" page for `mvn site` when the plugin is listed under `<reporting>`. |
| `check` | `verify` | Reads the `report.json` that `report` wrote and fails the build when the project score is above 1.00. List it after `report`; without a report it fails with `cause: target/coherence/report.json not found`. |
| `history` | none | Like the `history` command. Run it by name. |
| `validate` | none | Like the `validate` command. Run it after `history`. |

| Property | Default | Goals | Meaning |
|---|---|---|---|
| `coherence.profile` | `coherence.json` in the root | all | The profile. |
| `coherence.outputDirectory` | `target/coherence` of the root | all | Where the files go. |
| `coherence.skip` | `false` | `report`, `check` | Do nothing. |
| `coherence.strict` | `false` | `report`, `history` | Fail when too many files cannot be read. |
| `coherence.score` | the profile's, else `worst` | `report`, `check` | `worst` or `mean`. |
| `coherence.maxNormalizedEntropy` | the profile's | `report`, `check` | A number above 0, or `off`. |
| `coherence.maxSuppressionsPerKloc` | the profile's | `report`, `check` | The same. |
| `coherence.maxFanOutP90` | the profile's | `report`, `check` | The same. |
| `coherence.maxFanInP90` | the profile's | `report`, `check` | The same. |
| `coherence.maxReachP90Normalized` | the profile's | `report`, `check` | The same. |
| `coherence.maxCrossFamilyReach` | the profile's | `report`, `check` | The same. |
| `coherence.every` | `100` | `history` | Measure every n-th change. |
| `coherence.window` | `100` | `history` | Changes in one window of the change spread. |
| `coherence.period` | none | `history` | `day`, `week` or `month`: measure the last change of each. Not with `coherence.every` or `coherence.window`. |
| `coherence.historyFile` | `history.json` in the output folder | `validate` | The history to read. |

A maximum set by a property beats the profile's. A failed `check` ends the build with the message shown in
[Check and the score](#check-and-the-score).

### Opt in with a Maven profile

This `pom.xml` fragment runs Coherence only when you ask for it with `mvn verify -Pcoherence`. It needs a
`coherence.json` next to the root `pom.xml`.

```xml
<profiles>
  <profile>
    <id>coherence</id>
    <build>
      <plugins>
        <plugin>
          <groupId>tech.konnek.coherence</groupId>
          <artifactId>coherence-maven-plugin</artifactId>
          <version>0.1.0-SNAPSHOT</version>
          <executions>
            <execution>
              <id>report</id>
              <goals><goal>report</goal></goals>
            </execution>
            <execution>
              <id>check</id>
              <goals><goal>check</goal></goals>
            </execution>
          </executions>
        </plugin>
      </plugins>
    </build>
  </profile>
</profiles>
```

Move the `<plugin>` out of the profile to run it on every build. With the plugin in the `pom.xml`, `history` and
`validate` run by name:

```sh
mvn verify -Pcoherence                                  # report, then check
mvn verify -Pcoherence -Dcoherence.maxFanInP90=off      # switch one maximum off for this run
mvn verify -Pcoherence -Dcoherence.skip=true            # skip both goals
mvn coherence:history coherence:validate -Dcoherence.every=50
```

## The profile

`coherence.json` tells Coherence where your code is, how packages group into components and layers, and which ways
of doing one job compete. Any section or field that is not listed here is refused with exit 4.

| Section | Required | Holds |
|---|---|---|
| `schema_version` | no | Write `1`. |
| `scan` | yes | `source_roots`: folder names that hold the code, below the repository root or any module (`src/main/java`). `exclude`: path globs of files to leave out. `exclude_modules`: module folders to leave out. A module is the folder of the nearest `pom.xml`; a `.java` file with no `pom.xml` above it is skipped. |
| `components` | yes | `rules`: a package `prefix` and the `depth` of package segments after it that name a component. `fold`: segment names to ignore when looking for the layer. `groups`: package prefix to group name. |
| `roles` | yes | A layer (role) name and the segment names that put a type in it. The layer of a type is the role of the last package segment below its component that is not folded. |
| `families` | yes | Per job, the ways it can be done. A way has `matchers`, a `rationale` (both required) and `allowed_roles` (the layers it may be used in; leave it out for any). |
| `intentional` | no | Mixes you chose on purpose: a `component` (full name), a `concern` (the job) and the `families` (ways) that mix. Reported, not ranked, not checked. |
| `suppressions` | no | What counts as a suppressed rule. Default: `["SuppressWarnings"]`, each value in the annotation counts once. Any other entry is text: each comment that holds it counts once. |
| `hubs` | no | Full names of types that many classes use on purpose. A hub is reached, but the reach measure does not walk on through it. |
| `maxima` | no | A maximum per measure: a number above 0, or `"off"`. Keys: see [Measures](#measures). |
| `score` | no | `worst` (default) or `mean`. |
| `outlier_components` | no | How many components one change may touch before `history` flags it as an outlier. Default: 20. |

A matcher has exactly one of these fields:

| Matcher | Matches a type when |
|---|---|
| `import_prefix` | It has an import that starts with the prefix and a dot (`java.sql` matches `java.sql.Connection`). Where prefixes of one job overlap, the longest wins; one prefix cannot sit in two ways of a job. |
| `annotation` | It or one of its members carries the annotation, by simple name (`Entity`) or as written with its package. |
| `method_call` | It calls `Receiver.method`, with the receiver as written or as the type it was declared with (`ObjectMapper.readValue`). |
| `path_glob` | The path of its file matches the glob. See [Leaving files out](#leaving-files-out). |

A way without a `rationale`, an empty `import_prefix`, one prefix in two ways of a job, a job whose ways have no
matcher, an unknown measure under `maxima` and a maximum that is not above 0 or `off` are refused with exit 4.

### A minimal profile

```json
{
  "schema_version": 1,
  "scan": {"source_roots": ["src/main/java"]},
  "components": {"rules": [{"prefix": "com.example.shop", "depth": 1}]},
  "roles": {},
  "families": {
    "database": {
      "jpa":  {"matchers": [{"import_prefix": "jakarta.persistence"}], "rationale": "our standard"},
      "jdbc": {"matchers": [{"import_prefix": "java.sql"}], "rationale": "the old way"}
    }
  }
}
```

With the rule above, the package `com.example.shop.orders.db` belongs to the component `com.example.shop.orders`.
With no `roles`, every type of a component sits in one layer, `unmapped`.

### A full profile

```json
{
  "schema_version": 1,
  "scan": {
    "source_roots": ["src/main/java"],
    "exclude": ["**/generated/**", "**/com/example/core/Result.java"],
    "exclude_modules": ["api-client"]
  },
  "components": {
    "rules": [{"prefix": "com.example.shop.modules", "depth": 1}],
    "fold": ["internal"],
    "groups": {"com.example.shop.legacy": "LEGACY"}
  },
  "roles": {
    "db": ["db", "persistence"],
    "http": ["http", "rest"]
  },
  "families": {
    "database": {
      "jpa": {
        "matchers": [{"import_prefix": "jakarta.persistence"}, {"annotation": "Entity"}],
        "allowed_roles": ["db"],
        "rationale": "our standard for tables we own"
      },
      "jdbc": {
        "matchers": [{"import_prefix": "java.sql"}],
        "rationale": "the old way, kept where a query is too hard for JPA"
      }
    },
    "json": {
      "jackson": {
        "matchers": [{"import_prefix": "com.fasterxml.jackson"}],
        "rationale": "our standard"
      },
      "gson": {
        "matchers": [{"import_prefix": "com.google.gson"}],
        "rationale": "the billing client needs it"
      }
    }
  },
  "intentional": [
    {"component": "com.example.shop.modules.billing", "concern": "json", "families": ["jackson", "gson"]}
  ],
  "suppressions": ["SuppressWarnings", "NOSONAR"],
  "hubs": ["com.example.core.Json"],
  "maxima": {
    "normalized_entropy": 0.5,
    "suppressions_per_kloc": 5,
    "fan_out_p90": 12,
    "fan_in_p90": 40,
    "reach_p90_normalized": 0.6,
    "cross_family_reach": "off"
  },
  "score": "worst",
  "outlier_components": 20
}
```

A smaller version is in `examples/sample.coherence.json`.

### Leaving files out

`exclude` holds Java globs (the ones of `java.nio.file.FileSystem.getPathMatcher("glob:...")`). Each glob is matched
against the path of the file **relative to the repository root**, written with `/`, for example
`core/src/main/java/com/example/Result.java`. `*` stays inside one folder; `**` crosses folders.

**A leading `**/` needs at least one folder before the rest.** The `/` after `**` is part of the pattern, so
`**/core/**` does not match a path that starts with `core/`. Write that glob without the `**/`. The same holds for
`path_glob` matchers. Against the path `core/src/main/java/com/example/Result.java`:

| Glob | Matches? |
|---|---|
| `core/src/main/java/com/example/Result.java` | yes, the whole path |
| `**/com/example/Result.java` | yes, folders come before `com` |
| `**/Result.java` | yes, but also every other `Result.java` |
| `core/**` | yes, everything below the top folder `core` |
| `**/core/**` | no, nothing comes before `core` (a folder `core` deeper down would match) |
| `**/core/src/main/java/com/example/Result.java` | no, for the same reason |

To leave out single base classes that every class uses on purpose (such as a `Result` type), name their files:

```json
"scan": {
  "source_roots": ["src/main/java"],
  "exclude": ["**/com/example/core/{Result,Option}.java"]
}
```

An excluded file is known, not measured. Its type names, nested types included, are still read, so a use of an
excluded type is not an unresolved reference. But the file makes no edge, and its types stay out of the class map, the
class lists, the line counts, every fan-in and every measure. An excluded file that cannot be parsed is left out
without counting as skipped. To keep a type in the report but stop the reach measure at it, list it under `hubs`
instead; its fan-in still counts. To drop a whole module, use `exclude_modules`.

## Measures

Every measure is per component, and for all of them higher means worse. A measure with no data (a component with no
types, say) is `n/a`, never 0; it is left out of rankings and of the score.

| Key (in `maxima`) | Meaning |
|---|---|
| `normalized_entropy` | How evenly the types of one layer spread over the ways of one job, from 0 (one way) to 1 (every way used equally). The component takes its highest row that is not intentional. |
| `suppressions_per_kloc` | Suppressed rules per 1000 lines of the component. |
| `fan_out_p90` | The 90th percentile, over the component's types, of how many other project types a type uses. |
| `fan_in_p90` | The 90th percentile, over the component's types, of how many project types use a type. It finds dependency magnets: a change to one reaches all its users. |
| `reach_p90_normalized` | The 90th percentile of how many project types a change in one type may have to read (types it uses, within 3 steps), divided by the component's type count. |
| `cross_family_reach` | For the worst job: the share of the component's types that, within 3 steps, meet two or more ways of that job. |

### Paradigm mix

For each component, layer and job the report gives the share of each way that is present, the entropy of those
shares in bits, the effective number of ways and the normalized entropy (0 to 1). Higher means more mixed. A way is
present when at least 2 types use it and they are at least 5% of the types that use any way of the job. Ways used
in a layer that the profile does not allow there are listed apart and left out of the shares. The page ranks the
places with at least 2 present ways and at least 5 types by normalized entropy; a mix the profile names as
intentional is reported but not ranked.

## Output

Each run writes these files into the `--out` folder (Maven: `target/coherence`). It writes them to temporary names
first and renames them at the end, so a failed run leaves the last run's files as they were. Other files in the
folder stay.

| File | Written by | Holds |
|---|---|---|
| `report.json` | `measure`, `check`, `report` | Every figure, for scripts. Sorted keys, numbers rounded to 4 decimals, `null` for no data. Two runs on one commit differ only in `generated_at`. |
| `index.html` | `measure`, `check`, `report` | The report page. |
| `graph.svg` | `measure`, `check`, `report` | The class map as a picture. |
| `history.json`, `history.html` | `history` | The history and its page. |
| `validation.json`, `validation.html` | `validate` | The verdict per measure and its page. |
| `coherence.css` | every command | The style sheet that all pages link. It loads no fonts and nothing from the web. Each run replaces it, so do not edit it in place. |

### index.html

From top to bottom: a header (repository, short commit, profile, when it was generated, what was excluded, the
skipped files with "not reliable" next to the count above 2%, and the share of unresolved references), the score line,
the two class lists, the class map,
a table with one row per component, then a section each for paradigm mix, suppressions, reach, cross-family reach
and the maxima in force.

- **Sortable tables.** Every table on every page sorts by any column. Click a header to sort ascending, click again
  for descending; the headers are buttons, so Tab and Enter work too. Numbers sort as numbers, `n/a` and `-` always
  sort last, and the page loads in the order the report wrote.
- **Uses the most classes** and **Used by the most classes.** The ten types with the highest fan-out and the ten with
  the highest fan-in, ranked by the count, then by class name. The columns are Rank, Class, Component, the count,
  Value / maximum, Class score, Mixes ways and Crosses ways. Value / maximum reads `n > m` when the count is above the
  maximum, `n <= m` when not, and the bare count when no maximum is set. The lists show even with no maximum. With no
  usages they say "No class uses another project class".
- **Class score.** The highest ratio of a class's figures (suppressions per 1000 lines, fan-out, fan-in, normalized
  reach) to the maxima of those measures. It is `n/a` when none of them has a maximum. `check` does not use it.
- **Mixes ways** is yes when the type uses two or more ways of one job, unless the profile calls that mix intentional.
  **Crosses ways** is yes when it reaches, within 3 steps, a type that uses another way of the same job.
- **Unresolved** (in the reach table) is the share of the type names a component's types use that fit two or more
  of your own types, for example `Util` declared in two packages that one file imports with `*` (a name the file's own
  package declares wins over every import, as in Java). Own code is the packages whose types the scan reads, excluded
  files included. A name that no own package declares is a library or JDK name and is not counted, so a wildcard
  import of a library, or a nested type like `Entry` that a `Map` supertype brings in, never adds to it. It is `n/a`
  for a component whose types use no names. The header gives the share for the whole project. A method reference on a
  variable (`secrets::masked`) is not a type name and is not counted. A name that a supertype or an
  `import p.Outer.*` brings in as a member type is read as that project type.
- **Reliable.** At most 2% of the files may be skipped: empty files, files with a syntax error, and `.java` files with
  no `pom.xml` above them. Above 2% the page says "not reliable".

### The class map

The "Class map" section shows `graph.svg`, which you can also open on its own: it is a vector picture, so it stays
sharp at any zoom. It draws every class and interface that is counted, and a thin grey line from each type to each
project type it uses.

| Shape | Means |
|---|---|
| Green circle | A class (an enum or a record is a class too). |
| Blue circle | An interface (an `@interface` too). |
| Yellow box | A package. A package nested in another one has a box inside it, one step darker per level. |
| Grey line | One type uses the other. No arrowheads. |

A package box is labelled with its full name, or, when nested, with its name relative to the box around it. An
interface is labelled with its name under the circle. A class is labelled with the capital letters of its name inside
the circle (`OrderService` shows `OS`, `URLParser` shows `URLP`); a name with no capitals shows its first character.
Classes that use each other sit close together.

To move around: the mouse wheel zooms around the pointer, a drag pans, and the `+`, `-` and `Reset` buttons do the
same. With the viewer focused, the arrow keys pan and `+` and `-` zoom.

## Check and the score

Each measure divides by its maximum. A component's score is its highest ratio, and a measure with no maximum or no
data takes no part. The **project score** is the worst component's score, or with `"score": "mean"` the mean of the
component scores weighted by lines. Both are always shown. `check` fails when the project score is above 1.00; a
value equal to its maximum passes.

A failed check prints the score, then one line per component and measure over a maximum, the furthest over first:

```text
Coherence check failed: score 1.50 > 1.00 (worst; mean 1.50)
  com.example.shop.modules.orders  fan-in p90 3 > 2  (whole component)
no maximum: normalized entropy, suppressions per 1000 lines, fan-out p90, reach p90 normalized, cross-family reach
```

| Situation | What happens |
|---|---|
| Score above 1.00 | `check`: exit 7. Maven: the build fails with the message above. |
| Score at most 1.00 | Exit 0. Maven logs `Coherence check passed: score 0.71 <= 1.00 (worst; mean 0.71)`. |
| Mean mode, mean at most 1.00, a component over a maximum | Passes. Maven logs the lines as warnings. |
| No maximum set anywhere | Passes with `Coherence check passed: no maximum set`. There are no built-in maxima: you set them. |
| A maximum that is not a number above 0 or `off` | `check` (profile): exit 4. Maven property: the build fails naming the property. |
| `check` goal with no `report` before it | The build fails: `cause: target/coherence/report.json not found`. |

Maxima come from the profile's `maxima`; in Maven a `coherence.max...` property beats it. A measure left out has no
maximum and is not checked.

## Adopt it on an existing codebase

Set the maxima at today's values (a ratchet), so the build fails only when the code gets worse.

1. Write a `coherence.json` with one job you care about, run `measure`, and open `index.html`.
2. Fix the profile until the numbers make sense: list skipped files, put components right with `rules`, `fold` and
   `roles`, leave out generated code and base classes (see [Leaving files out](#leaving-files-out)), and mark mixes
   you chose as `intentional`.
3. Read today's highest value of each measure from `report.json` and write it under `maxima`:

   | Maximum | Highest value in `report.json` |
   |---|---|
   | `normalized_entropy` | `components[].paradigm_mix[].normalized_entropy`, rows where `intentional` is `false` |
   | `suppressions_per_kloc` | `components[].suppressions.per_kloc` |
   | `fan_out_p90` | `components[].degree.fan_out_p90` |
   | `fan_in_p90` | `components[].degree.fan_in_p90` |
   | `reach_p90_normalized` | `components[].reach.p90_normalized` |
   | `cross_family_reach` | `components[].cross_family_reach[].share` |

4. Run `check`. It exits 0, because no value is above its maximum.
5. Add the plugin (see [Opt in with a Maven profile](#opt-in-with-a-maven-profile)) or run `coherence check` in your
   build server. Commit `coherence.json`: the build measures the committed code.
6. Lower a maximum when a clean-up brings the value down. Raise one only on purpose, and say why in the commit.

Run `history` and `validate` once to see which switches stalled and which measures predict costly change here. Put
`off` on the measures `validate` finds unsupported.

## Reading the result

`report.json` holds the same figures as `index.html`. Under `score` it has the project score (`mode`, `value`,
`worst`, `worst_component`, `worst_measure`, `mean`); `most_using` and `most_used` hold the two class lists with
`count`, `maximum` and `score` (`null` when there is none); `data_quality` holds the share of unresolved type names
(names that fit two or more own types; library and JDK names are not counted) and the share of types in the largest circle of types that use each other. Each component carries its own
`unresolved_references`, the same share over its types (`null` when they use no names). When more than 40% of the
types sit in one such circle, `index.html` notes that reach there mostly measures the tangle.

## License

Licensed under the [Apache License, Version 2.0](LICENSE).
