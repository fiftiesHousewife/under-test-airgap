---
status: accepted
decision-makers: Airgap maintainers
group: How this repo works
---

# The quick check runs while working, and the full check before a push, with the examples three at a time

## Context and Problem Statement

`./gradlew check` takes about 13 minutes on a laptop. The examples launch Spring applications one after another, on
one port, after every jar is published. The dialect contracts replay every corpus, the integration tests run sample
builds on several Gradles and Mavens, and the agent's tests run on every supported JDK. A change to one class waits
for all of it. How can a change be checked faster, without checking less before a push?

## Considered Options

* **A quick check for working, the full check before a push**  
  `./gradlew check -Pquick` leaves out the slow tests and runs the agent's tests on one JDK. It starts with
  `./gradlew check`, so it runs where the full check runs, outside an assistant's sandbox.
* **A task of its own, such as `quickCheck`**  
  Clearer by name, but an assistant's sandbox lets only `./gradlew check` and `./gradlew test` run outside it, and
  Checkstyle and PMD can't run inside.
* **Run the examples side by side**  
  Each copied example gets a free port in place of a fixed one, and JUnit runs three at a time. The full check is
  shorter by the time the examples wait for each other.
* **Leave the full check to CI only**  
  The fastest for a person, but CI finds what the check would have, after the push.

## Decision Outcome

Accepted, as the maintainers chose in conversation: the quick check, `./gradlew check -Pquick`, while working; the
full check before a push and in CI; and the examples three at a time, each on a free port.

* `-Pquick` leaves out `:example-applications:test`, `:airgap-h2:contracts:test` and every `integrationTest`, and runs the agent's
  and the dialects' tests on JDK 25 only, unless `airgap.testJdks` names others.
* The examples' settings name `@airgap.port@`, which each copy fills with a free port.
* Three at a time: each example launches an application and a build, and more would strain a laptop's memory.

### Consequences

* Good: a change is checked in a few minutes.
* Good: the full check is shorter by the examples' waiting.
* Bad: a change that breaks only on JDK 8, or only an example, shows at the full check, not the quick one.
* Files: `build.gradle.kts`, `airgap-agent/build.gradle.kts`, `airgap-h2/rules/build.gradle.kts`, `example-applications/`, AGENTS.md.

## More Information

* Builds on: [The code is held to strict quality checks run by the build, and pushes go through a script that syncs the issues](0007-the-code-is-held-to-strict-quality-checks-run-by-the-build-and-pushes-go-through-a-script-that-syncs-the-issues.md)
* Later decisions that build on this: [The quick check leaves out test classes tagged slow, and coverage comes from unit tests](0075-the-quick-check-leaves-out-test-classes-tagged-slow-and-coverage-comes-from-unit-tests.md)
