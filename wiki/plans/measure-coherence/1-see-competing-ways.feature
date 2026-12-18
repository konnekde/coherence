# Source: wiki/plans/measure-coherence.md section 1 "What the user does, step by step" (steps 1-3), "What the user can
#         reach that goes wrong", "Mock-up"; section 2 "Flow", "Contracts", "Data", "External systems";
#         wiki/plans/measure-coherence/1-see-competing-ways.md
# Provenance: specification
# Binding: none -- xunit-with-annotations; a test pins a scenario by naming its title
Feature: See where my code does one job in competing ways

  # ---- the run ----
  # Golden files and generated_at use the fixed clock 2026-12-17T00:00:00Z (D2).
  # The git executable, the terminal and the interrupt signal are arranged through the environment seam (D1).

  Scenario: Mira measures a two-type repository and finds report.json and index.html in the output folder
    Given Mira's repository has one commit with 2 Java types in the component "orders" and a valid profile "coherence.json"
    When she runs "measure --repo . --profile coherence.json --out ../coherence-out"
    Then the exit code is 0
    And stdout lists "wrote ../coherence-out/report.json" and "wrote ../coherence-out/index.html"
    And report.json lists the component "com.acme.shop.modules.orders" with 2 types
    And index.html shows a row for "orders"

  Scenario Outline: Mira reads from the summary whether the measurement is reliable
    Given a repository of 2 components and 100 Java files of which <skipped> cannot be read
    When Mira runs measure
    Then the last line of stdout is "<line>"
    And report.json says reliable is <flag>
    Examples:
      | skipped | line                                                | flag  |
      | 2       | 2 components, 100 files, 2 skipped (2.0%), reliable     | true  |
      | 3       | 2 components, 100 files, 3 skipped (3.0%), not reliable | false |

  Scenario: Mira runs measure with --strict on a repository where 3 of 100 files are unreadable and nothing is written
    Given a repository of 100 Java files of which 3 cannot be read
    When Mira runs measure with "--strict"
    Then the exit code is 6
    And the output folder holds no report.json and no index.html
    And stderr reads "cause: 3 of 100 files cannot be read and --strict is set"
    And stderr reads "next: fix or exclude the unreadable files, or run without --strict"

  Scenario: The run reads only the committed HEAD and leaves the repository as it was
    Given HEAD holds 3 types, and the working tree also has an uncommitted extra type, an untracked type and an ignored folder
    When Mira runs measure
    Then report.json lists 3 types
    And git status with ignored files and HEAD are the same as before the run
    And no temporary directory is left behind

  Scenario: A file marked export-ignore in the git attributes is still measured
    Given a type in the repository is marked export-ignore
    When Mira runs measure
    Then report.json counts that type

  Scenario Outline: Mira measures an older commit named by a relative revision, a tag or a short sha
    Given the repository has two commits and a tag on the first
    When Mira runs measure with "--rev <revision>"
    Then the exit code is 0
    And report.json names the full sha of the first commit
    Examples:
      | revision    |
      | HEAD~1      |
      | the tag     |
      | a short sha |

  Scenario Outline: Mira names a revision that is no commit and the run exits 3
    When Mira runs measure with "--repo ." and "--rev <revision>"
    Then the exit code is 3
    And stderr reads "cause: revision <revision> is not a commit in ."
    And stderr reads "next: name a branch, tag or commit that exists"
    And <effect>
    Examples:
      | revision         | effect                             |
      | does-not-exist   | no file is written                 |
      | --output=<tmp>/x | the file "<tmp>/x" is not created  |
      | HEAD^{tree}      | no file is written                 |

  Scenario: A damaged repository ends the run with exit 3 and the git command with its error output
    Given the repository's object store is damaged so that git fails
    When Mira runs measure
    Then the exit code is 3
    And stderr has a line starting with "cause: git failed: git " that ends with git's error output
    And stderr reads "next: check the repository with git fsck"

  Scenario: A git that prints output the tool cannot read ends the run with exit 1
    Given the git on the PATH is a script that prints garbage
    When Mira runs measure
    Then the exit code is 1
    And stderr has a line starting with "cause: cannot read the output of git "
    And stderr reads "next: check that the git on the PATH is a regular git"

  Scenario: Without git on the PATH the run exits 3 and says so
    Given git is not on the PATH
    When Mira runs measure
    Then the exit code is 3
    And stderr reads "cause: git not found"
    And stderr reads "next: install git or add it to the PATH"

  Scenario: Mira puts the output folder inside the measured repository and is told where to put it
    When she runs measure with "--out" pointing inside the repository
    Then the exit code is 2
    And stderr reads "cause: --out lies inside the measured repository"
    And stderr reads "next: choose a directory outside it"
    And no file is written

  Scenario Outline: Mira's mistake in the command line or the repository ends the run with the exit code and cause the plan names
    When Mira runs measure and <situation>
    Then the exit code is <code>
    And stderr reads "<cause>"
    And stderr reads "<next>"
    And no file is written
    Examples:
      | situation                                       | code | cause                                          | next                                                       |
      | leaves out --profile                            | 2    | cause: option --profile is missing             | next: pass --profile with the path of your coherence.json  |
      | leaves out --out                                | 2    | cause: option --out is missing                 | next: pass --out with a directory outside the repository   |
      | gives --repo ../nowhere, a missing folder       | 3    | cause: repository folder ../nowhere does not exist | next: pass --repo with the folder of a git repository |
      | gives --repo plain, a folder without git        | 3    | cause: plain is not a git repository           | next: pass --repo with the folder of a git repository      |
      | gives --rev nope, an unknown revision           | 3    | cause: revision nope is not a commit in .      | next: name a branch, tag or commit that exists             |
      | gives --repo empty, a repository with no commit | 3    | cause: repository empty has no commit          | next: commit something or name another repository          |
      | gives --profile missing.json, a missing file    | 4    | cause: profile file missing.json not found     | next: pass --profile with an existing file                 |

  Scenario Outline: Mira mistypes a command or an option and the run exits 2
    When Mira runs "<arguments>"
    Then the exit code is 2
    And stderr reads "<cause>"
    And stderr reads "<next>"
    And no file is written
    Examples:
      | arguments                                                   | cause                          | next                                  |
      | frobnicate --repo .                                         | cause: unknown command frobnicate | next: run --help to list the commands |
      | measure --repo . --profile coherence.json --out ../o --verbose | cause: unknown option --verbose | next: run --help to list the options  |

  Scenario: A usage error wins over a repository problem
    When Mira runs measure with "--repo ../nowhere" and no "--profile"
    Then the exit code is 2
    And stderr reads "cause: option --profile is missing"
    And git was not called

  Scenario: A repository with no Java sources lists the source roots that were searched
    Given the profile names the source root "src/main/java" and the repository has no Java file there
    When Mira runs measure
    Then the exit code is 3
    And stderr reads "cause: no Java sources under the source roots src/main/java"
    And stderr reads "next: name the folders that hold your code in the scan section of the profile"
    And no file is written

  Scenario Outline: Progress lines appear on stderr only when stderr is a terminal
    When Mira runs measure with stderr <stderr>
    Then stderr <progress>
    And the summary is on stdout
    Examples:
      | stderr          | progress                                                  |
      | a terminal      | shows the phases "[read]", "[parse]" and "[measure]" with elapsed time |
      | not a terminal  | has no progress line                                      |

  Scenario: Interrupting the run exits 130 and leaves no file
    Given a run is in progress
    When Mira presses Ctrl-C
    Then the exit code is 130
    And stderr reads "cause: interrupted"
    And stderr reads "next: run the command again"
    And the output folder holds no report file and no temporary file

  Scenario: An output folder that cannot be written ends the run with exit 5 and leaves no file
    Given "--out" names "notes.txt/out" and "notes.txt" is a regular file
    When Mira runs measure
    Then the exit code is 5
    And stderr reads "cause: cannot write to notes.txt/out"
    And stderr reads "next: choose an output folder you can write to"
    And no report file and no temporary file is left

  # below the boundary: ReportsTest (a failure while writing the second file cannot be arranged end to end, D28)
  Scenario: A failure while writing index.html leaves neither new file nor a temporary file
    Given the output folder holds report.json and index.html of an earlier run
    And writing index.html fails
    When the reports are written
    Then report.json and index.html are still the earlier run's, byte for byte
    And no temporary file is left

  Scenario: A second run replaces both report files, keeps unrelated files and removes a stale temporary file
    Given the output folder holds report.json and index.html from an earlier run, an unrelated notes.txt and a stale temporary file
    When Mira runs measure again
    Then report.json and index.html are the new run's
    And notes.txt is untouched
    And the stale temporary file is gone

  Scenario: Two runs on one commit and profile give files that differ only in generated_at
    Given the clock reads 2026-12-17T00:00:00Z for the first run and 2026-12-18T00:00:00Z for the second
    When Mira runs measure twice on the same commit with the same profile
    Then report.json differs only in "generated_at"
    And index.html differs only in the generation time it shows
    And two runs with the clock at 2026-12-17T00:00:00Z give byte-identical files

  Scenario: The commands in the README run as written
    Given the README shows the measure commands and the profile format
    When Mira runs each shown command against the example repository
    Then each runs with the exit code the README states

  Scenario: The build server runs the shaded jar with --help and it exits 0
    Given the build server has built coherence-cli
    When it runs "java -jar coherence-cli-0.1.0-all.jar --help"
    Then the exit code is 0

  Scenario: A class reaching into another module's internal package fails the build
    Given a class in one module uses a class in another module's internal package
    When the build server runs "mvn verify"
    Then the build fails on the module layout rules

  # ---- the profile ----

  Scenario Outline: Mira's profile is rejected with exit 4 naming what is at fault
    Given Mira's profile has <mistake>
    When she runs measure
    Then the exit code is 4
    And stderr reads "<cause>"
    And stderr reads "<next>"
    And no file is written
    Examples:
      | mistake                                                          | cause                                                                                          | next                                                  |
      | malformed JSON, a comma missing at line 3 column 7               | cause: coherence.json line 3 column 7: malformed JSON                                          | next: fix the JSON at that place                      |
      | an unknown section "colours"                                     | cause: coherence.json: unknown section "colours"                                               | next: remove the section or use one the profile format knows |
      | an unknown field "colour" in the way "jpa"                       | cause: coherence.json: way "jpa" has the unknown field "colour"                                | next: remove the field                                |
      | an empty import_prefix in the way "jpa"                          | cause: coherence.json: way "jpa" has an empty import_prefix                                    | next: give it a prefix or remove the matcher          |
      | the import_prefix "java.sql" in the ways "jdbc" and "sql" of the job "database" | cause: coherence.json: job "database" has the import_prefix "java.sql" in the ways "jdbc" and "sql" | next: keep the prefix in one way of the job |
      | a job "database" whose ways have no matcher                      | cause: coherence.json: no way of job "database" has a matcher                                  | next: give at least one way of the job a matcher      |
      | the way "jpa" without a rationale                                | cause: coherence.json: way "jpa" has no rationale                                              | next: write why the way exists                        |

  Scenario: The same import prefix in two different jobs is accepted
    Given the profile uses the import prefix "java.sql" in a way of the job "database" and a way of the job "reporting"
    When Mira runs measure
    Then the exit code is 0

  # ---- what a file is: size, module, component, layer ----

  Scenario: A component of 2 top-level types in files of 25 and 15 lines is reported with 2 types and 40 lines
    Given one of the two types has a nested class
    When Mira runs measure
    Then report.json gives the component the size types 2 and lines 40

  Scenario Outline: Modern Java syntax is measured and not skipped
    Given a file uses <syntax>
    When Mira runs measure
    Then the file is counted and listed nowhere in "skipped"
    Examples:
      | syntax          |
      | a record        |
      | a sealed interface |
      | a pattern switch |
      | a text block    |

  Scenario Outline: A file that cannot be parsed is listed as skipped with its reason
    Given a file with <defect>
    When Mira runs measure
    Then report.json lists that file in "skipped" with a reason
    And the summary counts it among the skipped files
    Examples:
      | defect         |
      | a syntax error |
      | 0 bytes        |

  Scenario: A file belongs to the module of the nearest pom.xml above it
    Given a pom.xml at the root of a module and another in a folder below it
    When Mira runs measure
    Then a file in the lower folder belongs to the lower pom's module

  Scenario: A file with no pom.xml above it is skipped with the reason no module
    Given a Java file with no pom.xml in any folder above it
    When Mira runs measure
    Then report.json lists the file in "skipped" with the reason "no module"

  Scenario: The same package name in two modules gives two component rows
    Given the modules "m1" and "m2" both have a package "c"
    When Mira runs measure
    Then report.json has one component row for "c" in "m1" and one in "m2"

  Scenario: Exclusion globs and excluded modules leave out exactly the named files
    Given the profile excludes "**/generated/**" and the module "api-client"
    When Mira runs measure
    Then no file under a generated folder and no file of "api-client" is measured
    And every other file is measured
    And index.html names both exclusions in its header

  Scenario: A file the profile excludes that cannot be read is never counted as skipped
    Given the profile excludes "**/generated/**"
    And a file under a generated folder cannot be parsed
    When Mira runs measure
    Then "skipped" in report.json does not list that file
    And the skipped files count in the header does not count it
    # The names of excluded types stay known to the resolution of slice 5: known, not measured.

  Scenario Outline: A file's path decides its component and its layer
    Given the profile maps the segment "db" to the layer "db" and folds the segment "internal"
    When Mira runs measure
    Then the file "<path>" belongs to the component "<component>" and the layer "<layer>"
    Examples:
      | path                                 | component | layer    |
      | .../orders/db/internal/Repo.java     | orders    | db       |
      | .../orders/web/Ctl.java              | orders    | unmapped |

  Scenario: A component in a configured group carries the group name in report.json
    Given the profile puts "com.acme.shop.legacy" in the group "LEGACY"
    When Mira runs measure
    Then report.json gives the legacy component the group "LEGACY" and other components the group null

  # ---- the measure: competing ways ----

  Scenario: A layer with 8 types on jpa and 2 on jdbc has shares 0.8 and 0.2 and normalized entropy 0.7219
    When Mira runs measure
    Then the mix row has the shares jpa 0.8 and jdbc 0.2
    And its entropy_bits is 0.7219, its effective_families 1.6494 and its normalized_entropy 0.7219, each within 0.0005

  Scenario Outline: The entropy of a layer follows its shares
    Given the ways of a layer have the shares <shares>
    Then entropy_bits is <bits>
    Examples:
      | shares        | bits   |
      | 0.8 and 0.2   | 0.7219 |
      | 1.0           | 0      |
      | 0.5 and 0.5   | 1      |

  Scenario: A type that uses both ways is a mixing point and counts toward both
    Given 7 types use jpa, 2 use jdbc and 1 uses both
    When Mira runs measure
    Then the counts are 8 for jpa and 3 for jdbc
    And the shares are 8/11 and 3/11
    And the mix row lists the type that uses both as a mixing point

  Scenario Outline: A way is present or below the floor by how many types use it
    Given a layer where <jpa> types use jpa and <jdbc> use jdbc
    When Mira runs measure
    Then jdbc is <state>
    And the normalized entropy is <entropy>
    Examples:
      | jpa | jdbc | state       | entropy |
      | 40  | 1    | below floor | null    |
      | 18  | 2    | present     | 0.4690  |
      | 39  | 2    | below floor | null    |
      | 38  | 2    | present     | 0.2864  |

  Scenario: A way used outside its allowed layers is reported as out-of-role usage and not mixed in
    Given jdbc is allowed only in the layer "db" and a type in the layer "http" uses it
    When Mira runs measure
    Then the layer "http" lists the way under out-of-role usage
    And the layer's shares do not count it

  Scenario: A layer where no type is classified has no ways and no entropy
    Given no type of a layer uses any way
    When Mira runs measure
    Then the mix row has no ways and entropy_bits null

  Scenario: A component of 20 types of which 5 use a way has coverage 0.25
    When Mira runs measure
    Then the mix row has coverage 0.25

  Scenario Outline: Each matcher kind recognises its way and misses what it should miss
    Given the way "jpa" is matched by <matcher>
    And a type <type>
    When Mira runs measure
    Then the type <outcome> the way "jpa"
    Examples:
      | matcher                                | type                                          | outcome          |
      | import_prefix "jakarta.persistence"    | imports jakarta.persistence.Entity            | uses             |
      | import_prefix "jakarta.persistence"    | imports jakarta.persistenceX.Entity           | does not use     |
      | import_prefix "jakarta.persistence"    | imports jakarta.persistence.*                 | uses             |
      | annotation "Entity"                    | carries @Entity                               | uses             |
      | path_glob "**/db/**"                   | lies in a folder db                           | uses             |
      | method_call "Thread.ofVirtual"         | calls Thread.ofVirtual() as written           | uses             |
      | method_call "Thread.ofVirtual"         | calls it through a variable declared as Thread | uses            |

  Scenario: The longest matching prefix decides which way a type uses
    Given the way "jpa" has the prefix "jakarta.persistence" and the way "hibernate" has "jakarta.persistence.criteria"
    And a type imports jakarta.persistence.criteria.Root
    When Mira runs measure
    Then the type uses "hibernate" and not "jpa"

  Scenario: An intended mix is reported but left out of the ranking
    Given the profile lists the component "reports" with the ways jpa and jdbc as intentional
    When Mira runs measure
    Then report.json marks that mix row intentional
    And the "Where competing ways mix" list leaves it out

  Scenario: Adding a second way to a layer raises its normalized entropy
    Given a layer where all 10 types use jpa
    When 3 of them are changed to use jdbc as well and Mira measures again
    Then entropy_bits was 0 before and is above 0 now

  Scenario: A measure with no data shows n/a in index.html and null in report.json
    Given a layer where no type is classified
    When Mira runs measure
    Then index.html shows "n/a" for its entropy, not 0
    And report.json holds null
    And the layer is left out of the ranking

  Scenario: report.json has sorted keys and rounds numbers to 4 decimals
    When Mira runs measure
    Then every object in report.json lists its keys in sorted order
    And no number has more than 4 decimals

  # ---- the report: ranking and index.html ----

  Scenario: Places are ranked by normalized entropy with ties by name and small layers left out
    Given the layers b (5 types, 0.8), a (6 types, 0.8), c (5 types, 0.4) and d (4 types, 0.9)
    When Mira opens index.html
    Then "Where competing ways mix" lists a, b, c in that order
    And d is not listed

  Scenario: A layer with a single present way is not ranked
    Given a layer of 8 types of which every classified type uses jpa
    When Mira opens index.html
    Then the layer is not in "Where competing ways mix"

  Scenario: Mira finds jpa and jdbc side by side in the ranked list with their shares
    Given the layer "db" of "orders" has 8 types on jpa and 2 on jdbc
    When Mira opens index.html
    Then "Where competing ways mix (worst first)" names "orders", "db" and the job "database"
    And the row shows "jpa 80% jdbc 20%" and 0.72

  Scenario: index.html opens with a header naming repository, commit, profile, exclusions and skipped files
    Given 3 of 1000 files were skipped
    And 3.1% of the type names the types of the project use fit two or more own types, so they are unresolved
    When Mira opens index.html
    Then the header shows the repository name, the short commit, the profile file name, the excluded paths, "skipped files: 3 (0.3%)" and "unresolved references: 3.1%"
    And the component table follows with a row per component and the columns types, lines, mixed jobs and worst normalized entropy

  Scenario: Each measure in index.html has a one-line definition and its reading direction
    When Mira opens index.html
    Then the paradigm mix section gives a one-line definition of the measure
    And it says "higher means more mixed"

  Scenario: A measurement with more than 2% unreadable files is marked not reliable in index.html
    Given 3 of 100 files cannot be read
    When Mira opens index.html
    Then the header says "not reliable" next to the skipped files
