---
status: proposed
decision-makers: Airgap maintainers
group: How it works
---

# The engine that stands in for a database is chosen by measuring each on the same corpora, H2 until another measures better

**Decided by:** Airgap maintainers · **Status:** proposed

## Context and Problem Statement

The dialect rules make H2 stand in for Postgres
([0034](0034-a-database-gets-the-first-stand-in-on-a-ladder-whose-check-passes-h2-flipped-to-its-dialect-first.md)).
H2 was the obvious first choice: pure Java, a Postgres mode, and a catalog complete enough for Liquibase and
Hibernate. It was not chosen against the others. Its Postgres mode is shallow, so the rules do much of the work, and it
differs quietly from Postgres in places (`TIME` precision, large-object `oid` columns, JSON kept as text).

The dialect-contracts checks hold a stand-in to conformance levels on known corpora (Fineract's changelogs, Spring
Batch's and Quartz's schemas): the migrations run, with a ledger of each rule that fired; and the schema and rows left
match a recording made once from a real Postgres, but for approved differences. These checks do not depend on the
engine, so any engine can be measured on the same corpora.

## Considered Options

* **Measure each candidate on the same corpora and levels, and choose per dialect by the result; H2 meanwhile**  
  The choice rests on evidence: differences counted, rules needed, statements rejected. A candidate with native code
  is measured too, but is used only where native libraries may load, since locked-down machines, and the agent's own
  native-library check, treat them with suspicion. Costs a pluggable engine in the checks, and each candidate's own
  rules where it needs them.
* **H2 only**  
  No more work, but its quiet differences stay, and nobody knows whether another engine would remove them.
* **DuckDB**  
  Parses with a grammar derived from Postgres's own, so it accepts much more Postgres SQL as written (`::` casts,
  `ON CONFLICT`, `RETURNING`, many functions, `pg_catalog` views). Its JDBC driver ships a native library, and it is
  built for analytics: one writer at a time, limited constraints and `ALTER TABLE`.
* **HSQLDB**  
  Pure Java, with modes for Postgres, Oracle, SQL Server, MySQL and DB2; already rung 3 of the ladder. Unmeasured.
* **Derby**  
  Pure Java and mature, but strict standard SQL with no compatibility modes: further from Postgres than H2.
* **Postgres itself, compiled to WebAssembly and run in a pure-Java runtime: pglite4j**  
  Postgres's own behaviour with no native code, closing the gaps at their root. It exists
  ([pglite4j](https://github.com/roastedroot/pglite4j): PostgreSQL 17 in a pure-Java WebAssembly runtime, a
  `jdbc:pglite:memory://` URL, Apache 2.0), but is experimental: single-user, a heap of 1 GB or more, and a loopback
  socket the agent would see. Worth measuring, not yet a commitment.
* **Always the real database**  
  Exact, but there is none to run for most databases on a locked-down machine (Zonky's Postgres needs System V shared
  memory, which some machines and sandboxes refuse or run out of).

## Decision Outcome

Proposed: measure each candidate on the same corpora and levels, and choose per dialect by the result; H2 stands in
meanwhile. First HSQLDB, DuckDB and pglite4j on the Postgres corpora.
The ladder of 0034 keeps its order of rungs; which engine fills each rung is what the measurements decide.

### Consequences

* dialect-contracts gains an engine as a dimension: each corpus replayed into each candidate, with an approved ledger
  and approved differences for each, so the counts compare directly.
* A candidate may need rules of its own; those are written as H2's are, each with its case, and counted as part of
  its cost.
* An engine with native code is reported by the agent as any native library is, and is chosen only where the
  project's settings allow it.
* The published Test Stand-Ins
  ([0035](0035-the-dialect-rules-are-published-as-test-stand-ins-a-library-of-their-own-once-schema-discovery-has-shaped-them-postgres-first.md))
  would carry each engine's conformance report.

## More Information

* Builds on: [A database gets the first stand-in on a ladder whose check passes, H2 flipped to its dialect first](0034-a-database-gets-the-first-stand-in-on-a-ladder-whose-check-passes-h2-flipped-to-its-dialect-first.md)
* Later decisions that build on this: none yet
* Background: [Discovering the database an application needs](../discovering-an-applications-database.md),
  sections "Conformance levels" and "Where Postgres stands"; [the database stand-in plan](../database-stand-in-plan.md)
