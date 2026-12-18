# Test list -- Slice 12 -- See which classes use which, inside their packages, on one zoomable picture

The walking rules (one line per cycle, `(likely green)`, `(changes)`, `(gap)`) are in [test-list.md](test-list.md).
The scenarios are in [12-see-the-class-map.feature](12-see-the-class-map.feature); every line cites the scenario it
pins by its exact title. Test classes are under `coherence-cli/src/test/java/tech/konnek/coherence/` unless named as
an invoker IT. `graph.svg` is plain text: tests read its elements and compare it with a golden file.

## Slice 12 -- See which classes use which, inside their packages, on one zoomable picture

[`12-see-the-class-map.feature`](12-see-the-class-map.feature)

### Tracer bullet: one class and one interface, from the parser to a green and a blue circle in graph.svg

- [x] SnapshotsTest: `interface OrderRepository {}` gives `isInterface` true and `class OrderService {}` false -- "A class is a green circle and an interface a blue circle inside the yellow box of its package"; fails: `ParsedType` has no `isInterface`
- [x] CoherenceTest: a measurement of `orders.OrderService` and `orders.OrderRepository` holds a `TypeMap` with both `TypeNode`s in package `orders` and no usage -- "A class is a green circle and an interface a blue circle inside the yellow box of its package"; fails: `Measurement` has no type map
- [x] ReportsTest: writing that measurement writes `graph.svg` equal to a golden file: a `circle` of class `class` filled `#3db87a` and one of class `interface` filled `#3b82f6`, both inside the `rect` of class `package` (top-level fill `#fef9e7`) labelled `orders` -- "A class is a green circle and an interface a blue circle inside the yellow box of its package"; fails: no `graph.svg`
- [x] CommandRunTest: `measure` on a fixture exits 0 and writes `report.json`, `index.html`, `graph.svg` and `coherence.css` -- "measure writes graph.svg and coherence.css with its reports and replaces them on the next run"; fails: only two files written (end-to-end, closes the tracer)

### What the picture holds

- [x] SnapshotsTest: an interface, an `@interface`, a class, an enum and a record give `isInterface` true, true, false, false, false -- "Annotations count as interfaces and enums and records as classes"; fails: the annotation type counts as a class, or enum/record as interfaces
- [x] CoherenceTest: A uses B, B uses A, A uses itself and A imports `java.util.List` give the usages A to B and B to A only -- "A use between two classes is a line, drawn once per direction and never to itself"; fails: the self-use or the external import is a usage
- [x] ReportsTest: the labels of `OrderService`, `URLParser`, `lower` and the interface `OrderRepository` are `OS`, `URLP`, `l` and `OrderRepository`, read from the `<text>` labels in `graph.svg` -- "A class is labelled with the capital letters of its name and an interface with its name"; fails: full class names, or no first-character fallback
- [x] ClassMapLayoutTest: `com.example.orders` and `com.example.orders.mail` give a box labelled `mail` whose rectangle lies inside the box labelled `com.example.orders` -- "A package inside another package is a box inside its box, named relative to it"; fails: the boxes sit side by side, or the nested box carries its full name
- [x] ClassMapLayoutTest (gap; the slice states it, no scenario): the same package declared in two modules gives one box -- (no scenario: merge rule)
- [x] ClassMapLayoutTest: 40 classes in 6 packages using each other: no two circles overlap, no two sibling boxes overlap, every circle lies inside its box -- "No two circles overlap and every circle stays inside its package box"; fails: the layout places circles without overlap removal
- [x] ClassMapLayoutTest: the same measurement laid out twice gives identical figures -- "The same code gives the same class map"; fails: unseeded randomness or unsorted input
- [x] ReportsTest: a measurement of 1000 classes writes a well-formed `graph.svg` (it parses as XML) with 1000 class circles within a few seconds -- "A picture of a thousand classes is written within seconds"; fails: an O(n^2) layout over all types, or unescaped names

### The page

- [x] ReportsTest: golden `index.html` has the "Class map" section with `graph.svg`, the alt text "Class map: 2 classes, 2 interfaces, 2 packages, 3 usages" and the buttons `+`, `-` and `Reset` -- "index.html shows the class map in a viewer that zooms and pans"; fails: no section
- [x] ReportsTest: golden `index.html`, `history.html` and `validation.html` each link `coherence.css`, and golden `coherence.css` holds `#2e3a8c`, `#ff7a59`, `Space Grotesk`, `Outfit` and no `url(` or `@import` -- "Every report page uses the konnek.tech stylesheet"; fails: no stylesheet
- [x] CommandRunTest (gap; the scenario names all three commands): `history` and `validate` write `coherence.css` next to their pages and no `graph.svg` -- "Every report page uses the konnek.tech stylesheet"; fails: only `measure` writes the stylesheet
- [x] ReportsTest `every_page_credits_konnek_in_its_header_and_its_footer` (three rows: `index.html`, `history.html`, `validation.html`): the credit line with both links sits in `<header>` right after `<body>` and in `<footer>` before the sort script -- "Every report page credits konnek in its header and its footer" (follow-up, user decision)

### Files

- [x] CommandRunTest: a second `measure` replaces `graph.svg` and `coherence.css` (their modification times change and no `.tmp` file remains) -- "measure writes graph.svg and coherence.css with its reports and replaces them on the next run"; fails: the new files are left as temporary files (likely green with D4's write-then-rename)
- [x] CommandRunTest: an unwritable `--out` exits 5 and writes neither `graph.svg` nor `coherence.css` -- "An output folder that cannot be written is refused and leaves no class map"; fails: the picture is written before the refusal (likely green)
- [x] Invoker IT `report-class-map`: the `report` goal writes `target/coherence/graph.svg` and `coherence.css` next to `index.html` -- "The Maven report goal writes the class map next to its report"; fails: the plugin writes only the old files (likely green through `Reports`)
