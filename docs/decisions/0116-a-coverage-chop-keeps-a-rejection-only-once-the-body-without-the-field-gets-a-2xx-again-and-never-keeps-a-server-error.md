---
status: proposed
decision-makers: Airgap maintainers
group: How it works
---

# A coverage chop keeps a rejection only once the body without the field gets a 2xx again, and never keeps a server error

## Context and Problem Statement

The [coverage chop](0113-after-a-routes-first-2xx-the-explorer-sends-the-optional-fields-no-try-sent-in-groups-it-halves-on-a-400.md)
sends a body that reached a 2xx, with optional fields added, and keeps a field as rejected when the try fails. The
rejections become generated tests expected to fail, under
[A field an API document lists that the application rejects, or takes only apart from another, gets a generated test expected to fail](0114-a-field-an-api-document-lists-that-the-application-rejects-or-takes-only-apart-from-another-gets-a-generated-test-expected-to-fail.md).

On one application tried, two kinds of failure were kept as rejections, and their tests passed in the next run:

| What happened | Why the field wasn't at fault |
|---|---|
| A user create's first 2xx made a user; every try after it sent the same email, and got "email already used" | The body failed with any field added, or none |
| An operation create sent a bank account's and a label's id that no row held, and got a 500, "Failure during data access" | The application failed on a missing row; the document was right to list the field |

## Considered Options

* **A control before keeping a rejection, and no server error kept**  
  Before a rejection is kept, the chop sends the body that reached a 2xx with nothing added. A 2xx keeps the
  rejection. A failure shows the request fails now whatever is added, so the chop ends and keeps nothing. A 5xx is
  not kept: [server errors](0115-a-server-error-the-explorer-meets-whose-cause-is-the-application-gets-a-generated-test-expected-to-fail.md)
  are sorted by their cause instead.
* **Fresh values for the unique fields on each try**  
  The clash goes, but the explorer must know which fields are unique, and a body changed between tries is no longer
  the one that reached a 2xx.
* **Keep every failure, as now**  
  Each wrong rejection becomes a test that fails as fixed in the next run.

## Decision Outcome

Proposed: a control before keeping a rejection, and no server error kept.

### Consequences

* Good: a generated test expected to fail lists a field only when the body without it still succeeds.
* Bad: each rejection costs one more try.
* Bad: a chop that meets a clash ends, so the optional fields it hadn't sent yet aren't mapped to their columns.
* Files: `airgap-test-bench/loop/.../explore/binarychop/CoverageChop.java` and its tests, the glossary's
  [coverage chop](../../GLOSSARY.md#coverage-chop), and the local-start guide.

## More Information

* Builds on: [After a route's first 2xx, the explorer sends the optional fields no try sent, in groups it halves on a 400](0113-after-a-routes-first-2xx-the-explorer-sends-the-optional-fields-no-try-sent-in-groups-it-halves-on-a-400.md),
  [A field an API document lists that the application rejects, or takes only apart from another, gets a generated test expected to fail](0114-a-field-an-api-document-lists-that-the-application-rejects-or-takes-only-apart-from-another-gets-a-generated-test-expected-to-fail.md)
* Later decisions that build on this: none yet
* Background: [delta debugging](https://www.st.cs.uni-saarland.de/papers/tse2002/)
