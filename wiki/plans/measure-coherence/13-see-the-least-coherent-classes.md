# Slice 13 -- See the ten least coherent classes, and sort every table

Part of [Measure the coherence of a Java codebase](../measure-coherence.md).

A component score says where to look; the maintainer still has to find the class to change. The report lists the
ten classes with the highest class score, each with the measure that drives it. Every table on every page sorts by
any column with one click.

## The change

- **Class lines.** `ParsedType` gains `int lines`, the lines of its declaration as JavaParser counts them, comments
  inside included.
- **Class measures** (`measure`). Each counted type gets `ClassMeasures(String name, String component, int lines,
  int fanOut, Double reachNormalized, Double suppressionsPerKloc, boolean mixesWays, boolean crossesWays)`:
  - `fanOut` is the type's fan-out from slice 5's dependency graph.
  - `reachNormalized` is the types it reaches within depth 3, divided by its component's type count, as for
    components. It is null for a component of 0 types.
  - `suppressionsPerKloc` is its suppressions per 1000 of its lines, counted as slice 2 counts them; null for 0
    lines.
  - `mixesWays` is true when the type uses two or more ways of one job, unless the profile declares that mix
    intentional.
  - `crossesWays` is true when the type is classified for a job and reaches, within depth 3, a type classified with
    another way of that job (slice 6).
- **Class score** (`check`). `ClassScore.of(ClassMeasures, Maxima)` divides each of `fan_out_p90`,
  `reach_p90_normalized` and `suppressions_per_kloc` by its maximum, skips `off`, null values and measures with no
  maximum, and takes the highest ratio and its measure. With no ratio the class score is null. The flags do not
  enter the score.
- **Top ten.** `Measurement` gains `worstClasses`: the ten highest class scores, ties broken by class name, null
  scores left out.
  - `report.json` gains `worst_classes: [{name, component, score, measure, value, maximum, mixes_ways,
    crosses_ways}]`.
  - `index.html` gains a "Least coherent classes" table after the score line, with the columns Rank, Class,
    Component, Score, Measure, Value / maximum, Mixes ways, Crosses ways.
  - With no maximum set the section says "No class score: no maximum is set".
- **Sorting.** One shared inline script, from one resource, makes every `<table>` in `index.html`, `history.html` and
  `validation.html` sortable:
  - each header is a `<button>`, so it works by click and by keyboard;
  - the first activation sorts ascending, the next descending, and the header carries `aria-sort`;
  - numbers sort as numbers (`1,234`, `0.81`, `7 > 5` by its first number), and `n/a` and `-` always sort last;
  - the page loads with the order the report wrote.
- **Out of scope:** using class scores in `check` or `history`, and a class list per component.

## The tests that prove it

- `SnapshotsTest`: a 12-line class has `lines` 12.
- `ClassMeasuresTest` (through `Coherence.measure`): fan-out, normalized reach, suppressions per kloc and both flags
  for small fixtures; an intentional mix sets no `mixesWays`.
- `ClassScoreTest`: the highest ratio wins with its measure; `off`, null and no maximum are skipped; no ratio gives
  null.
- `ReportsTest`:
  - golden `report.json` holds `worst_classes`;
  - golden `index.html` shows the "Least coherent classes" table, ten rows, ties by name;
  - the no-maximum text;
  - every table header is a sort button.
- `CommandRunTest`: `measure` on a fixture with maxima lists the expected top class first.

## How a human sees it working

- Mira opens `index.html` and reads the top class first, with the measure that put it there.
- She clicks "Score" in the component table to sort it, clicks again to reverse it, and tabs to a header and presses
  Enter to sort by keyboard.

## Depends on

Slices 2, 5, 6 and 7 (suppressions, the dependency graph, cross-family reach, maxima and score), and slice 12 (the
pages and their shared resources).
