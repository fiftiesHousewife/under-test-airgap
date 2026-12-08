---
status: "superseded by [Generated tests start from the application's reference data, reset only after a write, and create the rows they need, rather than replay the explorer's run](0091-generated-tests-start-from-the-applications-reference-data-reset-only-after-a-write-and-create-the-rows-they-need-rather-than-replay-the-explorers-run.md)"
decision-makers: Airgap maintainers
group: How it works
---

# Generated test classes are split by the path's first two words, and each test re-sends what the explorer sent before it

## Context and Problem Statement

Local start wrote a test class for each first part of the path, and the generated code is held to this repo's own
checks ([The code local start generates is held to this repo's own checks](0074-the-code-local-start-generates-is-held-to-this-repos-own-checks.md)).
Petclinic's `OwnersBehavioursTest` came to 1,138 lines, against a limit of 150.

Splitting the classes further broke tests that depend on order. The explorer records behaviours in the order it sent
them, each meeting the database as the ones before left it: `GET /owners/2` finds the owner an earlier
`POST /owners/new` made. Each class resets the databases first, so a class split off from the request that made its
rows found none. One class per first part of the path had kept Petclinic's together by chance.

## Considered Options

* **Classes**  
  * A class for each first two words of the path, numbers and parameters left out (`/owners/1/edit` in
    `OwnersEditBehavioursTest`), cut into numbered classes where one would pass 150 lines.
  * Relax the file-length rule for generated tests.
  * One parameterised test per class, a behaviour per row: short, but names become rows, not sentences.
* **The state each test meets**  
  * **Re-send what came before.** Each test first re-sends, unchecked, every behaviour the explorer sent before its
    own and not yet sent since the class's reset. Each class then starts from the state the explorer met, runs
    alone in an IDE, and in any order.
  * **Classes in the explorer's order.** Consecutive runs of behaviours, reset once a run, JUnit told to run classes
    in order. Cheap, but no class runs alone, and a class covers several paths.
  * **Reset once, path classes in order.** A write in a later class that an earlier test needed stays out of order.

## Decision Outcome

Accepted, as the maintainers chose in conversation: classes by the path's first two words, cut to fit; and each test
re-sends what the explorer sent before it.

* Each test sends through `requests.upTo(<its place in the explorer's order>).send(...)`.
* The generated class `Explored` reads the explorer's behaviours from a fixture beside the tests, `explored.json` in
  the tests' package, with RestAssured's own `JsonPath`, and re-sends those not yet sent, values and relative dates
  made as the test's own are.
* Each class resets the databases before its first test, as before.
* Each test is one statement, `assertAll(requests.upTo(12).send("POST", "/owners/new", "lastName=Lee").answered(200,
  "/owners/2"))`, its values one form-encoded text, and its name unique across its group's classes. The copy-paste
  check ignores literal values, so two tests with longer bodies read as copies of each other.
* Each class is in a package for its path's first word under the tests' package, `airgap.owners`, so no package
  holds more than 20 classes; `Requests`, which they send with, is public in `airgap`.

### Consequences

* Good: every generated file meets the 150-line rule, and each class's tests pass alone, in an IDE, or in any order.
* Good: the fixture is the explorer's record, adopted with the tests, so a person can read what a test depends on.
* Bad: a class re-sends what came before its tests: more requests a run, each in the same JVM.
* Bad: a test depends on the fixture as well as its own code; editing one without the other changes what it meets.

## More Information

* Builds on: [Generated tests are named as sentences](0070-generated-tests-are-named-as-sentences-for-what-each-behaviour-does-grouped-by-api-tag-with-the-exact-request-as-display-name.md),
  [Generated tests send each behaviour with RestAssured](0071-generated-tests-send-each-behaviour-with-restassured-check-the-whole-approved-response-and-start-the-application-once-a-run.md),
  [The code local start generates is held to this repo's own checks](0074-the-code-local-start-generates-is-held-to-this-repos-own-checks.md)
* Later decisions that build on this: none yet
