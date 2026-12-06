---
status: accepted
decision-makers: Airgap maintainers
group: How it works
---

# Each system's fixtures are generated with the tests and adopted with them, the schema as Liquibase changesets the tests run, and the loop reads the same files

## Context and Problem Statement

The component written for testing reached its database's schema and stubs by paths from the project folder, in the
stand-in driver's URL: `jdbc:airgap:postgresql:petclinic-db;schema=testing/airgap-schemas/petclinic-db.sql`. So its
tests ran only from that folder, adopting them left their fixtures behind, and the loop kept a second copy of each in
`testing/`. Its `reset()` used H2's own `SCRIPT` and `RUNSCRIPT`, which a stand-in in a dialect doesn't give, since it
names itself the database it stands in for. And a schema rewritten whole on each run shows a reviewer nothing of what
changed.

## Considered Options

* **Who runs the schema**  
  `<Application>ForTesting` calls Liquibase on each stand-in database; Spring Boot's `spring.liquibase.change-log`,
  which takes one data source and clashes with an application's own Liquibase; the stand-in driver's `schema=` file, as
  before.
* **What a change looks like**  
  A changeset for each table or column found; one for each run of the loop; a file for each finding.
* **Where the fixtures are**  
  In the component's resources, generated and adopted with it, read from the class path; in `testing/`, by path.
* **How a database is reset**  
  A copy the stand-in driver keeps once the application has started, restored before each class; the changelogs run
  again, which loses the rows the application writes as it starts.

## Decision Outcome

Accepted, as the maintainers chose in conversation, one question at a time.

* **Fixtures:** each system's are under `airgap/<system>/` in the component's test resources: generated into
  `build/generated/airgap/tests/resources/`, adopted with the tests into `src/airgap-tests/resources/`, and with Maven
  in `src/test/resources/`. They are the schema's changelog, its seed rows, stored procedures' stubs and the stand-in
  servers' answers, read from the class path, never by a path from the working folder.
* **Schema:** a Liquibase changelog in formatted SQL, `airgap/<system>/changelog.sql`, a changeset for each table or
  column found, author `airgap`, its id what it does (`create-table-visits`, `add-column-visits-description`). A later
  finding is a changeset appended; one written is never changed, so Liquibase's checksums catch an edit, and a review
  shows only what was added.
* **Seed rows:** changesets in the same changelog, in the context `airgap-seed`, for a team that seeds its own way to
  leave out.
* **A schema a person kept:** one changeset, `schema-kept-by-a-person`, with later findings appended after it.
* **An application that migrates itself** (Liquibase, Flyway, Hibernate making tables): no airgap changelog; its own
  migrations make the schema as in production, and airgap adds only seed rows and stubs.
* **Running:** `<Application>ForTesting.running()` runs Liquibase's API on each stand-in database before the
  application starts. Liquibase's version is the one the build pins, else one from a table by the tests' Java.
* **Reset:** once the application has started, airgap's stand-in driver keeps a copy of each database, taken from H2
  beneath the dialect; `reset()` restores it before each class.
* **The loop:** reads and writes the same fixtures, the adopted ones once there are any. On its next run it moves a
  project's `testing/airgap-schemas/`, `testing/airgap-procedures/` and `testing/airgap-stand-ins/` into them, a `[~]`
  row for each file. `testing/` keeps the settings, the baseline and the behaviours, and `testing/airgap-dialects/`,
  reserved for a project's dialect rules.

### Consequences

* Good: one copy of each fixture, which the tests and the loop both use; the tests run from any folder, an IDE's
  included; adopting the tests commits what they need.
* Good: a schema's history is its changesets, reviewed one finding at a time.
* Good: reset works the same in every dialect, and for every way a schema is made.
* Bad: the component needs Liquibase on its class path, at a version that agrees with the application's.
* Bad: projects with the old folders are moved on their next run, a change to files they committed.
* Affected: the stand-in driver (no `schema=`, stubs from the class path, the kept copy), the schema writer, the loop's
  readers of schemas, stubs and answers, `<Application>ForTesting`, the plugin's dependencies, the guides.

## More Information

* Builds on: [An inferred schema is also written as a Liquibase changelog in formatted SQL](0040-an-inferred-schema-is-also-written-as-a-liquibase-changelog-in-formatted-sql-its-made-up-rows-in-a-changeset-of-their-own.md),
  [Local start generates the component for testing into a source set the plugin sets up](0068-local-start-generates-the-component-for-testing-into-a-source-set-the-plugin-sets-up-and-a-task-adopts-it-into-src-airgap-tests.md),
  [A component for testing has the agent stand in for a database whose address the application builds in code](0069-a-component-for-testing-has-the-agent-stand-in-for-a-database-whose-address-the-application-builds-in-code.md),
  [Generated tests send each behaviour with RestAssured](0071-generated-tests-send-each-behaviour-with-restassured-check-the-whole-approved-response-and-start-the-application-once-a-run.md)
* Later decisions that build on this: none yet
