# Slice 2 -- See where rule suppressions pile up

Part of [Measure the coherence of a Java codebase](../measure-coherence.md).

Each suppression of a lint rule is a hand-made exception to the codebase's own model. The maintainer sees, per
component, how many suppressions there are per 1000 lines, and of which kind. They can then tell where the codebase
has stopped following its own rules.

## The change

- **Profile.** `Profile` gains `SuppressionMarkers suppressions`, read from the `suppressions` list, such as
  `["SuppressWarnings", "NOPMD", "CHECKSTYLE:OFF"]`. An absent list means `SuppressWarnings` only.
- **Parse model.** `ParsedType` gains `List<String> comments`, read here and dropped after counting, to bound memory.
- **Counting,** in the plain class `measure.internal.SuppressionDensity`:
  - Annotations are counted from the parse tree, one per `@SuppressWarnings` value. The fully qualified form counts
    too.
  - Comment markers come from the profile list and are counted only in comment nodes, never in string literals or
    text blocks.
  - `per_kloc` is the total per 1000 lines. A component with 0 lines gives `null`.
- `ComponentMeasures` gains `suppressions`.
- `report.json` gains `"suppressions": {"per_kloc": 4.0, "by_kind": {"checkstyle_off": 1, "nopmd": 1,
  "suppress_warnings": 2}}`.
- `index.html` gains a "Suppressions" section and the component-table column "Suppr/kLOC", ranked by `per_kloc`, for
  components with at least 5 types.

Signatures:

```java
// modules.profile
public record SuppressionMarkers(List<String> markers) {}
// modules.measure
public record Suppressions(Double perKloc, Map<String, Integer> byKind) {}
// measure.internal
final class SuppressionDensity {
    static Suppressions of(Snapshot s, SuppressionMarkers markers, String component) {...}
}
```

Call stack: `Coherence.measure` calls `SuppressionDensity.of` after `ParadigmMix.of`, once per component.

Files:

```diff
+ modules/profile/SuppressionMarkers.java
+ modules/measure/Suppressions.java  modules/measure/internal/SuppressionDensity.java
~ modules/profile/Profile.java  modules/profile/internal/ProfileDto.java
~ modules/snapshot/ParsedType.java  modules/snapshot/internal/JavaParserSnapshots.java
~ modules/measure/ComponentMeasures.java  modules/measure/internal/DefaultCoherence.java
~ modules/reports/internal/{JsonReport,HtmlReport}.java  src/test/resources/golden/report.json, index.html
+ src/test/java/.../measure/internal/SuppressionDensityTest.java
```

What the user sees in `index.html`:

```text
| Suppressions per 1000 lines (higher means more exceptions to the codebase's own rules) |
| billing   7.50   suppress_warnings 11  nopmd 3  checkstyle_off 1                       |
| orders    4.00   suppress_warnings 2   nopmd 1  checkstyle_off 1                       |
```

## The tests that prove it

- **`SuppressionDensityTest`:**
  - A component with 1000 lines and the markers below gives `suppress_warnings` 2, `nopmd` 1, `checkstyle_off` 1, and
    `per_kloc` 4.0. The markers are:
    - `@SuppressWarnings({"unchecked","rawtypes"})`;
    - one `// NOPMD`;
    - one `// CHECKSTYLE:OFF` ... `// CHECKSTYLE:ON` pair.
  - `String s = "NOPMD"; // NOPMD` plus a text block containing NOPMD give `nopmd` exactly 1.
  - `@java.lang.SuppressWarnings("x")` gives 1.
  - A 0-line component gives `null`.
- **`ProfileFactoryTest`:** an absent `suppressions` list gives `SuppressWarnings` only; an empty marker is refused
  (exit 4).
- **`ReportsTest`:** the expected files are updated with the new section.

## How a human sees it working

1. The maintainer adds `"suppressions": ["SuppressWarnings", "NOPMD"]` to their profile and reruns
   `java -jar coherence-cli-<version>-all.jar measure --repo . --profile coherence.json --out ../coherence-out
  `.
2. In `index.html`, the "Suppressions" section lists the component with the most suppressions per 1000 lines first,
   with the count of each kind. They now know which component to clean up first.

## Depends on

Slice 1: this slice reuses its parse model, its `measure` command and its report writer.
