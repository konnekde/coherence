# Slice 12 -- See which classes use which, inside their packages, on one zoomable picture

Part of [Measure the coherence of a Java codebase](../measure-coherence.md).

The essay draws a codebase as nodes and edges and lets the eye see a tangle. The maintainer gets the same picture of
the real code: every class and interface, the classes it uses, and the package boxes that hold them. They zoom into
the part a measure flagged. All report pages get one stylesheet in the konnek.tech design.

## The change

- **Interfaces.** `ParsedType` gains `boolean isInterface`, true for an `interface` and an `@interface`. An enum or a
  record is a class.
- **Type map.** `measure` adds `TypeMap(List<TypeNode> types, List<Usage> usages)` to `Measurement`:
  - `TypeNode(String name, String packageName, boolean isInterface)` covers every type the measure counts.
  - `Usage(String from, String to)` is one project-internal use, resolved as slice 5's dependency graph resolves it.
    A use in both directions is two usages, and a type using itself is left out.
  - `report.json` does not carry the map.
- **Package boxes.** Every package that declares a type gets a box. It sits inside the box of its nearest ancestor
  package that also has one; boxes with no such ancestor sit side by side.
  - A top box is labelled with its full package name, a nested box with its name relative to its parent box (e.g.
    `mail` inside `com.example.orders`).
  - The same package in two modules is one box.
- **Layout** (`reports`):
  - Inside each box, its circles and child boxes are placed by a force-directed layout: usages pull, everything
    repels, overlaps are removed.
  - Each box then sizes to fit its content plus padding.
  - The layout is deterministic: sorted input, fixed seed, fixed iteration count.
- **Drawing** (`reports`, plain SVG text, no dependency): `graph.svg`, vector so it stays sharp at any zoom, on a
  white background in the decoherence-page style:
  - usages are straight `<line>`s in slate `rgb(71 85 105)` at 28% opacity, without arrowheads, drawn under the circles;
  - classes are green `<circle>`s (`#3db87a`) and interfaces blue ones (`#3b82f6`), all the same size, with a faint
    outline;
  - packages are yellow `<rect>` boxes, a step darker per nesting level (`#fef9e7`, `#fdf0b8`, `#fde68a`, then
    `#fcd34d` below), with the border `#d4a017`; children are packed tightly towards their box's centre;
  - **Labels.** An interface is labelled with its simple name. A class is labelled with the capital letters of its
    simple name only (`OrderService` gives `OS`, `URLParser` gives `URLP`), or with its first character if it has
    none.
  - Every element carries `class` (`package`, `class`, `interface`, `usage`) and `data-name`; names are XML-escaped;
    a `viewBox` covers the layout.
- **Viewer.** `index.html` gains a "Class map" section that shows `graph.svg` (as an `<img>`) in a viewer with no library and no
  download:
  - the mouse wheel zooms around the pointer, a drag pans, and `+`, `-` and `Reset` buttons do the same;
  - with the viewer focused, the arrow keys pan and `+`/`-` zoom;
  - the image has alt text: "Class map: N classes, M interfaces, P packages, U usages".
- **Stylesheet.** `coherence.css` is written next to `index.html`, `history.html` and `validation.html`, and each page
  links it. It is in the konnek.tech design:
  - indigo `#2e3a8c` headings and links, with coral `#ff7a59` accents;
  - a soft surface `#f2f4fa` for table headers;
  - Space Grotesk at weight 300 for headings and Outfit for body text, falling back to `system-ui`, with nothing
    downloaded;
  - small corner radii (0.15-0.4rem) and the website's focus ring.
- **Credit line.** Every page (`index.html`, `history.html`, `validation.html`) carries "made by konnek.de with love,
  published on konnek.tech" in a `<header>` right after `<body>` and in a `<footer>` before the sort script. Both
  names link to `https://konnek.de` and `https://konnek.tech`.
- **Files.** Each run replaces `graph.svg` and `coherence.css` with its other files, all written first and then
  renamed (D4). `measure` and the `report` goal write `graph.svg`; `history` and `validate` write `coherence.css`
  only.
- **Out of scope:** the Maven site page (fluido skin), a raster picture, sizing circles by lines, and colours per job.

## The tests that prove it

- `SnapshotsTest`: an interface, an `@interface`, a class, an enum and a record give `isInterface` true, true,
  false, false, false.
- `CoherenceTest`: `A` uses `B` and `B` uses `A`, plus `A` using itself, give the usages A to B and B to A only; an
  external import gives none.
- `ClassMapLayoutTest` (`reports`, through the public `Reports` write and a read-back of the elements of
  `graph.svg`):
  - every circle lies inside its package box, and every child box inside its parent;
  - no two circles overlap, and no two sibling boxes overlap;
  - the same measurement laid out twice gives the same figures.
- `ReportsTest`:
  - golden `index.html` and `history.html` link `coherence.css` and show the "Class map" section with the alt text;
  - golden `coherence.css` holds the konnek.tech tokens;
  - each of the three pages carries the credit line, linked, in its header and in its footer;
  - golden `graph.svg`: a class is a green circle, an interface a blue one, inside a yellow package box;
  - a 1000-class measurement writes a well-formed `graph.svg` in a few seconds;
  - the labels: `OrderService` is labelled `OS`, `URLParser` `URLP`, `lower` `l`, and an interface its full name.
- `CommandRunTest`: `measure` writes `report.json`, `index.html`, `graph.svg` and `coherence.css`; a second run
  replaces them; an unwritable `--out` exits 5 and leaves none of the four.
- Invoker IT `report-class-map`: the `report` goal writes `graph.svg` and `coherence.css` next to `index.html`.

## How a human sees it working

- Mira runs `measure`, opens `index.html` and sees the page in the konnek.tech look.
- In "Class map" she sees yellow package boxes holding green and blue circles joined by thin grey lines.
- She zooms into `com.example.orders`, reads the nested box `mail`, the interface names, and `MS` on the class
  `MailSender`, and follows its lines out of the box.

## Depends on

Slice 5 (the dependency graph, its resolution and unresolved share), slice 1 (reports, D4 writes).
