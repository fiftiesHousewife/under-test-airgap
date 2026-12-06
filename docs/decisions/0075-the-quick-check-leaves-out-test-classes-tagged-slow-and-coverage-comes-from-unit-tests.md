---
status: accepted
decision-makers: Airgap maintainers
group: How this repo works
---

# The quick check leaves out test classes tagged slow, and coverage comes from unit tests

## Context and Problem Statement

[The quick check](0065-the-quick-check-runs-while-working-and-the-full-check-before-a-push-with-the-examples-three-at-a-time.md)
leaves out whole projects' tests: the examples, the dialect contracts, the integration tests. A few test classes
inside other projects are as slow: each starts a whole application or build. Three take most of the quick check's
test time:

| Class | Project | Time | What it starts |
|---|---|---|---|
| `CancelledRunTest` | local start | about 50 s | an application under the local-start loop, then cancels it |
| `ClientAnswersTest` | the Maven plugin | about 49 s | an application whose client calls are answered by stand-ins |
| `AirgapPluginTest` | the Gradle plugin | about 13 s | Gradle projects that apply the plugin |

Should the quick check leave such classes out, and if it does, what keeps the coverage rule honest?

## Considered Options

* **Tag each slow class, and leave the tag out of the quick check**  
  A JUnit `@Tag("slow")`; under `-Pquick` every test task excludes it. The full check and CI still run it.
* **Move each into a source set of its own, such as `integrationTest`**  
  Clearer in the tree, but a class moves with its helpers, and the projects' coverage would be counted apart.
* **Leave them in**  
  The quick check stays as it is, a few minutes longer for every change.

And for coverage:

* **Coverage from unit tests, checked in the quick check too**  
  The 80% line coverage still applies under `-Pquick`. A class tagged slow is end to end: it shows the parts work
  together, not that each method does what it should. Code that only it reaches needs unit tests of its own.
* **Skip the coverage check under `-Pquick`**  
  Hides code that only an end-to-end test reaches until the full check.

## Decision Outcome

Accepted, as the maintainers chose in conversation.

* A test class that starts a whole application or build, and takes more than about 10 seconds, is tagged `slow`.
* `./gradlew check -Pquick` leaves out every class tagged `slow`, in every project; the full check and CI run them.
* The coverage rule still runs in the quick check. If leaving out the slow classes drops a project below 80%, the
  fix is unit tests at the method level, not running the slow classes in the quick check.

### Consequences

* Good: the quick check is shorter by the slow classes' time, about two minutes.
* Good: coverage measures what unit tests prove, method by method.
* Bad: a change that breaks only an end-to-end class shows at the full check.
* Bad: a new slow class must be tagged by hand; the test reports' timings show which.
* Files: `build.gradle.kts`, the three classes above, AGENTS.md.

## More Information

* Builds on: [The quick check runs while working, and the full check before a push, with the examples three at a time](0065-the-quick-check-runs-while-working-and-the-full-check-before-a-push-with-the-examples-three-at-a-time.md)
* Later decisions that build on this: none yet
