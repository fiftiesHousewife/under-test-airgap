---
status: accepted
decision-makers: Airgap maintainers
group: How it works
---

# The generated tests are characterization tests, in the source set characterizationTests, generated into build/generated/airgap/characterization-tests and adopted into src/characterization-tests

## Context and Problem Statement

Local start writes the explorer's behaviours as tests of the component written for testing. The Gradle plugin compiled
them as the source set `airgapTests`, ran them with `airgapTest`, generated them into `build/generated/airgap/tests`
and adopted them into `src/airgap-tests`
([the decision on the source set](0068-local-start-generates-the-component-for-testing-into-a-source-set-the-plugin-sets-up-and-a-task-adopts-it-into-src-airgap-tests.md)).

Those names say which tool made the tests, not what they are. Once a project adopts them, they are its own tests, kept
beside `src/test` and `src/integrationTest`, and the folder's name should say what kind of tests it holds.

The tests pin what the application did while the explorer ran, a bug included: a test fails when a response or the
data a request left differs from the approved one. That is what Michael Feathers calls a characterization test in
*Working Effectively with Legacy Code*.

## Considered Options

* **`characterizationTests`**  
  The industry's name for a test that pins what code does now, right or wrong, so a change that alters it shows.
  Known to anyone who works on old code, which is who adopts these tests. Long, and spelt the American way, as the
  term is known.
* **`contractTests`**  
  Already means something else: a test agreed between a service and its callers, as in Pact and Spring Cloud
  Contract. Clashes, too, with this repo's `dialect-contracts`, the claims that H2 in a dialect agrees with the real
  database.
* **`behaviourTests`**  
  Says where the tests came from, the explorer's behaviours, but reads as behaviour-driven development, whose tests
  are written from a specification before the code, not from what running code did.
* **Keep `airgapTests`**  
  No change, but names the tool, and reads as tests of airgap.

## Decision Outcome

Accepted, as the maintainers chose in conversation: `characterizationTests`.

| What | Name |
|---|---|
| The Gradle source set | `characterizationTests` |
| Its test task | `characterizationTest`, as Gradle names a source set's test task, like `integrationTest` |
| The folder local start generates into | `build/generated/airgap/characterization-tests` |
| The task that adopts them, an action of the plugin's, so named with its prefix | `airgapAdoptCharacterizationTests` |
| The folder they are adopted into | `src/characterization-tests` |

With Maven, local start writes the tests into `src/test`, as before; no name changes there.

The rest of [the decision on the source set](0068-local-start-generates-the-component-for-testing-into-a-source-set-the-plugin-sets-up-and-a-task-adopts-it-into-src-airgap-tests.md)
stands with the new names: what the source set compiles against, that its task runs under the agent, and that
adopting copies the tests once, never over a file, after which local start writes only their fixtures.

### Consequences

* Good: an adopted folder says what its tests are, in the industry's word, to a person who never ran local start.
* Good: no clash with contract testing or with this repo's dialect contracts.
* Bad: long names: `airgapAdoptCharacterizationTests` is a lot to type, though IDEs and Gradle's abbreviated task
  names (`aACT`) shorten it.
* Neutral: adoption had not been released, so no project has a `src/airgap-tests` to move.

## More Information

* Replaces [Local start generates the component for testing into a source set the plugin sets up, and a task adopts it into src/airgap-tests](0068-local-start-generates-the-component-for-testing-into-a-source-set-the-plugin-sets-up-and-a-task-adopts-it-into-src-airgap-tests.md).
* [The design](../design.md), on the component written for testing.
* The word list: [characterization test](../../GLOSSARY.md).
