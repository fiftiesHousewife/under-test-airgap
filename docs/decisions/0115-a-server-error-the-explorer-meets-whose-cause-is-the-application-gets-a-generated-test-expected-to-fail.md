---
status: accepted
decision-makers: Airgap maintainers
group: How it works
---

# A server error the explorer meets whose cause is the application gets a generated test expected to fail

## Context and Problem Statement

On its way to a 2xx, the explorer sends an application values its validation doesn't catch, and some of them end in a
500. On one application tried:

* a product named a delinquency bucket that doesn't exist, and the application responded with a bare 500, where a 404
  or a 400 was meant. The same request to the application with its own database gave the same 500;
* a loan's term, sent as a number in the millions, passed validation, and the application then failed computing a
  date out of range, a `DateTimeException`, and responded with a 500.

The authors meant neither: each is a value the application should reject with a 4xx. The explorer gets past each one
and keeps only the request that reached a 2xx, so the generated tests show nothing of them.

[Server errors](../explorer-plan.md#server-errors), in the explorer's plan, sorts each server error into a cause, from the evidence on the
request's thread: a system with no stand-in, a procedure with no stub, a dialect gap, a missing row the application
doesn't check for, a value it doesn't validate, a row the explorer's values break, or the application's own fault.
Only some of those causes are the application's; the others are made by the stand-ins or the explorer.

How should the generated tests show a server error whose cause is the application?

## Considered Options

* **A test expected to fail**  
  The test sends the request, cut down to the fields that cause the 500, and expects a 4xx. It is marked as expected
  to fail, with the exception and its first frame in the application's code in the reason. A run reports it as an
  expected failure; once the application rejects the value, the test passes, and the build fails until the marker is
  removed. The same as [A field an API document marks optional that the application requires gets a generated test
  expected to fail](0111-a-field-an-api-document-marks-optional-that-the-application-requires-gets-a-generated-test-expected-to-fail.md).
* **A test of today's 500**  
  The test expects the 500, as a characterization test expects today's behaviour. It passes, so the fault shows only
  to someone who reads it, and it fails when the authors fix the fault, as if the fix were a break.
* **A test that fails**  
  The test expects a 4xx and fails. A team gets a red build from the first run, for faults it didn't make, and turns
  the tests off.
* **A report only**  
  The summary and the console list each server error with its cause. Nothing in the build shows the fault, or its
  fix.

## Decision Outcome

Chosen by the maintainers in conversation: a test expected to fail, for a server error whose cause is the application, and only that.

* Causes that count: a value the application doesn't validate, and a missing row it doesn't check for, from the
  rules in the explorer plan's server errors section. A dialect gap, a blocked call, a procedure with no stub, or a row made with SQL in a
  state the application itself couldn't reach is the stand-ins' or the explorer's, and gets no test.
* The 500 is confirmed by sending the request again, and the body is cut down, one field at a time, to the fields
  that cause it, so the test reads as a report of the fault.
* The tests sit in a class of their own for each class of characterization tests, with the tag `server-error`, and
  local start's console and report list them as faults found.
* The explorer goes on as before: it doesn't look for server errors, and still has to reach a 2xx past each one. It
  keeps each server error it meets, with the request, the exception and its frames, and the cause, with the create's
  results.

### Consequences

* Good: a fault the explorer meets reaches the team in every test run, with a request short enough to file as a bug,
  and its fix fails the build so the marker comes off.
* Good: the build stays green on the first run.
* Bad: a cause sorted wrongly blames the application for the stand-ins' fault. The rules must be shown on cases of
  each cause before tests are written from them.
* Bad: cutting the body down costs one request for each field the body sends, for each server error kept.
* Bad: like the document mismatches, the tests depend on a way to mark a test expected to fail.
* Files: `airgap-test-bench/loop/.../explore/creates/` (keeping each server error with the create's results),
  `airgap-test-bench/loop/.../explore/servererrors/` (the causes), the generated tests' writer, and the local-start guide.

## More Information

* Builds on: [A field an API document marks optional that the application requires gets a generated test expected to fail](0111-a-field-an-api-document-marks-optional-that-the-application-requires-gets-a-generated-test-expected-to-fail.md);
  [A field an API document lists that the application rejects, or takes only apart from another, gets a generated test expected to fail](0114-a-field-an-api-document-lists-that-the-application-rejects-or-takes-only-apart-from-another-gets-a-generated-test-expected-to-fail.md)
* Later decisions that build on this: none yet.
* Background: [Server errors](../explorer-plan.md#server-errors), in the explorer's plan;
  [the explorer reach plan](../explorer-plan.md);
  [JUnit Pioneer's ExpectedToFail](https://junit-pioneer.org/docs/expected-to-fail-tests/);
  [Zeller's delta debugging, which cuts a failing input down to what causes it](https://www.st.cs.uni-saarland.de/dd/).
