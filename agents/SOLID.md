# Keep code SOLID

- The minimalism ladder in [`CLAUDE.md`](../CLAUDE.md#how-to-work-here) decides **whether** code should
  exist; SOLID decides **where the seams go** once it does.
- Apply it to the change at hand, never to add a layer nobody asked for: an interface with one
  implementation, one caller and no boundary between them is a speculative feature - the ladder already
  refused it.
- Each principle below: one rule, then a **test you can answer while looking at the code**, then a
  Wrong/Correct pair from a worked example.

## S -- Single responsibility

**A class has one reason to change. Say what it does in one sentence; if the sentence needs "and", it is two
classes.**

**The test:**
- Name who would file the bug that changes this class.
- Two different owners -- the git reader and the report format, the profile file layout and the
  ranking rule -- means two classes.
- A reader class (`*Reader`, `*Parser`) that also decides what a value *means* has two owners by
  construction.

```java
Wrong (one class reads the profile file and also decides which mixes are worth ranking):

    class ProfileFile {
        // parses coherence.json, validates the ways, and picks the rows to rank
        List<MixRow> read(Path file, Measurement measurement);
    }

Correct (one class per reason to change):

    final class ProfileRules {                           // the file layout
        Profile load(Path file);
    }

    final class Ranking {                                // the product's rule for "worst first"
        static List<MixRow> of(Measurement measurement);
    }
```

- Same rule one level down: one method, one level of abstraction; the section headings you were
  about to write as comments are the method names.

## O -- Open/closed

**Adding a case adds a type. Construction is the one place that switches on the case; everything downstream
holds the interface and does not change.**

**The test:** Ask "what does a third report format touch?" If the honest answer names anything beyond the new
class and the construction switch's arm, the case leaks.

```java
Wrong (construction decides the format, and then every consumer decides it again):

    Report create(String format) {
        return switch (format) { ...one arm per format... };
    }

    void write(String format, Measurement measurement, Path out) {
        if (format.equals("html")) {
            writeHtml(measurement, out);
        } else {
            writeJson(measurement, out);
        }
    }

Correct (one switch, at construction; the consumer holds the interface):

    ReportWriter create(Format format) {
        return switch (format) {
            case JSON -> new JsonReportWriter();
            case HTML -> new HtmlReportWriter();
        };
    }

    void write(ReportWriter writer, Measurement measurement, Path out) {
        writer.write(measurement, out);              // the caller never asks the format
    }
```

**An exhaustive `switch` over a closed enum is not an open/closed violation** -- it is the required style here
(a case per known value, no `else`/ternary folding, `default` only for genuinely unknown input).
- The principle forbids the *same* switch appearing in a second and third class.
- One switch that constructs is the extension point; a switch that re-derives the kind downstream is the
  smell.

## L -- Liskov substitution

**Every implementation honours the contract the caller was promised. A subtype may not throw where the return
type says "value", tighten a precondition, or silently do nothing.**

**The test:** Read the *caller*, not the subtype. A `try`, an `instanceof` or a null check that exists only
because one implementation misbehaves is the caller paying for a broken contract.

```java
Wrong (the subtype answers with an exception where the type says List):

    @Override
    public List<ParsedType> parse(SourceFile file) {
        throw new UnsupportedOperationException("kotlin files are not supported");
    }

Correct (the contract already has a failure value; answer with it):

    @Override
    public Parsed parse(SourceFile file) {
        return Parsed.skipped(file, "kotlin files are not supported");
    }
```

- The caller loops over modules and asks `computation.skipped()`; there is no `catch` in that loop. An
  implementation that throws is not substitutable for one that does not: one unsupported module takes the
  whole report down.

## I -- Interface segregation

**A client depends only on the methods it calls. Split an interface by client, not by entity.**

**The test:** For every class that takes the interface, count the methods it never calls. A client using two of
eight is holding somebody else's contract, and gets recompiled -- and re-reviewed -- for changes that can't
affect it.

```java
Wrong (one interface for everyone; the threshold check can now write files):

    public interface TypeSource {
        List<ParsedType> typesIn(SourceTree tree);
        Map<String, Double> shares(Measurement measurement);
        void writeHistory(Path file, List<Measurement> samples);
        List<Measurement> readHistory(Path file);
    }

Correct (the same four, split by client):

    public interface Types {                     // what the measure needs
        List<ParsedType> typesIn(SourceTree tree);
        Map<String, Double> shares(Measurement measurement);
    }

    public interface History {                   // what the history command needs
        List<Measurement> read(Path file);
        void write(Path file, List<Measurement> samples);
    }
```

- One implementation may implement several interfaces. Segregation is about what the **caller** holds, not
  how many classes you end up with.
- **Segregation is not one method per interface.** An interface still offers one way to do one thing;
  splitting a coherent interface into single-method interfaces is the opposite failure, not a stricter
  reading of this one.
- **One client, one interface.** Operations the same client calls stay on one interface even when they are
  different concerns. A second client with a disjoint need gets its own.

## D -- Dependency inversion

**The policy declares the interface; the detail implements it. The arrow points at the domain, never out of
it.**

**The test:** Ask which side owns the interface *file*. If the domain imports an interface that lives beside
its HTML or JSON implementation, nothing was inverted -- only the dependency was renamed.

```java
Wrong (the reports class is typed as the detail, so it cannot be built without the HTML format):

    package tech.konnek.coherence.modules.reports.internal;
    import tech.konnek.coherence.modules.reports.internal.html.HtmlReportFile;

    final class FileReports implements Reports {
        private final HtmlReportFile html;            // names how the file is written in its own type
    }

Correct (the field is typed as an interface the domain owns, so the detail comes to it):

    package tech.konnek.coherence.modules.reports.internal;     // the domain owns the port
    public interface ReportFile {
        void write(Measurement measurement, Path file) throws IOException;
    }

    final class FileReports implements Reports {
        private final ReportFile html;                // asks for a file to be written, does not name how
    }

    package tech.konnek.coherence.modules.reports.internal.html; // the detail implements it
    public final class HtmlReportFile implements ReportFile { ... }
```

- The domain (`measure.internal`'s `ParadigmMix`, the value records) compiles without the report formats, and the
  Maven plugin module depends on the cli jar's public packages, never the reverse -- the module graph and
  `ModuleRulesTest` make the inversion a compile-time fact, not a convention. Layout:
  [`MODULES.md`](MODULES.md).
- Take the interface, never the implementation; the module's factory is the one place that constructs the
  detail.
- **An inversion needs two sides.** An interface inverts something only when two production classes
  implement it, or a caller outside its package names it. One implementation, one caller: the interface is a
  rename of the class. A test fake is not a second implementation; delete the interface and test the class.

## The check, in order

Run it on the class you are about to write or the one you are about to extend.

| What you can see | Principle | What to do |
|---|---|---|
| The one-sentence description needs "and" | S | Split by reason to change; move the rule to a named domain type |
| A rule lives in a `*Reader` / `*Parser` | S | The reader reads; the judgement is a domain class |
| The same `switch` over a kind in a second class | O | One switch at construction; downstream holds the interface |
| A new case means edits in five files | O | The case is leaking; give it a type and one factory arm |
| The caller has a `try` or `instanceof` for one impl | L | The impl broke the contract; answer with the contract's failure value |
| An implementation throws where the type says value | L | Return the failure value |
| A client calls two of the interface's eight methods | I | Split the interface by client; one class can implement both |
| An interface grew methods for a second caller | I | Second interface, same class -- not a wider first one |
| `internal` imports an adapter type (`internal.html`) | D | Declare the port in `internal`; implement it in the adapter |
| An interface exists with one impl and no boundary | -- | Delete it; the minimalism ladder already said no |
