# Release and commit messages

- Nothing is released yet: publishing to Maven Central is out of scope of the first plan
  ([`wiki/plans/measure-coherence.md`](../wiki/plans/measure-coherence.md)), to be done once the maintainer has
  verified the tool. There is no release job, no `release` profile and no version script.
- What does exist: the commit message rules below, so a later release pipeline can read the history.

## Commit messages

- Commit messages follow [Conventional Commits](https://www.conventionalcommits.org/en/v1.0.0/): a prefix, a colon,
  a short summary in the imperative.

| Prefix | Use for |
|---|---|
| `feat:` | a slice's code: new behaviour a user can see |
| `fix:` | a defect fix, with the test that reproduced it |
| `perf:` | a change that only makes something faster |
| `refactor:` | a change of structure with the same behaviour |
| `test:` | tests only |
| `docs:` | documentation only |
| `chore:` | plan-only changes, tooling, dependency pins |
| `ci:` | the workflow files |
| `build:` | the poms |

- A breaking change is `type!:` or carries a `BREAKING CHANGE:` footer, and needs the user's explicit confirmation
  first.
- A commit without a prefix is never counted by a future release script: write the prefix every time.
- Never add a `Co-Authored-By` line or any other AI attribution; `.githooks/commit-msg` strips it, and the
  maintainer's global hook does the same. A message never mentions Claude or Anthropic anywhere: the hook
  rejects it and CI checks the history.
- The user confirms the prefix; "when done, commit" is that confirmation in advance.

## CI

- `.github/workflows/ci.yml`, job **check**, on every push to `main` and every pull request:
  1. `python3 scripts/check-wiki-docs.py` -- the plan checker
  2. `python3 scripts/test_check_wiki_docs.py` -- the tests of the plan checker
  3. `python3 -m unittest scripts/test_check_docs_links.py`, then `python3 scripts/check-docs-links.py` -- every relative
     link and `#anchor` in `README.md`, `CLAUDE.md`, `agents/` and `wiki/plans/`
  4. `python3 -m unittest scripts/test_check_pinned_versions.py` -- the tests of the tool-version check
  5. `git log` over the full history -- fails when a commit message mentions Claude or Anthropic
  6. `python3 -m unittest scripts/test_commit_msg_hook.py` -- the tests of `.githooks/commit-msg`
  7. install gitleaks 8.30.1 from its release tarball, checked against a pinned SHA-256
  8. `mvn -B -ntp verify` on JDK 21 (Temurin) -- tests, static analysis, coverage, secret scan of the git history
  9. `java -jar coherence-cli/target/coherence-cli-*-all.jar --help` -- proves the shaded jar starts
- Every `uses:` in the workflow is pinned to a full commit SHA with the version in a trailing comment
  (`# vX.Y.Z`), and `java-version` is one exact version.

## Files

| File | Purpose |
|---|---|
| `.github/workflows/ci.yml` | job `check` on every push to `main` and every pull request |
| `.github/dependabot.yml` | weekly bumps of the GitHub Actions (`ci:`) and the Maven dependencies (`build:`) |
| `.github/zizmor.yml` | the zizmor config: only the `unpinned-uses` audit |
| `.githooks/pre-commit` | the plan check, the pinned-version checks (poms, workflows) and the secret scan, before a commit |
| `.githooks/commit-msg` | strips AI attribution from the commit message, rejects any mention of Claude or Anthropic |
