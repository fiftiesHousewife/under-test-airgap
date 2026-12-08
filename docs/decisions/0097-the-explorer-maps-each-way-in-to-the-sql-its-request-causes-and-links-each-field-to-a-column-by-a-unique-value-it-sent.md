---
status: proposed
decision-makers: Airgap maintainers
group: How it works
---

# The explorer maps each way in to the SQL its request causes, and links each field to a column by a unique value it sent

## Context and Problem Statement

The explorer sends values it can't know are valid: ids from other responses, the API document's examples, fillers. On
an API application tried, 86 of 90 requests to two operations responded 404. Each 404 traces to a lookup in H2 that
found no row, and H2's trace named the table, the column and the value bound. So the SQL a request causes shows, for
each field, the column its value reached.

The same holds for any endpoint of an application: an API operation, a form's submit, a link. The explorer needs a
mapping of each endpoint to the tables it reads and writes, and of each parameter to its column, before it can send
values that exist.

The [research on the explorer's data from SQL](../explorer-data-from-sql-research.md) found:

* EvoMaster watches the SQL each request causes, and links resources by the tables they share. It doesn't link a field
  to a column.
* Its unique value markers, special strings in inputs, fail "when strings are modified", and fit only text fields.
* Full taint tracking (Phosphor, retired; Galette, 2025) needs an instrumented JDK.
* Hibernate runs inserts at commit in its own order; open-in-view runs queries while a page renders; caches skip
  lookups.

## Considered Options

* **Match the values the explorer happened to send against the bound values**  
  Nothing new to send. Two fields that both send `1` look alike, so links are wrong.
* **Full taint tracking in the JVM**  
  Exact, through any change of value. Needs an instrumented JDK, which an agent for JDK 8 to 25 can't ask for.
* **A unique value of each field's type, matched against the bound values by named rules**  
  Each field sends a value unique in the run that its type accepts: a large prime, a rare date, a distinct pattern. A
  value the application changes is matched by a ladder of rules, cheapest first: exact, numeric across types, case and
  trimming, dates across formats, LIKE wrapping, IN lists, booleans and enums, common hashes. A value read by one
  statement and bound by a later one links through. Encryption and salted hashes aren't matched.

## Decision Outcome

Proposed: **a unique value of each field's type, matched by named rules.**

* The endpoint-to-SQL mapping holds, for each endpoint: the tables it inserts into, updates, deletes from and reads; for each field, the
  column its value reached and the rule that matched; for each other bound value, where it came from: a generated key,
  a value read from a result, a sequence, or unexplained.
* The window of a request runs from its first byte to its last, view rendering and commit included. Requests go one at
  a time with a short quiet gap. The driver records the thread.
* The second-level and query caches are off in local-start runs. A lookup that ran no SQL is unknown, never "the field
  is unused".
* Galette is tried on one hard case, not used by default.

### Consequences

* Good: links come from what the application did, for API operations and pages alike, with no names.
* Good: each link keeps its rule, so a trial counts which changes of value occur.
* Bad: one request at a time, with a gap, makes the explorer slower.
* Bad: values encrypted, or swapped for a code through a lookup the driver doesn't see, stay unlinked.
* Bad: a unique value marker may fail a validation a value from the application's own rows would pass.

## More Information

* Builds on: [The stand-in's driver records bound values, generated keys and row counts only in local-start runs](0098-the-stand-ins-driver-records-bound-values-generated-keys-and-row-counts-only-in-local-start-runs-and-no-value-is-ever-committed.md).
* Later decisions that build on this: [Inner rows are made through the way in that inserts into their table](0101-inner-rows-are-made-through-the-way-in-that-inserts-into-their-table-and-only-otherwise-by-an-insert-copied-from-a-row-the-application-wrote.md).
* Background: [the plan for the explorer's data from SQL](../explorer-data-from-sql-plan.md);
  [the research](../explorer-data-from-sql-research.md); [the design's section on local start](../design.md).
