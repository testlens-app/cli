---
name: testlens
description: |
  Query test results that TestLens collected from GitHub Actions with the
  testlens CLI. Use when fixing failing tests reported on a pull request,
  triaging, ranking, or fixing flaky tests, or looking up a test's execution
  history. Covers testlens pr, statistics flakiness, test, and flakes.
---
# TestLens CLI

TestLens captures test executions in GitHub Actions while they run and keeps
them in a database. The `testlens` CLI queries that data. Prefer it over
clicking through GitHub Actions logs: one command prints which tests failed on
a pull request, which tests are flaky on a branch, and the individual
executions with environment, expected-vs-actual diff, and stack trace.

The target repository does not have to be cloned or checked out; every command
accepts repository and token explicitly. Full documentation:
https://testlens.app/docs/features/cli

## Check that the installation is current

If `testlens --help` does not list all of the commands used here (`pr`,
`statistics`, `test`, `flakes`), the installed CLI predates this skill:
compare `testlens --version` with the latest release on the
[release page](https://github.com/testlens-app/cli/releases/latest) and tell
the user if it needs an update. How to update depends on how the CLI was
installed — see the
[installation instructions](https://testlens.app/docs/features/cli). Do not
update the installation unless the user asks for it.

## Check availability first

The skill may trigger in any repository, but only repositories that run tests
through the `setup-testlens` GitHub Action have TestLens data. Probe with the
cheapest command, from the clone (or with an explicit `--repo`):

```sh
GH_TOKEN="$(gh auth token)" testlens statistics flakiness --mode CLI
```

- `Repository not found` — the repository has no TestLens data (or the token
  lacks access, which the CLI cannot distinguish). If the repository is a
  fork, retry against its upstream (`gh repo view <owner/repo> --json
  isFork,parent`): a fork has no TestLens data of its own, its upstream
  usually does. Otherwise, do not use testlens here; fall back to the GitHub
  Actions logs, e.g. via `gh run view --log-failed`.
- `No flaky or failing tests.` — nothing is flaky or failing. Also returned
  when the repository was just onboarded and its workflows do not run
  `setup-testlens` yet, so this does not prove that data was collected.
- A ranked list — data is available, and these are the flakiest tests.

Note that `Pull request not found` from `testlens pr` is ambiguous: the
repository may lack TestLens data, or the PR number may be wrong. Probe with
`statistics flakiness` before concluding anything. On an onboarded repository,
`pr` can still report `Tests: 0 executed` or `Jobs: 0/0 completed` for commits
whose builds ran no tests.

## Always pass these options

| Option | Purpose |
|---|---|
| `--mode CLI` | Plain text on stdout. Without it, the CLI starts a full-screen interactive TUI when the session has a terminal, which hangs. Always pass this. |
| `--repo owner/repo` | Repository to query, e.g. `junit-team/junit-framework`. Defaults to the `origin` remote of the current directory. |
| `--token <token>` | GitHub token with read access to the repository. Defaults to `$GITHUB_TOKEN`, then `$GH_TOKEN`. Prefer the environment variable: a token passed as `--token` is exposed in the process list. |

```sh
GH_TOKEN="$(gh auth token)" testlens pr 42 --repo junit-team/junit-framework --mode CLI
```

## Workflows

### Fix the failing tests of a pull request

1. `testlens pr <number>` and read the failures (anatomy in the command
   reference below).
2. Route each failing test: repeated FAILED entries are likely a regression
   introduced by the PR, fix it like any failing test. A FAILED-then-SUCCESSFUL
   pair on the same commit is flaky — switch to one of the two workflows below.
3. Commit and push the fix, then wait for CI to execute the tests on the new
   head (e.g. `gh pr checks --watch`); only then re-run the command. The
   `Head:` line confirms the results belong to the new commit.

### Reduce flakiness: what to fix first

1. Rank: `testlens statistics flakiness`, start at the 🔴 entries.
2. Inspect: `testlens flakes <id>` and read the flip patterns:
   - The same error flipping with the environment (OS, arch, Java version)
     points to a portability or resource problem.
   - Assertion failures with near-boundary numbers, timeouts, or
     concurrency-related errors point to timing or ordering problems; look
     for shared state between tests.
   - Different errors across builds point to cascading failures, often from
     test ordering or state leaked by an earlier test.
3. Widen: `testlens test <id>` shows more failure history when the flakes
   alone are thin.
4. Fix the root cause in test or production code. Adding retries, lengthening
   timeouts, or disabling the test only hides the symptom; do not do this
   unless the user asks for it.

### Improve a known flaky test

Start from the test, not from the ranking. A method name seen in a build log
or a display name from `pr` output is enough to find the test:

```sh
testlens test --query "<part of the display name or method name>"
```

This prints `test <id>` for each match; continue with `testlens flakes <id>`
for the flips and their diagnosis (flip patterns as in the triage workflow
above) and `testlens test <id>` for the wider failure history.

### Check whether a test is still flaky

Find the test with `testlens test --query "<name>"`, then:

- `testlens flakes <id>` — `No flakes in the last 30 days.` means no outcome
  flipped in the window; otherwise the newest flake's date is the last flip.
- `testlens statistics flakiness` — a test that improved sinks in or drops off
  the ranking, which orders by flaky percentage.
- `testlens test <id>` — the newest non-successful executions show when it
  last failed at all.

Results refresh periodically, so a fix that just landed may not be visible
yet. `--branch` scopes verification to one branch: projects that maintain
several release lines at once effectively have multiple default branches, and
a test can be flaky only on a specific release line — verify on the branch
you fixed.

## Commands

### `testlens pr <number>` — failing and flaky tests of a pull request

Shows the tests that failed on the pull request's head commit (or on
`--sha <sha>`). Passing tests are not listed. Output, top to bottom:

- Header: PR title, head sha, number of executed tests, and
  `Jobs: <completed>/<total> completed`. When these differ, the run is still
  in progress and the test list can grow; re-run later for the complete picture.
- Tests grouped by `job > Gradle task` (or `job > Maven goal`).
- One numbered entry per execution of a test, chronological. `1. FAILED` and
  `2. SUCCESSFUL` on the same commit means the test is flaky; repeated FAILED
  entries mean it fails consistently.
- Each execution: outcome, time range with duration, URL of the job log, the
  environment (`OS · arch · Java version`), the expected (`-`) vs actual (`+`)
  diff, and the stack trace.
- `Commit: <sha>`: the commit the listed tests belong to. Same as the head
  sha unless `--sha` is passed.
- `No failed or flaky tests.` when nothing failed on that commit. This is an
  empty result, not an error; check the `Jobs:` line to see whether the run
  is complete.

### `testlens statistics flakiness` — ranked flaky tests of a branch

Ranks the flakiest tests of the default branch (or `--branch`) of the last 30
days, one entry per test and task/job combination, so the same test can appear
more than once. On projects that maintain several release lines, check each
line's branch separately — flakiness is per branch. The severity icon is the
percentage of builds in which the
test's outcome flipped after retries: 🟡 under 5%, 🟠 5–10%, 🔴 10% or more.
Each entry's meta line carries the work unit, the job,
`flaky <flipped>/<executions> (<percent>%)`, the number of builds that failed
outright, and the internal `test <id>` for the drill-down commands. Empty
output prints `No flaky or failing tests.` Tests that consistently fail and
never pass are absent from this ranking — it ranks flakiness, not breakage.

### `testlens test [<id> | --query <text> | --unique-id <uid>]` — a test's executions

- `testlens test <id>` prints the test with its unique ID and its recent
  non-successful executions, newest first; successful runs are omitted. CLI
  mode prints the first page only — use `flakes` for the complete flip
  history. Without data it prints `No failed executions in the last 30 days.`
- `testlens test --query <text>` matches unique ID and display names
  case-insensitively and prints `test <id>` per match.
- `testlens test --unique-id <uid>` prints the single test whose unique ID
  matches exactly.
- `--branch`, `--task` (alias `--project`), and `--job` filter the
  executions. `--branch main` includes PR builds that target main.

### `testlens flakes <id>` — flaky builds with the full flip

Lists, newest first, every build of the last 30 days in which the test's
outcome flipped after retries, with all executions of that build in retry
order, oldest first — the canonical flake reads `1. FAILED`, `2. SUCCESSFUL`.
The FAILED entry holds the error, the SUCCESSFUL entry proves the same code
can pass. Prints `No flakes in the last 30 days.` when empty. `--branch`,
`--task`, and `--job` filter like in `test`.

## Errors and limits

- Data covers the last 30 days. `No ... in the last 30 days.` is an empty
  result, not an error.
- Exit codes: 0 success, 1 request failed, 2 usage error. Errors go to stderr:
  `Invalid GitHub token` (401), `Pull request not found` (also when the
  repository has no TestLens data), `Repository not found`, `No GitHub token
  provided`, `Cannot determine repository`.
- Unknown commands or options: run `testlens <command> --help`.
