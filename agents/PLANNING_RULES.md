# Planning rules

- This file is the procedure for writing a plan.
- Read this before writing any plan. Do the steps in order. Never skip or reorder a step.
- **Who reads the plan.** A human reads it and decides yes or no, then hands it to tooling that
  writes the code. The tooling never saw your conversation.
- Two consequences, and every rule below comes from them:
  1. What is not on the page does not exist. Never write "as discussed" or "the approach we agreed".
  2. What you guessed gets built. Never guess -- ask (Step 2).

Detectors: `COH-PR-NEVER-AS-DISCUSSED`.

## Step 1. Ask which phases to fill

- Ask the user which of the four phases to fill, once, before writing anything.
  1. Product requirements
  2. System architecture
  3. Program design
  4. Vertical slices
- Settled when: the user has named the phases.
- Never decide this yourself. Never shorten a phase you were asked to fill.
- A phase the user drops still gets its heading in the plan, with one line under it: `Not requested.`
  The reader must see the difference between "left out on purpose" and "forgotten".

Detectors: `COH-PR-DROPPED-PHASE-HEADING`.

## Step 2. Interview the user until nothing is missing

- Take the checklist of the phase you are about to write (Step 5). Ask the user for every item
  not already supplied.
- How to ask:
  1. Ask one item. Wait for the answer. Write it down. Ask the next item.
  2. Batch only items that do not depend on each other. Never more than a handful at once.
  3. Before asking, search the repo and `git log`. Never ask what the code already answers.
  4. When the user has no preference, name the options, recommend one, let the user pick.
  5. Keep asking about the same item until the answer can be built from.

```text
Wrong (cannot be built from):
  "The report shows the bad places."

Correct (can be built from):
  "One line per place, worst first: 'orders / db / database  jpa 80% jdbc 20%  0.72'. Layers with
  fewer than 5 types are not listed. The exit code is 0 whatever is listed."
```

- Never write `TBD`, a placeholder, or a default you invented.
- When an answer will not come, write this line in the plan instead:

```text
Open question: <the question>. Options: <a> / <b>. Decided by: <who>.
```

- If you guess instead of asking, the tooling builds your guess, and nobody chose it.
- Repeat this step for each phase you write; it is not a one-time preamble.

Detectors: `COH-PR-NEVER-TBD`, `COH-PR-OPEN-QUESTION-FORM`.

## Step 3. Count the use cases, then pick the files

- A slice is one **use case** (see where one job is done in competing ways, stop the build above a
  maximum), never a layer or a build stage.
- A **use case** is one complete thing a user can do, end to end.
- List the use cases. Count them.

```text
Feature "Coherence report" -> 3 use cases:
  1. See where my code does one job in competing ways
  2. Fail the build when a component exceeds a maximum
  3. Read the report as an HTML page
```

- Count is 1 -> write one file:

```text
wiki/plans/<feature-slug>.md
```

- Count is more than 1 -> write one main plan plus one sub-plan per use case:

```text
wiki/plans/<feature-slug>.md                  <- main plan: phases 1-3, and phase 4 as an index
wiki/plans/<feature-slug>/1-<use-case>.md     <- one use case
wiki/plans/<feature-slug>/2-<use-case>.md     <- one use case
```

- Self-check: count the use cases, count the sub-plan files. They always match.
- **One plan file holds at most one use case.** These are NOT use cases:

```text
Wrong (layers -- nothing is usable until the last line lands):
  1. Read the files of a commit from git
  2. Parse the files with JavaParser
  3. Compute the entropy of a layer
  4. The Maven plugin goal

Wrong (build stages of ONE use case -- these are steps inside use case 1):
  1. The command prints a hard-coded report
  2. The command reads the real files
  3. The command computes the real entropy

Wrong (the two halves of ONE use case -- setting the thing up, then using it):
  1. Configure the maximum in the pom
  2. Fail the build above the maximum

Correct (one use case per slice):
  1. See where my code does one job in competing ways
  2. Fail the build when a component exceeds a maximum
  3. Read the report as an HTML page
```

- The mock-first order is how you build one slice; put it inside that slice's sub-plan, never let
  it become the slice list.
- Same for the setup half and the doing half: building the parameter before the check that uses it
  is how you build one slice, not how you split two.

### Find the use cases when the feature is not simple

Do this, in order:

1. Write Phase 1's "What is different afterwards" as one sentence: `<person> can now <finish a job>`.
2. That sentence is use case 1 -- the whole feature at its smallest: one module, one report format,
   every option left at its default, nothing optional built.
