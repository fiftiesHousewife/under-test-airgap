---
status: accepted
decision-makers: Airgap maintainers
group: How this repo works
---

# Local start is renamed the test bench, everywhere

## Context and Problem Statement

"Local start" named only the first thing the loop does. The loop starts an old application with a stand-in for each
system it reaches, explores its API until each endpoint succeeds, and writes characterization tests for what it found.
A reader of "local start" expects the first step only, and its modules, task, goal, settings file and build folder all
carried the narrower name.

## Considered Options

* Keep "local start".
* `airgap-test-bench`: a test bench is an engineering rig that runs one component cut off from the rest, feeds it
  made-up inputs and records what it does.
* `airgap-characterize`: names the result, but not the starting and the stand-ins, half the code.
* `airgap-isolated-run`: names the starting, but not the exploring and the tests.

## Decision Outcome

Chosen: the test bench, everywhere, as the maintainers agreed in conversation. No release has published the loop under
its old name, so nobody's build changes.

| Was | Is |
|---|---|
| The loop's modules at the top of the repo | `airgap-test-bench/`, with `base`, `api-document`, `schema-inference`, `stand-in-servers`, `constraints`, `api-explorer`, `generated-tests` and `loop` |
| Package `io.github.fiftieshousewife.airgap.localstart` | `io.github.fiftieshousewife.airgap.testbench` |
| Gradle task `airgapLocalStart` | `airgapTestBench` |
| Maven goal `local-start` | `test-bench` |
| `testing/airgap-local-start.json` | `testing/airgap-test-bench.json` |
| `build/airgap/local-start/` | `build/airgap/test-bench/` |
| The agent's `run=local-start` | `run=test-bench` |
| The guide `local-start.md`, the skill make-the-application-start-locally | `test-bench.md`, run-the-test-bench |

### Consequences

* Good, because the name covers what the code does, and the same name is used from the task to the folder.
* Good, because `airgap-` now marks each part of airgap at the top of the repo.
* Bad, because the term needs a line in the glossary, as people in software may not know it.
* Bad, because the accepted decisions keep the old name in their titles and text: they are records of what was
  decided then.

## More Information

* Builds on [The local-start loop is split into modules, each using only those below it](0123-the-local-start-loop-is-split-into-modules-each-using-only-those-below-it.md)
  and [H2 in a database's dialect is published as airgap-h2, and the mail server as airgap-mail-stand-in](0124-h2-in-a-databases-dialect-is-published-as-airgap-h2-and-the-mail-server-as-airgap-mail-stand-in.md).
* [The test bench guide](../guides/test-bench.md).
