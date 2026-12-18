# Slice 14 -- See the classes that use the most, and the dependency magnets that most classes use

Part of [Measure the coherence of a Java codebase](../measure-coherence.md).

The maintainer cares most about two kinds of class. One uses many other classes (fan-out); the other is a dependency
magnet that many classes point to (fan-in). A magnet spreads every change it gets to its users. The report lists the
worst ten of each, and fan-in gets a maximum, so a growing magnet fails the build the way a growing fan-out does.

## The change

- **Fan-in measure.** `fan_in_p90`, the 90th percentile of the component's types' fan-in (already in `Degree` and in
  `report.json` since slice 5), becomes a checked measure:
  - `Measure` gains `FAN_IN_P90` (key `fan_in_p90`, label `fan-in p90`);
  - the profile's `maxima` and `Profile.MAXIMUM_MEASURES` accept it;
  - the plugin gains `coherence.maxFanInP90` on `report` and `check`;
  - `Breaches`, the component score, the project score and the check message include it like `fan_out_p90`;
  - `Maxima.BUILT_IN` stays empty (K2).
- **Class fan-in.** `ClassMeasures` gains `int fanIn`, the number of project types that use the type (slice 5's
  dependency graph). `ClassScore` adds the ratio `fanIn / fan_in_p90` maximum.
- **Two lists replace "Least coherent classes".**
  - `index.html` shows "Uses the most classes" and "Used by the most classes": the ten types with the highest
    fan-out and the ten with the highest fan-in. Rank by the count, then by class name.
  - Columns: Rank, Class, Component, Fan-out (or Fan-in), Value / maximum, Class score, Mixes ways, Crosses ways.
  - Value / maximum prints `n > m` only when n exceeds m, `n <= m` otherwise, and the bare count with no maximum
    (fan-out or fan-in `off` or unset).
  - Class score is slice 13's, including fan-in, or `n/a` with no maximum.
  - A list ranks by counts, so it is shown even when no maximum is set. A codebase with no usages shows "No class
    uses another project class" under both headings.
- **Near and over.** `index.html` marks a value against its maximum, so the eye finds the figures that need action:
  - **Near** is from 80% of the maximum up to and including it (yellow). **Over** is above it (red). A value below
    80%, or a measure with no maximum, is not marked.
  - The mark sits on the cell and on its row, or on the list item or the project score line. A row takes the mark of
    its worst cell.
  - Every mark has a visually hidden text, "near the maximum" or "over the maximum", so colour is not the only
    signal.
  - It covers the component table, the Reach, Cross-family reach, paradigm mix and suppressions listings, both class
    lists and every score (a score against 1.00).
  - `coherence.css` holds the two colours and the hidden-text rule.
- **report.json.** `worst_classes` is replaced by `most_using` and `most_used`, each `[{name, component, count,
  maximum, score, mixes_ways, crosses_ways}]`, with `maximum` and `score` null when there is none.
- **Out of scope:** a fan-in figure for history or validation (slice 10 validates the existing measures only).

## The tests that prove it

- `MaximaTest`, `BreachesTest`, `CheckMessageTest`, `ProfileFactoryTest`: `fan_in_p90` is accepted, refused when not
  a number above 0 or `off`, breaches over its maximum and is named `fan-in p90`.
- `ClassMeasuresTest`: a type used by three project types has `fanIn` 3; uses from outside the project do not count.
- `ClassScoreTest`: fan-in 12 against a maximum of 6 gives 2.00 from `fan_in_p90`.
- `ReportsTest`: golden `index.html` shows both lists, with ties by name, the `<=` and bare-count cells and the
  no-usage text. Golden `report.json` holds `most_using` and `most_used` and no `worst_classes`.
- `StandingTest`: 7.0 of 10 is within, 8.0 and 10.0 are near, 10.01 is over; a score of 0.79 is within, 1.0 near,
  1.0001 over.
- `ReportsTest`: a component row, a class row, the listings and the score line carry `near` or `over` with the
  hidden text, and a row takes its worst cell; `coherence.css` holds the colours and the hidden-text rule.
- `CommandRunTest`: `check` with `fan_in_p90` 2 on a fixture whose magnet has fan-in 3 exits 7, naming
  `fan-in p90 3 > 2`.
- Invoker IT `check-fan-in`: `-Dcoherence.maxFanInP90=2` fails the build with the same message, and `off` passes.

## How a human sees it working

- Mira opens `index.html` and sees the dependency magnet `Json` at the top of "Used by the most classes", with
  `64 > 40`, its row red. A figure at 80% of its maximum or more shows yellow.
- She lowers `fan_in_p90` in the profile below today's value, runs `check`, and the build fails naming that
  component.

## Depends on

Slice 13 (class measures, class score, the list sections), slices 4 and 7 (maxima, check, score), slice 5 (the
dependency graph).
