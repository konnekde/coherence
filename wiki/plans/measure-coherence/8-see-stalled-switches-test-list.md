# Test list -- Slice 8 -- See which switches between ways stalled half-way

The walking rules (one line per cycle, `(likely green)`, `(changes)`, `(gap)`) are in [test-list.md](test-list.md)
(written by another agent). The scenarios are in [8-see-stalled-switches.feature](8-see-stalled-switches.feature);
every line cites the scenario it pins by its exact title. Test classes are under
`coherence-cli/src/test/java/tech/konnek/coherence/`. A line marked `(gap)` pins a behaviour the plan states but the
slice's "The tests that prove it" does not name.

## Slice 8 -- See which switches between ways stalled half-way

[`8-see-stalled-switches.feature`](8-see-stalled-switches.feature)

### Tracer bullet: a stalled switch, from `git log` to the Migrations row and the `history` command

- [x] GitRepositoryTest: `changeUnits` on 3 commits and a merge gives ordinals 1-4, each with commit, subject and line counts per file -- "A merged branch of three commits counts as one change when history numbers the changes"; fails: no `changeUnits`, no `ChangeUnit`/`FileChange`, no `LogParser`
- [x] MigrationsTest: jdbc 60, 45, 30, 29, 31, 30 gives samples 2-5 open and sample 6 stalled since sample 4 at patience 3 -- "A way is open at each sample whose last three deltas hold a move of 5 points" (below the boundary); fails: no `Migrations`
- [x] MigrationsTest: the same series gives the migration state "stalled", since sample 4, shares 60, 45, 30, 29, 31, 30 -- "A way that stopped moving inside the band is stalled since the first quiet sample"; fails: no `Migration` record
- [x] HistoryTest: on `FixtureRepo`, 30 changes with `--every 10` give samples 10, 20, 30 with the fixture's shas, each measured by `Coherence.measure` -- "history samples every N-th change along the main line and always the newest change"; fails: no `History.sample`
- [x] HistoryTest: the result of `sample` carries the migrations that `Migrations.of(samples)` finds -- "A way that stopped moving inside the band is stalled since the first quiet sample"; fails: `HistoryResult.migrations` stays empty
- [x] ReportsTest: the golden `history.json` and `history.html` of a fixture with one stalled switch hold the row "orders / database / jdbc  stalled since change #2100  30%  also at 2, 5" (series 60, 45, 30, 29, 31, 30, 30, 30, sample 4 = change 2100) and the open row "billing / json / jsonp  open  45%  also at 2" (the open row's "also at" is an open TODO) -- "history.html lists the stalled switch with its change number, its share and the patiences it also holds at"; fails: no `Reports.write(HistoryResult, ...)`, no `HistoryHtml`
- [x] CommandRunTest: `history --every 10` on a fixture exits 0, writes `history.json` and `history.html` and ends stdout with the summary line "3 samples (2 ok, 1 empty), 0 stalled, 0 open"; with `Environment` (D1) set to a terminal and a fixed clock, stderr shows the progress lines and each elapsed time matches `\d+\.\ds` -- "history prints its progress and a summary and writes both files"; fails: unknown command `history` (end-to-end, closes the tracer)
- [x] ReportsTest (the 3964-change text of the plan): a `HistoryResult` of 40 samples (39 ok, 1 empty), 3 stalled and 2 open writes the summary "40 samples (39 ok, 1 empty), 3 stalled, 2 open" and the progress lines "[1/40]  9c01b2e (change #100)  measure  3.1s" and "[40/40] 4f2a9c1 (change #3964)  measure  2.4s" -- "The history summary counts ok and empty samples and the stalled and open switches" (below the boundary); fails: no summary writer

### Sampling

- [x] HistoryTest rows: 35 changes with `--every 10` give 10, 20, 30, 35; 30 give 10, 20, 30; 4 give 4 -- "history samples every N-th change along the main line and always the newest change"; fails: HEAD missing when it is not a multiple, or listed twice when it is
- [x] HistoryTest: a merged branch of 3 commits is one ordinal in the samples -- "A merged branch of three commits counts as one change when history numbers the changes"; fails: the merge's branch commits get ordinals of their own
- [x] GitRepositoryTest: a git failure in the middle of the log throws `GitException` with the command and stderr -- (no scenario: below the boundary; the boundary rows are "history reports the same exit code as measure for an unusable repository or profile" and "history exits 3 and writes nothing when git fails while reading the change log")
- [x] HistoryTest: ordinal 20 with no Java sources gives status `empty` -- "A sample that is empty, failed or unreliable is marked in history.json"; fails: an empty tree is treated as an error
- [x] HistoryTest: an injected failure at ordinal 30 gives `failed` with its reason, and the other samples are still taken -- "A sample that is empty, failed or unreliable is marked in history.json"; fails: one failure aborts the run
- [x] HistoryTest: 5% unreadable files at ordinal 40 give `ok` with `reliable` false -- "A sample that is empty, failed or unreliable is marked in history.json"; fails: `reliable` missing from `Sample`
- [x] HistoryTest: a `file://` shallow clone of 5 changes (D6) warns "warning: shallow clone; history sees only the last 5 changes" and records `shallow` true -- "A shallow clone of five changes makes history warn and record shallow true"; fails: no shallow detection in `changeUnits`
- [x] HistoryTest (gap; the slice states "parse results are reused across samples by blob sha", no test names it): an unchanged file is parsed once over all samples -- (no scenario: not observable at the boundary)

### Migrations

- [x] MigrationsTest: 40, 50, 60 is open (likely green: the tracer's open rule) -- "A way that still moves is open"
- [x] MigrationsTest: 40, 38, 41, 40 is a stable plurality, neither open nor stalled -- "A way that stays inside the band without ever moving is a stable plurality"; fails: the tracer calls any quiet way stalled
- [x] MigrationsTest: 40, 20, 5 is neither open nor stalled at the end (likely green: the band rule of the tracer) -- "A way that fell out of the band is neither open nor stalled at the end"
- [x] MigrationsTest rows: s1, s2, then e four times, for 30/20/10, 30/20/10.1, 70/80/90, 70/80/89.9 -- "A way is stalled only while it sits strictly inside the 10 to 90 percent band"; fails: the band edge is inclusive
- [x] MigrationsTest: 60, 40 with patience 3 has nothing stalled -- "Two samples are too few for a stalled switch at patience 3"; fails: fewer deltas than patience counted as quiet
- [x] MigrationsTest: jackson 40, 50, 60, 60, 60, 60; jsonp 50, 40, 30, 30, 30, 30; generated 10 throughout give two stalled since sample 4 and generated neither -- "Three ways of one job are judged each on its own, two stalled and one pinned at 10 percent"; fails: ways of one job share one state
- [x] MigrationsTest: 60, 45, 30, empty, 29, 31, 30 is stalled since the sample with 29 -- "An empty sample is bridged when a way's quiet stretch is counted"; fails: the empty sample counts as a delta
- [x] MigrationsTest (gap; the slice states it, no test names it): a failed sample and an unreliable sample between others change nothing (a failed sample between 30 and 29, an unreliable sample showing 80 between 31 and 30; shares stay 60, 45, 30, 29, 31, 30) -- "A failed or unreliable sample is left out of the migration windows too"; fails: only `empty` is dropped
- [x] MigrationsTest: a way first appearing at sample 3 gives a birth at that ordinal -- "The first sample in which a way appears in a component is recorded as its birth"; fails: no `Birth`
- [x] MigrationsTest (gap; "reported at patience 2, 3 and 5", no test): the same series gives records for patience 2, 3 and 5 (patience 2 and 3 both since sample 4, patience 5 not stalled, D23) -- "The report holds each switch at patience 2, 3 and 5"; fails: only patience 3 is computed, or `since` differs by patience

### The files

- [x] ReportsTest: the expected `history.json` holds `schema_version`, `repository`, `profile_hash`, `shallow`, samples, migrations and births with the listed keys -- "history.json holds the samples, the migrations and the births"; fails: no `HistoryJson`
- [x] ReportsTest: `history.html` holds a project-score row (worst and mean) per sample and one trend column per sample (needs slice 7's `Score`) -- "history.html shows a project score row and one trend column per sample"; fails: no score row
- [x] ReportsTest: `history.html` lists empty, failed and unreliable samples under "Skipped samples" -- "history.html lists empty, failed and unreliable samples under \"Skipped samples\""; fails: no section
- [x] ReportsTest: two writes of one `HistoryResult` are byte-identical -- "Two history runs on one commit and one profile write the same files"; fails: a timestamp or an unsorted map leaks in
- [x] ReportsTest: `readHistory(write(h))` equals `h` -- (no scenario: below the boundary until slice 10 reads the file; the boundary row is slice 10's "validate refuses a history file it cannot trust and writes nothing")
- [x] ReportsTest (gap; "every run replaces the files it wrote last time", main plan section 2): a second write replaces both files and leaves an unrelated file -- "A second history run replaces its two files and leaves other files alone"; fails: the writer refuses an existing file (likely green if `AtomicWriter` is reused as-is)

### The ways it fails

- [x] CommandRunTest: `history` with `--out` inside the repository exits 2 with the two lines of the twin message (likely green: the option check is shared with `measure`) -- "history refuses an output folder inside the measured repository"
- [x] CommandRunTest rows: `--every 0`, `--every -5` and `--every abc` exit 2 with "cause: option --every must be a whole number of at least 1" and its `next:`, nothing written -- "history refuses an --every that is not a whole number of at least 1"; fails: `--every` unknown
- [x] CommandRunTest (gap; the main plan says "the same for every command", the slice has no row): a plain folder, an unknown `--rev`, a missing profile file, no `--profile` and no `--out` exit 3, 3, 4, 2 and 2 for `history`, each with its `cause:` and `next:` line -- "history reports the same exit code as measure for an unusable repository or profile"; fails: `HistoryCommand` skips the shared checks
- [x] CommandRunTest (git script of D1 failing on `git log`; exit 3, the git command and its error on stderr, "next: check the repository with git fsck", nothing written) -- "history exits 3 and writes nothing when git fails while reading the change log"; fails: the exception escapes with exit 1
- [x] CommandRunTest: 30 changes with no Java source exit 3 with "cause: no Java sources in any sample" and its `next:` (D16), nothing written -- "history exits 3 when no sample has Java sources"; fails: empty files are written
- [x] ReportsTest (D4): `--out` under a regular file exits 5 with "cause: cannot write to <out>", and no `history.json`, `history.html` or temporary file is left -- "history exits 5 and leaves no file when its output folder cannot be written"; fails: the first file stays, or exit 1
- [x] CommandRunTest: all samples failing exits 6 with "cause: all 3 samples failed to measure" and writes nothing -- "history exits 6 and writes nothing when every sample failed"; fails: files written with failed samples only
- [x] CommandRunTest: `--strict` with one unreliable sample exits 6 with "cause: 1 of 4 samples are not reliable and --strict is set" and writes nothing -- "history --strict exits 6 and writes nothing when one sample is unreliable"; fails: `--strict` is ignored
- [x] CommandRunTest: Ctrl-C at sample 5 (the test sets the `CancelSignal` of `Environment`, D1) exits 130 with "cause: interrupted" and leaves no file and no temporary file -- "Ctrl-C at sample 5 stops history and leaves nothing behind"; fails: the SIGINT hook only covers `measure`
- [x] CommandRunTest: after a `history` run the repository (working tree, index, HEAD) is unchanged -- "history leaves the measured repository exactly as it was"; fails: `changeUnits` touches the tree
- [x] CommandRunTest (gap; slice 8 states it, no test names it): with `Environment.stderrIsTerminal` false (D1) no progress line is written -- "history writes no progress lines when stderr is not a terminal"; fails: progress is written unconditionally

