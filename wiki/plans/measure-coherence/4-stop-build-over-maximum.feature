# Source: wiki/plans/measure-coherence.md section 1 "What the user does, step by step" (steps 5, 6), "Every error
#         prints two lines", "A failed check prints the score", "What the user can reach that goes wrong";
#         section 2 "Contracts" (plugin parameters), "External systems"; section 4 "Built-in maxima";
#         wiki/plans/measure-coherence/4-stop-build-over-maximum.md
# Provenance: specification
# Binding: none -- xunit-with-annotations; a test pins a scenario by naming its title
# Slice 7 replaces the header line "Coherence check failed: <n> components above a maximum" with the score line;
# the scenarios below describe the check as slice 4 ships it.
Feature: Stop a build that pushes a component over a maximum

  # The fixture is the main plan's "check-fails" fixture (D26): its numbers give exactly the plan's message.
  # Every maximum a scenario relies on is set in coherence.json (D3); the built-in values are tested in MaximaTest only.
  Background:
    Given Mira keeps her repository in git with a committed coherence.json
    And coherence.json sets the maximum for normalized entropy to 0.50 and for suppressions per 1000 lines to 5.00
    And the component "orders" has 1000 lines, 4.00 suppressions per 1000 lines and a normalized entropy of 0.81 in its job "database" (layer db), from the shares jpa 75% and jdbc 25%
    And the component "billing" has 1000 lines, 7.50 suppressions per 1000 lines and a normalized entropy of 0.25
    And the component "catalog" has 5000 lines and a normalized entropy of 0.185

  # ---- the check command ----

  Scenario: Mira's check command lists both components over a maximum, worst first, and exits 7
    When Mira runs "check --repo . --profile coherence.json --out ../coherence-out"
    Then the exit code is 7
    And stdout is
      """
      wrote ../coherence-out/report.json
      wrote ../coherence-out/index.html
      Coherence check failed: 2 components above a maximum
        orders   normalized entropy 0.81 > 0.50  (database, layer db)
        billing  suppressions per 1000 lines 7.50 > 5.00  (whole component)
      """
    And stderr is empty
    And "../coherence-out/report.json" and "../coherence-out/index.html" exist

  Scenario: Mira's check command exits 0 when every component is under its maximum
    Given "orders" has shares jpa 90% and jdbc 10%, a normalized entropy of 0.47
    And "billing" has 4.00 suppressions per 1000 lines
    When Mira runs "check --repo . --profile coherence.json --out ../coherence-out"
    Then the exit code is 0
    And stdout lists no component
    And "../coherence-out/report.json" and "../coherence-out/index.html" exist

  # Normalized entropy of exactly 0.50 cannot be reached from whole type counts, so equality is shown on suppressions.
  Scenario: A component exactly at its maximum does not fail the check
    Given "billing" has exactly 5.00 suppressions per 1000 lines
    And "orders" has shares jpa 90% and jdbc 10%, a normalized entropy of 0.47
    When Mira runs "check --repo . --profile coherence.json --out ../coherence-out"
    Then the exit code is 0

  # below the boundary: BreachesTest (D9: values are compared after rounding HALF_EVEN to 4 decimals, in the command
  # and in the check goal alike; the report.json the goal reads holds the rounded values)
  Scenario Outline: A value is compared with its maximum after rounding to 4 decimals
    Given a component has a normalized entropy of <value> and the maximum is 0.50
    When the breaches are computed
    Then the component is <result>
    Examples:
      | value   | result           |
      | 0.50004 | not a breach     |
      | 0.50006 | a breach         |

  Scenario: Components over a maximum are ordered by how far over it they are, whatever the measure
    Given the component "orders" has a normalized entropy of 0.81, 1.62 times its maximum
    And the component "billing" has 7.50 suppressions per 1000 lines, 1.50 times its maximum, and a normalized entropy of 0.25
    And the component "catalog" has a normalized entropy of 0.60, 1.20 times its maximum, and 4.00 suppressions per 1000 lines
    When Mira runs "check --repo . --profile coherence.json --out ../coherence-out"
    Then the listed components are "orders", "billing", "catalog" in that order

  Scenario: A component over two maxima is listed once per measure
    Given the component "billing" has a normalized entropy of 0.60 in its job "database" (layer db) and 7.50 suppressions per 1000 lines
    When Mira runs "check --repo . --profile coherence.json --out ../coherence-out"
    Then the exit code is 7
    # the header counts components, not lines (D9); lines are ordered by value / maximum descending, then component, then measure
    And stdout ends with
      """
      Coherence check failed: 2 components above a maximum
        orders   normalized entropy 0.81 > 0.50  (database, layer db)
        billing  suppressions per 1000 lines 7.50 > 5.00  (whole component)
        billing  normalized entropy 0.60 > 0.50  (database, layer db)
      """

  Scenario: Two components equally far over a maximum are listed in name order
    Given the components "orders" and "billing" both have a normalized entropy of 0.75
    And "billing" has 4.00 suppressions per 1000 lines
    When Mira runs "check --repo . --profile coherence.json --out ../coherence-out"
    Then the component "billing" is listed before "orders"

  Scenario: A component with no data for a measure is never listed as over its maximum
    Given the component "audit" has no data for normalized entropy, shown as "n/a" in index.html
    When Mira runs "check --repo . --profile coherence.json --out ../coherence-out"
    Then "audit" is not listed

  Scenario: An intended mix over the maximum is not listed
    Given Mira marked the mix of jpa and jdbc in "orders" as intended in coherence.json
    And its normalized entropy is 0.90
    When Mira runs "check --repo . --profile coherence.json --out ../coherence-out"
    Then "orders" is not listed

  # D14: exit 6 wins over exit 7
  Scenario: check --strict on unreliable data exits 6 instead of 7 and writes nothing
    Given 3 of the 100 files of the repository cannot be read
    When Mira runs "check --repo . --profile coherence.json --out ../coherence-out --strict"
    Then the exit code is 6
    And stdout shows no check message
    And stderr is
      """
      cause: 3 of 100 files cannot be read and --strict is set
      next: fix or exclude the unreadable files, or run without --strict
      """
    And no file is written to "../coherence-out"

  # ---- where the maxima come from ----

  Scenario: A maximum written in coherence.json is applied without any flag
    Given coherence.json has "maxima": {"normalized_entropy": 0.9, "suppressions_per_kloc": 8.0}
    When Mira runs "check --repo . --profile coherence.json --out ../coherence-out"
    Then the exit code is 0

  Scenario: A maximum set to off in coherence.json switches that measure off
    Given coherence.json has "maxima": {"normalized_entropy": 0.5, "suppressions_per_kloc": "off"}
    When Mira runs "check --repo . --profile coherence.json --out ../coherence-out"
    Then "billing" is not listed
    And "orders" is still listed

  # D11: "no maximum" is shown in the maximum cell of index.html and as a last line of the check output
  Scenario: A measure with no maximum from any source is not checked and the output says no maximum
    Given coherence.json sets no maximum for suppressions per 1000 lines
    And no built-in value is recorded for it
    When Mira runs "check --repo . --profile coherence.json --out ../coherence-out"
    Then the exit code is 7
    And stdout ends with
      """
      Coherence check failed: 1 component above a maximum
        orders   normalized entropy 0.81 > 0.50  (database, layer db)
      no maximum: suppressions per 1000 lines
      """
    And index.html shows "no maximum" in the maximum cell of suppressions per 1000 lines

  # below the boundary: MaximaTest (D3: CLI and invoker fixtures set their maxima; the built-in table is asserted
  # against the constants recorded in the main plan, section 4 "Built-in maxima", and has no entry until one is recorded)
  Scenario: The built-in maximum applies when neither coherence.json nor the pom names one
    Given neither coherence.json nor the pom names a maximum for normalized entropy
    When the maxima are resolved
    Then the maximum for normalized entropy is the built-in value recorded in the main plan

  # ---- refusals ----

  Scenario Outline: A maximum in coherence.json that is not a positive number or off is refused with exit 4
    Given coherence.json has "maxima": {"normalized_entropy": <value>}
    When Mira runs "check --repo . --profile coherence.json --out ../coherence-out"
    Then the exit code is 4
    And stderr is
      """
      cause: coherence.json: maximum "normalized_entropy" must be a number above 0 or off
      next: write a number above 0 or off
      """
    And no file is written to "../coherence-out"
    Examples:
      | value |
      | "x"   |
      | 0     |
      | -1    |

  Scenario: An unknown measure name under maxima is refused with exit 4
    Given coherence.json has "maxima": {"entropy_of_everything": 0.5}
    When Mira runs "check --repo . --profile coherence.json --out ../coherence-out"
    Then the exit code is 4
    And stderr is
      """
      cause: coherence.json: unknown measure "entropy_of_everything" under maxima
      next: use a measure name the report knows or remove the entry
      """
    And no file is written to "../coherence-out"

  Scenario: The check command refuses an output folder inside the repository like measure does
    When Mira runs "check --repo . --profile coherence.json --out ./out"
    Then the exit code is 2
    And stderr is
      """
      cause: --out lies inside the measured repository
      next: choose a directory outside it
      """

  # ---- the build server ----

  Rule: The build server's check goal judges the report the report goal wrote

  Background:
    Given the build server's root pom runs the "report" goal and then the "check" goal of the plugin at "verify"

  Scenario: The build server's check goal lets a project under every maximum pass
    Given "orders" has shares jpa 90% and jdbc 10%, a normalized entropy of 0.47
    And "billing" has 4.00 suppressions per 1000 lines
    When the build server runs "mvn verify"
    Then the build succeeds

  Scenario: The build server's check goal fails the build and prints both components
    When the build server runs "mvn verify"
    Then the build fails
    And the Maven build log contains "Coherence check failed: 2 components above a maximum"
    And the Maven build log contains "orders   normalized entropy 0.81 > 0.50  (database, layer db)"
    And the Maven build log contains "billing  suppressions per 1000 lines 7.50 > 5.00  (whole component)"

  Scenario: A pom parameter beats the maximum in coherence.json
    Given "billing" has 4.00 suppressions per 1000 lines
    When the build server runs "mvn verify -Dcoherence.maxNormalizedEntropy=0.9"
    Then the build succeeds

  Scenario: A pom parameter set to off lets the build pass
    Given "billing" has 4.00 suppressions per 1000 lines
    When the build server runs "mvn verify -Dcoherence.maxNormalizedEntropy=off"
    Then the build succeeds

  Scenario Outline: The suppressions parameter is applied like the entropy parameter
    When the build server runs "mvn verify <parameters>"
    Then the build <result>
    And the Maven build log lists <listed> above a maximum
    Examples:
      | parameters                                                                   | result    | listed          |
      | -Dcoherence.maxSuppressionsPerKloc=8.0 -Dcoherence.maxNormalizedEntropy=off  | succeeds  | no component    |
      | -Dcoherence.maxSuppressionsPerKloc=8.0                                       | fails     | only "orders"   |

  Scenario: The check goal applies a maximum written in coherence.json without a pom parameter
    Given coherence.json has "maxima": {"normalized_entropy": 0.9, "suppressions_per_kloc": 8.0}
    And the pom sets no coherence.max parameter
    When the build server runs "mvn verify"
    Then the build succeeds

  Scenario: The check goal without a report goal before it fails the build and says what to add
    Given the root pom runs only the "check" goal
    When the build server runs "mvn verify"
    Then the build fails
    And the Maven build log contains "cause: target/coherence/report.json not found"
    And the Maven build log contains "next: add the report goal before check"

  Scenario Outline: The check goal refuses a pom parameter that is not a positive number or off
    When the build server runs "mvn verify -D<parameter>=<value>"
    Then the build fails
    And the Maven build log contains "cause: <parameter> must be a number above 0 or off"
    And the Maven build log contains "next: set a number above 0 or off, or remove the parameter"
    Examples:
      | parameter                        | value |
      | coherence.maxNormalizedEntropy   | abc   |
      | coherence.maxNormalizedEntropy   | 0     |
      | coherence.maxNormalizedEntropy   | -1    |
      | coherence.maxSuppressionsPerKloc | abc   |

  # D21: the cause names the path of the report.json
  Scenario Outline: The check goal refuses a report.json it cannot read back
    Given "target/coherence/report.json" is <state>
    When the build server runs "mvn verify" with only the "check" goal bound
    Then the build fails
    And the Maven build log contains "<cause>"
    And the Maven build log contains "<next>"
    Examples:
      | state                            | cause                                                                  | next                                                               |
      | not valid JSON                   | cause: target/coherence/report.json is not valid JSON                  | next: run the report goal again before check                       |
      | written with "schema_version": 2 | cause: target/coherence/report.json has schema_version 2, expected 1   | next: run the report goal of the same plugin version before check  |

  # D15
  Scenario: The check goal with coherence.skip does nothing and never reads a stale report
    Given "target/coherence/report.json" is the report of an earlier build in which "orders" is over its maximum
    When the build server runs "mvn verify -Dcoherence.skip=true" with only the "check" goal bound
    Then the build succeeds
    And the Maven build log does not contain "Coherence check failed"

  # D15: the check goal reads the profile for the maxima, so a profile problem fails it with the profile's cause
  Scenario Outline: The check goal with a missing or broken profile fails with the profile's cause
    Given "target/coherence/report.json" is a valid report of this build
    And coherence.json <state>
    When the build server runs "mvn verify" with only the "check" goal bound
    Then the build fails
    And the Maven build log contains "<cause>"
    And the Maven build log contains "<next>"
    Examples:
      | state                         | cause                                                 | next                                                                  |
      | is missing                    | cause: profile file coherence.json not found          | next: put coherence.json at the project root or set coherence.profile |
      | has the way "jpa" with no rationale | cause: coherence.json: way "jpa" has no rationale | next: write why the way exists                                        |
