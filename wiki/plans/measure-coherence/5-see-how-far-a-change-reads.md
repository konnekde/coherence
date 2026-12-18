# Slice 5 -- See how far a change in a component has to read

Part of [Measure the coherence of a Java codebase](../measure-coherence.md).

To change a type safely, the maintainer must read the types it depends on, and those types' dependencies in turn.
This slice shows, per component:

- how many project types each type uses directly (connection degree);
- how many it reaches within three steps (static path length, called "reach").

The maintainer sees which components make every change a long read.

## The change

- **Profile.** `Profile` gains `Hubs hubs`, a list of type names from `hubs`; an absent list means none.
- **Parse model.** `ParsedType` gains three sets:
  - `referencedNames`: every simple or qualified type name used in a field, parameter, return type, local variable,
    cast, `new`, supertype or annotation. It leaves out the type itself, its nested types and its type parameters.
    It also leaves out the scope of a method reference that starts in lower case: `secrets::masked` names a
    variable, not a type.
  - `supertypes`: the names in the `extends` and `implements` clauses of the type and of its nested types.
  - `memberTypes`: the simple names of the types declared directly in its body.
- **Excluded files are known, not measured.** `Snapshot` gains `List<ParsedType> excluded`: the types of the files
  that `scan` leaves out. Their names resolve, so a use of one is not unresolved. They make no edge and stay out of
  every measure, list, map, line count and fan-in. An unreadable excluded file is never counted as skipped.
- **Graph,** in the plain class `measure.internal.DependencyGraph`:
  - **Own code only.** `TypeResolver` builds one index from the measured and the excluded types: for each package,
    the simple names of its top-level types, and for each type, its member types declared directly. Only own code
    is in it. The code names no package root, and it asks neither the JDK class loader nor a `java.lang` list.
  - **Resolution order,** following Java scoping, for a simple name:
    1. a member type of the type itself or of one of its supertypes (an inherited member), measured or excluded,
       followed through each other;
    2. an explicit import (an imported type that is not own code is external);
    3. the own package. It wins over every on-demand import, as in Java;
    4. on-demand imports: `import p.*` holds the own types of `p`, and `import p.Outer.*` holds the member types
       of `Outer`. Exactly one holder resolves the name. Two or more holders make it **unresolved**: the name is
       ambiguous own code. No holder makes it **external**.
  - **External** means not own code: a library or JDK name, whatever its origin, such as `Entity` from
    `import jakarta.persistence.*`, `List` from `import java.util.*`, or `Entry` inherited from `Map`.
  - A qualified name is read as written (`p.Outer.Inner` is `p.Outer`), or by its first segment (`Outer.Inner`). A
    qualified name that starts in lower case and is no own type is external.
  - A nested type resolves to its top-level type, so every edge joins two top-level types.
  - A static import links to its owner type.
  - External names and excluded types make no edge and are not counted as unresolved.
  - Edges are distinct type pairs; a type pointing at itself gives none.
  - Known limit: `import p.Outer.*` sees only the member types declared directly in `Outer`.
- **Reach** is a breadth-first walk to depth 3, excluding the type itself.
  - A declared hub counts as reached but is not walked through.
  - `p90_normalized` is the p90 divided by the component's type count.
- **Degree:**
  - `fan_out_p90`, `fan_out_max`, `fan_in_p90`;
  - `hub_candidates`, the types whose fan-in is above the 99th percentile. These are informational only.
- `utils.Stats` gains the nearest-rank percentile.
- **Unresolved share.** It is the share of the type names a set of types uses that two or more own types fit, such
  as `Util` declared in two packages that one file imports with `*`. External names are not counted as unresolved,
  but they are in the total of names. Each component has its own share, `null` when its types use no names. The
  project has one share over all types.
- **`data_quality`** gains `unresolved_references` (the project share) and `largest_scc_share`. Above 0.4,
  `index.html` says that reach there mostly measures one tangle.
