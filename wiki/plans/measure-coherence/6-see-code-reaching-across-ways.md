# Slice 6 -- See where code reaches across competing ways

Part of [Measure the coherence of a Java codebase](../measure-coherence.md).

A type written the jpa way that, within three steps, ends up calling code written the jdbc way forces its reader to
hold both models in mind. The maintainer sees, per component and job, the share of types whose reach crosses
competing ways. This is the essay's "paradigm transitions", called "cross-family reach" in the report, never just
"reach".

## The change

- **Cross-family reach,** in the plain class `measure.internal.CrossFamilyReach`:
  - It walks the slice 5 graph to depth 3, through both classified and unclassified types, collecting the set of ways
    reached per job.
  - `share` is the share of classified types in the component that reach more than one way of a job.
  - `edge_share` is a secondary figure. An edge is eligible when both ends carry a way of that job; it crosses when
    those ways differ.
    - An edge belongs to the component of its source type.
    - A mixing point (a type using two ways) at either end counts as crossing.
  - No classified type gives `null` for both figures.
- `report.json` gains `"cross_family_reach": [{"concern": "database", "share": 0.25, "edge_share": 0.5}]`.
  `index.html` gains a "Cross-family reach" section and the component-table column "Cross".
- `check.Maxima` gains `cross_family_reach` (the worst job of a component), with its built-in value taken as in slice 4.
  The profile `maxima` gains `cross_family_reach`; the plugin gains `coherence.maxCrossFamilyReach`.

Signatures:

```java
// modules.measure
public record CrossFamily(String concern, Double share, Double edgeShare) {}
// measure.internal
final class CrossFamilyReach {
    static List<CrossFamily> of(DependencyGraph graph, Map<String, Set<String>> waysByType, String component) {...}
}
```

Call stack: `Coherence.measure` calls `CrossFamilyReach.of` after `DependencyGraph.of`, passing the ways per type
that `ParadigmMix` classified.

Files:

```diff
+ modules/measure/CrossFamily.java  modules/measure/internal/CrossFamilyReach.java
~ modules/measure/ComponentMeasures.java  modules/measure/internal/{DefaultCoherence,ParadigmMix}.java
~ modules/reports/internal/{JsonReport,HtmlReport}.java  golden/report.json, index.html
~ modules/check/Maxima.java
```

What the user sees in `index.html`:

```text
| Cross-family reach (higher means more readers meet two ways of one job) |
| Component | Job                   | Share | Edge share                 |
| orders    | reaching the database |  0.25 | 0.50                       |
```

## The tests that prove it

- **`CrossFamilyReachTest`:**
  - A{jpa} -> N -> B{jdbc}, with N unclassified: A reaches {jpa, jdbc}.
  - 4 classified types, 1 reaching two ways: share 0.25.
  - A{jpa}->B{jpa}->C->D{jdbc}: A reaches jdbc at depth 3, through a classified type.
  - A{jpa}->E->F->G->H{jdbc}: H at depth 4 is not counted.
  - Edges A{jpa}->B{jdbc}, A{jpa}->C{jpa} and A{jpa}->D{}: `edge_share` 1 of 2, and A->D is not eligible.
  - A{jpa,jdbc}->B{jpa}: eligible and crossing.
  - Nothing classified: both figures are `null`.
- **`BreachesTest`, `MaximaTest`:** rows for the new maximum, including `off`.
- **`ReportsTest`:** the expected files are updated.

## How a human sees it working

1. The maintainer reruns `java -jar coherence-cli-<version>-all.jar measure --repo . --profile coherence.json
   --out ../coherence-out`.
2. The "Cross-family reach" section lists first the component where the most types end up touching both database
   ways.
3. They now know where a reader of the code meets both models at once, and where finishing the switch to one way
   pays off first.

## Depends on

- Slice 5: this slice reuses its dependency graph.
- Slice 1: it reuses the classification into ways.
- Slice 4: it reuses `Maxima` and `check`.
