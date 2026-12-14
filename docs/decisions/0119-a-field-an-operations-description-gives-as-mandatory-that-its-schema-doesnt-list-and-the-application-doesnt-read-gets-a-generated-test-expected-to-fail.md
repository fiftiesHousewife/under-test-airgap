---
status: accepted
decision-makers: Airgap maintainers
group: How it works
---

# A field an operation's description gives as mandatory that its schema doesn't list and the application doesn't read gets a generated test expected to fail

## Context and Problem Statement

An API document can say a field is mandatory twice: in the body's schema, as `required`, and in the operation's
description, in prose such as "Mandatory fields: entities". The two can disagree.

On Apache Fineract, the description of `POST /search/advance` gives `entities` as mandatory. The body's schema
doesn't list it. The class the body is read into holds an `entities` field, but nothing in the application reads it.
A search sent without it succeeds. So the description promises a 4xx that the application never sends.

The explorer already writes a test expected to fail for a field the document marks optional that the application
requires, and for a field the document lists that the application rejects. This is a third kind of mismatch, and
none of the existing tests covers it.

## Considered Options

* **A test expected to fail that sends the first success and expects a 4xx**
  It holds the mismatch in the suite and reports it until the document or the application is fixed. It needs the
  description read, and the body's class read from bytecode to check that nothing reads the field.
* **Trust the description and send the field**
  The explorer would send a value nothing reads. The suite would hold nothing of the mismatch.
* **Leave it out**
  Costs nothing, but a person reading the document is misled and nothing tells them.

## Decision Outcome

Chosen by the maintainers in conversation: a test expected to fail.

* The names after "Mandatory fields" or "Mandatory parameters" in an operation's description, on that line or the
  next, up to "Optional", are read as the fields it gives as mandatory.
* Of those the schema doesn't list, a field counts when the class a JAX-RS method serving the operation reads its body
  into holds it, and no class in the package above that class's, other than the class itself, reads the field or
  calls its getter.
* Once the create is made, those fields are kept in `explore-results.jsonl` as `unread_mandatory`.
* The generated test sends the first success again, as it was, expects a 4xx, and is marked `@ExpectedToFail` with
  why. It sits in the operation's document-mismatch class, tagged `document-mismatch`.

### Consequences

* Good: a promise the document makes and the application doesn't keep is in the suite, and reported.
* Good: the check is from bytecode, so a field the application does read is left alone.
* Bad: it reads prose, so a description written another way is passed by.
* Bad: a field read only by code outside the package above the body's class, or by reflection, is taken as unread.

## More Information

* Builds on: [A field an API document marks optional that the application requires gets a generated test expected to fail](0111-a-field-an-api-document-marks-optional-that-the-application-requires-gets-a-generated-test-expected-to-fail.md)
* And: [A field an API document lists that the application rejects, or takes only apart from another, gets a generated test expected to fail](0114-a-field-an-api-document-lists-that-the-application-rejects-or-takes-only-apart-from-another-gets-a-generated-test-expected-to-fail.md)
