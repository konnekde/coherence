# Source: wiki/plans/measure-coherence.md section 1 "What the user does, step by step" (step 7), "What is different
#         afterwards"; section 2 "Contracts" (history options, exit codes), "Data"; section 3 "Seams" (one-way
#         dependencies); wiki/plans/measure-coherence/9-see-changes-spread-wider.md
# Provenance: specification
# Binding: none -- xunit-with-annotations; a test pins a scenario by naming its title
Feature: See whether changes touch more of the codebase over time

  # Fixture commits that create components are changes and are counted (D22); each Given says so.
  # A window's median and p90 are read from history.json and history.html; p90 is the nearest-rank 90th percentile.

  # ---- how wide one change is ----

  Scenario: A change touching two components has a change spread of 2
    Given change 1 of Mira's repository creates one main source in component a and one in component b
    When she runs history with --window 1
    Then the change_spread record for window 1-1 in history.json shows a median of 2

  Scenario: Only lines in main Java sources count as the churn of a change
    Given change 1 creates a/A.java with 20 lines, and a test, a Markdown file and a binary file
    And change 2 adds 10 and deletes 4 lines in a/A.java
    And change 2 also edits 100 lines in the test, the Markdown file and the binary file
    When Mira runs history with --window 1
    Then the record for window 2-2 shows a median of 1 and a churn of 14
    And the record for window 1-1 shows a median of 1 and a churn of 20

  Scenario: A change touching only tests keeps its ordinal but is left out of the windows
    Given change 1 creates a/A.java, change 2 edits only a test file, and changes 3 and 4 each edit a/A.java
    When Mira runs history with --window 3
    Then the record for window 1-3 shows a median of 1, from changes 1 and 3 alone
    And the next record starts at ordinal 4

  Scenario: A change touching only excluded generated sources keeps its ordinal but is left out of the windows
    Given the profile excludes "**/generated/**"
    And change 1 creates a/A.java, change 2 edits only a/generated/G.java, and changes 3 and 4 each edit a/A.java
    When Mira runs history with --window 3
    Then the record for window 1-3 shows a median of 1, from changes 1 and 3 alone
    And the next record starts at ordinal 4

  Scenario: A merged branch that touches three components is one change with a spread of 3
    Given change 1 creates a/A.java and a merge brings a branch of 2 commits that edit a and create b and c
    When Mira runs history with --window 1
    Then history.json has two records and the record for window 2-2 shows a median of 3
    # The merge is change 2; the branch commits get no ordinals of their own.

  Scenario: Renaming a source from one component to another counts both components and no churn
    Given change 1 creates a/X.java with 8 lines and change 2 renames it to b/X.java without other edits
    When Mira runs history with --window 1
    Then the record for window 2-2 shows a median of 2 and a churn of 0
    # TODO: the slice test also expects "renames 1"; no field, column or record named in the slice carries it.

  Scenario: Renaming a source with edits counts the edited lines as churn
    Given change 1 creates a/X.java with 8 lines and change 2 renames it to b/X.java, adding 3 lines and deleting 2
    When Mira runs history with --window 1
    Then the record for window 2-2 shows a median of 2 and a churn of 5

  Scenario: A change touching more components than the outlier limit is flagged and still counted
    Given the profile sets "outlier_components": 20
    And change 1 creates one main source in each of 21 components
    And change 2 edits 20 of them and change 3 edits one of them
    When Mira runs history with --window 3
    Then the record for window 1-3 shows 1 outlier, a median of 20 and a p90 of 21
    # The 21-component creation change is itself the outlier; both it and the 20-component change are counted.

  Scenario: Without outlier_components in the profile the limit is 20 components
    Given the profile has no "outlier_components" and change 1 creates one main source in each of 21 components
    When Mira runs history with --window 1
    Then the record for window 1-1 shows 1 outlier

  # ---- windows ----

  Scenario: Windows of ten changes report the median and p90 spread and a partial last window
    Given Mira's repository has 25 changes: ten of spread 1, then ten of spread 3, then five of spread 2
    And change 1 creates component a and change 11 creates b and c while editing a
    And changes 21 to 25 edit a and b
    When she runs history with --window 10
    Then the first window, changes 1-10, has median 1 and p90 1
    And the second window, changes 11-20, has median 3 and p90 3
    And the third window, changes 21-25, has median 2 and is marked partial

  Scenario: A repository of five changes has one partial window of ten
    Given Mira's repository has 5 changes, the first creating component a
    When she runs history with --window 10
    Then change_spread in history.json has one window, 1 to 5, with "partial": true

  Scenario: Thirty-five one-component changes give three whole windows of median 1 and a partial one
    Given Mira's repository has 35 changes, each touching 1 component, the first creating it
    When she runs history with --every 10 --window 10
    Then the windows 1-10, 11-20 and 21-30 each have median 1
    And the window 31-35 is partial

  Scenario: The window is 100 changes when --window is not given
    Given Mira's repository has 250 changes, each touching 1 component, the first creating it
    When she runs history without --window
    Then the windows are 1-100, 101-200 and 201-250, the last one partial

  # ---- the files ----

  Scenario: history.html shows a "Change spread" table with one row per window
    Given Mira's history of 3964 changes with --window 100 ends with a partial window of 64 changes
    When she opens history.html
    Then the heading reads "Change spread (components a change touched; higher means wider)"
    And the columns are "Changes", "Median", "p90", "Churn" and "Outliers"
    And a row reads "3301-3400", median 1, p90 3, churn "4,210", outliers 0
    And the last row reads "3901-3964", median 3, p90 7, churn "6,880", outliers 1, marked "(partial)"

  Scenario: history.json holds change_spread with a record per window
    Given Mira's history has two whole windows and one partial one
    When she opens history.json
    Then change_spread lists three records with from_ordinal, to_ordinal, median, p90, churn, partial and outliers
    And only the last record has "partial": true

  Scenario: Mira sees that recent work spreads wider than earlier work
    Given Mira's repository has 600 changes whose median spread per window of 100 goes 1, 1, 2, 2, 3, 3
    When she runs history with --window 100 and opens the "Change spread" table in history.html
    Then the rows "1-100" and "101-200" show median 1, "201-300" and "301-400" show 2, "401-500" and "501-600" show 3
    And the first row with a median above 1 is "201-300"

  # ---- the ways it fails ----

  Scenario Outline: history refuses a window that is not a whole number of at least 1
    Given Mira's repository has 30 changes
    When she runs history with --window <value>
    Then the exit code is 2
    And stderr shows "cause: option --window must be a whole number of at least 1"
    And stderr shows "next: pass --window with a number such as 100"
    And no file is written
    # D20: --window abc exits 2 like 0 and -1.
    Examples:
      | value |
      | 0     |
      | -1    |
      | abc   |

  Scenario Outline: A profile with an unusable outlier_components is refused
    Given Mira's profile coherence.json sets "outlier_components" to <value>
    When she runs history
    Then the exit code is 4
    And stderr shows "cause: coherence.json: outlier_components must be a whole number of at least 1"
    And stderr shows "next: write a number such as 20 or remove the field"
    And no file is written
    # D20: outlier_components must be an integer >= 1.
    Examples:
      | value |
      | 0     |
      | -3    |
      | 2.5   |
      | "x"   |

  Scenario: A window in which no change touches main sources has no median
    Given change 1 creates a/A.java and changes 2 to 20 edit only tests
    When Mira runs history with --window 10
    Then the window 11-20 shows "n/a" for median and p90 in history.html and null in history.json
    And its churn is 0
    # Follows the rule of slice 1: a measure with no data is null in the JSON and "n/a" in the HTML.