3. Ask what else the feature lets that person do that the smallest version does not. Each answer is
   one more use case.
4. Cut along what varies **for the person**: another kind of user (a developer at the terminal, a CI
   pipeline), another output, another build tool. Never along what varies **for the machine**: the
   reader exists, the parameter parses, the computation works.

- The build order is never the slice list -- it is the order inside use case 1.
- Phase 1 is where the bad split comes from. Its "What the user does, step by step" is a numbered
  list of one person's steps through one job -- adds the plugin, sets the maximum, runs the build,
  reads the output. Cutting that list in half hands you the setup half and the doing half, and both
  read like something a user does. Never slice along that list -- it is one use case, however many
  steps it has.

### Test every slice: ship it alone

- Apply this to each candidate slice before you write its file.

```text
Ship this slice. Ship nothing else from this plan. Assume the rest never ships.
Name the person, and the job they finish now that they could not finish before.
```

- The job must happen outside coherence: the maintainer saw the three worst mixed layers of their codebase,
  the pipeline went red on a component over its maximum, the reviewer opened the report from the build
  artifacts. Configuration that parses is not a job.

| The answer you write | Verdict |
|---|---|
| "A maintainer sees which layers of her codebase mix two ways of reaching the database." | Use case. |
| "A CI pipeline fails when a component's normalized entropy is above 0.50." | Use case. |
| "A reviewer opens the report as an HTML page from the build artifacts." | Use case. |
| "The maximum parameter parses and reads back." | Build stage. Nobody's day changed. |
| "Everything is in place for the next slice." | Build stage. |
| "It does not print anything yet." | Build stage, and it says so itself. |
| "It makes the previous slice actually do something." | Build stage, and the two are one slice. |

- Two slices that only pass this test together are one slice. Merge them, put the build order
  inside the merged file.

### The worked pair

Right -- each line survives the ship-it-alone test on its own:

```text
Feature "Coherence report", sliced by what a person finishes:
  1. See where my code does one job in competing ways  (a maintainer, at the terminal)
  2. Fail the build when a component exceeds a maximum (a CI pipeline)
  3. Read the report as an HTML page                   (a reviewer, from the build artifacts)
  4. Leave generated code out of the report            (a maintainer whose module has generated sources)
```

Wrong -- the two halves of one job, in use-case clothing:

```text
Feature "fail the build above a maximum", sliced wrongly:
  1. Set up the maximum parameter
  2. Fail the build above the maximum
```

- Its own sub-plans convict it. Slice 1 would say: "It does not fail anything yet." Slice 2 would
  say: "This slice is what makes the configured maximum actually do something." Ship slice 1
  alone and the pipeline has a parameter that parses and never turns red -- no job, no answer to
  the test.
- Its use cases were there to be found. Smallest first, then what else the person can do: fail the
  build on any component above its maximum; fail it only on components changed in the branch; let a
  known-bad mix through with an explicit intended entry; fail on a project-wide mean instead.

### Sanity signals

- Smells, not rules. A smell sends you back to the ship-it-alone test; it never decides on its own.

| Signal | What it usually means |
|---|---|
| A whole feature came out as two slices | You halved a lifecycle instead of listing jobs |
| One sub-plan is far thinner than its siblings | It carries a stage, not a job |
| A slice title pairs "set up" with a later "use" | The two are one use case |

- Never use character count as the test -- a short slice that passes ship-it-alone is a slice; a
  long one that fails it is still a build stage.
- `scripts/check-wiki-docs.py` fails a file with more than one heading starting "Slice".
  The pre-commit hook runs it when `wiki/` changes.

Detectors: `COH-PR-USECASE-COUNT-MATCHES`, `COH-PR-ONE-SLICE-PER-FILE`.

## Step 4. Obey the file rules

| Rule | Do this |
|---|---|
| Location | `wiki/plans/<feature-slug>.md`; sub-plans in `wiki/plans/<feature-slug>/` |
| Sub-plan name | `<slice-number>-<slice-name>.md`, e.g. `1-see-competing-ways.md` |
| Slug | kebab-case, the feature name. Not a date. Not a ticket id. |
| Links | The main plan links every sub-plan in its folder |
| Nesting | One level only. No folder inside `wiki/plans/<feature-slug>/` |
| Size | 20000 characters maximum, per file |
| Characters | ASCII only (`0x00`-`0x7F`). Use `--`, `->`, straight quotes |
| Shipped plans | Move a delivered plan to `wiki/plans/done/`; the checker leaves it alone |
| Not this | Never put user documentation here. That belongs in the README |

