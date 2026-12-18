# Test list -- Slice 2 -- See where rule suppressions pile up

The walking rules are in [test-list.md](test-list.md). Scenarios: [`2-see-suppressions-pile-up.feature`](2-see-suppressions-pile-up.feature).
JUnit tests are under `coherence-cli/src/test/java/tech/konnek/coherence/` (called `test/` below).

### Tracer bullet

The thinnest path: one `@SuppressWarnings` from the profile default to a figure in `report.json` and in `index.html`.

- [x] test/modules/profile/ProfileFactoryTest: an absent `suppressions` list gives the markers `SuppressWarnings` only -- "Without a suppressions list in the profile only SuppressWarnings is counted"; fails: no `SuppressionMarkers`
- [x] test/modules/measure/internal/SuppressionDensityTest: a 1000-line component with `@SuppressWarnings({"unchecked","rawtypes"})` gives `suppress_warnings` 2 and `per_kloc` 2.0 -- "A 1000-line component with 2 SuppressWarnings values, one NOPMD and one CHECKSTYLE:OFF has 4.0 suppressions per 1000 lines"; fails: no `SuppressionDensity`
- [x] test/modules/measure/CoherenceTest (gap; the slice names no test for the wiring): `Coherence.measure` fills `ComponentMeasures.suppressions` per component, after the paradigm mix -- "A 1000-line component with 2 SuppressWarnings values, one NOPMD and one CHECKSTYLE:OFF has 4.0 suppressions per 1000 lines"; fails: the field is null
- [x] test/modules/reports/ReportsTest: the expected `report.json` holds `"suppressions": {"per_kloc": 4.0, "by_kind": {...}}` per component (golden file updated) -- "A 1000-line component with 2 SuppressWarnings values, one NOPMD and one CHECKSTYLE:OFF has 4.0 suppressions per 1000 lines"; fails: no `suppressions` key
- [x] test/modules/reports/ReportsTest: the expected `index.html` shows the section "Suppressions per 1000 lines (higher means more exceptions to the codebase's own rules)" with billing 7.50 before orders 4.00 and their counts by kind -- "The Suppressions section lists the component with the most suppressions per 1000 lines first"; fails: no section
- [x] test/modules/cli/CommandRunTest (gap; the slice names no end-to-end test): `measure` on a `FixtureRepo` whose type carries `@SuppressWarnings("unchecked")` writes `suppress_warnings` 1 in `report.json` and exits 0 -- "Without a suppressions list in the profile only SuppressWarnings is counted"; fails: the default markers are not passed on

### Counting

- [x] SuppressionDensityTest: with the markers `SuppressWarnings`, `NOPMD`, `CHECKSTYLE:OFF`, one `// NOPMD` and one `// CHECKSTYLE:OFF` ... `// CHECKSTYLE:ON` pair add `nopmd` 1 and `checkstyle_off` 1, `per_kloc` 4.0 -- "A 1000-line component with 2 SuppressWarnings values, one NOPMD and one CHECKSTYLE:OFF has 4.0 suppressions per 1000 lines"; fails: comments are not read (`ParsedType.comments`)
- [x] SuppressionDensityTest: `String s = "NOPMD"; // NOPMD` plus a text block containing NOPMD give `nopmd` exactly 1 -- "A marker word in a string literal or a text block is not counted as a suppression"; fails: a text search counts 3
- [x] SuppressionDensityTest (gap; the slice names the line comment only): rows line comment, block comment, Javadoc comment each give `nopmd` 1 -- "A comment marker is counted in a line comment, a block comment and a Javadoc comment"; fails if only line comments are read
- [x] SuppressionDensityTest: `@java.lang.SuppressWarnings("x")` gives 1 -- "A fully qualified SuppressWarnings annotation counts as one suppression"; fails: only the simple name matches
- [x] SuppressionDensityTest (below the boundary, D28): a 0-line component gives `null` -- "A component with 0 lines shows n/a for suppressions per 1000 lines"; fails: division by zero
- [x] SuppressionDensityTest (gap; the slice names the default only): a list of `SuppressWarnings` and `NOPMD` leaves `// CHECKSTYLE:OFF` uncounted -- "Mira's profile list decides which comment markers are counted"; fails: the built-in markers are always counted
- [x] test/modules/profile/ProfileFactoryTest: an empty marker is refused (exit 4) -- "An empty marker in the suppressions list is refused with exit 4"; fails: the empty string matches every comment
- [x] test/modules/cli/CommandRunTest (gap; the slice names the refusal at the profile level only): the empty marker exits 4 with `cause: coherence.json: the suppressions list has an empty marker` and `next: remove the marker or give it a name`, and no file -- "An empty marker in the suppressions list is refused with exit 4"; (likely green once the profile refuses it, as slice 1 maps profile errors)

### The report

- [x] ReportsTest: a component with 4 types and 20.00 per 1000 lines is not in the Suppressions section but is in the component table -- "A component with fewer than 5 types is left out of the Suppressions ranking"; fails: no type floor
- [x] ReportsTest: the component table has the column "Suppr/kLOC" -- "The component table gains a Suppr/kLOC column"; fails: no column
- [x] ReportsTest (gap): a component with `per_kloc` null shows "n/a" in the table and the section, `null` in `report.json` -- "A component with 0 lines shows n/a for suppressions per 1000 lines"; fails: 0 is shown
- [x] ReportsTest (the golden files of slice 1 now include the new section): the paradigm mix figures and ranking are unchanged -- "Counting suppressions leaves the paradigm mix figures and the ranking unchanged"; (likely green)
