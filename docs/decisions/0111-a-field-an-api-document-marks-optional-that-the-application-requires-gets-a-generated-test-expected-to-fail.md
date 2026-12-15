---
status: accepted
decision-makers: Airgap maintainers
group: How it works
---

# A field an API document marks optional that the application requires gets a generated test expected to fail

## Context and Problem Statement

The explorer grows a create's body from the application's responses: a 400 that names a field as missing makes that
field required for the route. The explorer also reads the API document's `required` list for each operation. Where
the two differ, the document or the application has a fault:

* the application rejects a body without a field the document marks optional, often because it validates in its own
  code, which a document generator such as springdoc can't read;
* the document marks a field required that the application accepts a body without.

On one application tried, 59 of its API document's 1,559 schemas marked any field required, while almost every
create's 400 named fields as missing. A team reading only the generated tests of successes would not see these faults.

How should the generated tests show such a fault?

## Considered Options

* **A test expected to fail**  
  The test sends a body the document accepts and expects a 2xx, and it also reads the `required` list from the served
  document, so it passes only once the two agree. It is marked as expected to fail, with each mismatched field in the
  reason. A run reports it as an expected failure; the day the document or the application is fixed it passes, and
  the build fails until the marker is removed. This is how pytest's `xfail(strict=True)` and JUnit Pioneer's
  `@ExpectedToFail` treat a known bug.
* **A test of today's 400**  
  The test expects the 400 that names the field, as a characterization test expects today's behaviour, in a class and
  tag of its own. It passes, so the fault is visible only to someone who reads that class, and a fix to either side
  goes unnoticed unless it changes the 400.
* **A test that fails**  
  The test expects what the document promises and fails. Schemathesis's `positive_data_acceptance` check works this
  way. An under-specified document makes many such tests fail from the first run, and a build that is red from the
  start gets switched off.
* **A report only**  
  Local start lists each mismatch in its report and console, and generates no test. Nothing in the build shows the
  fault, or its fix.

## Decision Outcome

Chosen in conversation by the maintainers: a test expected to fail.

* Each operation with a mismatch gets one test, which checks every mismatched field, in both directions.
* The tests sit in a class of their own for each class of characterization tests, with the tag `document-mismatch`,
  and local start's console and report list them as faults found.
* The test sends a body that the document accepts, made from the body the explorer sent that reached a 2xx, with the
  fields the application required and the document doesn't removed. It still expects a 2xx, so the generated tests
  still send no error probes.
* A team that wants a mismatch to fail the build removes the marker.

### Consequences

* Good: each fault shows in every test run, as an expected failure with its reason, and its fix fails the build so the
  marker comes off.
* Good: the build stays green on the first run, however under-specified the document is.
* Bad: the generated tests depend on a way to mark a test expected to fail: JUnit Pioneer's `@ExpectedToFail`, if it
  runs on every JUnit version the generated tests support, else a small extension of airgap's own.
* Bad: the tests read the served API document, so they need the application to serve it in the run.
* Files: `airgap-test-bench/loop/.../openapi/` (the document's `required` list), `airgap-test-bench/loop/.../explore/routes/` (the fields a
  400 named), the generated tests' writer, and the local-start guide.

## More Information

* Builds on: [The generated tests are characterization tests, in the source set characterizationTests, generated into build/generated/airgap/characterization-tests and adopted into src/characterization-tests](0095-the-generated-tests-are-characterization-tests-in-the-source-set-characterizationtests-generated-into-build-generated-airgap-characterization-tests-and-adopted-into-src-characterization-tests.md);
  [Generated tests are named for their operation and outcome, and each sends the request the explorer kept, exactly](0089-generated-tests-are-named-for-their-operation-and-outcome-and-each-sends-the-request-the-explorer-kept-exactly.md)
* Later decisions that build on this: none yet.
* Background: [Schemathesis's checks](https://schemathesis.readthedocs.io/en/stable/reference/checks/);
  [pytest's xfail](https://docs.pytest.org/en/stable/how-to/skipping.html);
  [JUnit Pioneer's ExpectedToFail](https://junit-pioneer.org/docs/expected-to-fail-tests/);
  [EvoMaster's options, which split generated tests by fault](https://github.com/EMResearch/EvoMaster/blob/master/docs/options.md);
  [the plan for the explorer's data from SQL](../explorer-plan.md).
