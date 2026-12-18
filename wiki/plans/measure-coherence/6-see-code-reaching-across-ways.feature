# Source: wiki/plans/measure-coherence.md section 1 "What the user does, step by step" (step 3), "What the user can
#         reach that goes wrong" (no data is n/a); section 2 "Contracts";
#         wiki/plans/measure-coherence/6-see-code-reaching-across-ways.md
# Provenance: specification
# Binding: none -- xunit-with-annotations; a test pins a scenario by naming its title
Feature: See where code reaches across competing ways

  Background:
    Given Mira keeps her repository in git with a committed coherence.json
    And the job "database" has the ways "jpa" and "jdbc"

  # ---- what Mira reads ----

  Scenario: The Cross-family reach section lists first the component where most types touch both database ways
    Given in "orders" 1 of 4 classified types reaches both jpa and jdbc within three steps and 1 of 2 eligible edges crosses
    And "catalog" has fewer such types
    When Mira runs "measure --repo . --profile coherence.json --out ../coherence-out" and opens "../coherence-out/index.html"
    Then the section "Cross-family reach (higher means more readers meet two ways of one job)" lists "orders" first
    And its row reads job "database", share 0.25, edge share 0.50
    And the component table has the column "Cross"
    And the section is not called just "Reach"

  Scenario: report.json carries the cross-family reach of each job of a component
    Given in "orders" 1 of 4 classified types reaches both ways and 1 of 2 eligible edges crosses
    When Mira runs "measure --repo . --profile coherence.json --out ../coherence-out" and reads "../coherence-out/report.json"
    Then "orders" has "cross_family_reach": [{"concern": "database", "edge_share": 0.5, "share": 0.25}]

  Scenario: A component with no classified type shows n/a for cross-family reach and is left out of the ranking
    Given no type of "utils" uses jpa or jdbc
    When Mira runs "measure --repo . --profile coherence.json --out ../coherence-out" and opens "../coherence-out/index.html"
    Then the row of "utils" shows "n/a" for share and edge share
    And "utils" is not ranked in the Cross-family reach section
    And "../coherence-out/report.json" has null for both figures of "utils"

  # ---- how far the walk goes ----

  # below the boundary: CrossFamilyReachTest (which type counts is in no file; D27); the share is pinned at the boundary below
  Scenario Outline: A type counts as reaching two ways when the walk of three steps meets both
    Given the types depend on each other as <shape>, where jpa and jdbc mark classified types
    When the cross-family reach of "orders" is computed
    Then A <counts> toward the share of "orders"
    Examples:
      | shape                                   | counts           |
      | A{jpa} -> N -> B{jdbc}, N unclassified  | counts           |
      | A{jpa} -> B{jpa} -> C -> D{jdbc}        | counts           |
      | A{jpa} -> E -> F -> G -> H{jdbc}        | does not count   |

  Scenario: The share is taken over the classified types of the component only
    Given "orders" has 4 classified types, 1 of which reaches two ways, and 6 unclassified types
    When Mira runs "measure --repo . --profile coherence.json --out ../coherence-out" and reads "../coherence-out/report.json"
    Then the share of "orders" is 0.25

  # ---- edges ----

  Scenario: The edge share counts only edges whose two ends carry a way of the job
    Given A{jpa} -> B{jdbc}, A{jpa} -> C{jpa} and A{jpa} -> D{} with D classified in no way
    When Mira runs "measure --repo . --profile coherence.json --out ../coherence-out" and reads "../coherence-out/report.json"
    Then the edge share is 0.5 (1 of 2 eligible edges)

  Scenario: An edge that touches a mixing point counts as crossing
    Given A{jpa, jdbc} -> B{jpa}
    When Mira runs "measure --repo . --profile coherence.json --out ../coherence-out" and reads "../coherence-out/report.json"
    Then the edge share is 1.0 (1 of 1 eligible edges)

  Scenario: An edge is counted for the component of its source type
    Given A{jpa} in "orders" depends on B{jdbc} in "billing" and nothing else depends on anything
    When Mira runs "measure --repo . --profile coherence.json --out ../coherence-out" and reads "../coherence-out/report.json"
    Then the edge share of "orders" is 1.0 (1 of 1 eligible edges)
    And the edge share of "billing" is null

  Scenario: A job whose classified types have no eligible edge has no edge share
    Given "orders" has A{jpa} and B{jdbc} and no dependency between any types
    When Mira runs "measure --repo . --profile coherence.json --out ../coherence-out" and reads "../coherence-out/report.json"
    Then "orders" has "cross_family_reach": [{"concern": "database", "edge_share": null, "share": 0.0}]
    # D17: classified types but no eligible edge give null, not 0.

  Scenario: A component's maximum is checked against its worst job
    Given "orders" has the jobs "database" with a cross-family reach of 0.25 and "http" with 0.60
    And the maximum for cross-family reach is 0.50 and every other maximum is off
    When Mira runs "check --repo . --profile coherence.json --out ../coherence-out"
    Then the exit code is 7
    And stdout is
      """
      wrote ../coherence-out/report.json
      wrote ../coherence-out/index.html
      Coherence check failed: 1 component above a maximum
        orders  cross-family reach 0.60 > 0.50  (http)
      """
    And stderr is empty

  # ---- the build server ----

  Scenario: The build server's check goal fails the build over a cross-family reach maximum
    Given the root pom runs the "report" goal and then the "check" goal
    And "orders" has a cross-family reach of 0.25 in the job "database"
    And every other maximum is off
    When the build server runs "mvn verify -Dcoherence.maxCrossFamilyReach=0.20"
    Then the build fails
    And the Maven build log lists "  orders  cross-family reach 0.25 > 0.20  (database)"

  Scenario Outline: The maximum for cross-family reach can be set in coherence.json or the pom, or switched off
    Given "orders" has a cross-family reach of 0.25
    And coherence.json sets <profile maximum> and every other maximum to "off"
    And the pom sets <pom parameter>
    When the build server runs "mvn verify"
    Then the build <result>
    Examples:
      | profile maximum                | pom parameter                        | result   |
      | "cross_family_reach": 0.2      | nothing                              | fails    |
      | "cross_family_reach": 0.3      | nothing                              | succeeds |
      | "cross_family_reach": 0.2      | coherence.maxCrossFamilyReach=off    | succeeds |
      | "cross_family_reach": "off"    | coherence.maxCrossFamilyReach=0.20   | fails    |

  Scenario: Mira's check command refuses a cross-family reach maximum that is not a positive number
    Given coherence.json has "maxima": {"cross_family_reach": "x"}
    When Mira runs "check --repo . --profile coherence.json --out ../coherence-out"
    Then the exit code is 4
    And stderr contains the lines
      """
      cause: coherence.json: maximum "cross_family_reach" must be a number above 0 or off
      next: write a number above 0 or off
      """

  Scenario: The build server's cross-family reach parameter with a bad value fails the build naming the parameter
    Given the root pom runs the "report" goal and then the "check" goal
    When the build server runs "mvn verify -Dcoherence.maxCrossFamilyReach=abc"
    Then the build fails
    And the Maven build log contains the lines
      """
      cause: coherence.maxCrossFamilyReach must be a number above 0 or off
      next: set a number above 0 or off, or remove the parameter
      """
