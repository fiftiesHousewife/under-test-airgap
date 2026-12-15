---
status: accepted
decision-makers: Airgap maintainers
group: How this repo works
---

# Mutation testing runs weekly and before a release, not in the full check or on each push

## Context and Problem Statement

[Mutation testing runs in a task and a CI step of its own, not in check](0037-mutation-testing-runs-in-a-task-and-a-ci-step-of-its-own-not-in-check.md)
had CI run PIT after `check` on every push, and the full `check` came to run it too, so a maintainer's run failed on
whatever CI would. Since PIT was added to the dialects, `:airgap-h2:rules:mutationTests` alone runs for well over an hour. A
full `check` before a push took about two hours, most of it PIT, and showed no progress while it ran.

## Considered Options

* **Keep PIT in the full check and on every push**  
  Every push holds the floor, and every push waits two hours for it.
* **Make PIT faster: fewer mutators, more threads, incremental analysis**  
  Worth doing, but it narrows what PIT checks or depends on the machine, and is a change of its own.
* **Run PIT in a workflow of its own, each week and before a release**  
  A push waits only for the checks that are quick. A change that lowers the score is found within a week, or before
  any release, rather than before the push.

## Decision Outcome

Chosen by the maintainers in conversation: neither the full `check` nor CI on a push runs PIT. The mutation testing
workflow runs `:airgap-agent:mutationTests` and `:airgap-h2:rules:mutationTests` each Monday, before a release, which publishes
only if it passes, and whenever a maintainer starts it. A maintainer runs the task for the module after changing the
code PIT covers there.

### Consequences

* Good: the full check before a push takes minutes, not hours.
* Bad: a change that lets PIT's planted bugs through is found up to a week later, unless the task is run by hand.
* `build-logic`'s check plugin, `.github/workflows/build.yml`, `release.yml` and the new `mutation-testing.yml`, and
  AGENTS.md change with it.

## More Information

* Builds on: [Mutation testing runs in a task and a CI step of its own, not in check](0037-mutation-testing-runs-in-a-task-and-a-ci-step-of-its-own-not-in-check.md),
  which it replaces
* Later decisions that build on this: none yet
* Background: none
