---
status: proposed
decision-makers: Airgap maintainers
group: How it works
---

# No link is guessed from names: references come from declared keys, the ORM's mapping and the recorded SQL, in that order

## Context and Problem Statement

The explorer guessed from names: a field named for a collection was filled from that collection's ids, and a field
whose name ended in "name" was given a unique suffix. On an API application tried, that suffix turned the name of a data
table that exists into one that doesn't, and 23 requests responded 404.

Old schemas often declare no foreign keys. The research found every subsetting tool needs some source of references
the schema lacks: Tonic's virtual keys, Jailer's own associations, Greenmask's virtual references, each declared by a
person. RESTler matches names, and the largest comparison of REST tools names that guessing as a main reason tools
miss code. Finding references from joins in an application's SQL goes back to the 1990s. Finding them from data
(SPIDER, BINDER) yields many false candidates.

## Considered Options

* **Match names**  
  What black-box tools do. Wrong when names differ or mislead.
* **Use nothing but declared foreign keys**  
  Never wrong, but stalls on schemas that declare none.
* **Ban guessing from names, and rank other sources**  
  Declared metadata and what the application was seen to do count; the likeness of two names never does.

## Decision Outcome

Proposed: **ban guessing from names, and take references from these sources, in order, each edge keeping its source:**

1. the schema's foreign keys;
2. the ORM's mapping, read at run time;
3. joins in the recorded SQL;
4. a value read by one statement and bound by a later one;
5. a person's declaration in the project's settings.

Columns whose values are all contained in another table's key are candidates for a person to confirm, never links. A
join has no direction: the side that is a primary key or unique is the parent. A polymorphic reference is found by its
shape: a type column bound with a constant beside an id that matches different tables under different constants.

The maintainers chose in conversation that nothing is inferred from names. The ranked sources come from the research.

### Consequences

* Good: a reference comes from what was declared or seen, so it can be checked.
* Good: works for pages, which have no API document to name links.
* Bad: a reference used by no recorded statement, and not declared, is missed until a person declares it.
* Bad: the explorer's name rules go: the fillers chosen by a field's name and the unique suffix are gone, and the
  last, values a response returned under a similar name filling path parameters, goes once the registry replaces it.

## More Information

* Builds on: [The explorer maps each endpoint to the SQL its request causes](0097-the-explorer-maps-each-endpoint-to-the-sql-its-request-causes-and-maps-each-parameter-to-a-column-by-a-unique-value-it-sent.md).
* Background: [the plan for the explorer's data from SQL](../explorer-data-from-sql-plan.md);
  [the research](../explorer-data-from-sql-research.md); [discovering an application's database](../discovering-an-applications-database.md).
