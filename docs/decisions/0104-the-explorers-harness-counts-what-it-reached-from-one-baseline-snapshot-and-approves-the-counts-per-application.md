---
status: proposed
decision-makers: Airgap maintainers
group: How this repo works
---

# The explorer's harness counts what it reached from one baseline snapshot, and approves the counts per application

## Context and Problem Statement

A change to the explorer was tried by a whole local start of an API application: about 15 minutes a run. That is too
slow to work by. The maintainers chose in conversation a long-lived application with its data reset between runs, and
runs filtered by tag or path with the creates they need added.

The research found the literature measures line and branch coverage, distinct 500s and, for forms, the share
submitted. None measures what an explorer reached in the database. EMB, the usual corpus, has no server-rendered
applications.

## Considered Options

* **Code coverage only**  
  What papers report. Needs JaCoCo, and doesn't show whether rows were made.
* **Counts of reach from the database and the responses, coverage less often**  
  Read from the record the explorer keeps anyway.

## Decision Outcome

Proposed: **counts of reach, approved per application, with coverage less often.** Each application in a small fixed
set starts from the same baseline snapshot, and these are counted:

* endpoints reached with a 2xx, or a redirect after a POST, by kind;
* the share of requests that succeed;
* inner tables inserted into, of all inner tables;
* foreign-key fields filled from the registry, and inserts that failed on a constraint;
* parameters mapped to a column, by rule;
* rows made by direct insert;
* distinct statements, and tables read or written;
* distinct 500s by stack trace;
* whether two runs reach the same endpoints and tables;
* time.

A drop fails the run, as an example's report does. The endpoint-to-SQL mapping, the registry and the ordering are tested from a recorded
log and a schema, with no application.

### Consequences

* Good: a change shows its effect in counts, in minutes.
* Good: the counts point at the step that failed.
* Bad: the approved counts are kept and updated per application.

## More Information

* Builds on: [The explorer maps each endpoint to the SQL its request causes](0097-the-explorer-maps-each-endpoint-to-the-sql-its-request-causes-and-maps-each-parameter-to-a-column-by-a-unique-value-it-sent.md).
* Background: [the plan for the explorer's data from SQL](../explorer-data-from-sql-plan.md);
  [the research](../explorer-data-from-sql-research.md).
