---
status: accepted
decision-makers: Airgap maintainers
group: How it works
---

# A field an API document lists that the application rejects, or takes only apart from another, gets a generated test expected to fail

## Context and Problem Statement

[A field an API document marks optional that the application requires gets a generated test expected to fail](0111-a-field-an-api-document-marks-optional-that-the-application-requires-gets-a-generated-test-expected-to-fail.md)
covers one way an API document and its application disagree about a request. The explorer meets others:

| The document says | The application does | What the document could have said |
|---|---|---|
| A field is optional | Requires it | `required` (covered by the earlier record) |
| A field is required | Takes a body without it | Leave it out of `required` (covered by the earlier record) |
| A field is in the request's schema | Rejects it: "The parameter buyDownFeeCalculationType is not supported." | Leave it out, or `readOnly` |
| Two fields are optional | Rejects them sent together | `not` with `required: [a, b]`, or `oneOf` |
| Two fields are optional | Requires one when the other is sent | `dependentRequired` |
| A field is optional | Requires one of several | `anyOf` of `required` lists |

On one application tried, the whole document used none of `oneOf`, `anyOf`, `allOf`, `not`, `discriminator`,
`dependentRequired` or `dependentSchemas`, and its loan create listed 66 properties with no `required` list. Each
rule between fields lived only in the application's own validation.

## Considered Options

* **A test expected to fail for each kind, as the earlier record chose**  
  The faults show in every run, the build stays green, and a fix fails the build until the marker comes off.
* **A report only**  
  The console lists them, and nothing in the build shows a fix.
* **Leave them out**  
  The explorer drops a rejected field and moves on, as it does now. A team sees nothing.

## Decision Outcome

Chosen in conversation by the maintainers: a test expected to fail, for each kind the explorer confirms, in the same
`document-mismatch` class and tag as the earlier record's.

* **A rejected field.** After a 400 names a field, the explorer sends a body that reached a 2xx with that field alone
  added. A 400 naming it again confirms it. The test sends that body and expects a 2xx; the reason quotes the
  application's message.
* **Fields taken only apart.** Two fields that each reach a 2xx alone, and a 400 together, found by the
  [coverage chop](0113-after-a-routes-first-2xx-the-explorer-sends-the-optional-fields-no-try-sent-in-groups-it-halves-on-a-400.md)'s
  halving. The test sends both and expects a 2xx.
* **A field required with another, or one of several required.** Recorded here as kinds the explorer meets; each gets
  its test once the explorer confirms it, in a later piece of work.
* The console and the summary list each kind beside `document_mismatches`.

### Consequences

* Good: a team sees each rule its document leaves out, in the build, and a fix to either side shows.
* Bad: each confirmation costs a try, and a pair costs two.
* Bad: a rule that depends on a value, such as a field taken only for one loan type, shows as a field taken only
  apart, or as rejected. The reason quotes the application's message so a person can tell.
* Files: `airgap-test-bench/loop/.../explore/DocumentMismatches.java`, `airgap-test-bench/loop/.../explore/optionalcheck/`, the generated
  tests' `DocumentMismatchTests`, the summary's schema, the glossary's [document mismatch](../../GLOSSARY.md#document-mismatch),
  and the local-start guide.

## More Information

* Builds on: [A field an API document marks optional that the application requires gets a generated test expected to fail](0111-a-field-an-api-document-marks-optional-that-the-application-requires-gets-a-generated-test-expected-to-fail.md);
  [After a route's first 2xx, the explorer sends the optional fields no try sent, in groups it halves on a 400](0113-after-a-routes-first-2xx-the-explorer-sends-the-optional-fields-no-try-sent-in-groups-it-halves-on-a-400.md)
* Later decisions that build on this: none yet.
* Background: [JSON Schema's keywords for conditional and combined schemas](https://json-schema.org/understanding-json-schema/reference/conditionals),
  [OpenAPI's schema object](https://spec.openapis.org/oas/v3.1.0#schema-object).