- `report.json` gains, per component, `"degree": {"fan_out_p90": 7, "fan_out_max": 12, "fan_in_p90": 5,
  "hub_candidates": []}`, `"reach": {"p90": 41, "p90_normalized": 0.64}` and `"unresolved_references": 0.031`
  (`null` when its types use no names), and for the project `"data_quality": {"unresolved_references": 0.012,
  "largest_scc_share": 0.18}`.
- `check.Maxima` gains `fan_out_p90` and `reach.p90_normalized`, with built-in values taken from the gated codebase
  as in slice 4. The profile `maxima` gains `fan_out_p90` and `reach_p90_normalized`; the plugin gains
  `coherence.maxFanOutP90` and `coherence.maxReachP90Normalized`, each a number or `off`.

Signatures:

```java
// modules.profile
public record Hubs(Set<String> types) {}
// modules.snapshot
public record Snapshot(List<ParsedFile> files, List<SkippedFile> skipped, List<ParsedType> excluded) {}
// modules.measure
public record Degree(Integer fanOutP90, Integer fanOutMax, Integer fanInP90, List<String> hubCandidates) {}
public record Reach(Integer p90, Double p90Normalized) {}
public record DataQuality(double unresolvedReferences, double largestSccShare) {}   // here, the fields of this slice
// ComponentMeasures gains: Double unresolvedReferences (null when its types use no names)
// measure.internal
sealed interface Resolution { Optional<String> known(); }   // Project, Excluded, Other.EXTERNAL, Other.UNRESOLVED
final class TypeResolver {
    TypeResolver(List<ParsedType> measured, List<ParsedType> excluded);
    Resolution resolve(ParsedType from, String name);
}
final class DependencyGraph {
    static DependencyGraph of(Snapshot s, Hubs hubs);
    Set<String> reachable(String type, int depth);
    int fanOut(String type);
    int fanIn(String type);
    Double unresolvedShareOf(Collection<String> types);   // null when they use no names
}
// utils
public static Double percentile(List<? extends Number> values, int p);   // nearest rank, null when empty
```

Call stack: `Coherence.measure` builds `DependencyGraph.of(snapshot, hubs)` once per run, then derives `Degree` and
`Reach` per component.

Files:

```diff
+ modules/profile/Hubs.java  modules/measure/{Degree,Reach,DataQuality}.java
+ modules/measure/internal/{DependencyGraph,TypeResolver,Resolution}.java
~ modules/profile/Profile.java  modules/snapshot/{Snapshot,ParsedType}.java  modules/snapshot/internal/JavaParserSnapshots.java
~ utils/Stats.java  modules/measure/{ComponentMeasures,Measurement}.java  modules/measure/internal/DefaultCoherence.java
~ modules/reports/internal/{JsonReport,HtmlReport}.java  golden/report.json, index.html
~ modules/check/Maxima.java
+ coherence-maven-plugin/src/it/check-fan-out/
```

What the user sees in `index.html`:

```text
| Reach (higher means a change there has to read more)                     |
| Component | Reach p90 | normalized | Fan-out p90 | Unresolved            |
| orders    |        41 |       0.64 |           7 | 3.1%                  |
| catalog   |        12 |       0.30 |           4 | n/a                   |
| Note: 18% of types form one tangle; reach there mostly measures it.      |
```

The Unresolved column shows the component's own share, and `n/a` when its types use no type names. The header of
`index.html` gains the item `unresolved references: 1.2%`, the project share.

## The tests that prove it