- At 20000 characters: move the next use case into its own sub-plan and link it. Never delete
  diagrams to fit; never compress prose into shorthand.
- Never invent a branch name or plan a branch split. A slice touches the command line and the Maven
  plugin, and that is correct -- who lands what on which branch is decided later, by the user.
- `scripts/check-wiki-docs.py` fails on every row of that table except the last two.

Detectors: `COH-PR-PLAN-ASCII`, `COH-PR-PLAN-SIZE`, `COH-PR-SUBPLAN-NAME`, `COH-PR-MAIN-LINKS-SUBPLANS`,
`COH-PR-ONE-NESTING-LEVEL`, `COH-PR-MAIN-PLAN-EXISTS`, `COH-PR-NEVER-INVENT-BRANCH`.

## Step 5. Write each phase

- Write only the phases from Step 1. Interview first (Step 2), then write.
- Before putting a feature in the plan, walk the minimalism ladder in `CLAUDE.md`. Never plan a
  speculative feature -- the cheapest plan is the one that drops the part nobody asked for.

### Phase 1 -- Product requirements

- Write what the user touches. Everything the user touches.

1. The problem, in the user's words. What they cannot do today.
2. Who uses coherence: maintainers of Java codebases and their build servers.
3. Every command-line flag, Maven parameter, output line, file and exit code the user meets, in the
   order they meet them.
4. The unhappy paths the user can reach: no Java sources found, no git repository, an unreadable
   file, a profile nobody can parse.
5. What is different afterwards, seen from the user's chair.
6. What is out of scope.
7. A mock-up for anything the user sees that does not exist yet: the exact console output or the
   report page.

- Use the user's words: "job", "way", "component", "build". Never "visitor", "AST node", "blob
  sha".
- Never write a class name, a method name or JSON in this phase.

```text
Wrong (our internals; the user touches none of it):
  Adds a ProfileReader that maps the JSON fields onto ImportPrefix records.

Correct (what the maintainer sees and does):
  After "measure", the terminal ends with "12 components, 1000 files, 3 skipped (0.3%), reliable".
  The maintainer opens index.html, where the list "Where competing ways mix" names the layers
  worst first: "orders / db / database  jpa 80% jdbc 20%  0.72". Today she has to read the code
  file by file. The report is a page only; the build does not fail.
```

Detectors: `COH-PR-PHASE1-NO-INTERNALS`.

### Phase 2 -- System architecture

1. One Mermaid sequence diagram per interaction that crosses a boundary (CLI -> library, Maven
   plugin -> library, library -> file system). One diagram per flow, never one giant diagram.
2. Each command-line flag / Maven parameter / file format written out: name, type, default,
   required or not, and what happens on a bad value. For each file the tool reads or writes: its
   path rule, its layout, and what is in every field.
3. Data: the profile and the git objects read, the report written, the exit codes.
4. External systems: what happens when an input is missing, truncated, produced by another git
   version, or does not match its profile.

- Never write class layout, method names or call order here -- that is Phase 3.

### Phase 3 -- Program design

1. Real type and method signatures for the key new functions. Copy-pasteable, not descriptions.
2. A call-stack tree for every control-flow change. Use diff syntax for what changes:

   ```diff
     CommandRun.run(args, out, err)
       Coherence.measure(tree, profile)
   +     ParadigmMix.of(snapshot, families, intentional) -> List<MixRow>
   +   Reports.write(measurement, out) -> List<Path>
   -   measurement.print(out)
   ```

3. A file-tree diff for every file added, moved or deleted:

   ```diff
     coherence-cli/src/main/java/tech/konnek/coherence/modules/
       measure/internal/
   +     ParadigmMix.java
       reports/internal/
   +     HtmlReport.java
   ```

4. The seams: which interface, where its implementation lives, where each invariant is enforced.
   Rules: `SOLID.md`.
5. Alternatives considered, one or two sentences each, and why this one won.

- Never write method bodies -- stop at signatures and control flow. Writing the body is the
  tooling's job.

Detectors: `COH-PR-PHASE3-REAL-SIGNATURES`.

### Phase 4 -- Vertical slices

- In the **main plan**, phase 4 is an index: one numbered line per use case, each linking to its
  sub-plan:

````markdown
## 4. Vertical slices

