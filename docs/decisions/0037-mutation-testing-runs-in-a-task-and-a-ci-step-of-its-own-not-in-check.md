---
status: "superseded by [Mutation testing runs weekly and before a release, not in the full check or on each push](0106-mutation-testing-runs-weekly-and-before-a-release-not-in-the-full-check-or-on-each-push.md)"
decision-makers: Airgap maintainers
group: How this repo works
---

# Mutation testing runs in a task and a CI step of its own, not in check

## Context and Problem Statement

[The code-quality rules come from the shared java-conventions plugin, pinned to a version](0023-the-code-quality-rules-come-from-the-shared-java-conventions-plugin-pinned-to-a-version.md)
has PIT's floor run by `check`, for the agent. PIT, and PIT run under the agent on each JDK from 11, print so much
that a maintainer running `./gradlew check` can't find the failure that matters in the output, and they add minutes to
every run. The floor still matters: a bug PIT plants in the agent's refusing and reporting code that no test catches is
a call that could get through.

## Considered Options

* **Keep PIT in `check`**  
  Every run holds the floor, and every run is slow and hard to read.
* **Quieten PIT and keep it in `check`**  
  Less to read, but still minutes on every run, and PIT's own logging is set by the conventions plugin.
* **Run PIT in a task of its own, `:airgap-agent:mutationTests`, and in CI as a step of its own**  
  `check` is quick and readable; the floor is held on every push, by CI, and by anyone who runs the task. A change
  that lowers the score is found after the push rather than before it.

## Decision Outcome

Chosen by the maintainers in conversation: PIT runs in `:airgap-agent:mutationTests`, which runs PIT on the agent's code,
held to `min-mutation-score`, and PIT under the agent on each JDK from 11; `check` doesn't run it; CI runs it as a step
of its own after `check`. The rest of the record above stands.

### Consequences

* Good: `./gradlew check` is quicker, and its failures are readable.
* Bad: a change that kills fewer mutants passes `check`; run `./gradlew :airgap-agent:mutationTests` before pushing a change
  to the code that decides, refuses and reports calls.
* `airgap-agent/build.gradle.kts`, `.github/workflows/build.yml` and AGENTS.md change with it.

## More Information

* Builds on: [The code-quality rules come from the shared java-conventions plugin, pinned to a version](0023-the-code-quality-rules-come-from-the-shared-java-conventions-plugin-pinned-to-a-version.md),
  [Every hook is proved on every supported JDK, and the agent checks its own hooks at start](0008-every-hook-is-proved-on-every-supported-jdk-and-the-agent-checks-its-own-hooks-at-start.md)
* Later decisions that build on this: none yet
