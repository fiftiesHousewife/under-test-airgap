---
status: proposed
decision-makers: Airgap maintainers
group: How it works
---

# Where the database schema, the Java classes and the API document disagree on a field, the explorer holds a conflict, and a generated test expected to fail sends the value only the looser takes

## Context and Problem Statement

The explorer reads a create's field rules from several sources into one model: the database schema, the Java
classes' bytecode, the SQL a request ran and the comparisons the code made, and the API document. They often
disagree: a column of 50 characters behind a field the document allows 100 for, a Java enum narrower than the
document's, a `NOT NULL` column behind a field the document holds optional. Until now the model kept the firmest
source's rule and logged only a clash between closed sets of equal rank, as text. A client that sends what the
looser source allows meets a server error, and nothing in the generated tests shows it.

## Considered Options

* **One `Conflict` in the model, with a resolution strategy and a schema deficiency test expected to fail**  
  Each disagreement is read in one place, with the stricter rule, the looser and a value only the looser takes. The
  create sends a value every source takes where one exists, else the firmest's. Its first success settles each
  conflict. A generated test sends the value only the looser takes and expects a 4xx; it fails while the application
  responds with a server error, and passes once either side is fixed. The test sends a failing request, so it sits
  apart from the tests of successes, as the tests of server errors the application caused do.
* **Keep the firmest source and log the rest**  
  The create still succeeds, but the disagreement stays in a log nobody reads, and a fix to either side goes unseen.
* **A test that compares the document's schema with the database's and the classes', sending nothing**  
  It shows the disagreement, but not whether the application handles the value: a looser document is harmless if
  the code checks the value before the database sees it.

## Decision Outcome

Proposed: one `Conflict` in each create's model, the resolution strategy, and a schema deficiency test expected to
fail for each conflict with a value only the looser source takes. The person asked for the conflicts drawn out in
one place, ready for schema deficiency tests, with a strategy for resolving them; the strategy's details are
proposed here.

### Consequences

* `CreateRules.conflicts()` returns each `Conflict`, read across the sources that state rules; a failure's message
  and a field's name don't take part, and a closed set the SQL or the comparisons show, which holds only the values
  seen, is part of a set it shares a value with.
* Deciding a field's value meets every stating source where a value can: the tightest bound, the shared values.
* The run writes each create's conflicts to a file with a schema, and the generated tests gain a class tagged
  `schema-deficiency` beside each operation's.
* The plans: [Conflicts](../explorer-simplification-plan.md#conflicts) and
  [the schema deficiency test](../code-only-validations-plan.md#the-schema-deficiency-test-expected-to-fail).

## More Information

* Builds on: [The bytecode, the SQL a request ran and the database schema rank together as a field's firmest evidence, and the API document's schema ranks below them](0120-the-bytecode-the-sql-a-request-ran-and-the-database-schema-rank-together-as-a-fields-firmest-evidence-and-the-api-documents-schema-ranks-below-them.md);
  [A rule the application's code holds that its API document doesn't state gets a generated test expected to fail](0122-a-rule-the-applications-code-holds-that-its-api-document-doesnt-state-gets-a-generated-test-expected-to-fail.md);
  [A field an API document marks optional that the application requires gets a generated test expected to fail](0111-a-field-an-api-document-marks-optional-that-the-application-requires-gets-a-generated-test-expected-to-fail.md)
* Later decisions that build on this: none yet
* Background: none
