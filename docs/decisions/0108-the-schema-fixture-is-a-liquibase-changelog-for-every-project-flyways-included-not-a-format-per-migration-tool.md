---
status: accepted
decision-makers: Airgap maintainers
group: How it works
---

# The schema fixture is a Liquibase changelog for every project, Flyway's included, not a format per migration tool

## Context and Problem Statement

[Each system's fixtures are generated with the tests and adopted with them, the schema as Liquibase changesets](0072-each-systems-fixtures-are-generated-with-the-tests-and-adopted-with-them-the-schema-as-liquibase-changesets-the-tests-run-and-the-loop-reads-the-same-files.md)
writes a stand-in database's schema as a Liquibase changelog, which the generated tests run before the application
starts. Many applications keep their migrations for Flyway instead. Below the fixture, nothing depends on the tool:
each migration statement, Liquibase's or Flyway's, goes through airgap's driver and the dialect rules, and both
tools' history tables are told apart from the application's. Should a Flyway project's fixture be a Flyway migration?

## Considered Options

* **One format, a Liquibase changelog in formatted SQL, for every project**  
  One code path in the generated tests. The file is still plain SQL, readable by a team that uses Flyway. A Flyway
  project's tests depend on Liquibase.
* **The project's own tool's format**  
  The fixture looks like the team's migrations, at the cost of two code paths in the generated tests, for files only
  airgap reads.

## Decision Outcome

Chosen by the maintainers in conversation: one format, a Liquibase changelog, for every project. The fixture is
airgap's file, not the project's migrations. Where an application runs its own migrations at start, the fixture must
not make the same tables again; the first Flyway trial shows how, and its backlog item checks it.

### Consequences

* Good: one way to make a stand-in's schema in the generated tests, whatever the application uses.
* Good: the dialect rules and the schema's sources stay as they are, already the same for both tools.
* Bad: a Flyway project's generated tests bring Liquibase as a test dependency.
* Bad: a fixture and an application's own migrations could make the same tables twice, until the trial settles how
  they share the database.

## More Information

* Builds on: [Each system's fixtures are generated with the tests and adopted with them, the schema as Liquibase changesets](0072-each-systems-fixtures-are-generated-with-the-tests-and-adopted-with-them-the-schema-as-liquibase-changesets-the-tests-run-and-the-loop-reads-the-same-files.md)
* Later decisions that build on this: none yet
* Background: the backlog item for the first trial on an application whose migrations are Flyway's
