# Release Pipeline

- Releases are automatic. Every push to `main` that passes CI and carries a `feat`, `fix`, `perf`,
  `revert` or breaking commit since the last tag is published to Maven Central, tagged
  `v<version>` and given a GitHub release; its two release commits arrive in `main` through a release
  pull request.
- The commit messages decide the version; the one hand-set version is a POM version raised past the last tag (section 3).
  Tags are pushed by the job, by hand only when a failed release is recovered (section 4).

## How It Works

### 1. Every push to `main` and every pull request runs CI

- `.github/workflows/ci.yml` runs on every push to `main`, every pull request and on `workflow_dispatch`; jobs
  **check** and **release-dry-run** run in parallel.
- Job **check**:

1. `python3 scripts/check-wiki-docs.py` -- the plan checker
2. `python3 scripts/test_check_wiki_docs.py` -- the tests of the plan checker
3. `python3 -m unittest scripts/test_check_docs_links.py`, then `python3 scripts/check-docs-links.py` -- every relative
   link and `#anchor` in `README.md`, `CLAUDE.md`, `agents/` and `wiki/plans/`
4. `python3 -m unittest scripts/test_check_pinned_versions.py` -- the tests of the tool-version check
5. `git log` over the full history -- fails when a commit message mentions Claude or Anthropic
6. `python3 -m unittest scripts/test_commit_msg_hook.py` -- the tests of `.githooks/commit-msg`
7. `.github/scripts/test-next-version.sh`, `test-release-checksums.sh` and `test-release-pr.sh` -- the tests of the
   version, checksum and release pull request scripts; they share `.github/scripts/test-lib.sh`
8. install gitleaks 8.30.1 from its release tarball, checked against a pinned SHA-256
9. `mvn -B -ntp verify` on JDK 21.0.13+2 (Temurin) -- tests, static analysis, coverage, secret scan of the git history.
   `java-version` is one exact version, never `21`: `scripts/check-pinned-versions.py` rejects a floating one
10. `java -jar coherence-cli/target/coherence-cli-*-all.jar --help` -- proves the shaded jar starts

- Job **release-dry-run**: its own checkout and JDK, `.github/scripts/release-dry-run.sh` -- the release dry run:
  `mvn -P release deploy -DskipUpload=true -Dgpg.skip -Dmaven.install.skip=true` at version 0.1.0 in a throwaway copy
  of the tree, then
  - the POMs of `central-bundle.zip` checked for the metadata Central requires: `url`, `licenses`, `developers` and
    `scm` on the parent POM, and, for every module, the resolved `url` and `scm` are the plain repository URL (no module
    name appended)
  - the files of `central-bundle.zip` compared to an exact allowlist (jars, POMs, sources, Javadoc and their
    checksums)
  - it runs with `-Dgpg.skip` and sends nothing to Central: it checks names, checksums and POM metadata, not
    signatures; signing runs only in the real release
- The `release` job needs both jobs.

### 2. Commit messages decide the version

