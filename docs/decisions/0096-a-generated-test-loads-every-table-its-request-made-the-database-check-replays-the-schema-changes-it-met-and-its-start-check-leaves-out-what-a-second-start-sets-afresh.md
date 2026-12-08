---
status: proposed
decision-makers: Airgap maintainers
group: How it works
---

# A generated test loads every table its request made the database check, replays the schema changes it met, and its start check leaves out what a second start sets afresh

## Context and Problem Statement

[Each table is classed by what the explorer's run did to it](0094-each-table-is-classed-by-what-the-explorers-run-did-to-it-and-the-generated-tests-check-they-start-from-the-data-the-explorer-started-from.md)
checks the tables a test run starts from against those the explorer started from, and
[each generated test class loads the data its tests read](0092-each-generated-test-class-loads-the-data-its-tests-read-as-the-explorer-met-it-and-reverts-to-the-reference-data-after.md).
A trial on an API application of about 290 tables generated 2,313 tests, of which 11 failed. Each failure was the
data, not the application:

| Failures | Why |
|---|---|
| 4 starting-data tests | A column the application sets at every start, such as the time a job last ran, differs from the explorer's run |
| 2 | A table read in the middle of a transaction, through another connection, was kept as it was before the transaction's own writes |
| 1 | A delete was blocked by a row referring to the one deleted, in a table no statement named, so the test didn't load it |
| 4 | A request read a table the application made at run time, for data a person defines; the test's database had no such table |

## Considered Options

For the columns set at each start:

* **A person lists the columns to leave out**  
  Right, but found only by running the tests and reading the failures.
* **Leave out columns whose values look like times**  
  A guess: a time that is part of the data, such as a date of birth, would go unchecked; a counter would not.
* **Start the application a second time, alone, and compare each table with the explorer's start**  
  What changes between two starts is measured. Costs one more start.

For the other three, the only options found were to keep what the database did, or to leave the tests failing.

## Decision Outcome

Proposed: **start a second time, and keep what the database did.** The maintainers chose the second start in
conversation.

* **The second start.** Once the explorer is done, local start starts the application once more, with no explorer:
  the stand-in keeps every table as the data folder is made. A column whose values, compared as a whole and in any
  order, differ between the two starts is set afresh at each start; `calls-tables.json` names each table's
  `set_at_start` columns, and the start check leaves them out. A table holding another number of rows at the second
  start has `starts_alike: false`, and isn't checked. The second start's files are kept in `second-start/`.
* **Transactions.** A table a connection writes in a transaction stays as it was for every other connection until the
  transaction commits or rolls back, through JDBC or as SQL; it is kept again after.
* **Foreign keys.** A write to a table counts the tables a foreign key ties to it, either way, as met: the database
  checks them though no statement names them. The keys are read from H2's catalog, once a database, and again after a
  change to its schema.
* **Schema changes.** A change to the schema while the explorer runs is kept as the H2 statements that make it, found
  by comparing H2's script of the schema before and after. Each request meets the number of changes so far, and its
  test replays them before loading its rows.

### Consequences

* Good: the trial's 11 failures each had a cause in the data, and each is now kept.
* Good: what a start sets afresh is measured, and named in `calls-tables.json`.
* Bad: one more start of the application, after the explorer.
* Bad: a value set at start that happens to be the same at both starts is still checked, and fails if it differs
  under test.
* Bad: a table changed at run time is dropped and made again when replayed, with what names it, and loses its rows
  unless the test loads them; an index or constraint dropped alone isn't replayed.
* Bad: a test that met fewer schema changes than an earlier test replayed sees the later ones, until the next revert.

## More Information

* Builds on: [Each table is classed by what the explorer's run did to it](0094-each-table-is-classed-by-what-the-explorers-run-did-to-it-and-the-generated-tests-check-they-start-from-the-data-the-explorer-started-from.md);
  [Each generated test class loads the data its tests read](0092-each-generated-test-class-loads-the-data-its-tests-read-as-the-explorer-met-it-and-reverts-to-the-reference-data-after.md).
* Background: [the research on the data a generated test needs](../test-data-state-research.md);
  [the design's section on local start](../design.md).
