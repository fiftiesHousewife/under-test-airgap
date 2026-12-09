---
status: accepted
decision-makers: Airgap maintainers
group: How it works
---

# The outermost tables are filled in the baseline, and their keys kept in a registry by table

## Context and Problem Statement

A request that names a row needs the row to exist. On an API application tried, the tables most requests needed were
empty at start; only reference tables, such as offices and code values, had rows. Rows further in need rows of the
tables they point at first.

The outermost tables are those with no foreign keys of their own, only keys other tables point at. Every subsetting
tool orders tables parents first; DOMINO makes parent rows first and copies their keys into later rows. No tool found
keeps a registry of seeded keys for an explorer to fill fields from.

The research challenges the outermost tables as a definition of reference data:

| Table | Outermost? | What it is |
|---|---|---|
| A state that points at its country | No | Reference data |
| A category or office that points at its parent | Only if a table's reference to itself is ignored | Reference data |
| An audit, log or session table with no keys | Yes | Written by requests |
| A settings table no table points at | Yes | Configuration |

It suggests classing a table by what the run did to it, as
[Each table is classed by what the explorer's run did to it](0094-each-table-is-classed-by-what-the-explorers-run-did-to-it-and-the-generated-tests-check-they-start-from-the-data-the-explorer-started-from.md)
already does.

## Considered Options

* **The outermost tables, ignoring a table's references to itself**  
  Clear, and read from the schema alone. Misses reference tables that point at others; takes in log tables.
* **The outermost tables, widened by the tables the run only reads whose parents are filled, and narrowed by those a
  request writes**  
  Takes in a state that points at a country; leaves out a log table. Needs a run first, which the explorer has.
* **The tables a person lists**  
  Right, but slow on hundreds of tables, and goes stale.

## Decision Outcome

Chosen: **the outermost tables, widened by the tables the run only reads whose parents are filled, and narrowed by
those a request writes, are filled in the baseline, and their keys remembered.** The maintainers chose the outermost
tables in conversation, then chose to follow the research and widen and narrow them by what the run did.

* A table's reference to itself doesn't count.
* A table the run only reads, whose parents are all filled, is filled too, its nullable keys left null when their
  table isn't filled. A table a request writes is left out, whatever its keys, as
  [the run's classes](0094-each-table-is-classed-by-what-the-explorers-run-did-to-it-and-the-generated-tests-check-they-start-from-the-data-the-explorer-started-from.md)
  show.
* Rows come, in order, from: the rows the application writes as it starts; one row for each literal the application's
  SQL compares a column of the table against; at least one row made from the column types and constraints; a
  person's script, for what none covers.
* The registry keeps each row's key under its table: the whole key when it has several columns, and each unique column
  other tables point at. It marks each row as the baseline's or made by the explorer.
* The baseline is a snapshot with its sequences, restored before each exploration and each generated test.

### Consequences

* Good: every reference to an outermost table can be filled from the start.
* Good: requests that only read reference data succeed from the first try.
* Bad: a code table the migrations leave empty gets rows made from the schema, which may match none of the
  application's own codes, unless its SQL compares against them.
* Bad: a table the run never reached counts as only read; it is filled though no request needed it.

## More Information

* Builds on: [Each table is classed by what the explorer's run did to it](0094-each-table-is-classed-by-what-the-explorers-run-did-to-it-and-the-generated-tests-check-they-start-from-the-data-the-explorer-started-from.md);
  [No link is guessed from names](0099-no-link-is-guessed-from-names-references-come-from-declared-keys-the-orms-mapping-and-the-recorded-sql-in-that-order.md).
* Later decisions that build on this: [Inner rows are made through the endpoint that inserts into their table](0101-inner-rows-are-made-through-the-endpoint-that-inserts-into-their-table-and-only-otherwise-by-an-insert-copied-from-a-row-the-application-wrote.md).
* Background: [the plan for the explorer's data from SQL](../explorer-data-from-sql-plan.md);
  [the research](../explorer-data-from-sql-research.md); [the research on the data a generated test needs](../test-data-state-research.md).
