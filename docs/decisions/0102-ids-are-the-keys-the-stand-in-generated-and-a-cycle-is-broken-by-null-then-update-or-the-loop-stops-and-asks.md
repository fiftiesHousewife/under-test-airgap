---
status: proposed
decision-makers: Airgap maintainers
group: How it works
---

# Ids are the keys the stand-in generated, and a cycle is broken by null then update, or the loop stops and asks

## Context and Problem Statement

Rows made by the explorer need ids, and some tables point at each other in a cycle.

The research found:

* In Postgres, an explicit id in an identity column doesn't move its sequence, so the application's next insert fails
  on a duplicate key.
* Neosync and Jailer break a cycle at a nullable key: insert with it null, update it once the other row exists. Tonic
  leaves it null.
* With no nullable key in the cycle, Tonic's subset fails and DbUnit throws `CyclicTablesDependencyException`.
* DOMINO found a fresh unique value can break a foreign key another column already matched, in a key of several
  columns.

## Considered Options

* **Ids chosen by the explorer, sequences reset after**  
  Predictable ids. Every load needs a reset, and a missed one fails later.
* **Ids the stand-in generated, taken from the generated keys**  
  The application's own way. Ids vary from run to run.
* **For a cycle: leave the key null; null then update; deferred constraints; constraints off; stop and ask**  
  Null alone makes shapes the application never makes; constraints off hides real failures.

## Decision Outcome

Proposed:

* Ids are the keys the stand-in generated, read from the driver's record. A baseline loaded with explicit ids resets
  each sequence past its highest id.
* A cycle is broken at a nullable key: null, then an update once the other row exists.
* With no nullable key, the rows go in one transaction with the constraints deferred, if H2 in the dialect supports it.
* Otherwise the loop stops and names the tables of the cycle. Constraints are never turned off.
* A key of several columns is kept whole, and its columns checked together.

### Consequences

* Good: no duplicate keys from sequences left behind.
* Good: a cycle that can't be broken is reported, not hidden.
* Bad: generated tests can't hard-code ids; they take them from the data they load.
* Bad: whether H2 defers foreign keys in each dialect is not yet known.

## More Information

* Builds on: [Inner rows are made through the endpoint that inserts into their table](0101-inner-rows-are-made-through-the-endpoint-that-inserts-into-their-table-and-only-otherwise-by-an-insert-copied-from-a-row-the-application-wrote.md).
* Background: [the plan for the explorer's data from SQL](../explorer-data-from-sql-plan.md);
  [the research](../explorer-data-from-sql-research.md).