- Versions follow [Semantic Versioning](https://semver.org/);
  `.github/scripts/next-version.sh` reads the
  [Conventional Commits](https://www.conventionalcommits.org/en/v1.0.0/) since the last `v*` tag:

| Commit | Bump | Example |
|---|---|---|
| `type!:` or `type(scope)!:` (any type), or a `BREAKING CHANGE:` footer | major | 1.2.3 --> 2.0.0 |
| `feat:` or `feat(scope):` | minor | 1.2.3 --> 1.3.0 |
| `fix:`, `perf:` or `revert:` (with or without a scope) | patch | 1.2.3 --> 1.2.4 |
| anything else: `docs:`, `chore:`, `ci:`, `test:`, `refactor:`, `build:`, `style:` | no release | -- |

- The highest bump among the commits wins.
- No release: a version on Central can never be withdrawn, so changes that reach no user publish
  nothing. They ship with the next release that does.
- A breaking change needs the user's explicit confirmation first.
- A commit without a prefix is never counted: write the prefix every time.
- Only a subject starting `revert:` (or `revert(scope):`) releases. The default message of `git revert` and of GitHub's
  Revert button, `Revert "..."`, does not match: reword it to `revert: ...` when the revert is to be released.

| Prefix | Use for | Release |
|---|---|---|
| `feat:` | a slice's code: new behaviour a user can see | minor |
| `fix:` | a defect fix, with the test that reproduced it | patch |
| `perf:` | a change that only makes something faster | patch |
| `refactor:` | a change of structure with the same behaviour | none |
| `test:` | tests only | none |
| `docs:` | documentation only | none |
| `chore:` | plan-only changes, tooling, dependency pins | none |
| `ci:` | the workflow files | none |
| `build:` | the poms | none |

- Never add a `Co-Authored-By` line or any other AI attribution; `.githooks/commit-msg` strips it, and the
  maintainer's global hook does the same. A message never mentions Claude or Anthropic anywhere: the hook
  rejects it and CI checks the history.
- The user confirms the prefix; "when done, commit" is that confirmation in advance.

### 3. The first release

- The root `pom.xml` has a `release` profile from the start, so the first push to `main` after the release pipeline
  landed publishes version 0.1.0: with no `v*` tag yet, the first release is the POM's version without `-SNAPSHOT`
  (the history already holds a `feat:` commit, and the POM says `0.1.0-SNAPSHOT`).
- With no `v*` tag yet, **any** push to `main` publishes the POM version (0.1.0), even a `docs:` commit: the
  history already holds a `feat:`, and no tag marks it as released.
- A version raised by hand in the POM (say to `0.5.0-SNAPSHOT`) is never lowered by the script.

### 4. The release job

- `ci.yml`, job **release**: runs after **check** and **release-dry-run** on a push to `main` only, one at a time
  (`concurrency: release`), never for pull requests. It runs in the GitHub Environment `release`, which holds the
  secrets (see Prerequisites).
- Its checkout keeps no credentials (`persist-credentials: false`); the workflow token is `GH_TOKEN` on
  three steps only: the push step, the GitHub release step and the open-pull-request step. `mvn` runs
  without it (`release-pr.sh push` starts it with `env -u GH_TOKEN`), and the push authenticates with
  it on its one command line.
- Its checkout uses `fetch-depth: 0`, which fetches every branch as `refs/remotes/origin/*`:
  `next-version.sh` reads `origin/main` and `origin/release/*` from them.
- Permissions: `contents: write` (branch, tag, release) and `pull-requests: write` (the release pull request).

1. works out the next version; stops here when there is nothing to release, while a release pull request is
   not merged yet, or when this run is older than a release already merged into `main`
2. fetches `origin/main` and stops with an error when it is no longer the commit being released
   (`$GITHUB_SHA`): a push that landed after this run started
3. `mvn versions:set` to the release version, then `mvn -B -ntp -P release deploy`: sources and Javadoc jars, GPG
   signatures, upload to the Central Portal, waiting until the version is published (at most 2700 seconds,
   `waitMaxTime` in the `release` profile; the job's timeout is 60 minutes). The tests and gates are not repeated, the
   **check** job ran them: the `release` profile's `<properties>` switch them off (`skipTests`, `invoker.skip`,
   `checkstyle.skip`, `pmd.skip`, `cpd.skip`, `spotbugs.skip`, `jacoco.skip`, `gitleaks.skip`). The build has no
   coverage file without the tests, so `fastcrap.missingCoverage=skip` in the profile makes fast-crap warn and skip
   the module instead of failing. The dry run builds with the same profile
4. That build also makes `coherence-cli-<version>-all.jar` and, from maven-gpg-plugin, its signature
   `coherence-cli-<version>-all.jar.asc` in `coherence-cli/target`. `.github/scripts/release-checksums.sh
   coherence-cli/target release-files <version>` owns the release file set: it copies the two files into
   `release-files/` and writes `SHA256SUMS` over the jar (not the signature, which verifies the jar by itself). It stops
   the job when either file is missing, named for another version, or `release-files/` holds anything else (dotfiles
   included). The files exist only after the deploy, so the sums are written after the publish and before the tag and
   the push. `SHA256SUMS` is also uploaded as a workflow artifact of the release run
5. `.github/scripts/release-pr.sh push`: commits `chore(release): v<version>` as `github-actions[bot]`, tags it
   `v<version>`, sets the next development version `<major>.<minor>.<patch+1>-SNAPSHOT`, commits
   `chore(release): next development version ...`, and pushes branch `release/v<version>` and the tag in one
   `git push --atomic` (both land or neither), authenticating with the workflow token on that one command line
6. creates the GitHub release with generated notes, naming the Central coordinates and attaching everything in
   `release-files/`: `coherence-cli-<version>-all.jar`, its `.asc` signature and `SHA256SUMS`
7. `.github/scripts/release-pr.sh open`: opens the pull request `chore(release): v<version>` from the release
   branch into `main` with `gh pr create`; last, so a failure here leaves Central, the tag, the branch and the
   GitHub release in place

- Central is published before anything is tagged or pushed: a failure before Central has published leaves the remote
  as it was, and re-running the job starts over.
- **A failure after Central has published is not safe to re-run**: the Central wait times out, the checksum step
  fails, or `git push --atomic` is rejected. Check the deployment on the Central Portal first. If it is `PUBLISHED`,
  do **not** re-run the job (Central rejects the duplicate version). One procedure recovers it whether or not the
  release commit exists, because the runner's clone is gone either way: check out the run's commit
  (`git checkout $GITHUB_SHA`, the commit named on the run page), set the released version with
  `mvn -B versions:set -DnewVersion=<version> -DgenerateBackupPoms=false`, then run
  `GH_TOKEN=<token with contents:write> GITHUB_REPOSITORY=konnekde/coherence .github/scripts/release-pr.sh push <version> <major>.<minor>.<patch+1>-SNAPSHOT`.
  `push` expects the release version already set in the working tree and `mvn` on the `PATH`; it sets the git user
  in that clone, commits the release version, tags `v<version>`, sets and commits the next development version, and
  pushes `release/v<version>` and the tag in one atomic push. Then create the GitHub release and open the pull
  request by hand as the "If creating the GitHub release fails" and "If opening the pull request fails" bullets
  below say. If the deployment failed or was dropped, re-running is safe.
- The job never pushes to `main`. The release pull request carries the two release commits; once it is
  merged, `main` has moved by those two commits (and the merge commit): pull before the next commit.
- **Merge the release pull request with a merge commit, never squash or rebase.** Tag `v<version>`
  sits on the first release commit; a squash or rebase writes new commits and orphans the tag, and
  `next-version.sh` then stops every later run on it.
- While a release pull request is unmerged, tag `v<version>` is not in `main`'s history, and a later `feat` would
  count the same commits again and publish a higher version. `next-version.sh` therefore looks at every `v*` tag
  outside HEAD's history:
  - `origin/main` holds it (a re-run, or an older run, after the release pull request merged and its branch was
    deleted): the run skips with "main has moved past this run"
  - its `release/v<version>` branch exists: the run skips and prints a `::warning::` that the release pull
    request is not merged yet; nothing is released, the run is green
  - neither (a squashed or rebased release pull request, a rewritten history): an error on every run
- A release pull request closed without merging leaves tag `v<version>` and its `release/v<version>` branch: every
  run keeps skipping, with the `::warning::` visible, until the branch is deleted; the tag then makes every run
  fail until it is deleted too, which needs the tag rule's admin bypass.
- Release pull requests run no CI: they are opened with `GITHUB_TOKEN`, and
  [GitHub documents](https://docs.github.com/en/actions/how-tos/write-workflows/choose-when-workflows-run/trigger-a-workflow)
  that events triggered by `GITHUB_TOKEN` create no new workflow run. Their content was checked on `main` by the
  run that released it. Add no required status checks to the `main` rule unless release pull requests are
  exempted, or they can never be merged.
- If opening the pull request fails (say the Actions pull request setting is off), Central, the tag, the
  branch and the GitHub release exist: open the pull request by hand from `release/v<version>` into `main`,
  merge it with a merge commit, and do not re-run the job.
- If creating the GitHub release fails, Central, the tag and the branch exist and no pull request is open:
  create the GitHub release by hand (`gh release create v<version>`) attaching all three files:
  `coherence-cli-<version>-all.jar`, `coherence-cli-<version>-all.jar.asc` and `SHA256SUMS`. Download the jar and its
  `.asc` from Maven Central and `gpg --verify` the jar against its `.asc`. Take `SHA256SUMS` from the run's artifact;
  if the checksum step failed there is no artifact: put the two downloaded files in a directory and run
  `.github/scripts/release-checksums.sh <that dir> release-files <version>`, which writes `SHA256SUMS` next to copies
  of both files in `release-files/`. Check the jar with `sha256sum -c SHA256SUMS` before attaching. Then open the
  pull request by hand as above. A re-run skips and does neither.
- A push to `main` while a release job runs cannot be released by that job: the release pull request
  would hold a version built without it, and a Central version can never be withdrawn. The job
  therefore checks `origin/main` before the deploy and stops with an error; nothing is published.
  The newer push has its own run, which releases both.
- A tag `v<version>` that is in HEAD's history but not on HEAD stops the job with an error ("already exists on
  another commit"); a tag outside HEAD's history is handled above. Moving or deleting a `v*` tag needs the
  tag rule's admin bypass.
- The `release` profile in the root `pom.xml` holds the signing and publishing configuration; the
  default build never needs credentials.
- Every `uses:` in `ci.yml` is pinned to a full commit SHA with the version in a trailing comment
  (`# vX.Y.Z`); Dependabot (`.github/dependabot.yml`, weekly, `github-actions` ecosystem) opens the
  update pull requests. Its commits are prefixed `ci:`, which is no release.
- Dependabot also opens weekly pull requests for the Maven dependencies and plugins of the reactor
  (`maven` ecosystem). Their commits are prefixed `build:`, which is no release; a bump ships with the
  next `feat:` or `fix:`.
- `next-version.sh` accepts only `MAJOR.MINOR.PATCH` as the next version and stops with an error
  otherwise: the POM's text never reaches the shell arithmetic or `$GITHUB_OUTPUT` unchecked.

### Where each artifact goes

- Everything to Maven Central; the `-all` jar, its `.asc` signature and `SHA256SUMS` also to the GitHub release page.
- Central gets `coherence-cli` (and its `-all` jar), `coherence-maven-plugin` and the parent POM
  `coherence-parent`, with their sources, Javadoc and signatures; the release dry run checks the list.
- The GitHub release page gets the `-all` jar, its `.asc` signature and `SHA256SUMS` (a line for the jar).

## Prerequisites

### Central Portal

- The namespace `tech.konnek` is verified on the Central Portal before the first release.

### GitHub Actions secrets

- The secrets are stored in the GitHub Environment `release`, not as repository secrets: create the environment
  with a deployment branch rule that allows `main` only. The release job declares `environment: release`, so only a
  run on `main` can read them; the other jobs and any other branch never see them.

| Secret | Purpose |
|---|---|
| `CENTRAL_USERNAME` | Central Portal user token: user name |
| `CENTRAL_TOKEN` | Central Portal user token: password |
| `GPG_PRIVATE_KEY` | ASCII-armored signing key |
| `GPG_PASSPHRASE` | passphrase of that key |

- The public half of the signing key is on a public key server (Central checks the signatures
  against it).
- Never print a secret in a workflow step and never write one into the repository.
- The release job runs only on pushes to `main` and the environment allows `main` only, so pull requests from forks
  never see the secrets.

### GitHub settings

- Done by the maintainer in the repository settings, once; nothing in the repository sets them:
  1. a rule on `main` (branch protection or ruleset): pull requests required, force pushes and
     deletion blocked. The release job never pushes to `main`, so the rule is fine
  2. in that rule's pull request requirement: allowed merge methods **merge only**, and **require approval
     of the most recent reviewable push**. Release pull requests need a merge commit. `github-actions[bot]`
     cannot approve its own release pull request; for other pull requests the review rule relies on who holds
     write access, and the last-push approval is defense in depth, since a bot approval can still count on a
     pull request whose last push was by a human
  3. the workflow-permissions setting **Allow GitHub Actions to create and approve pull requests**
     enabled; without it `gh pr create` fails after Central is published and the tag, the branch and the
     GitHub release exist
  4. tag rule for `v*`: block updates and deletion, so a published version's tag never moves
  5. **Automatically delete head branches** enabled: the release branch goes when its pull request is
     merged, and `next-version.sh` then recognizes the merged release by `origin/main` holding its tag
- Release pull requests are reviewed like any other and merged with a merge commit; the rule's required
  approval applies to them too.

## Files

| File | Purpose |
|---|---|
| `.github/workflows/ci.yml` | jobs `check` and `release-dry-run` on every push to `main` and every pull request; job `release` on push to `main` |
| `.github/dependabot.yml` | weekly bumps of the GitHub Actions (`ci:`) and the Maven dependencies (`build:`) |
| `.github/zizmor.yml` | the zizmor config: only the `unpinned-uses` audit |
| `.github/scripts/next-version.sh` | the next version from the commits since the last tag |
| `.github/scripts/test-next-version.sh` | its tests, run by the `check` job |
| `.github/scripts/test-lib.sh` | the isolated git environment, the `$stubs` scratch directory, `failures`, `verdict`, `yes_if` and `finish`, sourced by every `test-*.sh` |
| `.github/scripts/release-checksums.sh`, `test-release-checksums.sh` | the release file set (`-all` jar and its `.asc`) and `SHA256SUMS` over the jar; its tests |
| `.github/scripts/release-pr.sh`, `test-release-pr.sh` | `push` (the release commits, the tag, the release branch) and `open` (the release pull request); its tests, run by the `check` job |
| `.github/scripts/release-dry-run.sh` | the release profile without upload or signing; the bundle's POM metadata checked and its files compared to an allowlist; run by the `release-dry-run` job |
| `pom.xml` (profile `release`) | sources, Javadoc, signing, publishing, and the skip properties of the gates the `check` job ran |
| `.githooks/pre-commit` | the plan check, the pinned-version checks (poms, workflows) and the secret scan, before a commit |
| `.githooks/commit-msg` | strips AI attribution from the commit message, rejects any mention of Claude or Anthropic |
