# Source: wiki/plans/measure-coherence/14-see-dependency-magnets.md
# Provenance: specification (maintainer request: list the worst fan-out and fan-in classes; fan-in gets a maximum)
# Binding: none -- xunit-with-annotations; a test pins a scenario by naming its title
Feature: See the classes that use the most, and the dependency magnets that most classes use

  # Fan-out: project types a class uses. Fan-in: project types that use it. Uses from outside the project never count.

  # ---- the two lists ----

  Scenario: The report lists the ten classes that use the most classes and the ten used by the most
    Given twelve classes with distinct fan-out and twelve with distinct fan-in
    When Mira runs measure
    Then index.html shows "Uses the most classes" and "Used by the most classes", ten rows each, highest count first

  Scenario: A dependency magnet tops the fan-in list with its count against the maximum
    Given the class Json is used by 64 project classes and the fan-in maximum is 40
    When Mira runs measure
    Then "Used by the most classes" starts with Json and shows "64 > 40"

  Scenario: Ties in a list are broken by class name
    Given two classes used by 5 classes each at the tenth place
    When Mira runs measure
    Then the one first by name is listed

  Scenario: The lists rank by counts even when no maximum is set
    Given a profile with no maxima
    When Mira runs measure
    Then both lists show their ten classes with bare counts and the class score "n/a"

  Scenario: A codebase whose classes use no other project class has empty lists
    Given three classes that use no project class
    When Mira runs measure
    Then both lists say "No class uses another project class"

  Scenario: report.json holds both lists instead of worst_classes
    When Mira runs measure on a repository with maxima
    Then report.json holds most_using and most_used with name, component, count, maximum, score and both flags
    And it holds no worst_classes

  # ---- near and over ----

  Scenario Outline: A figure stands within, near or over its maximum, and the page says it in words
    Given the maximum for suppressions per 1000 lines is 10
    And the component "orders" has <value> suppressions per 1000 lines
    When Mira runs measure and opens index.html
    Then the figure of "orders" and its row are marked <mark>
    And the project score line and the score cell of "orders" carry the same mark, for the score <score> against 1.00
    And the mark has the hidden text <text>
    Examples:
      | value | score | mark   | text                  |
      | 7.9   | 0.79  | none   | none                  |
      | 8.0   | 0.80  | near   | "near the maximum"    |
      | 10.0  | 1.00  | near   | "near the maximum"    |
      | 10.5  | 1.05  | over   | "over the maximum"    |

  Scenario: A figure with no maximum is not marked
    Given the maximum for suppressions per 1000 lines is off
    And the component "orders" has 50.0 suppressions per 1000 lines
    When Mira runs measure and opens index.html
    Then the figure of "orders" and its row carry no mark
    And the score of "orders" is "n/a"

  Scenario Outline: A class count stands against its maximum in the class lists
    Given the fan-out maximum is 5
    And the class "orders.Router" uses <count> project classes
    When Mira runs measure and opens index.html
    Then the row of "orders.Router" is marked <mark> and its value reads "<value>"
    Examples:
      | count | mark | value  |
      | 3     | none | 3 <= 5 |
      | 4     | near | 4 <= 5 |
      | 5     | near | 5 <= 5 |
      | 6     | over | 6 > 5  |

  Scenario: A row takes the mark of its worst cell
    Given the reach figure of "orders" is near its maximum and its fan-out figure is over its maximum
    When Mira runs measure and opens index.html
    Then the Reach row of "orders" is marked over, and its reach cell near and its fan-out cell over

  Scenario: The stylesheet colours near yellow and over red and keeps the words for screen readers
    When Mira runs measure
    Then coherence.css colours "near" yellow and "over" red
    And it hides the notice from the eye and leaves it to screen readers

  # ---- fan-in as a checked measure ----

  Scenario: A component over the fan-in maximum fails the check
    Given the profile sets fan_in_p90 to 2 and a component's fan-in p90 is 3
    When Mira runs check
    Then check exits with code 7 and names "fan-in p90 3 > 2"

  Scenario: A fan-in maximum that is not a number above 0 or off is refused
    Given the profile sets fan_in_p90 to "x"
    When Mira runs measure
    Then measure exits with code 4 and names the invalid maximum fan_in_p90

  Scenario: The Maven check goal fails on the fan-in maximum and passes with it off
    When Mira runs the check goal with -Dcoherence.maxFanInP90=2 on a magnet of fan-in 3
    Then the build fails naming "fan-in p90 3 > 2"
    And with -Dcoherence.maxFanInP90=off the build passes

  Scenario: Fan-in enters the class score
    Given the fan-in maximum is 6 and a class is used by 12 classes and has no other ratio above 1
    When Mira runs measure
    Then its class score is 2.00 from fan-in p90
