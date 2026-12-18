# Source: wiki/plans/measure-coherence.md section 1 "What the user does, step by step" (step 8), "What the user can
#         reach that goes wrong" (validate given another repository's or profile's history), "What is different
#         afterwards"; section 2 "Contracts" (options table, exit codes, validation.json); wiki/plans/measure-coherence/
#         10-learn-which-measures-matter.md
# Provenance: specification
# Binding: none -- xunit-with-annotations; a test pins a scenario by naming its title
Feature: Learn which measures go with costly change in my codebase

  # ---- the run ----

  Scenario: validate writes validation.json and validation.html and sums up the verdicts
    Given Mira ran history with --out ../history on her repository
    When she runs "validate --repo . --profile coherence.json --out ../history"
    Then stdout shows "wrote ../history/validation.json" and "wrote ../history/validation.html"
    And stdout ends with a line of the form "8 measures: <n> supported, <n> weak, <n> unsupported, <n> insufficient data"
    And the four counts in that line are the verdicts across components in validation.json and add up to 8
    And the exit code is 0

  # below the boundary: ReportsTest (D28; the fixture's own verdict counts are not fixed in advance)
  # below the boundary: StatsTest (D27; the coefficients are arithmetic on number lists, not a file of the run)
  Scenario Outline: Spearman and partial Spearman give the documented coefficients
    Given the lists x <x>, y <y> and control z <z>
    When the coefficient "<kind>" is computed
    Then the result is <result>

    Examples:
      | kind     | x                | y                | z                | result                                    |
      | spearman | [1,2,2,3]        | [1,3,2,4]        | none             | 0.9487                                    |
      | partial  | [1,2,3,4,5,6,7,8] | [2,1,4,3,6,5,8,7] | [1,3,2,5,4,7,6,8] | 0.9819 (plain 0.9048)                     |
      | spearman | [1,2,3,4]        | [10,20,30,40]    | none             | 1                                         |
      | spearman | [1,2,3,4]        | [40,30,20,10]    | none             | -1                                        |
      | partial  | [1,2,3]          | [3,1,2]          | [1,3,2]          | no coefficient (n 3 with 1 control)       |

  Scenario: The summary line counts each verdict
    Given the verdicts across components are 2 supported, 1 weak, 4 unsupported and 1 insufficient data
    When the summary of the run is written
    Then the last line reads "8 measures: 2 supported, 1 weak, 4 unsupported, 1 insufficient data"

  Scenario: validate reads history.json from the output folder unless --history names another file
    Given Mira's history.json is in ../history and a second one is in ../old/history.json
    When she runs validate with --out ../history, and then again with --history ../old/history.json
    Then the first run reads ../history/history.json
    And the second run reads ../old/history.json

  Scenario: validation.json and validation.html list all eight measures with their n, rho, interval and rule
    Given Mira ran history and then validate on a fixture repository
    When she opens validation.json and validation.html
    Then both list Size, Degree, Mix, Cross-family reach, Reach, Change spread, Suppressions and Migrations
    And each measure shows its n, its partial rho and its 95% interval for each proxy, and the rule

  Scenario: validation.json holds a verdict for each measure across components and over time
    Given Mira ran history and then validate
    When she opens validation.json
    Then it has the keys schema_version, repository and profile_hash
    And each entry of measures has measure, n, proxies, cross_sectional and longitudinal
    And each proxy has proxy, partial_rho, ci_low and ci_high

  Scenario: A second validate run replaces validation.json and validation.html
    Given Mira's output folder holds validation.json and validation.html from an earlier run
    When she runs validate again
    Then both files are the new ones

  Scenario: Two validate runs on one history write the same files
    Given Mira ran validate once
    When she runs validate again on the same history and repository
    Then validation.json and validation.html are byte-identical to those of the first run, so the fixed seed gives the same intervals

  # ---- what each component is measured by ----

  # below the boundary: ProxiesTest (D27; proxy values per component are not in any file)
  Scenario: A component with 12 touching changes gets churn per 1000 lines per change 33.3333 and fix share 0.3333
    Given component a has 12 changes touching it, 600 changed lines of churn over 1500 lines, and 4 fix subjects
    When Mira runs validate
    Then the proxies used for component a are churn per 1000 lines per change 33.3333 and fix share 0.3333

  # below the boundary: ProxiesTest (D27)
  Scenario Outline: The fix share needs at least 10 changes touching the component
    Given component b has <touching> changes touching it, 3 of them with a fix subject
    When Mira runs validate
    Then the fix share of component b is <fixshare>
    Examples:
      | touching | fixshare                |
      | 3        | not available           |
      | 9        | not available           |
      | 10       | 0.3                     |

  Scenario Outline: The fix share is available only when 60% of all subjects follow Conventional Commits
    Given <share> of the subjects of Mira's repository follow Conventional Commits
    When she runs validate
    Then the proxy "fix share" is <availability>
    Examples:
      | share | availability                                           |
      | 59%   | reported as unavailable, with a reason                 |
      | 60%   | used                                                   |

  # below the boundary: ProxiesTest (D27)
  Scenario Outline: A fix subject is recognised by its Conventional Commits type
    Given a change touching component a has the subject "<subject>"
    When Mira runs validate
    Then that change <counts> as a fix
    Examples:
      | subject                  | counts     |
      | fix: null check          | counts     |
      | Bugfix(orders)!: totals  | counts     |
      | hotfix: rollback         | counts     |
      | feat: add fixtures       | does not count |
      | fixture: add data        | does not count |

  Scenario: A component with no mix row of at least 10 classified types is left out of the mix measure
    Given the repository has 12 components and component c has only layer-and-job rows with fewer than 10 classified types
    When Mira runs validate
    Then validation.json shows n 11 for the measure Mix and n 12 for the measure Size

  # below the boundary: ProxiesTest (D27)
  Scenario: Cross-family reach is the highest share over jobs with at least 10 classified types
    Given component d has job x with 12 classified types and a share of 0.40, and job y with 9 classified types and a share of 0.70
    When Mira runs validate
    Then the value of Cross-family reach for component d is 0.40

  # below the boundary: ProxiesTest (D27)
  Scenario: Migrations are the open plus the stalled switches at HEAD
    Given component e has 1 open and 2 stalled switches at HEAD
    When Mira runs validate
    Then the value of Migrations for component e is 3

  # below the boundary: ValidationTest (gap; D27)
  Scenario: Size is controlled only for the number of touching changes
    Given a measure other than Size and the measure Size
    When Mira runs validate
    Then the measure Size is controlled for the number of touching changes alone
    And every other measure is controlled for log lines and the number of touching changes

  Scenario: A measure that is the same in every component has no variance
    Given every component has the same fan-out p90
    When Mira runs validate
    Then the measure Degree shows no partial rho, no interval and the reason "no variance"
    And its verdict is "insufficient data"

  # ---- the verdicts ----

  # below the boundary: VerdictsTest (D27; the rho values are arranged directly)
  Scenario Outline: The verdict follows the partial rho and the interval of each available proxy
    Given the measure has n <n> components
    And its churn proxy has partial rho <a> with an interval that <ia>
    And its fix-share proxy is <b> with an interval that <ib>
    When Mira runs validate
    Then the verdict across components is "<verdict>"
    Examples:
      | a     | b           | ia         | ib         | n  | verdict                     |
      | 0.45  | 0.10        | excludes 0 | includes 0 | 12 | weak                        |
      | 0.45  | -0.40       | excludes 0 | excludes 0 | 12 | weak                        |
      | -0.45 | -0.40       | excludes 0 | excludes 0 | 12 | contradicted                |
      | 0.10  | 0.05        | includes 0 | includes 0 | 12 | unsupported                 |
      | 0.90  | 0.90        | excludes 0 | excludes 0 | 7  | insufficient data           |
      | 0.90  | 0.90        | excludes 0 | excludes 0 | 8  | supported                   |
      | 0.45  | unavailable | excludes 0 | -          | 12 | supported, based on 1 proxy |
      | 0.45  | 0.40        | is missing | excludes 0 | 12 | weak                        |
      | 0.90  | 0.90        | is missing | is missing | 12 | unsupported                 |

  # below the boundary: LongitudinalTest (D27; pairs are not in any file)
  Scenario: Over time, a rise in a measure is paired with the change cost after it, and four pairs are too few
    Given samples 10, 20 and 30, and four components a, b, c and d
    And their mix at samples 10 and 20 is 0.2 and 0.5, 0.4 and 0.4, 0.1 and 0.3, 0.6 and 0.5
    And their churn proxy over changes 21 to 30 is 50, 20, 40 and 10
    When Mira runs validate
    Then the pairs for Mix are (0.3, 50), (0.0, 20), (0.2, 40) and (-0.1, 10)
    And the verdict over time is "insufficient data", because n is 4

  Scenario: validation.json gives no verdict over time for a measure with four components and three samples
    Given Mira's history has three samples and four components
    When she runs validate
    Then in validation.json the measure Mix has the verdict "insufficient data" over time

  Scenario: The same seed gives the same interval on every run
    Given Mira ran validate on her history
    When she runs validate again
    Then every interval in validation.json is the same as in the first run

  # below the boundary: StatsTest and VerdictsTest (D18, D28; a bootstrap with 99 usable resamples cannot be arranged from a repository)
  Scenario: Fewer than 100 usable resamples give no interval
    Given the churn proxy of a measure has 99 usable bootstrap resamples and a partial rho of 0.45
    And its fix-share proxy has a partial rho of 0.40 with an interval that excludes 0, and n is 12
    When the verdict is decided
    Then the churn proxy has no interval and misses the bar
    And the verdict across components is "weak", not "insufficient data"

  # ---- the report Mira reads ----

  Scenario: validation.html shows the table of verdicts and says it is exploratory
    Given Mira's validation found Mix supported (n 34) and Reach unsupported (n 34)
    When she opens validation.html
    Then it is headed "Which measures go with costly change here (exploratory)"
    And the table has the columns "Measure", "n", "churn/kLOC rho [95%]", "fix share rho [95%]", "Across" and "Over time"
    And a row reads "mix", 34, "0.41 [0.12, 0.65]", "0.36 [0.05, 0.61]", "supported", "weak"
    And a row reads "reach", 34, "0.08 [-0.25, 0.39]", "0.02 [-0.31, 0.33]", "unsupported", "-"

  Scenario: validation.html states the rule, explains partial rho and leaves the decision to Mira
    Given Mira ran validate
    When she opens validation.html
    Then it states the verdict rule word for word
    And it explains partial rho in one plain sentence
    And it says keeping, gating or dropping a measure is her decision
    # TODO: the plan words none of these three texts; the slice test checks only that they are present.

  Scenario: validation.html warns that change spread shares its changes with the proxies
    Given Mira ran validate
    When she opens validation.html
    Then next to Change spread it says the measure shares its input changes with the proxies
    # TODO: wording is not quoted in the plan.

  # ---- the ways it fails ----

  # D8: the pairs are in the table of 0-review-decisions-test-list.md
  Scenario Outline: validate refuses a history file it cannot trust and writes nothing
    Given Mira's history file ../history/history.json is <problem>
    When she runs "validate --repo . --profile coherence.json --out ../history"
    Then the exit code is 4
    And stderr shows "<cause>"
    And stderr shows "<next>"
    And no validation.json and no validation.html is written
    Examples:
      | problem                                        | cause                                                                | next                                               |
      | missing                                        | cause: ../history/history.json not found                             | next: run history first, or pass --history with the file |
      | not valid JSON                                 | cause: ../history/history.json is not valid JSON                     | next: run history again                            |
      | of a schema_version this tool does not read    | cause: ../history/history.json has schema_version 99, expected 1     | next: run history again with the same tool version |
      | made from another repository                   | cause: ../history/history.json was made from another repository      | next: run history again on this repository         |
      | made with another profile (other profile_hash) | cause: ../history/history.json was made with another profile         | next: run history again with this profile          |

  Scenario: validate leaves the repository and an earlier validation untouched when it refuses
    Given Mira's output folder holds validation.json from an earlier run
    And her history file is missing
    When she runs validate
    Then the exit code is 4
    And stderr shows "cause: ../history/history.json not found"
    And stderr shows "next: run history first, or pass --history with the file"
    And the earlier validation.json is unchanged
    And the repository is unchanged

  Scenario: validate ends with exit 5 when the output folder cannot be written and leaves no file
    Given Mira's history file is fine and the file "blocker" is a regular file
    When she runs "validate --repo . --profile coherence.json --out blocker/out"
    Then the exit code is 5
    And stderr shows "cause: cannot write to blocker/out"
    And stderr shows "next: choose an output folder you can write to"
    And no validation.json, no validation.html and no temporary file exists

  Scenario: validate refuses an output folder inside the measured repository
    When Mira runs "validate --repo . --profile coherence.json --out ./out"
    Then stderr shows "cause: --out lies inside the measured repository"
    And stderr shows "next: choose a directory outside it"
    And the exit code is 2

  # D19: validate reads change units up to the newest sample commit of the history, not past it
  Scenario: validate reads the changes up to the newest commit of its history, not a repository that moved on
    Given Mira ran history and validate, then committed 20 more changes
    When she runs validate again on the same history
    Then validation.json and validation.html are byte-identical to those of the first validate run
