# Source: wiki/plans/measure-coherence/13-see-the-least-coherent-classes.md
# Provenance: specification (maintainer request: sortable tables, top 10 classes with the lowest coherence)
# Binding: none -- xunit-with-annotations; a test pins a scenario by naming its title
Feature: See the ten least coherent classes, and sort every table

  # A class score is its highest ratio of fan-out, normalized reach or suppressions per 1000 lines to the maximum.

  # ---- the class score ----

  Scenario: A class scores its highest ratio and names the measure behind it
    Given the maxima fan-out 5, reach 0.50 and suppressions 5.00
    And the class Router has fan-out 10, normalized reach 0.25 and no suppressions
    When Mira runs measure
    Then Router has the class score 2.00 from fan-out, 10 > 5

  Scenario: A measure that is off or has no maximum does not count in the class score
    Given the maximum for fan-out is off and the other maxima are 0.50 and 5.00
    And the class Router has fan-out 10 and normalized reach 0.25
    When Mira runs measure
    Then Router has the class score 0.50 from reach

  Scenario: With no maximum set no class gets a score
    Given a profile with no maxima
    When Mira runs measure
    Then index.html says "No class score: no maximum is set"
    And report.json holds an empty worst_classes list

  Scenario: A class that uses two ways of one job is flagged, unless the mix is intentional
    Given the class Store imports both jakarta.persistence and java.sql in the job database
    When Mira runs measure
    Then Store is flagged "mixes ways"
    But with the mix declared intentional in the profile it is not flagged

  Scenario: A class that reaches a class of another way is flagged as crossing ways
    Given the class A uses jpa and calls B through one plain class, and B uses jdbc
    When Mira runs measure
    Then A is flagged "crosses ways"

  # ---- the list ----

  Scenario: The report lists the ten classes with the highest class score, ties by name
    Given twelve classes with distinct class scores and two more tied at the tenth score
    When Mira runs measure
    Then index.html lists ten classes under "Least coherent classes", highest score first
    And of the two tied classes the one first by name is listed

  Scenario: report.json holds the worst classes with their measure, value and maximum
    When Mira runs measure on a repository with maxima
    Then report.json holds worst_classes with name, component, score, measure, value, maximum and both flags

  Scenario: A class in a file that fails to parse is missing from the list
    Given the file Broken.java fails to parse and declares a class with fan-out 20
    When Mira runs measure
    Then Broken is missing from worst_classes and the skipped file is counted as in slice 1

  # ---- sorting ----

  Scenario: Every table sorts by a column, ascending then descending
    When Mira opens index.html and activates the header "Score" of the component table
    Then the rows are ordered by score ascending, and activating it again orders them descending

  Scenario: Numbers sort as numbers and n/a sorts last
    Given the scores 10.00, 9.50, n/a and 0.81
    When Mira sorts by score ascending
    Then the order is 0.81, 9.50, 10.00, n/a

  Scenario: Sorting works by keyboard and announces the order
    When Mira tabs to a header and presses Enter
    Then the table sorts and the header carries aria-sort "ascending"

  Scenario: history.html and validation.html tables sort too
    When Mira opens history.html and validation.html
    Then every table header on them is a sort button

  Scenario: A page loads in the order the report wrote
    When Mira opens index.html
    Then no header carries aria-sort and the rows are in the written order
