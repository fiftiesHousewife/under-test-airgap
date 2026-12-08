---
status: accepted
decision-makers: Airgap maintainers
group: How it works
---

# The stand-in accepts every version's functions, and only rules for behaviour that changed between versions name a version

## Context and Problem Statement

Old applications were written for old databases: Postgres 9.6, Oracle 11g, SQL Server 2012. The census is recorded
from the oldest and newest versions supported. A version can add functions (`gen_random_uuid` in Postgres 13,
`STRING_AGG` in SQL Server 2017), and it can change how something behaves (Oracle 23 takes `SELECT` without `FROM`;
Postgres before 8.3 converted types implicitly; SQL Server's compatibility levels).

The application's SQL ran on its real database before it ran on the stand-in: the stand-in stands in for the
database, it doesn't check the application against it.

## Considered Options

* **The union of every version's functions; only rules for changed behaviour name a version**  
  The stand-in takes any function any supported version has. A function the application's version lacked is one it
  never sends, so taking it costs nothing. Where behaviour differs, the rule names the version it applies from or
  until, and the system's `version` setting chooses.
* **A full map from dialect and version to a census and rules**  
  The stand-in rejects what that version would. Every rule and census kept once per version, and an application
  seldom says which version it needs.
* **The newest version only**  
  Simplest, but wrong where an old version behaves differently.

## Decision Outcome

Chosen in conversation by the maintainers: the union. The stand-in accepts every supported version's functions and
syntax; a rule for behaviour that changed between versions names the version it applies from or until, and the
`version` setting for a system, planned in [the conformance-layer plan](../conformance-layer-plan.md), chooses
which apply, defaulting to the newest.

### Consequences

* The census for the oldest and newest versions is compared once, to find what each version added; new functions go
  into the dialect for every version.
* A rule that names a version is tested on each side of it.
* An application that relies on an old version rejecting something gets no such rejection; none has been seen.

## More Information

* Builds on: [Each dialect's function census is recorded from the real database's catalog, from the oldest and newest versions supported](0083-each-dialects-function-census-is-recorded-from-the-real-databases-catalog-from-the-oldest-and-newest-versions-supported.md)
* Later decisions that build on this: none yet
