# Source: wiki/plans/measure-coherence.md section 1 "What the user does, step by step" (step 3), "What the user can
#         reach that goes wrong"; section 3 "Signatures";
#         wiki/plans/measure-coherence/2-see-suppressions-pile-up.md
# Provenance: specification
# Binding: none -- xunit-with-annotations; a test pins a scenario by naming its title
Feature: See where rule suppressions pile up

  Scenario: A 1000-line component with 2 SuppressWarnings values, one NOPMD and one CHECKSTYLE:OFF has 4.0 suppressions per 1000 lines
    Given Mira's profile lists the markers "SuppressWarnings", "NOPMD" and "CHECKSTYLE:OFF"
    And the component "orders" has 1000 lines with:
      | in the code                                    |
      | @SuppressWarnings({"unchecked","rawtypes"})    |
      | one comment "// NOPMD"                         |
      | a pair "// CHECKSTYLE:OFF" and "// CHECKSTYLE:ON" |
    When she runs measure
    Then report.json gives "orders" the suppressions per_kloc 4.0
    And its by_kind is suppress_warnings 2, nopmd 1 and checkstyle_off 1

  Scenario: A marker word in a string literal or a text block is not counted as a suppression
    Given a type has the line String s = "NOPMD"; // NOPMD and a text block that contains NOPMD
    When Mira runs measure
    Then by_kind gives nopmd exactly 1

  Scenario Outline: A comment marker is counted in a line comment, a block comment and a Javadoc comment
    Given a type has the marker "NOPMD" in <comment>
    When Mira runs measure
    Then by_kind gives nopmd 1
    Examples:
      | comment                |
      | a line comment         |
      | a block comment        |
      | a Javadoc comment      |

  Scenario: A fully qualified SuppressWarnings annotation counts as one suppression
    Given a type carries @java.lang.SuppressWarnings("x")
    When Mira runs measure
    Then by_kind gives suppress_warnings 1

  # below the boundary: SuppressionDensityTest and ReportsTest (D28: a component of 0 lines cannot be arranged end to end)
  Scenario: A component with 0 lines shows n/a for suppressions per 1000 lines
    Given a component has 0 lines
    When Mira runs measure
    Then report.json gives per_kloc null
    And index.html shows "n/a", not 0, for that component

  Scenario: Without a suppressions list in the profile only SuppressWarnings is counted
    Given Mira's profile has no "suppressions" list
    And a type carries @SuppressWarnings("unchecked") and a comment "// NOPMD"
    When she runs measure
    Then by_kind gives suppress_warnings 1 and no nopmd

  Scenario: Mira's profile list decides which comment markers are counted
    Given Mira's profile lists "SuppressWarnings" and "NOPMD" only
    And a type has "// NOPMD" and "// CHECKSTYLE:OFF"
    When she runs measure
    Then by_kind gives nopmd 1 and no checkstyle_off

  Scenario: An empty marker in the suppressions list is refused with exit 4
    Given Mira's profile lists the markers "SuppressWarnings" and ""
    When she runs measure
    Then the exit code is 4
    And stderr is
      """
      cause: coherence.json: the suppressions list has an empty marker
      next: remove the marker or give it a name
      """
    And no file is written

  Scenario: The Suppressions section lists the component with the most suppressions per 1000 lines first
    Given "billing" has 7.50 suppressions per 1000 lines and "orders" has 4.00, each with at least 5 types
    When Mira opens index.html
    Then the section "Suppressions per 1000 lines (higher means more exceptions to the codebase's own rules)" lists "billing" before "orders"
    And "billing" shows its counts by kind, for example "suppress_warnings 11  nopmd 3  checkstyle_off 1"

  Scenario: A component with fewer than 5 types is left out of the Suppressions ranking
    Given "tiny" has 4 types and 20.00 suppressions per 1000 lines
    When Mira opens index.html
    Then the Suppressions section does not list "tiny"
    And the component table still shows its "Suppr/kLOC" value

  Scenario: The component table gains a Suppr/kLOC column
    When Mira opens index.html
    Then the component table has the column "Suppr/kLOC" with each component's suppressions per 1000 lines

  Scenario: Counting suppressions leaves the paradigm mix figures and the ranking unchanged
    Given Mira measured a repository before suppressions were counted
    When she measures it again with the suppressions list
    Then the paradigm mix figures and the ranking are the same as before
