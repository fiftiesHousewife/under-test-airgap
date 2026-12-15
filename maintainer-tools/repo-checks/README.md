# repo-checks

Checks this repo's own files, and keeps the decision indexes in step with the records. `./gradlew check` runs the
checks. Maintainers run the other two tasks after adding, renumbering or moving a decision record.

## What's in it

Classes in `io.github.fiftieshousewife.airgap.tools.repochecks`:

| Class | What |
|---|---|
| `RepoChecks` | The entry point: `check <root>`, `index <root>` or `fix-links <root>` |
| `LinkChecker` | Finds Markdown links to files in this repo that don't exist |
| `YamlSchemaChecker` | Checks each YAML file against the JSON Schema named on its first line |
| `DecisionIndex`, `DecisionRecord` | Rebuilds a folder's README index of decision records, below its marker line |
| `DecisionLinkFixer` | Points each link to a decision record at its current file, matched by name |
| `GuideCoverage` | Fails when a decision guide isn't linked from the README |
| `RepoFiles`, `Problem` | The files the checks read, skipping build output and `.claude/`, and one problem in one file |

## Build and test

```
./gradlew :maintainer-tools:repo-checks:checkRepoFiles      # part of check
./gradlew :maintainer-tools:repo-checks:buildDecisionIndexes
./gradlew :maintainer-tools:repo-checks:fixDecisionLinks
./gradlew :maintainer-tools:repo-checks:test
```

The tests and `checkRepoFiles` run with the agent this build makes attached. Either task fails if it makes any risky
call at all.

## In this repo

- Depends on: [airgap-agent](../../airgap-agent/README.md), which it runs under, and `runWithOwnAgent` from
  [build-logic](../../build-logic/README.md).
- Used by: nothing. It runs as part of `./gradlew check`.

## Read more

- [The decisions index](../../docs/decisions/README.md)
- [This repo runs its own builds under its own agent, and fails on any risky call](../../docs/decisions/0009-this-repo-runs-its-own-builds-under-its-own-agent-and-fails-on-any-risky-call.md)
- [The JSON Schemas](../../schema/)
