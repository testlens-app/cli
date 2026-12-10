---
name: testlens
description: |
  Query test results that TestLens collected from GitHub Actions with the
  testlens CLI. Use it when onboarding a repository to TestLens. Use it to
  fix failing tests on a pull request, to rank and fix flaky tests, and to
  look up a test's execution history. Covers testlens status, pr, statistics
  flakiness, test, and flakes.
---
# TestLens CLI

TestLens captures test executions in GitHub Actions while they run and keeps
them in a database. The `testlens` CLI queries that data. Prefer it over
clicking through GitHub Actions logs. One command prints the failed tests of
a pull request and the flaky tests of a branch. Each execution comes with
environment, expected-vs-actual diff, and stack trace.

The target repository does not have to be cloned or checked out. Every
command accepts repository and token explicitly. Full documentation:
https://testlens.app/docs/features/cli

## Check that the installation is current

If `testlens --help` does not list all of the commands used here (`pr`,
`statistics`, `status`, `test`, `flakes`), the installed CLI predates this
skill. Compare `testlens --version` with the latest release on the
[release page](https://github.com/testlens-app/cli/releases/latest) and tell
the user if it needs an update. How to update depends on how the user
installed the CLI — see the
[installation instructions](https://testlens.app/docs/features/cli). Do not
update the installation unless the user asks for it.

## Check availability first

The skill may trigger in any repository. TestLens only has data for a
repository that someone onboarded: the GitHub App, an active plan, and
workflows that run the `setup-testlens` action.

Determine the repository to query before anything else. Contributors almost
always work in a fork, and a fork has no TestLens data of its own. TestLens
captures the builds of the upstream repository, whose workflows run
`setup-testlens`. `gh repo view --json isFork,parent` identifies the
situation. If `isFork` is true, pass `--repo <parent.nameWithOwner>` to every
testlens command. Pull request numbers also belong to the upstream, so this
applies to `testlens pr` as well. In a fork of junit-team/junit-framework,
query junit-team/junit-framework, not your own fork.

Then ask the repository's state (from the clone, or with an explicit
`--repo`):

```sh
GH_TOKEN="$(gh auth token)" testlens status
```

The first line names the state, and the exit code is 0 only for `active`:

- `active` — TestLens receives data. Use the commands below. The output also
  gives the date when data first arrived and the start time of the last test
  session. Use it to judge whether recent runs already have data.
- `awaiting data` — the installation exists, but no test data reached
  TestLens yet. The workflows do not run `setup-testlens`. There is nothing
  to query. Continue with the onboarding workflow below.
- `not installed`, `suspended`, or `no active plan` — TestLens cannot work
  here yet. Continue with the onboarding workflow below. The output names
  the step that is missing.
- `Repository not found or not accessible with this token` — the token
  cannot read the repository, or the repository does not exist. If you did
  not run the fork check above, run it now. Querying the upstream is the
  likely fix. Otherwise, do not use testlens here. Fall back to the GitHub
  Actions logs, e.g. via `gh run view --log-failed`.

`Pull request not found` from `testlens pr` is ambiguous. The repository may
have no TestLens data, or the PR number may be wrong. Run `testlens status`
to rule the first out. On an onboarded repository, `pr` can still report
`Tests: 0 executed` or `Jobs: 0/0 completed` for commits whose builds ran no
tests.

## Always pass these options

| Option | Purpose |
|---|---|
| `--mode CLI` | Plain text on stdout. Without it, the CLI starts a full-screen interactive TUI when the session has a terminal, which hangs. Always pass this — except for `status`, which has no `--mode` and always prints plain text. |
| `--repo owner/repo` | Repository to query, e.g. `junit-team/junit-framework`. Defaults to the `origin` remote of the current directory. In a fork, that is the fork. Pass the upstream (see "Check availability first"). |
| `--token <token>` | GitHub token with read access to the repository. Defaults to `$GITHUB_TOKEN`, then `$GH_TOKEN`. Prefer the environment variable. Other users can read a token that you pass as `--token` in the process list. |

```sh
GH_TOKEN="$(gh auth token)" testlens pr 42 --repo junit-team/junit-framework --mode CLI
```

## Workflows

### Onboard a repository into TestLens

`status` reported a state other than `active` (see "Check availability
first"). Carry out every step that you can do yourself. Only installing the
GitHub app needs the user.

1. Check the build requirements by reading the build files. The build needs
   Gradle 7.3+ or Maven Surefire/Failsafe 3.0.0+. The tests need a framework
   on JUnit Platform 5.8+: JUnit Jupiter, JUnit Vintage, Spock, KoTest,
   Cucumber, or the TestNG engine. The build needs Java 8+ or later. Report
   any requirement that the build does not meet, and stop.
2. Ask the user to install the TestLens GitHub app or to add the repository
   to their existing installation. Ask the user to choose a plan in the
   [GitHub Marketplace](https://github.com/marketplace/testlens-app). You
   cannot do this step yourself. `status` tells you which state applies:
   `not installed`, `suspended`, or `no active plan`. Tell the user what to
   do. Run `status` again afterwards to check the result.
3. Add the `testlens-app/setup-testlens` action to the workflows that run
   tests (`.github/workflows/*.yml`). Pin the action the way the file pins
   its other actions:
   - Major tag: `testlens-app/setup-testlens@v1`.
   - Full version: `testlens-app/setup-testlens@v1.10.2`.
   - Full commit SHA with a version comment:
     `testlens-app/setup-testlens@<sha> # v1.10.2`. Resolve the current
     `v1` tag to its commit SHA with
     `gh api repos/testlens-app/setup-testlens/commits/v1 --jq .sha`.

   Default to the major tag when the file has no pins to follow.
   - Gradle: right after `gradle/actions/setup-gradle`, before the step
     that runs the build. The action writes an init script into
     `$GRADLE_USER_HOME/init.d` that instruments all `Test` tasks. If the
     build runs inside a container, mount `$GRADLE_USER_HOME` into it.
   - Maven: right after `actions/setup-java`, before the first `mvn` call
     that runs tests. The action expects the root parent POM in the
     repository root. The action adds a profile that instruments surefire
     and failsafe.
4. Commit and push so the workflow runs. Wait for it to finish, e.g. with
   `gh run watch`. Then check the onboarding with `testlens status`. It must
   report `active`. The last test session should be the run you just
   triggered. Only now do the other workflows have data.

### Fix the failing tests of a pull request

1. Run `testlens pr <number>` and read the failures (anatomy in the command
   reference below).
2. Route each failing test. Repeated FAILED entries are likely a regression
   that the PR introduced. Fix it like any failing test. A
   FAILED-then-SUCCESSFUL pair on the same commit is flaky — switch to one
   of the two workflows below.
3. Commit and push the fix, then wait for CI to execute the tests on the new
   head, e.g. with `gh pr checks --watch`. Only then re-run the command.
   The `Head:` line tells you that the results belong to the new commit.

### Reduce flakiness: what to fix first

1. Rank: `testlens statistics flakiness`, start at the 🔴 entries.
2. Inspect: `testlens flakes <id>` and read the flip patterns:
   - The same error flipping with the environment (OS, arch, Java version)
     points to a portability or resource problem.
   - Assertion failures with near-boundary numbers, timeouts, or
     concurrency-related errors point to timing or ordering problems. Look
     for shared state between tests.
   - Different errors across builds point to cascading failures, often from
     test ordering or state leaked by an earlier test.
3. Widen: `testlens test <id>` gives more failure history when the flakes
   alone are thin.
4. Fix the root cause in test or production code. Adding retries, lengthening
   timeouts, or disabling the test only hides the symptom. Do not do this
   unless the user asks for it.

### Improve a known flaky test

Start from the test, not from the ranking. A method name seen in a build log
or a display name from `pr` output is enough to find the test:

```sh
testlens test --query "<part of the display name or method name>"
```

This prints `test <id>` for each match. Continue with `testlens flakes <id>`
for the flips and their diagnosis. The flip patterns are in the triage
workflow above. Use `testlens test <id>` for the wider failure history.

### Check whether a test is still flaky

Find the test with `testlens test --query "<name>"`, then:

- `testlens flakes <id>` — `No flakes in the last 30 days.` means no outcome
  flipped in the window. Otherwise, the newest flake's date is the last
  flip.
- `testlens statistics flakiness` — a test that improved sinks in or drops
  off the ranking, which orders by flaky percentage.
- `testlens test <id>` — the newest non-successful executions print when it
  last failed at all.

Results refresh periodically, so a fix that just landed may not be visible
yet. `--branch` scopes the check to one branch. Projects that maintain
several release lines effectively have multiple default branches. A test can
be flaky on one release line only. Check the branch that you fixed.

## Commands

### `testlens pr <number>` — failing and flaky tests of a pull request

Prints the tests that failed on the pull request's head commit (or on
`--sha <sha>`). It does not list passing tests. Output, top to bottom:

- Header: PR title, head sha, number of executed tests, and
  `Jobs: <completed>/<total> completed`. When these differ, the run is still
  in progress and the test list can grow. Re-run later for the complete
  picture.
- Tests grouped by `job > Gradle task` (or `job > Maven goal`).
- One numbered entry per execution of a test, chronological. `1. FAILED` and
  `2. SUCCESSFUL` on the same commit means the test is flaky. Repeated
  FAILED entries mean it fails consistently.
- Each execution has the outcome, a time range with duration, and the job
  log URL. It also has the environment (`OS · arch · Java version`), the
  expected-vs-actual diff, and the stack trace.
- `Commit: <sha>`: the commit the listed tests belong to. Same as the head
  sha unless you pass `--sha`.
- `No failed or flaky tests.` when nothing failed on that commit. This is an
  empty result, not an error. Check the `Jobs:` line to see whether the run
  is complete.

### `testlens statistics flakiness` — ranked flaky tests of a branch

Ranks the flakiest tests of the default branch (or `--branch`) of the last
30 days. One entry covers one test and task/job combination, so the same
test can appear more than once. On projects that maintain several release
lines, check each line's branch separately — flakiness is per branch. The
severity icon is the flip percentage: 🟡 under 5%, 🟠 5–10%, 🔴 10% or more.
The percentage counts the builds in which the outcome flipped after retries.
Each entry's meta line carries the work unit, the job, and
`flaky <flipped>/<executions> (<percent>%)`. It also gives the number of
builds that failed outright. The internal `test <id>` feeds the drill-down
commands. With no data, the output reads `No flaky or failing tests.`
Truncated output ends with a note that more entries exist. The omitted
entries rank lower. Tests that consistently fail and never pass
are absent from this ranking — it ranks flakiness, not breakage.

### `testlens test [<id> | --query <text> | --unique-id <uid>]` — a test's executions

- `testlens test <id>` prints the test with its unique ID and its recent
  non-successful executions, newest first. The output omits successful
  runs. CLI mode prints the first page only. When more executions exist,
  the output ends with a hint. The hint says that more executions exist
  and tells you to narrow with `--branch`, `--task`, or `--job`. Refine
  with those filters instead of paging. Without data it prints `No failed
  executions in the last 30 days.`
- `testlens test --query <text>` matches unique ID and display names
  case-insensitively and prints `test <id>` per match. Truncated results
  end with a hint to refine the search.
- `testlens test --unique-id <uid>` prints the single test whose unique ID
  matches exactly.
- `--branch`, `--task` (alias `--project`), and `--job` filter the
  executions. `--branch main` includes PR builds that target main.

### `testlens flakes <id>` — flaky builds with the full flip

Lists the flaky builds of the last 30 days, newest first. A flaky build is a
build in which the test's outcome flipped after retries. The build's
executions appear in retry order, oldest first. The canonical flake reads
`1. FAILED`, `2. SUCCESSFUL`. The FAILED entry holds the error, the
SUCCESSFUL entry proves the same code can pass. With no data, the output reads `No flakes in the last 30 days.`
`--branch`, `--task`, and `--job` filter like in `test`.

### `testlens status` — is TestLens active on a repository?

Prints `<owner>/<repo>: <state>` and then the next step to fix anything
missing. The state is one of `not installed`, `suspended`, `no active plan`,
`awaiting data`, or `active`. `awaiting data` means: installed, but no
workflow runs `setup-testlens` yet. For `active`, the output also gives the
date when data first arrived and the start time of the last test session.
Exits 0 only for `active`, 1 otherwise — probe repositories with it (see
"Check availability first"). Takes `--repo` and `--token` like the other
commands, but no `--mode`. It always prints plain text.

## Errors and limits

- Data covers the last 30 days. `No ... in the last 30 days.` is an empty
  result, not an error.
- `test`, `test --query`, and `statistics flakiness` print only the first
  page of a large result. The output then ends with a hint that more
  exist. Do not try to page. Further refine the query instead: `--branch`,
  `--task`, `--job`, or a more specific search. The flakiness ranking puts
  the flakiest entries first.
- Exit codes: 0 success, 1 request failed, 2 usage error. `status` exits 1
  for every non-active state as well. Errors go to stderr:
  `Invalid GitHub token` (401), `Pull request not found` (also when the
  repository has no TestLens data), `Repository not found`, `No GitHub token
  provided`, `Cannot determine repository`.
- Unknown commands or options: run `testlens <command> --help`.
