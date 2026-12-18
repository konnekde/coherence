# Test list -- Slice 3 -- Read the coherence report on every Maven build and in the site

The walking rules are in [test-list.md](test-list.md). Scenarios: [`3-read-report-in-maven-build.feature`](3-read-report-in-maven-build.feature).
Every test is a `maven-invoker-plugin` integration test under `coherence-maven-plugin/src/it/` (called `it/` below); each
`setup.groovy` commits its project into a fresh git repository. `PluginRun` has no other test: JaCoCo takes its coverage
from these runs.

### Tracer bullet

The thinnest path: from a parent pom with one module to `mvn verify` writing the report at the reactor root.

- [x] (setup) parent `pom.xml` gains the module `coherence-maven-plugin`; its `pom.xml` (packaging `maven-plugin`, `maven-plugin-plugin` descriptors, depends on `coherence-cli`); `mvn -B verify` builds both modules; no scenario; fails: no module
- [x] coherence-maven-plugin/src/test/.../ModuleRulesTest: the layout rules hold for the plugin module, the mojo in `maven.internal`, only public packages of `coherence-cli` named -- "A plugin class reaching into the CLI jar's internal package fails the build"; fails: the probe class using an internal package is not flagged
- [x] (setup) `maven-invoker-plugin` runs `src/it` with `it/parent/pom.xml`, `verify.groovy`, `invoker.properties`; a sample IT with an empty `setup.groovy` passes; no scenario
- [x] it/report-writes-files (first assertion): a one-module project whose root has `coherence.json` and the `report` execution: `mvn verify` writes `target/coherence/report.json` -- "A two-module project gets report.json and index.html at the root only"; fails: the goal `report` does not exist
- [x] it/report-writes-files: `index.html` is written beside it -- "A two-module project gets report.json and index.html at the root only"; fails: only the JSON is written
- [x] it/report-writes-files (closes the tracer): with two modules the files appear at the root only, and the modules have no `target/coherence` -- "A two-module project gets report.json and index.html at the root only"; fails: the goal runs per module (not an aggregator)

### mvn verify

- [x] it/report-replaces: a stale `target/coherence/report.json` is replaced without an option -- "A stale report.json in target/coherence is replaced without any option"; fails: the stale file stays
- [x] it/report-reads-head: an uncommitted second database way is not in the report -- "An uncommitted second database way is not in the report"; fails: it reads the working tree
- [x] it/report-same-as-cli (gap; the Phase 1 says the same report, no IT compares): `report.json` of the build equals the CLI's for one commit apart from `generated_at` -- "The report of mvn verify holds the same ranking as the command line gives"; fails if the plugin builds another `Measurement`
- [x] it/report-suppressions (gap; "slice 2's section appears automatically" has no test): the profile lists `SuppressWarnings` and `NOPMD`; `index.html` and the site page show the section "Suppressions" with "Suppr/kLOC" -- "Counting suppressions appears in the Maven build's report and site page"; fails: the plugin builds `Profile` without the list
- [x] it/report-output-directory (gap): the files go to the named folder and `target/coherence` does not exist -- "The report goes to the folder named by coherence.outputDirectory"; fails: the parameter is ignored
- [x] it/report-profile-parameter (gap): the profile is read from the named path -- "The profile is taken from coherence.profile when it is set"; fails: the parameter is ignored

### mvn site

- [x] it/report-in-site: `mvn site` produces `target/site/coherence.html` with the commit, profile, skipped files, component rows and the ranking -- "mvn site shows a Coherence page among the project reports"; fails: `ReportMojo` is no `AbstractMavenReport`

### Skipping and refusing

- [x] it/report-skip: `-Dcoherence.skip=true` writes nothing and the build succeeds -- "Skipping the report with coherence.skip writes nothing"; fails: the goal ignores `skip`
- [x] it/report-missing-profile: the build fails, `build.log` has `cause: profile file coherence.json not found` and `next: put coherence.json at the project root or set coherence.profile` -- "A build with no coherence.json fails and says what to do"; fails: the exception text has no cause line
- [x] it/report-broken-profile (gap; the change turns every CLI cause into a `MojoFailureException`, but no IT names a profile error): a way without a rationale fails the build with `cause: coherence.json: way "jpa" has no rationale` and `next: write why the way exists` -- "A broken coherence.json fails the build with the profile's cause and next lines"; fails: the message loses the CLI text
- [x] it/report-no-git: `invoker.properties` sets `invoker.environmentVariables.GIT_CEILING_DIRECTORIES` to the IT's parent folder (D5); the build fails with `cause: target/it/report-no-git is not a git repository` and `next: run the build inside a git repository` -- "A project that is not in a git repository fails the build"; fails: `GitException` escapes as a stack trace
- [x] it/report-strict-poor-data: `-Dcoherence.strict=true` with 3% unreadable files fails the build with the two quoted lines in `build.log` and writes nothing -- "Strict mode with 3% unreadable files fails the build and writes nothing"; fails: the files are written
- [x] it/report-poor-data (gap; the strict IT has no unstrict twin): without strict, 3% unreadable files write the report with `reliable` false and the build succeeds -- "Without strict mode 3% unreadable files still write the report marked not reliable"; (likely green once strict is a switch)
