# Source: wiki/plans/measure-coherence.md section 1 "What the user does, step by step" (step 4), "What the user can
#         reach that goes wrong"; section 2 "Flow", "Contracts" (plugin parameters), "External systems";
#         wiki/plans/measure-coherence/3-read-report-in-maven-build.md
# Provenance: specification
# Binding: none -- xunit-with-annotations; a test pins a scenario by naming its title
Feature: Read the coherence report on every Maven build and in the site

  # ---- mvn verify ----

  Scenario: A two-module project gets report.json and index.html at the root only
    Given Mira's two-module Maven project is committed with the plugin's report goal and a coherence.json at the root
    When the build server runs "mvn verify"
    Then the build succeeds
    And target/coherence/report.json and target/coherence/index.html exist at the root
    And neither module has a target/coherence folder

  Scenario: A stale report.json in target/coherence is replaced without any option
    Given target/coherence/report.json holds the report of an earlier build
    When Mira runs "mvn verify"
    Then target/coherence/report.json is the new build's report

  Scenario: An uncommitted second database way is not in the report
    Given the committed code reaches the database one way
    And Mira has an uncommitted edit that adds a second way
    When she runs "mvn verify"
    Then report.json shows the one committed way and not the second

  Scenario: The report of mvn verify holds the same ranking as the command line gives
    Given a committed project and the same coherence.json
    When Mira runs "mvn verify" and runs the measure command on the same commit
    Then both reports differ only in "generated_at"

  Scenario: Counting suppressions appears in the Maven build's report and site page
    Given the profile lists the suppression markers "SuppressWarnings" and "NOPMD"
    When Mira runs "mvn verify" and "mvn site"
    Then index.html and the site page both show the section "Suppressions" with the "Suppr/kLOC" column

  # ---- mvn site ----

  Scenario: mvn site shows a Coherence page among the project reports
    Given the project is committed with the plugin's report goal
    When Mira runs "mvn site"
    Then target/site/coherence.html exists
    And the page shows the commit, the profile coherence.json, the skipped files and one row per component with the columns Types, Lines, Mixed, Worst mix and Suppr/kLOC
    And the page lists "Where competing ways mix (worst first)"

  # ---- parameters ----

  Scenario: Skipping the report with coherence.skip writes nothing
    When Mira runs "mvn verify -Dcoherence.skip=true"
    Then the build succeeds
    And no target/coherence folder exists

  Scenario: The report goes to the folder named by coherence.outputDirectory
    When Mira runs "mvn verify -Dcoherence.outputDirectory=target/reports/coherence"
    Then report.json and index.html are in target/reports/coherence
    And target/coherence does not exist

  Scenario: The profile is taken from coherence.profile when it is set
    Given the profile lives at "config/coherence.json" instead of the root
    When Mira runs "mvn verify -Dcoherence.profile=config/coherence.json"
    Then the build succeeds and the report names the profile "coherence.json"

  # ---- unhappy paths ----

  Scenario: A build with no coherence.json fails and says what to do
    Given the root has no coherence.json
    When the build server runs "mvn verify"
    Then the build fails
    And build.log contains "cause: profile file coherence.json not found"
    And build.log contains "next: put coherence.json at the project root or set coherence.profile"

  Scenario: A broken coherence.json fails the build with the profile's cause and next lines
    Given the profile has the way "jpa" without a rationale
    When the build server runs "mvn verify"
    Then the build fails
    And build.log contains "cause: coherence.json: way "jpa" has no rationale"
    And build.log contains "next: write why the way exists"

  Scenario: A project that is not in a git repository fails the build
    Given the project folder "target/it/report-no-git" is not a git repository
    And no folder above it is one either
    When Mira runs "mvn verify"
    Then the build fails
    And build.log contains "cause: target/it/report-no-git is not a git repository"
    And build.log contains "next: run the build inside a git repository"

  Scenario: Strict mode with 3% unreadable files fails the build and writes nothing
    Given 3 of 100 files cannot be read
    When Mira runs "mvn verify -Dcoherence.strict=true"
    Then the build fails
    And build.log contains "cause: 3 of 100 files cannot be read and --strict is set"
    And build.log contains "next: fix or exclude the unreadable files, or run without -Dcoherence.strict=true"
    And no report.json and no index.html is written

  Scenario: Without strict mode 3% unreadable files still write the report marked not reliable
    Given 3 of 100 files cannot be read
    When Mira runs "mvn verify"
    Then the build succeeds
    And report.json says reliable is false

  # ---- the plugin's own layout ----

  Scenario: A plugin class reaching into the CLI jar's internal package fails the build
    Given a class of the plugin uses a class in an internal package of coherence-cli
    When the build server runs "mvn verify"
    Then the build fails on the module layout rules
