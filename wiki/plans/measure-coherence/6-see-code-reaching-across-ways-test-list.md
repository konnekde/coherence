# Test list -- Slice 6 -- See where code reaches across competing ways

Part of the TDD walk for [Measure the coherence of a Java codebase](../measure-coherence.md); how to walk it:
[`test-list.md`](test-list.md#how-to-walk-it) (written by another agent).

[`6-see-code-reaching-across-ways.feature`](6-see-code-reaching-across-ways.feature)

Test classes: `CrossFamilyReachTest`, `BreachesTest`, `MaximaTest`, `ReportsTest` and `CommandRunTest` under
`coherence-cli/src/test/java/tech/konnek/coherence/modules/`. Slice 6 names no invoker case; the plugin rows are
marked (gap). Every line cites the scenario it pins by its exact title.

## Tracer bullet: one type reaching two ways, from the walk to the section

- [x] CrossFamilyReachTest (below the boundary, D27): A{jpa} -> N -> B{jdbc} with N unclassified: A reaches {jpa, jdbc} -- "A type counts as reaching two ways when the walk of three steps meets both"; fails: no `CrossFamilyReach`
- [x] CrossFamilyReachTest: 4 classified types, 1 reaching two ways: share 0.25 -- "The share is taken over the classified types of the component only"; fails: the share is not computed
- [x] ReportsTest: the expected `report.json` gains `cross_family_reach` with `concern`, `edge_share` and `share` -- "report.json carries the cross-family reach of each job of a component"; fails: the golden file differs
- [x] ReportsTest: the expected `index.html` gains the section "Cross-family reach (higher means more readers meet two ways of one job)", worst first, and the column "Cross" -- "The Cross-family reach section lists first the component where most types touch both database ways"; fails: the golden file differs
- [x] CommandRunTest (gap): `measure` on a fixture with A{jpa} -> N -> B{jdbc} writes the section and the figures -- "The Cross-family reach section lists first the component where most types touch both database ways"; the slice names no boundary test between the walk and the golden files

## How far the walk goes

- [x] CrossFamilyReachTest (below the boundary, D27): A{jpa}->B{jpa}->C->D{jdbc}: A reaches jdbc at depth 3, through a classified type -- "A type counts as reaching two ways when the walk of three steps meets both"; fails: the walk stops at classified types
- [x] CrossFamilyReachTest (below the boundary, D27): A{jpa}->E->F->G->H{jdbc}: H at depth 4 is not counted -- "A type counts as reaching two ways when the walk of three steps meets both"; (likely green: the depth bound is the slice 5 graph's)

## Edges

- [x] CrossFamilyReachTest: A{jpa}->B{jdbc}, A{jpa}->C{jpa}, A{jpa}->D{}: `edge_share` 1 of 2, A->D not eligible -- "The edge share counts only edges whose two ends carry a way of the job"; fails: no `edge_share`
- [x] CrossFamilyReachTest: A{jpa,jdbc}->B{jpa} is eligible and crossing: edge share 1.0 -- "An edge that touches a mixing point counts as crossing"; fails: a mixing point is read as one way
- [x] CrossFamilyReachTest (gap, D17): classified types with no eligible edge give `edge_share` `null` and share 0.0 -- "A job whose classified types have no eligible edge has no edge share"; fails: 0.0 or a division by zero
- [x] CrossFamilyReachTest (gap): an edge from `orders` into `billing` counts for `orders` only (edge share 1.0 for `orders`, `null` for `billing`) -- "An edge is counted for the component of its source type"; the plan states the rule, no slice test names it

## No data

- [x] CrossFamilyReachTest: nothing classified gives `null` for both figures -- "A component with no classified type shows n/a for cross-family reach and is left out of the ranking"; fails: 0.0
- [x] ReportsTest (gap): such a component shows "n/a" in `index.html`, `null` in `report.json`, and is not ranked -- "A component with no classified type shows n/a for cross-family reach and is left out of the ranking"; the slice's golden files name no such component

## The maximum

- [x] BreachesTest: cross-family reach above its maximum breaches, taking the component's worst job (two jobs at 0.25 and 0.60 against 0.50 list the job at 0.60); `null` does not breach -- "A component's maximum is checked against its worst job"; fails: the measure is not in `Breaches`
- [x] MaximaTest rows `cross_family_reach`: override beats profile beats built-in, `off` gives empty -- "The maximum for cross-family reach can be set in coherence.json or the pom, or switched off"; fails: unknown measure name
- [x] CommandRunTest (gap): `check` on a fixture over the maximum (every other maximum `off`, D3) exits 7, stdout is the two `wrote` lines, `Coherence check failed: 1 component above a maximum` and `  orders  cross-family reach 0.60 > 0.50  (http)`, stderr is empty -- "A component's maximum is checked against its worst job"; the slice names no command-level row for the new maximum
- [x] CommandRunTest (gap): `"cross_family_reach": "x"` in `maxima` exits 4 with the slice 4 pair `cause: <file>: maximum "cross_family_reach" must be a number above 0 or off` / `next: write a number above 0 or off` -- "Mira's check command refuses a cross-family reach maximum that is not a positive number"; fails: the value is read as 0
- [x] Invoker (gap, new case `check-cross-family`): `-Dcoherence.maxCrossFamilyReach=0.20` fails the build and `build.log` lists `  orders  cross-family reach 0.25 > 0.20  (database)` -- "The build server's check goal fails the build over a cross-family reach maximum"; slice 6 names no invoker test for `coherence.maxCrossFamilyReach`
- [x] Invoker (gap, rows of `check-cross-family`): the four rows (profile 0.2 fails, 0.3 passes, `off` beats a failing profile value, a pom 0.20 beats profile `off`) -- "The maximum for cross-family reach can be set in coherence.json or the pom, or switched off"; fails: the pom parameter does not override
- [x] Invoker (gap, new case `check-cross-family-bad`): `-Dcoherence.maxCrossFamilyReach=abc` fails the build, `build.log` has the slice 4 pom pair `cause: <parameter> must be a number above 0 or off` / `next: set a number above 0 or off, or remove the parameter` -- "The build server's cross-family reach parameter with a bad value fails the build naming the parameter"; fails: the value is read as 0 or the error escapes as a stack trace
