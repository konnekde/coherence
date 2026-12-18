# Test list -- Slice 14 -- See the classes that use the most, and the dependency magnets that most classes use

The walking rules (one line per cycle, `(likely green)`, `(changes)`, `(gap)`) are in [test-list.md](test-list.md).
The scenarios are in [14-see-dependency-magnets.feature](14-see-dependency-magnets.feature); every line cites the
scenario it pins by its exact title. Test classes are under `coherence-cli/src/test/java/tech/konnek/coherence/`
unless named as an invoker IT.

## Slice 14 -- See the classes that use the most, and the dependency magnets that most classes use

[`14-see-dependency-magnets.feature`](14-see-dependency-magnets.feature)

### Tracer bullet: one magnet, from the dependency graph to the top of "Used by the most classes"

- [x] ClassMeasuresTest: a type used by three project types has `fanIn` 3, and an import from `java.util` adds none -- "A dependency magnet tops the fan-in list with its count against the maximum"; fails: `ClassMeasures` has no `fanIn`
- [x] ReportsTest: golden `index.html` shows "Used by the most classes" with `Json` first and `64 &gt; 40`, and "Uses the most classes" beside it; golden `report.json` holds `most_using` and `most_used` and no `worst_classes` -- "report.json holds both lists instead of worst_classes"; fails: only the class-score list exists
- [x] CommandRunTest: `measure` on a fixture with a magnet used by three classes lists it first under "Used by the most classes" -- "The report lists the ten classes that use the most classes and the ten used by the most"; fails: no fan-in list (end-to-end, closes the tracer)

### The two lists

- [x] ReportsTest: twelve distinct fan-outs and twelve distinct fan-ins give ten rows each, highest first -- "The report lists the ten classes that use the most classes and the ten used by the most"; fails: eleven rows, or wrong order
- [x] ReportsTest: two classes tied at the tenth fan-in keep the one first by name -- "Ties in a list are broken by class name"; fails: unstable tie order
- [x] ReportsTest: with no maxima both lists show bare counts and class score `n/a` -- "The lists rank by counts even when no maximum is set"; fails: the lists are hidden without maxima (slice 13's no-maximum text)
- [x] ReportsTest: a value at or under its maximum prints `&lt;=`, over it `&gt;` -- "A dependency magnet tops the fan-in list with its count against the maximum"; fails: always `&gt;` (likely green, slice 13's fix)
- [x] ReportsTest: three classes using no project class give "No class uses another project class" under both headings -- "A codebase whose classes use no other project class has empty lists"; fails: empty tables
- [x] ReportsTest (changes): slice 13's "Least coherent classes" tests and goldens are replaced by the two lists; its `<=` test moves to the new section -- "report.json holds both lists instead of worst_classes"; fails: the old section still renders

### Fan-in as a checked measure

- [x] MaximaTest: `fan_in_p90` resolves from the profile, the pom parameter wins, and `off` disables it -- "A component over the fan-in maximum fails the check"; fails: unknown measure
- [x] ProfileFactoryTest: `"fan_in_p90": "x"` is refused, naming the measure -- "A fan-in maximum that is not a number above 0 or off is refused"; fails: the value is accepted
- [x] CommandRunTest: `measure` with `"fan_in_p90": "x"` exits 4 -- "A fan-in maximum that is not a number above 0 or off is refused"; fails: exit 0 (likely green once the profile refuses it)
- [x] BreachesTest: a component with fan-in p90 3 against 2 breaches, at 2 it does not -- "A component over the fan-in maximum fails the check"; fails: fan-in not checked
- [x] CheckMessageTest: the breach reads `fan-in p90 3 > 2  (whole component)` -- "A component over the fan-in maximum fails the check"; fails: no label
- [x] CommandRunTest: `check` with `fan_in_p90` 2 on the magnet fixture exits 7 and names `fan-in p90 3 > 2` -- "A component over the fan-in maximum fails the check"; fails: exit 0
- [x] ClassScoreTest: fan-in 12 against 6 with no other ratio above 1 gives 2.00 from `fan_in_p90` -- "Fan-in enters the class score"; fails: fan-in left out of the class score
- [x] Invoker IT `check-fan-in`: `-Dcoherence.maxFanInP90=2` fails naming `fan-in p90 3 > 2`, and `off` passes -- "The Maven check goal fails on the fan-in maximum and passes with it off"; fails: unknown parameter

### Follow-up: near and over (user decision)

- [x] StandingTest `a_value_stands_within_near_or_over_its_maximum` (7.0, 8.0, 0.56 of 0.7, 9.0, 10.0 and 10.01 against 10 and 0.7) and `a_score_is_a_value_against_a_maximum_of_1` (0.79, 0.7999999999999999, 1.0, 1.0001) -- "A figure stands within, near or over its maximum, and the page says it in words"; fails: no `Standing`
- [x] ReportsTest `a_component_row_its_figure_and_the_score_line_stand_against_the_maximum` (six rows, the last with the maximum `off`): the row, the figure cell, the score cell and the score line carry the mark and the hidden text -- "A figure stands within, near or over its maximum, and the page says it in words" and "A figure with no maximum is not marked"
- [x] ReportsTest `a_class_row_its_value_and_its_score_stand_against_the_maximum` (3, 4, 5 and 6 of 5) -- "A class count stands against its maximum in the class lists"
- [x] ReportsTest `the_reach_cross_family_paradigm_mix_and_suppression_listings_mark_their_figures_and_a_row_by_its_worst` -- "A row takes the mark of its worst cell"
- [x] ReportsTest `coherence_css_colours_near_yellow_and_over_red_and_keeps_the_notice_for_screen_readers` -- "The stylesheet colours near yellow and over red and keeps the words for screen readers"
