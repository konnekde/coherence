# Test list -- Measure the coherence of a Java codebase

The TDD walk for [Measure the coherence of a Java codebase](../measure-coherence.md). Each slice's scenarios are in
the `.feature` file beside it; every line cites the scenario it pins by its exact title. Each slice has its own list
beside its slice file: [slice 1](1-see-competing-ways-test-list.md), [slice 2](2-see-suppressions-pile-up-test-list.md),
[slice 3](3-read-report-in-maven-build-test-list.md), [slice 4](4-stop-build-over-maximum-test-list.md),
[slice 5](5-see-how-far-a-change-reads-test-list.md), [slice 6](6-see-code-reaching-across-ways-test-list.md),
[slice 7](7-see-one-project-score-test-list.md), [slice 8](8-see-stalled-switches-test-list.md),
[slice 9](9-see-changes-spread-wider-test-list.md), [slice 10](10-learn-which-measures-matter-test-list.md),
[slice 11](11-run-history-in-maven-test-list.md),
[slice 12](12-see-the-class-map-test-list.md),
[slice 13](13-see-the-least-coherent-classes-test-list.md),
[slice 14](14-see-dependency-magnets-test-list.md). The rules in "How to walk it" hold for all of them.
The review decisions in [0-review-decisions-test-list.md](0-review-decisions-test-list.md) are binding and win over
the slice text; the lists and features follow them.

## How to walk it

- **One line per cycle, top to bottom.** Write the line's test, watch it fail for the reason given,
  write the least code that turns it green, refactor, tick it. Then the next line.
- **A test lands green with its code** ([`agents/CODE_STYLE.md`](../../../agents/CODE_STYLE.md#development-loop)).
  No red test is committed.
- **A line that is green before any code is written is ticked as existing behaviour** -- note it,
  don't force a failure. Lines marked `(likely green)` are expected to go that way: earlier code
  already satisfies them.
- **Each slice opens with its tracer bullet**: the thinnest path, one line per layer, closed by its
  end-to-end test. Everything else comes after it.
- **`(gap)`** marks a line whose behaviour the plan states but no slice test names, or a test the slice
  does not name but the code makes necessary.
- **The list changes as you learn.** A line that proves wrong, redundant or too big is rewritten or
  split here first, then walked.
- Rows of one parameterised test that pin one behaviour are one line; a case and its refusal are two.
  Fold rules: [`agents/TEST_CONDENSING.md`](../../../agents/TEST_CONDENSING.md); what a test asserts:
  [`agents/UNIT_TEST.md`](../../../agents/UNIT_TEST.md).
- JUnit tests are under `coherence-cli/src/test/java/tech/konnek/coherence/` (called `test/` below); the
  invoker integration tests are under `coherence-maven-plugin/src/it/` (called `it/` below). `FixtureRepo` is the
  temp git repository of the tests (pinned dates and identity, hooks off, no gpgsign).
- A line with no quoted scenario sets the project up and has no behaviour to pin.
