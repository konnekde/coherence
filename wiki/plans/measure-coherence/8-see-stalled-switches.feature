# Source: wiki/plans/measure-coherence.md section 1 "What the user does, step by step" (step 7), "What the user can reach
#         that goes wrong" (shallow clone, every history sample failed), "Mock-up"; section 2 "Contracts" (options
#         table, fixed constants, exit codes, "every run replaces the files it wrote last time"), "External systems"
#         (shallow clone, interrupted); wiki/plans/measure-coherence/8-see-stalled-switches.md
# Provenance: specification
# Binding: none -- xunit-with-annotations; a test pins a scenario by naming its title
Feature: See which switches between ways stalled half-way

  # Fixture commits that create components are changes and are counted (D22); a Given with "N changes" counts them.
  # Fixtures set every maximum they rely on (D3). Tests pass the terminal state and a fixed clock (D1).

  # ---- the change axis and the samples ----

  Scenario Outline: history samples every N-th change along the main line and always the newest change
    Given Mira's repository has <changes> changes on its main line
    When she runs history with --every <every>
    Then history.json lists the samples at changes <samples>, each with the sha of that change
    Examples:
      | changes | every | samples      |
      | 35      | 10    | 10, 20, 30, 35 |
      | 30      | 10    | 10, 20, 30   |
      | 4       | 10    | 4            |

  Scenario: A merged branch of three commits counts as one change when history numbers the changes
    Given Mira's main line has 2 commits, then a merge of a branch of 3 commits, then 1 commit
    When she runs history with --every 1
    Then history.json lists the samples at changes 1, 2, 3 and 4
    And change 3 is the merge

  Scenario: history prints its progress and a summary and writes both files
    Given Mira's repository has 30 changes and her profile is coherence.json
    And change 20 deleted every Java source and change 21 brought them back
    And no way changes its share
    And stderr is a terminal and the clock is fixed
    When she runs "history --repo . --profile coherence.json --out ../history --every 10"
    Then stderr shows "3 samples, every 10 changes"
    And stderr then shows one line per sample like "[1/3]  9c01b2e (change #10)  measure  0.0s"
    And each elapsed time matches \d+\.\ds
    And the last of them is like "[3/3] 4f2a9c1 (change #30)  measure  0.0s"
    And stdout shows "wrote ../history/history.json" and "wrote ../history/history.html"
    And stdout ends with "3 samples (2 ok, 1 empty), 0 stalled, 0 open"
    And the exit code is 0
    # TODO: the plan does not word the summary for failed or unreliable samples (only "ok" and "empty" appear).

  # below the boundary: ReportsTest (golden file of a 3964-change history)
  Scenario: The history summary counts ok and empty samples and the stalled and open switches
    Given a history of 40 samples, 39 of them ok and 1 empty, with 3 stalled switches and 2 open ones
    When the summary line is written
    Then stdout ends with "40 samples (39 ok, 1 empty), 3 stalled, 2 open"
    And the first progress line is "[1/40]  9c01b2e (change #100)  measure  3.1s" and the last "[40/40] 4f2a9c1 (change #3964)  measure  2.4s"

  Scenario: history writes no progress lines when stderr is not a terminal
    Given Mira's repository has 30 changes
    And stderr is not a terminal
    When she runs history with --every 10
    Then stderr is empty
    And stdout still shows the "wrote" lines and the summary

  Scenario Outline: A sample that is empty, failed or unreliable is marked in history.json
    Given Mira's repository has 40 changes, with every 10 changes sampled
    And <cause>
    When she runs history with --every 10
    Then the sample at change <ordinal> has status "<status>" and <detail>
    And history exits 0
    Examples:
      | cause                                                       | ordinal | status | detail                                  |
      | change 20 deleted every Java source                         | 20      | empty  | no reason and no reliable flag          |
      | the commit at change 30 cannot be read                      | 30      | failed | the reason git gave                     |
      | 5% of the files at change 40 cannot be parsed               | 40      | ok     | reliable false                          |

  Scenario: history.html lists empty, failed and unreliable samples under "Skipped samples"
    Given Mira's history has an empty sample at change 20, a failed sample at change 30 and an unreliable one at change 40
    When she opens history.html
    Then the section "Skipped samples" names change 20, change 30 with its reason, and change 40

  Scenario: A shallow clone of five changes makes history warn and record shallow true
    Given Mira's build server cloned the repository with --depth 5 from a file:// URL
    When she runs history with --every 100
    Then stderr shows "warning: shallow clone; history sees only the last 5 changes"
    And history.json has "shallow": true
    And the exit code is 0

  # ---- migrations: open, stalled, stable plurality, birth ----

  Scenario: A way that stopped moving inside the band is stalled since the first quiet sample
    Given the share of jdbc in orders, job database, is 60, 45, 30, 29, 31 and 30 percent at samples 1 to 6
    When Mira runs history
    Then history.json holds a migration for jdbc in orders at patience 3 with state "stalled"
    And its since_ordinal is that of sample 4 and its since_commit the sha of sample 4
    And its shares are 60, 45, 30, 29, 31 and 30

  # below the boundary: MigrationsTest (a per-sample state is not in any file)
  Scenario: A way is open at each sample whose last three deltas hold a move of 5 points
    Given the share of jdbc in orders, job database, is 60, 45, 30, 29, 31 and 30 percent at samples 1 to 6
    When the migrations are computed
    Then jdbc in orders is open at samples 2, 3, 4 and 5
    And it is not open at sample 6

  Scenario: A way that still moves is open
    Given the share of jdbc in orders, job database, is 40, 50 and 60 percent at samples 1 to 3
    When Mira runs history
    Then history.json shows the migration for jdbc in orders at patience 3 with state "open"

  Scenario: A way that stays inside the band without ever moving is a stable plurality
    Given the share of jdbc in orders, job database, is 40, 38, 41 and 40 percent at samples 1 to 4
    When Mira runs history
    Then history.json shows the migration for jdbc in orders at patience 3 with state "stable plurality"
    And it is neither open nor stalled

  Scenario: A way that fell out of the band is neither open nor stalled at the end
    Given the share of jdbc in orders, job database, is 40, 20 and 5 percent at samples 1 to 3
    When Mira runs history
    Then history.json shows no open and no stalled migration for jdbc in orders at patience 3

  Scenario Outline: A way is stalled only while it sits strictly inside the 10 to 90 percent band
    Given the share of jdbc in orders, job database, is <s1>, <s2>, then <e> percent four times
    When Mira runs history
    Then history.json shows the migration for jdbc in orders as <outcome> at patience 3
    Examples:
      | s1 | s2 | e    | outcome     |
      | 30 | 20 | 10   | not stalled |
      | 30 | 20 | 10.1 | stalled     |
      | 70 | 80 | 90   | not stalled |
      | 70 | 80 | 89.9 | stalled     |

  Scenario: Two samples are too few for a stalled switch at patience 3
    Given the share of jdbc in orders, job database, is 60 and 40 percent at samples 1 and 2
    When Mira runs history
    Then history.json shows no stalled migration at patience 3

  Scenario: Three ways of one job are judged each on its own, two stalled and one pinned at 10 percent
    Given the job json in billing has the ways jackson, jsonp and generated
    And jackson is 40, 50, 60, 60, 60, 60 percent, jsonp is 50, 40, 30, 30, 30, 30 and generated is 10 throughout
    When Mira runs history
    Then history.json shows jackson as stalled since sample 4
    And history.json shows jsonp as stalled since sample 4
    And history.json shows generated as neither stalled nor open

  Scenario: The report holds each switch at patience 2, 3 and 5
    Given the share of jdbc in orders, job database, is 60, 45, 30, 29, 31 and 30 percent at samples 1 to 6
    When Mira runs history
    Then history.json holds a migration record for jdbc in orders at patience 2, at 3 and at 5
    And at patience 2 it is stalled since sample 4
    And at patience 3 it is stalled since sample 4
    And at patience 5 it is not stalled
    # D23: "since" is the first sample of the quiet run and the same at every patience; stalled needs
    # at least `patience` quiet deltas, and this series has three.

  Scenario: An empty sample is bridged when a way's quiet stretch is counted
    Given the share of jdbc in orders, job database, is 60, 45, 30, then an empty sample, then 29, 31 and 30 percent
    When Mira runs history
    Then history.json shows jdbc in orders as stalled at patience 3
    And its since_commit is the sha of the sample at 29 percent
    And its shares are 60, 45, 30, 29, 31 and 30

  Scenario: A failed or unreliable sample is left out of the migration windows too
    Given the share of jdbc in orders, job database, is 60, 45, 30, 29, 31 and 30 percent at six ok samples
    And a failed sample sits between the samples at 30 and 29 percent
    And an unreliable sample showing 80 percent sits between the samples at 31 and 30 percent
    When Mira runs history
    Then history.json shows jdbc in orders as stalled at patience 3, since the sample at 29 percent
    And its shares are 60, 45, 30, 29, 31 and 30, without the 80

  Scenario: The first sample in which a way appears in a component is recorded as its birth
    Given the way jpa first appears in orders, job database, at the third sample, change 30
    When Mira runs history
    Then history.json has a birth for jpa in orders, job database, at change 30 with the sha of that change
    # D22: the change that creates a component is itself a change and is counted.

  # ---- the report files ----

  Scenario: history.json holds the samples, the migrations and the births
    Given Mira's history has 3 samples, one stalled switch and one birth
    When she opens history.json
    Then it has the keys schema_version, repository, profile_hash, shallow, samples, migrations and births
    And each sample has ordinal, commit, status, reason, reliable and score
    And each migration has patience, component, concern, family, state, since_ordinal, since_commit and shares
    And each birth has component, concern, family, ordinal and commit

  Scenario: history.html lists the stalled switch with its change number, its share and the patiences it also holds at
    Given the share of jdbc in orders, job database, is 60, 45, 30, 29, 31, 30, 30 and 30 percent at samples 1 to 8
    And sample 4 is change 2100 and the last sample is change 4200, with --every 525
    And the share of jsonp in billing, job json, is 25, 35 and 45 percent at the last three samples
    When Mira opens history.html
    Then the list "Migrations (patience 3)" has a row like "orders / database / jdbc   stalled since change #2100   30%  also at 2, 5"
    And an open switch shows a row like "billing / json / jsonp   open   45%  also at 2"
    # D23: five quiet deltas end at sample 8, so the switch is stalled since sample 4 at patience 2, 3 and 5 alike.
    # TODO: the plan's mock-up shows "also at 2" for an open row; an open switch does not depend on patience in the rules above.

  Scenario: history.html shows a project score row and one trend column per sample
    Given Mira's profile sets maxima and her history has 3 samples
    When she opens history.html
    Then a row shows the project score, worst and mean, for each sample
    And each component has a trend row with one column per sample

  Scenario: Two history runs on one commit and one profile write the same files
    Given Mira ran history on a commit and a profile
    When she runs history again on the same commit and profile
    Then history.json and history.html are byte-identical to those of the first run
    # D2 covers report.json and index.html; the plan gives history.json no generated_at.
    # TODO: if history.json gets a generated_at, this reads "identical apart from generated_at".

  Scenario: A second history run replaces its two files and leaves other files alone
    Given Mira's output folder holds an older history.json and history.html and an unrelated file
    When she runs history again
    Then history.json and history.html are the new ones
    And the unrelated file is untouched

  # ---- the ways it fails ----

  Scenario: history refuses an output folder inside the measured repository
    Given Mira's repository is in "."
    When she runs "history --repo . --profile coherence.json --out ./history"
    Then stderr shows "cause: --out lies inside the measured repository"
    And stderr shows "next: choose a directory outside it"
    And the exit code is 2
    And no file is written

  Scenario Outline: history refuses an --every that is not a whole number of at least 1
    When Mira runs history with --every <value>
    Then the exit code is 2
    And stderr shows "cause: option --every must be a whole number of at least 1"
    And stderr shows "next: pass --every with a number such as 100"
    And no file is written
    # D20: --every -5 exits 2 like 0 and abc.
    Examples:
      | value |
      | 0     |
      | -5    |
      | abc   |

  Scenario Outline: history reports the same exit code as measure for an unusable repository or profile
    When Mira runs history with <input>
    Then the exit code is <exit>
    And stderr shows "cause: <cause>"
    And stderr shows "next: <next>"
    And no file is written
    # <path> is the --repo folder as given; <revision> the --rev as given.
    Examples:
      | input                        | exit | cause                                              | next                                                    |
      | --repo set to a plain folder | 3    | <path> is not a git repository                     | pass --repo with the folder of a git repository         |
      | an unknown --rev             | 3    | revision <revision> is not a commit in <path>      | name a branch, tag or commit that exists                |
      | a missing profile file       | 4    | profile file <path> not found                      | pass --profile with an existing file                    |
      | no --profile                 | 2    | option --profile is missing                        | pass --profile with the path of your coherence.json     |
      | no --out                     | 2    | option --out is missing                            | pass --out with a directory outside the repository      |

  Scenario: history exits 3 and writes nothing when git fails while reading the change log
    Given Mira's environment runs a git that fails on "git log" and prints an error
    When she runs history
    Then the exit code is 3
    And stderr shows "cause: git failed: " followed by the git log command and the error git printed
    And stderr shows "next: check the repository with git fsck"
    And no file is written

  Scenario: history exits 3 when no sample has Java sources
    Given Mira's repository has 30 changes and none of them holds a Java source
    When she runs history with --every 10
    Then the exit code is 3
    And stderr shows "cause: no Java sources in any sample"
    And stderr shows "next: name the folders that hold your code in the scan section of the profile"
    And no file is written

  Scenario: history exits 5 and leaves no file when its output folder cannot be written
    Given Mira's --out lies under a path whose parent is a regular file
    When she runs history
    Then the exit code is 5
    And stderr shows "cause: cannot write to <out>"
    And stderr shows "next: choose an output folder you can write to"
    And no history.json, no history.html and no temporary file is left
    # <out> is the --out as given (D4).

  Scenario: history exits 6 and writes nothing when every sample failed
    Given Mira's repository has 30 changes and every sampled commit fails to measure
    When she runs history with --every 10
    Then the exit code is 6
    And stderr shows "cause: all 3 samples failed to measure"
    And stderr shows "next: run measure on the newest commit to see the error"
    And no file is written

  Scenario: history --strict exits 6 and writes nothing when one sample is unreliable
    Given Mira's repository has 40 changes and 5% of the files at change 40 cannot be parsed
    When Mira runs history with --every 10 --strict
    Then the exit code is 6
    And stderr shows "cause: 1 of 4 samples are not reliable and --strict is set"
    And stderr shows "next: fix or exclude the unreadable files, or run without --strict"
    And no history.json and no history.html is written

  Scenario: Ctrl-C at sample 5 stops history and leaves nothing behind
    Given Mira's history run has reached sample 5 and her environment signals the interrupt (D1)
    When the run is interrupted
    Then the exit code is 130
    And stderr shows "cause: interrupted"
    And stderr shows "next: run the command again"
    And no history.json, no history.html and no temporary file is left in the output folder

  Scenario: history leaves the measured repository exactly as it was
    Given Mira's repository has an uncommitted file
    When she runs history
    Then the working tree, the index and HEAD are unchanged
