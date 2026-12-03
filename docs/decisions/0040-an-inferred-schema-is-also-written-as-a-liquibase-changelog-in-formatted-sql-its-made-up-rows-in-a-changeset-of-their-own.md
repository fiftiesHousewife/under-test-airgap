---
status: proposed
decision-makers: Airgap maintainers
group: How it works
---

# An inferred schema is also written as a Liquibase changelog in formatted SQL, its made-up rows in a changeset of their own

## Context and Problem Statement

The local-start loop infers a database's schema from the SQL an application sends, when the project keeps none, and
writes it as DDL for a person to review. The last step of the cycle is moving to the real database, and a team that
had no schema in source control needs one it can commit and change from then on: migrations, not one DDL file. The
inferred file also carries a made-up row a table, which the local start needs and no real database should get.

## Considered Options

* **Liquibase formatted SQL: a changeset for each schema and table, each with its rollback, the made-up rows in a
  changeset of their own with a context a run can leave out**  
  The tables are written exactly as the reviewed DDL, in the database's own dialect, so nothing is lost in
  translation, and the file is plain SQL too: a local Postgres stand-in can make a database from it as it stands, so
  the loop can prove the changelog before a team commits it. Liquibase is the most common migration tool in old
  Spring applications. A run that gives no contexts runs every changeset, the made-up rows included, so the rows'
  changeset is marked `airgap:` for a person to remove.
* **Liquibase XML or YAML, with its own change types**  
  The changes would be independent of the database, but the inferred types are chosen in the database's dialect, and
  a type Liquibase maps would no longer be the one reviewed; and it couldn't be run as plain SQL to prove it.
* **A Flyway migration (`V1__`)**  
  Also plain SQL, but Flyway's free edition has no undo, and the file is no different from the DDL the loop already
  writes; a team using Flyway can copy that DDL as its first migration.
* **Leave the DDL as the only output**  
  A team would write its own migrations from it by hand, which is the step most likely to drift from what was
  reviewed and proved.

## Decision Outcome

Proposed: beside `schemas/<system>.sql`, the loop writes `schemas/<system>.changelog.sql` in Liquibase formatted SQL,
one changeset for each schema and table with its rollback, and the made-up rows (or the rows the project keeps) in a
changeset with the context `airgap-made-up-rows`.

### Consequences

* A test runs the changelog with Liquibase itself on a real Postgres.
* The Petclinic example keeps its changelog approved, and its run on a real Postgres makes the database from that
  changelog, kept as its schema, and answers its approved behaviours as on H2.
* A team that runs Liquibase without contexts gets the made-up rows unless it removes their changeset.
* Foreign keys are still only suggested, as comments, so the changelog makes none.

## More Information

* Builds on: [The explorer's requests are kept as behaviours a person approves, and each start replays them in order](0039-the-explorers-requests-are-kept-as-behaviours-a-person-approves-and-each-start-replays-them-in-order.md)
* Later decisions that build on this: none yet
* The guide: [the local-start loop](../guides/local-start.md)
