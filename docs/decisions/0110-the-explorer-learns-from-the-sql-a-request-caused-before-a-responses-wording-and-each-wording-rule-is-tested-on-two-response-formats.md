---
status: proposed
decision-makers: Airgap maintainers
group: How it works
---

# The explorer learns from the SQL a request caused before a response's wording, and each wording rule is tested on two response formats

## Context and Problem Statement

[The explorer's rules hold for any application, and its code holds no rules for one application](0055-the-explorers-rules-hold-for-any-application-and-its-code-holds-no-rules-for-one-application.md).
The rules that read an API's error responses were written while trying one application, and some matched only its
wording and keys: a made id under `resourceId`, "with identifier 1 does not exist", "cannot also be provided", a field
named under `parameterName`. Each rule ran on every application, so in form the code held rules for any application.
In practice the explorer did well on that application, and its tests didn't cover any other.

The explorer has two kinds of evidence of what a request did:

* the SQL the request caused, which [the stand-in's driver records](0098-the-stand-ins-driver-records-bound-values-generated-keys-and-row-counts-only-in-local-start-runs-and-no-value-is-ever-committed.md):
  a lookup that found no row, the parameter whose unique value marker it was given, the key an insert generated;
* the response's body, whose keys and wording each framework and application chooses.

How should the explorer weigh the two, and how is a wording rule shown to hold for more than one application?

## Considered Options

* **SQL first, wording second, and each wording rule tested on two formats**  
  The explorer acts on the SQL where it holds the answer: a value whose lookup found no row is not sent again, and an
  id made is the key the insert generated. A rule reading a response's wording applies only where the SQL holds
  nothing, such as for a call to another system. Each such rule has test cases in at least two response formats, one
  of them a framework's documented format, with the documentation linked from the test.
* **Wording rules only, tuned per application tried**  
  Each trial adds the phrasing it met. The rules grow with every application, and a rule's reach is unknown until the
  next trial.
* **Wording rules in a project's settings**  
  A team writes the phrasing its application uses. The explorer does little on an application whose team wrote
  none, as
  [the record this builds on](0055-the-explorers-rules-hold-for-any-application-and-its-code-holds-no-rules-for-one-application.md)
  found.

## Decision Outcome

Proposed: SQL first, wording second, and each wording rule tested on two formats.

* A value sent in a field whose lookup found no row is struck for that field after a 404, or a 400 or 403 naming no
  field, whatever the response's wording says. After a 400 naming another field the empty lookup may have been the
  good outcome, as a check that an email isn't taken is, so it strikes nothing.
* An id made by a request is the key its insert generated, read with `getGeneratedKeys` or an identity function such
  as `lastval()`, and is offered to each lookup by a column of that table its inserts leave out. The response's id is
  the generated key under `id`, else the only generated key the response holds: an order's `storeId` may equal a key
  generated for a line in another table.
* A rule that reads a response's keys or wording has cases from at least two formats.
* The repo checks' list of applications tried covers the explorer's code and tests, so a trial's name stays out of
  them. A trial's recorded responses are kept as test data with those removed.

### Consequences

* Good: the rules that decide most of what the explorer sends hold for any application that uses a database, since
  they read SQL, which the stand-in's driver records the same way for every application.
* Good: each wording rule shows, in its tests, which formats it reads.
* Bad: an application whose database the explorer can't see, such as one that calls another service for its data,
  is explored by wording rules alone.
* Bad: a wording rule found on a trial waits for a case in a second format before it is kept.
* Files: `airgap-test-bench/loop/.../explore/routes/` (`Corrections`, `Made`, `AnsweredValues`, `Candidates`),
  `airgap-test-bench/loop/.../explore/endpointsql/` (`RowValues`, `EndpointSqlMapping`), `airgap-test-bench/loop/.../openapi/`
  (`Rejections`, `MissingRows`, `OfferedValues`, `Mentions`), and `maintainer-tools/repo-checks/trial-applications.txt`.

## More Information

* Builds on: [The explorer's rules hold for any application, and its code holds no rules for one application](0055-the-explorers-rules-hold-for-any-application-and-its-code-holds-no-rules-for-one-application.md);
  [The stand-in's driver records bound values, generated keys and row counts only in local-start runs, and no value is ever committed](0098-the-stand-ins-driver-records-bound-values-generated-keys-and-row-counts-only-in-local-start-runs-and-no-value-is-ever-committed.md)
* Later decisions that build on this: none yet.
* Background: [the plan for the explorer's data from SQL](../explorer-plan.md).
