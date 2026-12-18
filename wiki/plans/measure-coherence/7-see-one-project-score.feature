# Source: wiki/plans/measure-coherence.md section 1 "What the user does, step by step" (steps 5, 6), "A failed check
#         prints the score", "What the user can reach that goes wrong" (mean mode passes with a warning, no maximum);
#         section 2 "Contracts" (coherence.score), section 4 "Score";
#         wiki/plans/measure-coherence/7-see-one-project-score.md
# Provenance: specification
# Binding: none -- xunit-with-annotations; a test pins a scenario by naming its title
Feature: See one coherence score for the whole project

  Background:
    Given Mira keeps her repository in git with a committed coherence.json
    And the maximum for normalized entropy is 0.50 and for suppressions per 1000 lines is 5.00
    And every other maximum is set far above the fixture's values
    And the component "orders" (1000 lines) has shares 75/25 on jpa and jdbc, a normalized entropy of 0.81 and 4.0 suppressions per 1000 lines
    And the component "billing" (1000 lines) has a normalized entropy of 0.25 and 7.50 suppressions per 1000 lines
    And the component "catalog" (5000 lines) has a normalized entropy of 0.185
    # D26: the check-fails fixture; worst 1.62 (orders), mean 0.71.

  # ---- what Mira reads ----

  Scenario: Mira's measure summary ends with the project score, worst and mean
    When Mira runs "measure --repo . --profile coherence.json --out ../coherence-out"
    Then the last line of stdout ends with ", reliable, score 1.62 (worst; mean 0.71)"

  Scenario: index.html shows the score in its header and a score for every component
    When Mira runs "measure --repo . --profile coherence.json --out ../coherence-out" and opens "../coherence-out/index.html"
    Then the header reads "Score 1.62 (worst: orders, normalized entropy)   mean 0.71   mode: worst"
    And the component table has the column "Score" with 1.62 for "orders", 1.50 for "billing" and 0.37 for "catalog"

  Scenario: report.json holds the project score and each component's score
    When Mira runs "measure --repo . --profile coherence.json --out ../coherence-out" and reads "../coherence-out/report.json"
    Then it has "score": {"mean": 0.71, "mode": "worst", "value": 1.62, "worst": 1.62, "worst_component": "com.acme.shop.modules.orders", "worst_measure": "normalized_entropy"}
    And each component has its own "score"

  Scenario: A component's score is its highest ratio, and the ratio of an off measure is left out
    Given the maximum for suppressions per 1000 lines is "off"
    When Mira runs "measure --repo . --profile coherence.json --out ../coherence-out" and reads "../coherence-out/report.json"
    Then "orders" still scores 1.62, from normalized entropy
    And no suppressions ratio is listed for "orders"
    And "billing" scores 0.50

  Scenario: A measure with no maximum is left out of the score and named in the check output
    Given the maximum for suppressions per 1000 lines is "off"
    When Mira runs "check --repo . --profile coherence.json --out ../coherence-out" and opens "../coherence-out/index.html"
    Then the score is still 1.62
    And stdout ends with the line "no maximum: suppressions per 1000 lines"
    And the maximum cell of suppressions per 1000 lines in "../coherence-out/index.html" shows "no maximum"
    # D11

  Scenario: The mean weighs each component by its lines
    When Mira runs "measure --repo . --profile coherence.json --out ../coherence-out" and reads "../coherence-out/report.json"
    Then the mean is 0.71, from (1620 + 1500 + 1850) over 7000 lines

  Scenario: A component with no data, or only an intended mix, has no score and does not change the mean
    Given the component "audit" (500 lines) has no data for any measure with a maximum
    And the component "legacy" (500 lines) has only a mix that Mira marked as intended
    When Mira runs "measure --repo . --profile coherence.json --out ../coherence-out" and opens "../coherence-out/index.html"
    Then "audit" and "legacy" show "n/a" as their score
    And the mean is still 0.71

  Scenario: Equal worst scores name the component that comes first by name
    Given the component "billing" (1000 lines) has a normalized entropy of 0.81
    When Mira runs "measure --repo . --profile coherence.json --out ../coherence-out" and reads "../coherence-out/report.json"
    Then the worst component named in the score is "billing"

  # ---- the build stops on the score ----

  Scenario: Mira's check command in worst mode fails with the score line, then each component over a maximum
    When Mira runs "check --repo . --profile coherence.json --out ../coherence-out"
    Then the exit code is 7
    And stdout ends with
      """
      Coherence check failed: score 1.62 > 1.00 (worst; mean 0.71)
        orders   normalized entropy 0.81 > 0.50  (database, layer db)
        billing  suppressions per 1000 lines 7.50 > 5.00  (whole component)
      """
    And stderr is empty
    # D26 reproduces the main plan's example; D10 names the job by its profile key.

  Scenario: Mira's check command in worst mode passes when no component is over a maximum
    Given the maximum for normalized entropy is 0.90 and for suppressions per 1000 lines is 8.00
    When Mira runs "check --repo . --profile coherence.json --out ../coherence-out"
    Then the exit code is 0
    And stdout ends with "Coherence check passed: score 0.94 <= 1.00 (worst; mean 0.41)"
    # D13 gives the passed form for mean mode; worst mode is derived from it.

  Scenario: Without any maximum the check passes and the output says no maximum is set
    Given every maximum is "off"
    When Mira runs "check --repo . --profile coherence.json --out ../coherence-out"
    Then the exit code is 0
    And stdout ends with "Coherence check passed: no maximum set"
    # D11: with no ratio at all the score is not computed; the report shows "n/a" for it.

  # ---- mean mode ----

  Scenario: In mean mode a mean within 1.00 passes and prints the components over a maximum as warnings
    Given coherence.json has "score": "mean"
    When Mira runs "check --repo . --profile coherence.json --out ../coherence-out"
    Then the exit code is 0
    And stdout ends with
      """
      Coherence check passed: score 0.71 <= 1.00 (mean; worst 1.62)
        orders   normalized entropy 0.81 > 0.50  (database, layer db)
        billing  suppressions per 1000 lines 7.50 > 5.00  (whole component)
      """
    And stderr is empty
    # D13

  Scenario: In mean mode a mean above 1.00 fails even though it is lower than the worst component
    Given coherence.json has "score": "mean"
    And "orders" (1000 lines) scores 1.62 and "billing" (1000 lines) scores 1.20, and no other component exists
    When Mira runs "check --repo . --profile coherence.json --out ../coherence-out"
    Then the exit code is 7
    And stdout contains "Coherence check failed: score 1.41 > 1.00 (mean; worst 1.62)"
    And stderr is empty
    # D13

  Scenario: A mean of exactly 1.00 passes in mean mode
    Given coherence.json has "score": "mean"
    And "orders" (1000 lines) scores 1.50 and "billing" (1000 lines) scores 0.50, and no other component exists
    When Mira runs "check --repo . --profile coherence.json --out ../coherence-out"
    Then the exit code is 0
    And stdout contains "Coherence check passed: score 1.00 <= 1.00 (mean; worst 1.50)"

  Scenario: In mean mode index.html names the mode in its header
    Given coherence.json has "score": "mean"
    When Mira runs "measure --repo . --profile coherence.json --out ../coherence-out" and opens "../coherence-out/index.html"
    Then the header starts with "Score 0.71" and ends with "mode: mean"

  Scenario: The build server's mean mode passes with warnings in the build log
    Given the root pom runs the "report" goal and then the "check" goal
    And the same project fails the check in worst mode
    When the build server runs "mvn verify -Dcoherence.score=mean"
    Then the build succeeds
    And the Maven build log contains the warning lines
      """
      Coherence check passed: score 0.71 <= 1.00 (mean; worst 1.62)
        orders   normalized entropy 0.81 > 0.50  (database, layer db)
        billing  suppressions per 1000 lines 7.50 > 5.00  (whole component)
      """

  Scenario Outline: The pom's coherence.score beats the profile's score mode
    Given the root pom runs the "report" goal and then the "check" goal
    And coherence.json has "score": "<profile mode>"
    When the build server runs "mvn verify <pom parameter>"
    Then the build <result>
    Examples:
      | profile mode | pom parameter          | result   |
      | worst        | -Dcoherence.score=mean | succeeds |
      | mean         | -Dcoherence.score=worst| fails    |

  Scenario: The report goal scores against the pom's maximum parameters
    Given the root pom runs the "report" goal
    When the build server runs "mvn verify -Dcoherence.maxNormalizedEntropy=0.90 -Dcoherence.maxSuppressionsPerKloc=8.0"
    Then "target/coherence/report.json" holds a score of at most 1.00

  # ---- refusals ----

  Scenario: Mira's profile with an unknown score mode is refused with exit 4
    Given coherence.json has "score": "median"
    When Mira runs "check --repo . --profile coherence.json --out ../coherence-out"
    Then the exit code is 4
    And stderr contains the lines
      """
      cause: coherence.json: score "median" must be worst or mean
      next: write worst or mean
      """
    And no file is written to "../coherence-out"

  Scenario: The build server's score parameter with an unknown mode fails the build naming the parameter
    Given the root pom runs the "report" goal and then the "check" goal
    When the build server runs "mvn verify -Dcoherence.score=x"
    Then the build fails
    And the Maven build log contains the lines
      """
      cause: coherence.score must be worst or mean
      next: set worst or mean, or remove the parameter
      """
