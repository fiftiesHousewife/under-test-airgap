---
status: accepted
decision-makers: Airgap maintainers
group: How this repo works
---

# A release is published when a change users can see is on main and passes the checks, CI and the real-project trial, and at once for a hook that let a call through

## Context and Problem Statement

[The release steps in AGENTS.md](../../AGENTS.md#releasing) say how to publish, and that real projects' tests are run
under the agent before each release. When to publish was left open, so changes users can see built up on main
unreleased. When should a release be published?

## Considered Options

* **When a change users can see is on main, and it passes**  
  Each release carries something for users. The checks, CI and the trial on real projects run first.
* **On a fixed schedule**  
  Predictable, but a release can carry nothing for users, and an urgent fix waits for the date.
* **Whenever the maintainers choose**  
  No rule to follow, and changes build up unreleased.

## Decision Outcome

Accepted, as the maintainers chose in conversation: a release is published when a change users can see is on main,
`./gradlew check` and the CI build pass, and the try-it trial on real projects shows nothing new.

* A fix to a hook that let a call through is published at once, after the same checks.
* The release after this record waits for local start's airgapped component in `src/test`
  ([the decision](0042-when-local-start-finishes-it-writes-an-airgapped-version-of-the-component-into-src-test-replacing-each-system-through-the-components-own-seams-first.md)),
  so users get it with local start's choosing, acceptance and Playwright tests.
* Changes only maintainers see (the build, quality rules, internal docs) don't call for a release.

### Consequences

* Good: each release carries something for users, tried on real projects.
* Good: a hook that let a call through reaches users as soon as it's fixed.
* Bad: a release can wait on a trial that takes time to run.
* Files: AGENTS.md's release steps, `docs/releases/`.

## More Information

* Builds on: [The code is held to strict quality checks run by the build, and pushes go through a script that syncs the issues](0007-the-code-is-held-to-strict-quality-checks-run-by-the-build-and-pushes-go-through-a-script-that-syncs-the-issues.md)
* Later decisions that build on this: none yet.