1. [See where my code does one job in competing ways](coherence-report/1-see-competing-ways.md)
2. [Fail the build when a component exceeds a maximum](coherence-report/2-fail-the-build.md)
3. [Read the report as an HTML page](coherence-report/3-html-report.md)
````

- Each line names the use case from the user's side. Never a layer name ("the profile reader"), a
  build step ("wire up the mock"), or a lifecycle stage ("set up an X", followed by "use the X").
- Put every line through the ship-it-alone test in Step 3 before writing this index. A line that
  cannot name the person and the job belongs to the line below it.
- In each **sub-plan**, write one use case under one `# Slice <n> -- <use case>` title:
  1. The change: which files, which Phase 3 signatures.
  2. The tests that prove it, named. Every change carries tests (`CLAUDE.md`).
  3. How a human sees it working: the exact command. It ends with the job done: the list of worst
     places on the terminal, the red build, the report page open in the browser. A path ending by
     parsing a parameter and printing it back describes a build stage, not a use case.
  4. What it depends on: name the earlier slice whose work this one reuses. A dependency is reuse.
     "Nothing depends on this slice" is a fine sentence to be able to write.

```text
Wrong (in "Depends on" -- this sentence means the two are one use case, so merge them):
  Slice 1 -- the maximum parameter and its parser come from there. This slice is what makes
  a configured maximum actually do something.

Correct (reuse, and the limit of it):
  Slice 3: there is no HTML page until the worst places can be listed, and this slice reuses
  slice 1's ranked list and writes it as a table instead of lines.
```

- The title is the only heading in the file that starts with "Slice". A second one fails the checker.

Detectors: `COH-PR-SUBPLAN-FOUR-SECTIONS`.

## Step 6. Use the right form

- Show it, do not describe it.

| The plan covers | Write this |
|---|---|
| An interaction crossing a boundary | Mermaid sequence diagram |
| A control-flow change | Call-stack tree, diff syntax |
| Files added, moved, deleted | File-tree diff |
| Key new functions and types | Real type and method signatures |
| A flag, a parameter or a file format | The written-out shape, per bad value |
| Anything the user sees | The exact console output or a mock-up of the report |
| A choice with more than one answer | The alternatives, and why this one |

- A paragraph where one of these fits means the plan is not finished.

## Step 7. Check the plan, then hand it over

- Check each line. Any "no" means the plan is not ready.

1. The user was asked which phases to fill. Every requested phase is written. Every dropped phase
   has its heading and `Not requested.`
2. Every detail came from the user or from the repo. Nothing was invented.
3. Phase 1 lists every flag, parameter, output line, file and exit code the user touches, in the
   user's words, with no internals.
4. Every boundary-crossing interaction has a diagram. Every flag, parameter and file format has its
   written-out shape.
5. Every key function has a real signature. Every control-flow change has a call-stack tree. Every
   file change has a file-tree diff.
6. Every slice passes the ship-it-alone test in Step 3: shipped by itself, with nothing else from
   this plan, it finishes a named job for a named person. No layers, build stages, or lifecycle
   halves. No "Depends on" saying an earlier slice does not work without this one.
7. Nothing on the page depends on the conversation.
8. No open question is left that would change the shape of the work.
9. `python3 scripts/check-wiki-docs.py` prints PASS -- the check for placeholders, ASCII,
   the 20000-character limit, sub-plan naming and links, and use-case count against sub-plan count.
   It cannot judge items 2, 3 and 6; check those by eye.

## Skeletons

Main plan, `wiki/plans/<feature-slug>.md`:

````markdown
# <Feature name>

Phases filled in this plan: <the ones the user asked for>.

## 1. Product requirements
### The problem
### Who has it
### What the user does, step by step
### What is different afterwards
### Out of scope
### Mock-up

## 2. System architecture
### Flow
### Contracts
### Data
### External systems

## 3. Program design
### Signatures
### Call stack
### File tree
### Seams
### Alternatives considered

## 4. Vertical slices
1. [<use case 1, from the user's side>](<feature-slug>/1-<use-case>.md)
2. [<use case 2, from the user's side>](<feature-slug>/2-<use-case>.md)
````

Sub-plan, `wiki/plans/<feature-slug>/<n>-<use-case>.md`:

````markdown
# Slice <n> -- <the use case, from the user's side>

Part of [<feature name>](../<feature-slug>.md).

## The change
## The tests that prove it
## How a human sees it working
## Depends on
````
