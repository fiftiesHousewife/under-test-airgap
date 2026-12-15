---
status: accepted
decision-makers: Airgap maintainers
group: How it works
---

# A rule the application's code holds that its API document doesn't state gets a generated test expected to fail

## Context and Problem Statement

The explorer reads rules a request's values must meet from the application's bytecode: a closed set, reference data
in code, a range, a count of items, a required field. Often the API document doesn't state the rule: a field the code
takes only 0 and 2 for is documented as `integer`. Clients then learn the rule from an error. The generated tests
cover only successes, so nothing in them shows the document's gap.

## Considered Options

* **A generated test that reads the API document and checks the field's schema states the rule, expected to fail**  
  The gap reaches the team in every test run, and a fix to the document fails the test, so the marker comes off. It
  sends no failing request, so the tests still cover only successes.
* **A test for the database schema too**  
  Reference data kept in code rather than in a `CHECK` or a lookup table is a design choice, so most teams would
  find the test's failure noise.
* **Only listing the gaps in local start's report**  
  Nothing in the build shows them, and a fix to the document goes unseen.

## Decision Outcome

Chosen by the maintainers in conversation: a test expected to fail, for the API document only.

* One test per field, with every rule the document lacks for it in one `assertAll`, in a class of its own beside its
  operation's, tagged `api-schema-gap`, marked with the generated `@ExpectedToFail`.
* It reads the document the application serves, and checks `enum`, `minimum` and `maximum`, `required`, `minItems`
  and `maxItems`, `pattern` or `format`, and `dependentRequired`, as each rule's kind needs.
* A rule read only from a message gets no test; local start's console lists it.
* A rule the database schema doesn't hold is listed in local start's report, with no test.

### Consequences

* Good: the document's gaps are shown where a team runs its tests, and close themselves when fixed.
* Good: the explorer's reading of the code is put to use beyond reaching a 2xx.
* Bad: a rule read wrongly makes a test that blames the document for the explorer's fault. Each reader's rules must
  be shown on cases before tests are written from them.
* Bad: a document an application builds at run time, such as springdoc's, is the application's code; the test then
  needs the application running, as the other generated tests do.
* Files: the readers under `airgap-test-bench/loop/.../explore/`, the generated tests' writer in `behaviourtests/`, and the
  local-start guide.

## More Information

* Builds on: [A field an API document marks optional that the application requires gets a generated test expected to fail](0111-a-field-an-api-document-marks-optional-that-the-application-requires-gets-a-generated-test-expected-to-fail.md);
  [The bytecode, the SQL a request ran and the database schema rank together as a field's firmest evidence, and the API document's schema ranks below them](0120-the-bytecode-the-sql-a-request-ran-and-the-database-schema-rank-together-as-a-fields-firmest-evidence-and-the-api-documents-schema-ranks-below-them.md)
* The plan: [Rules only the code holds](../code-only-validations-plan.md)
