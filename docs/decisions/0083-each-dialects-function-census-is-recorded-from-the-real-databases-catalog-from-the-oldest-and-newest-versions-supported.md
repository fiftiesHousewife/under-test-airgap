---
status: accepted
decision-makers: Airgap maintainers
group: How it works
---

# Each dialect's function census is recorded from the real database's catalog, from the oldest and newest versions supported

## Context and Problem Statement

The loop's first Fineract runs met Postgres functions H2 lacks, such as `date(x)`, only when the explorer reached the
page that sends them. A census of common Postgres statements, written by hand and sent through the dialect's rules to
H2, then found 37 more H2 couldn't take, 13 of them easy to add to the dialect's pack. A list written by hand
misses what its writer didn't think of, and says nothing about a new version of the database.

Each database lists its functions differently:

| Database | Its functions | How a census reads them |
|---|---|---|
| Postgres | `pg_proc`, each with its arguments | A query |
| Oracle | `V$SQLFN_METADATA` and `V$SQLFN_ARG_METADATA` | A query |
| SQL Server, Sybase | No catalog of built-in functions | A list from the documentation, each called on the real database to see whether it exists |

## Considered Options

* **Recorded from the real database's catalog, from the oldest and newest versions supported**  
  Complete for the versions recorded; the difference between the two shows what each version added. Recording needs
  the real database, in CI or on a maintainer's machine, as the dialect contracts' real schemas do.
* **A list written by hand**  
  Needs no real database, but holds only what its writer thought of; the list in `airgap-h2/rules/src/test/resources/census/`
  starts as one.
* **Each application's recorded SQL only**  
  Finds only what one application's run reached, after the run.

## Decision Outcome

Chosen in conversation by the maintainers: each dialect's census is recorded from the real database's catalog, for the
oldest and the newest version supported, leaving out functions an application can't call (Postgres's type input and
output functions, for example), and ordered by how often the corpora use each. The census test sends each through the
dialect's rules to H2; those H2 can't take are an approved list, so a rule that fixes one, or an H2 upgrade that breaks
one, fails the test until the list is approved again.

### Consequences

* A census file per dialect and version, recorded with the real schemas (`-PrecordRealSchemas`), and approved with them.
* Oracle's and SQL Server's censuses wait for their databases in CI, in [the conformance-layer plan](../conformance-layer-plan.md).
* A skill for raising a database's version: raise it in the version catalog, record the census and schemas again, read
  what changed, write rules for new functions applications use, approve.
* Until a census is recorded, the hand-written one stands in for it.

## More Information

* Builds on: [the dialect contracts](../../airgap-h2/contracts/README.md), [the conformance-layer plan](../conformance-layer-plan.md)
* Later decisions that build on this: [The stand-in accepts every version's functions, and only rules for behaviour that changed between versions name a version](0084-the-stand-in-accepts-every-versions-functions-and-only-rules-for-behaviour-that-changed-between-versions-name-a-version.md)
