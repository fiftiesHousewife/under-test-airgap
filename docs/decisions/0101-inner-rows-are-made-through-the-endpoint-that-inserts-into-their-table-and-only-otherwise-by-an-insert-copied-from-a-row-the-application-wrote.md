---
status: proposed
decision-makers: Airgap maintainers
group: How it works
---

# Inner rows are made through the endpoint that inserts into their table, and only otherwise by an insert copied from a row the application wrote

## Context and Problem Statement

Once the outermost tables are filled, rows further in are needed: a loan needs a client and a product. Each can be
made through the application, by sending the endpoint whose request inserts into the table, or by inserting into H2
directly.

The research found:

* EvoMaster inserts rows directly, first. Its own paper found such rows crashed the application where the JPA entities
  held rules the schema lacked; reading those rules raised line coverage from 42.5% to 45.1% on one application and
  from 47.4% to 57.0% on another.
* Direct inserts skip validation and callbacks; Rails fixtures are the known example.
* RESTler and Schemathesis find which request makes a resource from the API document and names. No tool takes it from
  the insert the request was seen to cause.
* A row inserted without a soft-delete flag or a tenant every query on its table carries is never found.

## Considered Options

* **Direct inserts first, as EvoMaster**  
  Fast and needs no endpoint-to-SQL mapping. Rows may be ones the application never makes, and crash it.
* **Through the application only**  
  Rows as the application makes them. A table no endpoint inserts into, such as one a scheduled job fills, stays empty.
* **Through the application first, a direct insert copied from a row the application wrote otherwise**  
  Rows as the application makes them where it can, and gaps counted.

## Decision Outcome

Proposed: **through the application first, and a copied direct insert otherwise.**

* Tables are made in foreign-key order, parents first.
* For each, the endpoint the endpoint-to-SQL mapping names as inserting into it; when several do, the one whose
  insert filled most columns with no constraint failure.
* Each parameter mapped to a foreign key is filled from the registry; each mapped to a unique column gets a fresh
  unique value marker.
* The new key is the generated key the driver recorded, so no response is read and a form that redirects works.
* A creation is checked: the insert ran, no SQLState of class 23 followed, and a later read finds the row.
* Where no endpoint inserts, the row is copied from one of that table the application wrote in an earlier run, with the
  registry's keys, fresh unique values, and every constant its table's queries carry. With no such row, it is made from
  the schema. The report counts each direct insert.
* An empty lookup before a failure is confirmed as its cause by inserting a matching row and sending the request again.

### Consequences

* Good: rows are the application's own, with its derived columns and states.
* Good: the producer of each table is seen, not guessed, for pages and APIs.
* Bad: an endpoint may need its own preconditions: a role, a state, a value only the application can hash.
* Bad: making rows by requests is slower than inserting them.

## More Information

* Builds on: [The explorer maps each endpoint to the SQL its request causes](0097-the-explorer-maps-each-endpoint-to-the-sql-its-request-causes-and-maps-each-parameter-to-a-column-by-a-unique-value-it-sent.md);
  [The outermost tables are filled in the baseline](0100-the-outermost-tables-are-filled-in-the-baseline-and-their-keys-kept-in-a-registry-by-table.md).
* Later decisions that build on this: [Ids are the keys the stand-in generated](0102-ids-are-the-keys-the-stand-in-generated-and-a-cycle-is-broken-by-null-then-update-or-the-loop-stops-and-asks.md).
* Background: [the plan for the explorer's data from SQL](../explorer-data-from-sql-plan.md);
  [the research](../explorer-data-from-sql-research.md).
