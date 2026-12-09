---
status: accepted
decision-makers: Airgap maintainers
group: How it works
---

# The stand-in's driver records bound values, generated keys and row counts only in local-start runs, and no value is ever committed

## Context and Problem Statement

The SQL record, `calls-sql.jsonl`, holds each statement and the position and type of each bound value, but not the
value. It doesn't hold the rows a query returned either. So it can't show which field a value came from, nor that a
lookup found nothing.

H2's trace has more, but it can't be the record:

* It writes the row count only when it is above zero, so an empty result is a missing number.
* It writes values as SQL text, so types are lost.
* It has no generated keys, no values read from results, and no request.

P6Spy writes values into the SQL as text, and datasource-proxy counts no rows. Neither masks values. Bound values are
data: in an application's own run, or a test run on a copy of real data, they may be personal.

## Considered Options

* **Record bound values in every run**  
  The most data. Personal data from an application's own run or a test on real data would reach a file.
* **Record bound values in local-start runs only**  
  Local start runs on a stand-in with data the loop made or the project keeps. Test runs and an application's own run
  record as now.
* **Use H2's trace**  
  No code. Loses types and empty results, and has no keys or request.

## Decision Outcome

Chosen: **record bound values in local-start runs only.** The maintainers chose this in conversation.

* The driver records, per statement: each bound value as its typed Java value, the keys the database generated, the
  row count of each result read, the update count, the values read from results during the request, and the thread.
  Recording the SQLState and constraint of a failure, and the request, is planned.
* Only in a run named local-start. Never in a test run, an application's own run, or a run that names none.
* A password column's value is never recorded.
* Nothing committed holds a value: the endpoint-to-SQL mapping holds parameter-to-column mappings, rules and the
  shape of each value.

### Consequences

* Good: the explorer sees which lookup found nothing, which key was made, and which parameter reached which column.
* Good: test runs and an application's own run keep no data.
* Bad: the record grows; values read from results are many on a page that lists rows.
* Bad: a run on a copy of real data under local start would record it; the guide says so.

## More Information

* Builds on: [Each table is classed by what the explorer's run did to it](0094-each-table-is-classed-by-what-the-explorers-run-did-to-it-and-the-generated-tests-check-they-start-from-the-data-the-explorer-started-from.md).
* Later decisions that build on this: [The explorer maps each endpoint to the SQL its request causes](0097-the-explorer-maps-each-endpoint-to-the-sql-its-request-causes-and-maps-each-parameter-to-a-column-by-a-unique-value-it-sent.md).
* Background: [the plan for the explorer's data from SQL](../explorer-data-from-sql-plan.md);
  [the research](../explorer-data-from-sql-research.md); [the security plan](../security-plan.md).
