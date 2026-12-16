# TestLens CLI

[![CI](https://github.com/testlens-app/cli/actions/workflows/main.yml/badge.svg)](https://github.com/testlens-app/cli/actions/workflows/main.yml)
[![License](https://img.shields.io/badge/license-Apache%202.0-blue.svg)](LICENSE)

TestLens CLI — see https://testlens.app.

<a href="https://asciinema.org/a/1267842" target="_blank"><img width="1459" height="985" alt="testlens-cli" src="https://github.com/user-attachments/assets/8f374de4-d06c-4e0f-b785-a22a5ee10c33" /></a>

Find the full documentation including installation instructions at https://testlens.app/docs/features/cli.

## Agent skill

The [skills/testlens](skills/testlens/SKILL.md) directory contains an [agent skill](https://agentskills.io)
that teaches AI agents how to use the CLI to fix failing and flaky tests. To
use it, copy the directory into your agent's skills location, for example
`~/.claude/skills/testlens/` for Claude Code or
`~/.config/opencode/skills/testlens/` for OpenCode:

```sh
git clone https://github.com/testlens-app/cli
cp -r cli/skills/testlens ~/.claude/skills/testlens
```

Using the [GitHub CLI](https://cli.github.com/manual/gh_skill_install):

```sh
gh skill install testlens-app/cli testlens
```

Using the [skills CLI](https://github.com/vercel-labs/skills):

```sh
npx skills add testlens-app/cli --skill testlens
```

## Build from Source

Requirements:
- [GraalVM CE 25](https://www.graalvm.org), discoverable via [Gradle Toolchains](https://docs.gradle.org/current/userguide/toolchains.html) — easiest is to set it as `JAVA_HOME`

Alternatively, use the Nix dev shell by running `nix develop`.

Build the native binary:

```
./gradlew nativeCompile
```

The binary is written to `./build/native/nativeCompile`.
