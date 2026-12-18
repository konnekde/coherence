# Source: wiki/plans/measure-coherence.md section 1 "What the user does, step by step" (steps 7 and 8), "What the user
#         can reach that goes wrong"; section 2 "Contracts" (plugin goals, parameter table), "External systems"
#         (shallow clone, Maven without git); wiki/plans/measure-coherence/11-run-history-in-maven.md
# Provenance: specification
# Binding: none -- xunit-with-annotations; a test pins a scenario by naming its title
Feature: Run history and validation from Maven

  Scenario: mvn coherence:history writes history.json and history.html at the root only
    Given Mira's project has a git history of 25 commits with a second database way that grew and then stopped
    When she runs "mvn coherence:history -Dcoherence.every=10"
    Then target/coherence/history.json lists the samples 10, 20 and 25
    And target/coherence/history.html exists
    And no module of the reactor gets a history file

  Scenario: mvn coherence:history prints the same progress and summary as the command, as INFO lines
    Given Mira's project has a git history of 25 commits
    When she runs "mvn coherence:history -Dcoherence.every=10"
    Then the build log has a line matching "[INFO] --- coherence:[^:]+:history (default-cli) @ shop ---"
    And it shows "[INFO] 3 samples, every 10 changes"
    And it shows "[INFO] wrote target/coherence/history.json" and "[INFO] wrote target/coherence/history.html"
    And its last coherence line starts with "[INFO] 3 samples (3 ok"

  Scenario: mvn coherence:history samples every 100 changes when coherence.every is not given
    Given Mira's project has a git history of 250 commits
    When she runs "mvn coherence:history"
    Then target/coherence/history.json lists the samples 100, 200 and 250

  Scenario: mvn coherence:history passes coherence.window on and groups the changes in windows of that size
    Given Mira's project has a git history of 25 commits
    When she runs "mvn coherence:history -Dcoherence.every=10 -Dcoherence.window=10"
    Then history.json lists the change_spread windows 1-10, 11-20 and 21-25

  Scenario: mvn coherence:history writes into coherence.outputDirectory
    Given Mira's project has a git history of 25 commits
    When she runs "mvn coherence:history -Dcoherence.outputDirectory=target/out"
    Then target/out/history.json and target/out/history.html exist
    And target/coherence has no history file

  Scenario: mvn coherence:validate writes validation.json and validation.html beside the history
    Given Mira's project has a git history of 25 commits
    When she runs "mvn coherence:history coherence:validate"
    Then target/coherence/validation.json lists every measure
    And target/coherence/validation.html exists beside history.html
    And the build log shows "[INFO] wrote target/coherence/validation.json" and "[INFO] wrote target/coherence/validation.html"
    And the build log shows "[INFO] 8 measures: " followed by the verdict counts

  Scenario: mvn coherence:validate reads the history file named by coherence.historyFile
    Given Mira's history.json is in target/shop-history and target/coherence has none
    When she runs "mvn coherence:validate -Dcoherence.historyFile=target/shop-history/history.json"
    Then target/coherence/validation.json and validation.html are written

  Scenario: Neither history nor validate runs during mvn verify
    Given the plugin's report and check goals are in Mira's root pom
    When the build server runs "mvn verify"
    Then target/coherence has report.json and index.html
    And it has no history.json and no validation.json

  Scenario: mvn validate never runs the coherence validate goal
    Given the plugin is in Mira's root pom
    When the build server runs "mvn validate"
    Then no validation.json is written
    And the build log has no line of the goal coherence:validate

  # ---- the ways it fails ----
  # D8: the pairs are in the table of 0-review-decisions-test-list.md

  Scenario: history with coherence.every=0 fails the build and names the parameter
    Given Mira's project has a git history of 25 commits
    When she runs "mvn coherence:history -Dcoherence.every=0"
    Then the build fails
    And the build log contains "cause: coherence.every must be a whole number of at least 1"
    And it contains "next: set coherence.every to a number such as 100"
    And no history file is written

  Scenario: history with coherence.window=0 fails the build and names the parameter
    Given Mira's project has a git history of 25 commits
    When she runs "mvn coherence:history -Dcoherence.window=0"
    Then the build fails
    And the build log contains "cause: coherence.window must be a whole number of at least 1"
    And it contains "next: set coherence.window to a number such as 100"
    And no history file is written

  # D6: the clone is made from a file:// URL so that --depth applies
  Scenario: A shallow clone of five commits passes and the build log carries the shallow warning
    Given the build server cloned Mira's project from a file:// URL with --depth 5
    When it runs "mvn coherence:history -Dcoherence.every=10"
    Then the build passes
    And the build log has the WARN line "[WARNING] warning: shallow clone; history sees only the last 5 changes"
    And history.json has "shallow": true

  Scenario: validate without a history file fails and names the missing history.json
    Given Mira's project has no target/coherence/history.json
    When she runs "mvn coherence:validate"
    Then the build fails
    And the build log contains "cause: target/coherence/history.json not found"
    And it contains "next: add the history goal before validate, or set coherence.historyFile"
    And no validation file is written

  Scenario Outline: validate fails the build with the command's text for a history it cannot trust
    Given Mira's target/coherence/history.json is <problem>
    When she runs "mvn coherence:validate"
    Then the build fails
    And the build log contains "<cause>"
    And it contains "<next>"
    And no validation file is written
    Examples:
      | problem                             | cause                                                                  | next                                               |
      | not valid JSON                      | cause: target/coherence/history.json is not valid JSON                 | next: run history again                            |
      | of a schema_version not read        | cause: target/coherence/history.json has schema_version 99, expected 1 | next: run history again with the same tool version |
      | made from another repository        | cause: target/coherence/history.json was made from another repository  | next: run history again on this repository         |
      | made with another profile           | cause: target/coherence/history.json was made with another profile     | next: run history again with this profile          |

  Scenario Outline: history fails the build with the command's text where the command exits 3, 4 or 6
    Given <situation>
    When Mira runs "mvn coherence:history <options>"
    Then the build fails
    And the build log contains "<cause>"
    And it contains "<next>"
    And no history file is written
    Examples:
      | situation                                                                                  | options                                    | cause                                                             | next                                                                              |
      | the project in target/it/no-git is not in a git repository and git does not look above it (D5)        | -Dcoherence.every=10                       | cause: target/it/no-git is not a git repository                 | next: run the build inside a git repository                                       |
      | coherence.json is missing                                                                  | -Dcoherence.every=10                       | cause: profile file coherence.json not found                      | next: put coherence.json at the project root or set coherence.profile            |
      | every sampled commit fails to measure                                                      | -Dcoherence.every=10                       | cause: all 3 samples failed to measure                            | next: run measure on the newest commit to see the error                           |
      | commit 20 of 25 adds 3 files that cannot be parsed to 100 files, so samples 20 and 25 are unreliable | -Dcoherence.every=10 -Dcoherence.strict=true | cause: 2 of 3 samples are not reliable and --strict is set | next: fix or exclude the unreadable files, or run without -Dcoherence.strict=true |

  Scenario Outline: A Maven goal fails the build with exit 5's text when the output directory cannot be written
    Given Mira's project has a git history of 25 commits and the file "target/blocker" is a regular file
    And a history.json exists in target/shop-history
    When she runs "mvn <goal> -Dcoherence.outputDirectory=target/blocker/out -Dcoherence.historyFile=target/shop-history/history.json"
    Then the build fails
    And the build log contains "cause: cannot write to target/blocker/out"
    And it contains "next: choose an output folder you can write to"
    And no history file, no validation file and no temporary file is written
    Examples:
      | goal               |
      | coherence:history  |
      | coherence:validate |
