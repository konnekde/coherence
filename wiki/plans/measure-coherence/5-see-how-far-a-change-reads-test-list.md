# Test list -- Slice 5 -- See how far a change in a component has to read

Part of the TDD walk for [Measure the coherence of a Java codebase](../measure-coherence.md); how to walk it:
[`test-list.md`](test-list.md#how-to-walk-it) (written by another agent).

[`5-see-how-far-a-change-reads.feature`](5-see-how-far-a-change-reads.feature)

Test classes: `StatsTest`, `SnapshotsTest`, `DependencyGraphTest`, `ProfileFactoryTest`, `BreachesTest`,
`MaximaTest`, `ReportsTest` and `CommandRunTest` under `coherence-cli/src/test/java/tech/konnek/coherence/`; the
invoker case `check-fan-out` under `coherence-maven-plugin/src/it/`. Every line cites the scenario it pins.

## Tracer bullet: one component's reach, from the percentile to the Reach section

- [x] StatsTest: median 3 and p90 10 for `[1,2,3,4,10]`, `null` for an empty list -- "Fan-out p90 and max follow the types of the component"; fails: no `percentile`
- [x] SnapshotsTest rows field, parameter, cast, `extends`, `new`, return type, local variable, annotation: `referencedNames` lists the name, so fan-out is 1 -- "A type's uses become edges by Java scoping, and only project types count"; fails: `ParsedType` has no `referencedNames`
- [x] DependencyGraphTest: A uses B in a field, a parameter and an import, and uses C: fan-out 2, B's fan-in 1 -- "A type's uses become edges by Java scoping, and only project types count" and "A type named by one other type has a fan-in of 1"; fails: no `DependencyGraph`
- [x] DependencyGraphTest: chain A->B->C->D->E at depth 3: A reaches 3, reach p90 3 and normalized 0.6 -- "Reach counts the types one can get to within three steps" and "The reach p90 of a component follows the reach of its types"; fails: no `reachable`
- [x] DependencyGraphTest: fan-out values 1, 2, 3, 4, 10 give p90 10 and max 10 -- "Fan-out p90 and max follow the types of the component"; fails: no aggregates
- [x] ReportsTest: the expected `report.json` gains `degree`, `reach` and `data_quality` for the fixture -- "report.json carries degree, reach and data quality for each component"; fails: the golden file differs
- [x] ReportsTest: the expected `index.html` gains the "Reach (higher means a change there has to read more)" section, worst first, and the "Fan-out" and "Reach" columns -- "The Reach section lists first the component where a change has to read the most"; fails: the golden file differs
- [x] CommandRunTest (gap): `measure` on a fixture whose `orders` is a chain writes a `report.json` with its reach and an `index.html` with the Reach section -- "The Reach section lists first the component where a change has to read the most"; the slice names no boundary test between the parts and the golden files

## How types become edges

- [x] DependencyGraphTest: `import x.y.*` naming B gives an edge to `x.y.B` only, and `java.util.*` adds none -- "A type's uses become edges by Java scoping, and only project types count"; fails: wildcard imports link every type of the package or the JDK
- [x] DependencyGraphTest: `Util` named in two wildcard packages gives no edge and counts as unresolved -- "A type's uses become edges by Java scoping, and only project types count"; fails: an arbitrary package wins
- [x] DependencyGraphTest row "a name in the own package": `B` of the own package gives an edge to it -- "A type's uses become edges by Java scoping, and only project types count"; fails: a name of the own package is looked up by a wildcard only
- [x] DependencyGraphTest row "a name found in the own package and in a wildcard-imported package": `Util` in the own package and in `u1.*` gives one edge, to the own `Util`, and unresolved 0 -- "A type's uses become edges by Java scoping, and only project types count"; fails: the wildcard holder makes the name ambiguous (the own package must win, as in Java)
- [x] DependencyGraphTest rows "a name of a wildcard-imported library package no source declares" (`import jakarta.persistence.*`, `Entity`), "a member type inherited from a JDK supertype" (`Entry` of `Map`) and "a name in neither the own package nor a wildcard-imported one" (`Missing`): no edge and unresolved 0 -- "A type's uses become edges by Java scoping, and only project types count"; fails: a name that is not own code is counted unresolved (external names are not)
- [x] DependencyGraphTest rows: an imported `ext.List` beats a same-package `List`; a nested `B` shadows the package's `B` -- "A type's uses become edges by Java scoping, and only project types count"; fails: resolution order is wrong
- [x] DependencyGraphTest rows: a name only in a comment or a string, and a type referencing itself, make no edge -- "A type's uses become edges by Java scoping, and only project types count"; (likely green for the comment row: `referencedNames` comes from the parse tree)
- [x] DependencyGraphTest: `import static p.Q.m` links to `p.Q` -- "A type's uses become edges by Java scoping, and only project types count"; fails: static imports are ignored
- [x] CommandRunTest (gap): the data-quality share of unresolved references appears in `report.json` and as "Unresolved" in the Reach row -- "The Reach section lists first the component where a change has to read the most"; only `DependencyGraphTest` counts unresolved names

## Reach

- [x] DependencyGraphTest (below the boundary, D27): diamond A->B, A->C, B->D, C->D, D->E, E->F at depth 3: A reaches 4, D reaches 2 -- "Reach counts the types one can get to within three steps"; fails: duplicates counted, or depth 4 included
- [x] DependencyGraphTest (below the boundary, D27): cycle B->C->D->B: 2 each -- "Reach counts the types one can get to within three steps"; (likely green: the breadth-first walk marks visited types)
- [x] DependencyGraphTest (below the boundary, D27): a declared hub H on A->H->X: A reaches 1 -- "A declared hub counts as reached but the walk does not go through it"; fails: the walk passes through H
- [x] ProfileFactoryTest (gap): `"hubs": ["p.H"]` loads into `Profile.hubs`, and an absent list means none -- "A declared hub counts as reached but the walk does not go through it"; the plan gives the field, no slice test names it
- [x] DependencyGraphTest (below the boundary, D27): adding an edge to an unreachable type raises reach by at least 1 -- "A new dependency to a type outside the reach makes the reach grow"; (likely green)
- [x] DependencyGraphTest: a 1000-type synthetic graph finishes in under 10 seconds (D7) -- "A project of 1000 types is walked for reach within 10 seconds"; fails: a per-type walk of the whole graph
- [x] DependencyGraphTest: an empty component gives `null` for degree and reach -- "A component with no types shows n/a for degree and reach and is left out of the ranking"; fails: 0 instead of `null`
- [x] ReportsTest (gap): an empty component shows "n/a" in `index.html`, `null` in `report.json`, and is not ranked -- "A component with no types shows n/a for degree and reach and is left out of the ranking"; the slice's golden files name no empty component
- [x] DependencyGraphTest (gap): on 120 types, the type used by 30 is above the nearest-rank 99th percentile of fan-in over all project types (D24) and is listed as a `hub_candidate` -- "Types with a fan-in far above the others are listed as hub candidates"; the plan states it, no slice test names it; fails: no candidates
- [x] DependencyGraphTest (gap, below the boundary): the same graph with the candidate list emptied gives equal reach and degree figures -- "Listing a type as a hub candidate changes no reach or degree figure"; (likely green: candidates are only listed)
- [x] DependencyGraphTest: 6 of 10 project types in one strongly connected component give one project-level `largest_scc_share` 0.6 (D25) -- "A component whose types mostly form one tangle is marked as measuring that tangle"; fails: not computed
- [x] ReportsTest (gap): above 0.4 the Reach section header says "Note: 60% of types form one tangle; reach there mostly measures it." -- "A component whose types mostly form one tangle is marked as measuring that tangle"; the plan names the limit and the wording only in prose and the mock-up
- [x] ReportsTest (gap): rows 0.18 and exactly 0.40: the Reach section carries no note -- "A tangle at or below the limit gets no note"; (likely green for 0.18 once the note exists; the 0.40 row fails if the limit is written as `>= 0.4`)

## The maxima

- [x] ProfileFactoryTest (gap): `maxima` accepts `fan_out_p90` and `reach_p90_normalized`; `0` is refused, exit 4, with the slice 4 pair `cause: <file>: maximum "fan_out_p90" must be a number above 0 or off` / `next: write a number above 0 or off` -- "Mira's check command refuses a maximum for fan-out that is not a positive number"; the slice names no profile row for the new keys
- [x] BreachesTest: a fan-out p90 above its maximum and a reach p90 normalized above its maximum breach (rounded HALF_EVEN to 4 decimals, D9), and `null` does not -- "The build server's check goal fails the build over a fan-out maximum"; fails: the measures are not in `Breaches`; a `null` breaching fails with a NullPointerException on unboxing
- [x] MaximaTest rows `fan_out_p90` and `reach_p90_normalized`: override beats profile beats built-in, and `off` gives empty -- "Maxima for fan-out and reach can be set in coherence.json or the pom, or switched off"; fails: unknown measure names
- [x] Invoker `check-fan-out` (every other maximum `off`, D3): `-Dcoherence.maxFanOutP90=5` fails the build and `build.log` lists `  orders  fan-out p90 7 > 5  (whole component)` -- "The build server's check goal fails the build over a fan-out maximum"; fails: no parameter `coherence.maxFanOutP90`
- [x] Invoker (gap, rows of `check-fan-out`): the six rows (profile 5 fails, 8 passes, reach 0.5 fails, 0.7 passes, each `off` parameter beats a failing profile value) -- "Maxima for fan-out and reach can be set in coherence.json or the pom, or switched off"; the slice names one failing parameter only

## Follow-up: nested types, excluded types, method references and each component's own unresolved share

User decisions, built after the slice and written into the plan when it closed. A later decision, "only count
classes that come from our own code", changed what "unresolved" means: a name that two or more own types fit.
A name that no own package declares is external and is never counted. The rows above and below carry that reading.

- [x] SnapshotsTest `the_type_names_a_type_uses_are_listed_without_its_own_nested_types_and_type_parameters`, rows "a method reference on a variable" and "on a field of a variable": no name; rows "on a type", "a constructor reference", "on a qualified type": the name -- "A method reference names a type only when its scope is a type"
- [x] SnapshotsTest `the_supertypes_of_a_type_and_its_nested_types_and_its_member_types_are_listed`: `supertypes` of the type and of its nested types, `memberTypes` one level down, none for a local or anonymous class -- "A nested type is read through the supertypes, a member import or its owner, and counts as its top-level type"
- [x] DependencyGraphTest `a_member_type_is_read_through_the_supertypes_a_member_import_or_its_owner` (eight rows: an implemented interface, a nested type's supertype, `import b.Outer.*`, `import b.Outer.Inner`, `Outer.Inner` imported, `Outer.Inner` in the own package; a member type of a type that is neither a supertype nor imported (`import b.*`) is external, with no edge and unresolved 0; `Inner` declared by both `import b.One.*` and `import b.Two.*` is unresolved) -- "A nested type is read through the supertypes, a member import or its owner, and counts as its top-level type"
- [x] DependencyGraphTest `a_member_type_inherited_through_two_supertypes_is_read_and_has_an_edge_to_its_owner`: fan-out 2, unresolved 0 -- the same scenario, row "A extends Mid, Mid extends Base"
- [x] SnapshotsTest `exclusion_globs_and_excluded_modules_leave_out_exactly_the_named_files`: the types of the excluded files are in `Snapshot.excluded` and `skipped` is empty -- "A type the profile leaves out is known by name, so its use is not unresolved, and it is never measured"
- [x] DependencyGraphTest `a_type_the_profile_excludes_is_known_by_name_but_makes_no_edge_and_is_not_measured` (four rows: an excluded folder in a wildcard-imported package, the same imported by name, an excluded module in the own package, a member type of an excluded supertype): unresolved 0, one file, no skipped file, one component, one map type, no usage -- the same scenario
- [x] DependencyGraphTest `a_component_has_its_own_unresolved_share_and_none_when_its_types_use_no_names`: 1/3 (`X` is declared in both wildcard-imported packages), 0 and `null`, and the project share 0.25 (1 of 4 names) -- "The Unresolved column shows each component's own share, and n/a when its types use no type names"
- [x] ReportsTest `the_reach_section_lists_the_component_where_a_type_reaches_the_most_first_and_shows_the_data_quality`: the Unresolved cell shows the component's own share (26.4%) or `n/a` -- the same scenario
- [x] ReportsTest `index_html_opens_with_the_header_of_the_golden_file`: the header holds `unresolved references: 3.1%` -- the same scenario
- [x] CommandRunTest `measure_writes_the_reach_and_the_unresolved_names_of_a_chain_to_both_files`: `report.json` holds `unresolved_references` 0.2 -- the chain fixture ends in `Dup`, a name declared in two packages that every chain type imports with `*`, so 1 of 5 names is unresolved and the Reach row shows 20.0% -- the same scenario
