# Source: wiki/plans/measure-coherence.md section 1 "What the user does, step by step" (steps 3, 5), "What the user
#         can reach that goes wrong" (no data is n/a, no maximum); section 2 "Contracts", "Matcher kinds";
#         wiki/plans/measure-coherence/5-see-how-far-a-change-reads.md
# Provenance: specification
# Binding: none -- xunit-with-annotations; a test pins a scenario by naming its title
Feature: See how far a change in a component has to read

  Background:
    Given Mira keeps her repository in git with a committed coherence.json

  # ---- what Mira reads ----

  Scenario: The Reach section lists first the component where a change has to read the most
    Given the component "orders" has a reach p90 of 41 over 64 types, a fan-out p90 of 7 and 3.1% unresolved type names of its own
    And the component "catalog" reaches less
    When Mira runs "measure --repo . --profile coherence.json --out ../coherence-out" and opens "../coherence-out/index.html"
    Then the section "Reach (higher means a change there has to read more)" lists "orders" first
    And its row shows reach p90 41, normalized 0.64, fan-out p90 7 and unresolved 3.1%
    And the component table has the columns "Fan-out" and "Reach" for each component

  Scenario: report.json carries degree, reach and data quality for each component
    Given the component "orders" has a fan-out p90 of 7, a fan-out max of 12, a fan-in p90 of 5 and no hub candidates
    And 3.1% of the type names the types of "orders" use fit two or more own types, so they are unresolved, and 1.2% of those of the whole project
    When Mira runs "measure --repo . --profile coherence.json --out ../coherence-out" and reads "../coherence-out/report.json"
    Then "orders" has "degree": {"fan_in_p90": 5, "fan_out_max": 12, "fan_out_p90": 7, "hub_candidates": []}
    And "orders" has "reach": {"p90": 41, "p90_normalized": 0.64}
    And "orders" has "unresolved_references": 0.031
    And the report has "data_quality": {"largest_scc_share": 0.18, "unresolved_references": 0.012}

  Scenario: The Unresolved column shows each component's own share, and n/a when its types use no type names
    Given the types of "orders" use 3 type names, of which 1 fits two own types
    And the types of "billing" use 1 type name, which resolves
    And the types of "audit" use no type names
    When Mira runs "measure --repo . --profile coherence.json --out ../coherence-out" and opens "../coherence-out/index.html"
    Then the Reach row of "orders" shows unresolved 33.3%, that of "billing" 0.0% and that of "audit" "n/a"
    And the header shows "unresolved references: 25.0%"
    And "../coherence-out/report.json" has "unresolved_references" 0.3333 for "orders", 0.0 for "billing" and null for "audit"
    And it has "unresolved_references": 0.25 under "data_quality"

  Scenario: A component with no types shows n/a for degree and reach and is left out of the ranking
    Given the component "empty" has no types
    When Mira runs "measure --repo . --profile coherence.json --out ../coherence-out" and opens "../coherence-out/index.html"
    Then the row of "empty" shows "n/a" for fan-out p90 and reach p90
    And "empty" is not ranked in the Reach section
    And "../coherence-out/report.json" has null for its degree and reach figures

  # ---- how types become edges ----

  Scenario Outline: A type's uses become edges by Java scoping, and only project types count
    Given the type A in the component "orders" is written so that <code>
    When Mira runs "measure --repo . --profile coherence.json --out ../coherence-out" and reads "../coherence-out/report.json"
    Then the highest fan-out in "orders" is <fan_out>
    And the share of unresolved references is <unresolved>
    Examples:
      | code                                                                              | fan_out | unresolved   |
      | A uses B in a field, a parameter and an import, and uses C                        | 2       | 0            |
      | A imports x.y.* and names B, which lives in x.y                                   | 1       | 0            |
      | A imports java.util.* and names List                                              | 0       | 0            |
      | A names Util, which lives in two wildcard-imported packages                       | 0       | above zero   |
      | A imports u1.* and names Util, which lives in u1 and in the package of A          | 1       | 0            |
      | A names B, which lives in the package of A                                        | 1       | 0            |
      | A imports jakarta.persistence.* and names Entity, which no own package declares   | 0       | 0            |
      | A implements java.util.Map and names Entry, a member type of Map                  | 0       | 0            |
      | A names Missing, which no own package declares                                    | 0       | 0            |
      | A imports ext.List and its package also holds a List                              | 1       | 0            |
      | A has a nested B and its package also holds a B                                   | 0       | 0            |
      | A names B only in a comment and a string                                          | 0       | 0            |
      | A has import static p.Q.m                                                         | 1       | 0            |
      | A names itself in a field                                                         | 0       | 0            |
      | A names B in a cast                                                               | 1       | 0            |
      | A extends B                                                                       | 1       | 0            |
      | A creates B with new                                                              | 1       | 0            |
      | A returns B from a method                                                         | 1       | 0            |
      | A holds B in a local variable                                                     | 1       | 0            |
      | A is annotated with the annotation type B                                         | 1       | 0            |

  Scenario Outline: A nested type is read through the supertypes, a member import or its owner, and counts as its top-level type
    Given the type A in the component "orders" is written so that <code>
    When Mira runs "measure --repo . --profile coherence.json --out ../coherence-out" and reads "../coherence-out/report.json"
    Then the highest fan-out in "orders" is <fan_out>
    And the share of unresolved references is <unresolved>
    # Known limit: import p.Outer.* sees only the member types declared directly in Outer.
    Examples:
      | code                                                                              | fan_out | unresolved   |
      | A implements Base and names Owner, a member type of Base                          | 1       | 0            |
      | A has a nested N that implements Base and names Owner                             | 1       | 0            |
      | A extends Mid, Mid extends Base, and A names Owner, a member type of Base         | 2       | 0            |
      | A imports b.Outer.* and names Inner, a member type of Outer                       | 1       | 0            |
      | A imports b.Outer.Inner and names Inner                                           | 1       | 0            |
      | A imports b.Outer and names Outer.Inner                                           | 1       | 0            |
      | A names Outer.Inner, and Outer is in the package of A                             | 1       | 0            |
      | A imports b.* and names Inner, a member type of b.Outer                           | 0       | 0            |
      | A imports b.One.* and b.Two.* and names Inner, a member type of both              | 0       | above zero   |

  Scenario Outline: A type the profile leaves out is known by name, so its use is not unresolved, and it is never measured
    Given the profile excludes "**/generated/**" and the module "api-client"
    And the type A in the component "orders" is written so that <code>
    And a file under a generated folder cannot be parsed
    When Mira runs "measure --repo . --profile coherence.json --out ../coherence-out" and reads "../coherence-out/report.json"
    Then the share of unresolved references is 0
    And the highest fan-out in "orders" is 0
    And no excluded type is in a component, the file count, the class map or a usage
    And "skipped" does not list the file that cannot be parsed
    Examples:
      | code                                                                              |
      | A imports x.* and names Gen, which lives in the excluded folder x/generated       |
      | A names Client, which lives in the package of A inside the excluded module        |
      | A implements Client and names Owner, a member type of Client in the excluded module |

  Scenario Outline: A method reference names a type only when its scope is a type
    Given the type A in the component "orders" is written so that <code>
    When Mira runs "measure --repo . --profile coherence.json --out ../coherence-out" and reads "../coherence-out/report.json"
    Then the highest fan-out in "orders" is <fan_out>
    And the share of unresolved references is <unresolved>
    Examples:
      | code                                                                              | fan_out | unresolved   |
      | A passes the method reference secrets::masked, where secrets is a variable        | 0       | 0            |
      | A passes the method reference String::valueOf                                     | 0       | 0            |
      | A imports b.Orders and passes the constructor reference Orders::new               | 1       | 0            |

  Scenario: A type named by one other type has a fan-in of 1
    Given the component "orders" has the types A and B, and A uses B
    When Mira runs "measure --repo . --profile coherence.json --out ../coherence-out" and reads "../coherence-out/report.json"
    Then "orders" has a fan-in p90 of 1

  Scenario: Fan-out p90 and max follow the types of the component
    Given the component "orders" has five types with fan-out 1, 2, 3, 4 and 10
    When Mira runs "measure --repo . --profile coherence.json --out ../coherence-out" and reads "../coherence-out/report.json"
    Then "orders" has a fan-out p90 of 10 and a fan-out max of 10

  Scenario: Types with a fan-in far above the others are listed as hub candidates
    Given the project has 120 types and one type "Util" in "orders" is used by 30 of them
    When Mira runs "measure --repo . --profile coherence.json --out ../coherence-out" and reads "../coherence-out/report.json"
    Then "Util" is listed under "hub_candidates" of "orders"
    # D24: above the nearest-rank 99th percentile of fan-in over all project types; the fixture has at least 100 types.

  # below the boundary: DependencyGraphTest
  Scenario: Listing a type as a hub candidate changes no reach or degree figure
    Given the same 120 types with "Util" used by 30 of them
    When the figures of "orders" are computed once with the hub candidates listed and once with the list emptied
    Then the reach and degree figures of the two runs are equal

  # ---- how far a change reads ----

  # below the boundary: DependencyGraphTest (per-type reach is in no file; D27)
  Scenario Outline: Reach counts the types one can get to within three steps
    Given the types in "orders" depend on each other as <shape>
    When the reach of the type <start> is computed
    Then type <start> reaches <reach> types
    Examples:
      | shape                                | start | reach |
      | A->B, A->C, B->D, C->D, D->E, E->F   | A     | 4     |
      | A->B, A->C, B->D, C->D, D->E, E->F   | D     | 2     |
      | a cycle B->C->D->B                   | B     | 2     |
      | a chain A->B->C->D->E                | A     | 3     |

  Scenario: The reach p90 of a component follows the reach of its types
    Given the types of "orders" are the chain A->B->C->D->E
    When Mira runs "measure --repo . --profile coherence.json --out ../coherence-out" and reads "../coherence-out/report.json"
    Then "orders" has "reach": {"p90": 3, "p90_normalized": 0.6}
    # reach per type 3, 3, 2, 1, 0; p90 3 over 5 types

  # below the boundary: DependencyGraphTest (per-type reach; D27)
  Scenario: A declared hub counts as reached but the walk does not go through it
    Given coherence.json declares the type H as a hub
    And the types depend on each other as A->H and H->X
    When the reach of the type A is computed
    Then type A reaches 1 type

  # below the boundary: DependencyGraphTest (per-type reach; D27)
  Scenario: A new dependency to a type outside the reach makes the reach grow
    Given type A reaches 3 types
    When a dependency from A to a type it could not reach is added and the reach of A is computed again
    Then type A reaches at least 4 types

  # below the boundary: DependencyGraphTest (a performance bound, D7)
  Scenario: A project of 1000 types is walked for reach within 10 seconds
    Given a synthetic graph of 1000 types with 5 dependencies each
    When the reach of every type is computed
    Then the computation takes less than 10 seconds

  Scenario: A component whose types mostly form one tangle is marked as measuring that tangle
    Given 6 of the 10 types of the project lie in one strongly connected set
    When Mira runs "measure --repo . --profile coherence.json --out ../coherence-out" and opens "../coherence-out/index.html"
    Then "../coherence-out/report.json" has "largest_scc_share" 0.6 in its data quality
    And the header of the Reach section says "Note: 60% of types form one tangle; reach there mostly measures it."
    # D25: largest_scc_share is one figure for the whole project, not per component.
    # The plan's mock-up shows this note at 18% although the text puts the limit above 0.4; see the test list.

  Scenario Outline: A tangle at or below the limit gets no note
    Given <share> of the types of the project lie in one strongly connected set
    When Mira runs "measure --repo . --profile coherence.json --out ../coherence-out" and opens "../coherence-out/index.html"
    Then the Reach section carries no note about a tangle
    Examples:
      | share |
      | 18%   |
      | 40%   |

  # ---- the build server ----

  Scenario: The build server's check goal fails the build over a fan-out maximum
    Given the root pom runs the "report" goal and then the "check" goal
    And "orders" has a fan-out p90 of 7
    And every other maximum is off
    When the build server runs "mvn verify -Dcoherence.maxFanOutP90=5"
    Then the build fails
    And the Maven build log lists "  orders  fan-out p90 7 > 5  (whole component)"

  Scenario Outline: Maxima for fan-out and reach can be set in coherence.json or the pom, or switched off
    Given "orders" has a fan-out p90 of 7 and a reach p90 normalized of 0.64
    And coherence.json sets <profile maxima> and every other maximum to "off"
    And the pom sets <pom parameter>
    When the build server runs "mvn verify"
    Then the build <result>
    Examples:
      | profile maxima                  | pom parameter                       | result   |
      | "fan_out_p90": 5                | nothing                             | fails    |
      | "fan_out_p90": 8                | nothing                             | succeeds |
      | "reach_p90_normalized": 0.5     | nothing                             | fails    |
      | "reach_p90_normalized": 0.7     | nothing                             | succeeds |
      | "fan_out_p90": 5                | coherence.maxFanOutP90=off          | succeeds |
      | "reach_p90_normalized": 0.5     | coherence.maxReachP90Normalized=off | succeeds |

  Scenario: Mira's check command refuses a maximum for fan-out that is not a positive number
    Given coherence.json has "maxima": {"fan_out_p90": 0}
    When Mira runs "check --repo . --profile coherence.json --out ../coherence-out"
    Then the exit code is 4
    And stderr contains the lines
      """
      cause: coherence.json: maximum "fan_out_p90" must be a number above 0 or off
      next: write a number above 0 or off
      """
