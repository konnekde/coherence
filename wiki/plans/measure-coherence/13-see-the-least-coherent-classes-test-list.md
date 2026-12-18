# Test list -- Slice 13 -- See the ten least coherent classes, and sort every table

The walking rules (one line per cycle, `(likely green)`, `(changes)`, `(gap)`) are in [test-list.md](test-list.md).
The scenarios are in [13-see-the-least-coherent-classes.feature](13-see-the-least-coherent-classes.feature); every
line cites the scenario it pins by its exact title. Test classes are under
`coherence-cli/src/test/java/tech/konnek/coherence/`. The sort script runs in a browser only; its tests check the
markup and the sort rule's input, and the maintainer checks the behaviour in a browser (no browser runner is added).

## Slice 13 -- See the ten least coherent classes, and sort every table

[`13-see-the-least-coherent-classes.feature`](13-see-the-least-coherent-classes.feature)

### Tracer bullet: one class over a fan-out maximum, from the parser to the top of the list

- [x] SnapshotsTest: a class declared over 12 lines has `lines` 12 -- "A class scores its highest ratio and names the measure behind it"; fails: `ParsedType` has no `lines`
- [x] ClassMeasuresTest: a class using 10 project types has `fanOut` 10 in its `ClassMeasures` -- "A class scores its highest ratio and names the measure behind it"; fails: no class measures
- [x] ClassScoreTest: fan-out 10, reach 0.25, no suppressions against maxima 5 / 0.50 / 5.00 give 2.00 from `fan_out_p90` -- "A class scores its highest ratio and names the measure behind it"; fails: no `ClassScore`
- [x] ReportsTest: golden `index.html` shows the "Least coherent classes" table with `Router` first, `2.00`, `fan-out p90`, `10 > 5`; golden `report.json` holds the matching `worst_classes` entry -- "report.json holds the worst classes with their measure, value and maximum"; fails: no section
- [x] CommandRunTest: `measure` on a fixture with maxima lists its top class first in `index.html` -- "The report lists the ten classes with the highest class score, ties by name"; fails: `Measurement` has no `worstClasses` (end-to-end, closes the tracer)

### The class score

- [x] ClassScoreTest: with fan-out `off`, reach 0.25 against 0.50 gives 0.50 from reach; a measure with no maximum and a null value are skipped -- "A measure that is off or has no maximum does not count in the class score"; fails: `off` counted as 0 or as a ratio
- [x] ClassScoreTest: no maximum at all gives a null class score -- "With no maximum set no class gets a score"; fails: 0.00 instead of null
- [x] ClassMeasuresTest: reach is the types reached within depth 3 over the component's type count; suppressions per kloc use the class's own lines -- "A class scores its highest ratio and names the measure behind it"; fails: component-level figures reused
- [x] ClassMeasuresTest: `Store` importing `jakarta.persistence` and `java.sql` is `mixesWays`; with the mix declared intentional it is not -- "A class that uses two ways of one job is flagged, unless the mix is intentional"; fails: intentional mixes flagged
- [x] ClassMeasuresTest: A (jpa) using a plain class that uses B (jdbc) is `crossesWays`; at depth 4 it is not -- "A class that reaches a class of another way is flagged as crossing ways"; fails: no flag, or no depth limit

### The list

- [x] ReportsTest: twelve classes with distinct scores plus two tied at the tenth give ten rows, highest first, the tie broken by name -- "The report lists the ten classes with the highest class score, ties by name"; fails: eleven rows, or tie order unstable
- [x] ReportsTest: no maxima give "No class score: no maximum is set" and `worst_classes: []` -- "With no maximum set no class gets a score"; fails: an empty table or a missing key
- [x] ReportsTest: each `worst_classes` entry has name, component, score, measure, value, maximum, mixes_ways and crosses_ways -- "report.json holds the worst classes with their measure, value and maximum"; fails: a missing field

- [x] CommandRunTest (likely green): a file that fails to parse yields no `worst_classes` entry and counts as skipped -- "A class in a file that fails to parse is missing from the list"; fails: a skipped file scored as 0

### Sorting

- [x] ReportsTest: every `<th>` of every table in golden `index.html` holds a `<button>`, and the page carries the sort script once -- "Every table sorts by a column, ascending then descending"; fails: plain headers
- [x] ReportsTest: the sort key of a cell is its first number (`1,234` gives 1234, `7 > 5` gives 7), and `n/a` and `-` carry the marker that sorts them last, as `data-sort` attributes the report writes -- "Numbers sort as numbers and n/a sorts last"; fails: text order puts 10.00 before 9.50
- [x] ReportsTest: the script sets `aria-sort` on activation and no header carries `aria-sort` in the written page -- "Sorting works by keyboard and announces the order"; fails: no aria-sort handling
- [x] ReportsTest (likely green): no header carries `aria-sort` and rows keep their written order -- "A page loads in the order the report wrote"; fails: the script sorts on load
- [x] ReportsTest: golden `history.html` and `validation.html` headers are sort buttons and carry the script -- "history.html and validation.html tables sort too"; fails: only index.html sorts
