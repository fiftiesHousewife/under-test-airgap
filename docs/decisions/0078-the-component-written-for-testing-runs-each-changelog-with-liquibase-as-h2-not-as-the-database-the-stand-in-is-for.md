---
status: proposed
decision-makers: Airgap maintainers
group: How it works
---

# The component written for testing runs each changelog with Liquibase as H2, not as the database the stand-in is for

## Context and Problem Statement

A stand-in connection names the database its dialect stands in for, so tools write that database's SQL. Liquibase
also reads that database's own catalog to see what it holds: for Oracle, `USER_USERS`, `ALL_TABLES`,
`ALL_TAB_COMMENTS`, `ALL_INDEXES` and `ALL_IND_COLUMNS`. The Oracle dialect has no views for these, so Liquibase
failed on Oracle HR's fixture with `Table "USER_USERS" not found`. The fixture's SQL itself passes the dialect's
rules either way.

## Considered Options

* **Run Liquibase as H2, with `H2Database` over the stand-in connection**  
  Liquibase reads H2's own catalog, which is the one really there, and the fixture's SQL still goes through the
  dialect's rewrites. `H2Database` and the calls used are the same from Liquibase 4.9 to 5.0. Liquibase's own
  tables are written in H2's SQL, which every dialect's mode accepts.
* **Add each database's catalog views to its dialect's pack first**  
  Needed anyway for an application that runs its own Liquibase on a stand-in, but a large piece of work for each
  dialect, which would hold up the component.
* **Let Spring Boot run Liquibase with `spring.liquibase.change-log`**  
  Spring Boot runs one changelog, on the main data source, and needs its Liquibase module; an application with more
  than one database, or none of Spring's, gets nothing. It would also read the stand-in as Oracle.

## Decision Outcome

Proposed: `AirgapChangelogs` opens each stand-in database through airgap's driver and runs its fixture with
`H2Database`. The missing catalog views are noted on
[the Oracle application item](../../plan/airgap-backlog.yaml) for the pack.

### Consequences

* The fixtures run the same on every dialect, from the first one written.
* An application's own Liquibase on the Oracle stand-in still fails until the pack has the catalog views.

## More Information

* Builds on: [Each system's fixtures are generated with the tests and adopted with them](0072-each-systems-fixtures-are-generated-with-the-tests-and-adopted-with-them-the-schema-as-liquibase-changesets-the-tests-run-and-the-loop-reads-the-same-files.md)
* Later decisions that build on this: none yet