- **`DependencyGraphTest`:**
  - Edges:
    - A uses B in a field, a parameter and an import, and uses C: fan-out 2, and B's fan-in 1.
    - A imports `x.y.*` and names B: there is an edge to x.y.B only, and `java.util.*` adds no edge.
    - A name in the own package gives an edge to it.
    - `Util` named in both wildcard packages: no edge, counted unresolved (ambiguous own code).
    - `Util` declared in the own package and in a wildcard-imported package: the own package wins, so one edge to
      the own `Util`, and none unresolved.
    - A name that no own package declares is external: no edge, none unresolved. Three rows: `Entity` under
      `import jakarta.persistence.*`, `Entry` inherited from `java.util.Map`, and a missing name in the own package.
    - An imported `ext.List` beats a same-package `List`.
    - A nested `B` shadows the package's `B`; a name that appears only in a comment or a string makes no edge.
    - `import static p.Q.m` links to `p.Q`.
    - A type referencing itself has fan-out 0.
  - Nested types:
    - A member type inherited from an implemented interface resolves to the interface's top-level type; so does one
      inherited by a nested type, and one inherited through two supertypes.
    - `import p.Outer.*` and `import p.Outer.Inner` give an edge to `p.Outer`; so does `Outer.Inner`, written with
      its owner and imported or in the own package.
    - A member type of a type that is neither a supertype nor imported (`import b.*`, `Inner` of `b.Outer`) is
      external: no edge, none unresolved.
    - A member type that two types imported on demand (`import b.One.*`, `import b.Two.*`) both declare is
      unresolved.
  - Excluded types: a use of a type of an excluded folder in a wildcard-imported package, of an excluded module in
    the own package, and of a member type inherited from an excluded supertype each leave the unresolved share at 0.
    The excluded files add no file, no skipped file, no component, no map type and no usage.
  - Unresolved share: a component has its own share (1 of 3 names, one of them fitting two own types), 0 when no
    name is ambiguous, and `null` when its types use no names. The project share (0.25, 1 of 4 names) is its own
    figure.
  - Reach:
    - Diamond A->B, A->C, B->D, C->D, D->E, E->F at depth 3: A 4, D 2.
    - Cycle B->C->D->B: 2 each.
    - Hub H on A->H->X: A 1.
    - Chain A->B->C->D->E at depth 3: A 3.
  - Aggregates:
    - fan-out values 1, 2, 3, 4, 10 give p90 10 and max 10.
    - An empty component gives `null`.
    - 6 of 10 types in one strongly connected component give `largest_scc_share` 0.6.
  - A 1000-type synthetic graph finishes in under 10 seconds.
  - Adding an edge to an unreachable type raises reach by at least 1.
- **`SnapshotsTest`:**
  - `referencedNames` lists the names from a field, a parameter, a cast and a supertype. A method reference on a
    variable (`secrets::masked`, `secrets.inner::masked`) names no type; one on a type (`String::valueOf`,
    `Orders::new`, `x.y.Orders::new`) names it.
  - `supertypes` and `memberTypes` list the `extends` and `implements` names of the type and its nested types, and
    the member types one level down.
  - The types of excluded files are in `excluded`, and an excluded file that does not parse is not in `skipped`.
- **`StatsTest`:** median 3 and p90 10 for [1,2,3,4,10]; `null` for an empty list.
- **`BreachesTest`, `MaximaTest`:** rows for the two new maxima, including `off`.
- **`ReportsTest`:** the Reach table shows each component's own unresolved share, `n/a` when it has none; the header
  shows `unresolved references`; `report.json` holds `unresolved_references` per component.
- **`CommandRunTest`:** a fixture of five chained types, each importing `billing.*` and `lib.*`, the last naming
  `Dup`, which both packages declare. `measure` writes reach p90 3 (0.6) and `unresolved_references` 0.2 (1 of 5
  names) to `report.json`, and the Reach row shows 20.0%.
- **Invoker integration test `check-fan-out`:** the build fails over `coherence.maxFanOutP90`.

The named test methods are in [the test list](5-see-how-far-a-change-reads-test-list.md).

## How a human sees it working

1. The maintainer reruns `java -jar coherence-cli-<version>-all.jar measure --repo . --profile coherence.json
   --out ../coherence-out`.
2. In `index.html` the "Reach" section lists first the component where a type reaches the most others within three
   steps. Beside it are the fan-out p90 and the share of its own type names that two or more own types fit. The header
   shows the same share for the whole project.
3. They now know which component to split or untangle so that changes there need less reading.

## Depends on

- Slice 1: this slice reuses the parse model, `measure` and the report writer.
- Slice 4: it reuses `Maxima`, `Breaches` and the `check` goal for the two new maxima.
