---
status: accepted
decision-makers: Airgap maintainers
group: How it works
---

# The tests' seed rows are the rows local start made up for the explorer, a changeset for each table

## Context and Problem Statement

While the loop explores an application, each stand-in database holds a row local start made up for each table, so
that a page such as `/owners/1` has something to show
([An inferred schema is also written as a Liquibase changelog in formatted SQL](0040-an-inferred-schema-is-also-written-as-a-liquibase-changelog-in-formatted-sql-its-made-up-rows-in-a-changeset-of-their-own.md)).
The explorer's behaviours were recorded against those rows. The changelog fixture for the tests left them out, so the
tests had only the rows they make by re-sending what the explorer sent
([Generated test classes are split by the path's first two words](0076-generated-test-classes-are-split-by-the-paths-first-two-words-and-each-test-re-sends-what-the-explorer-sent-before-it.md)). They passed because they check a status
and where a redirect goes; a test of a page's content would meet an empty table where the explorer met a row.
[Each system's fixtures are generated with the tests and adopted with them](0072-each-systems-fixtures-are-generated-with-the-tests-and-adopted-with-them-the-schema-as-liquibase-changesets-the-tests-run-and-the-loop-reads-the-same-files.md) puts seed rows in the changelog,
in the context `airgap-seed`, but not where they come from.

## Considered Options

* **The made-up rows, as seed rows**  
  Each test starts from the rows the explorer met. They are few, made up, and hold nothing from a real database.
* **A copy of the whole database at the end of the loop**  
  It holds the rows the application wrote as the explorer went, which re-sending what the explorer sent makes a
  second time.
* **No seed rows until a test needs them**  
  The tests stay weaker until then.

## Decision Outcome

Chosen in conversation by the maintainers: the made-up rows are written into the fixture as seed rows, a changeset
for each table, `airgap:seed-<table>` in the context `airgap-seed`. A table found later gets its own seed changeset,
appended, and one written is never changed. `AirgapChangelogs` runs them with the schema, before the application
starts, so the copy the tests' reset restores holds them. Run with the system property `airgap.seed-rows=false`, it
leaves them out, for a team that seeds its own way.

### Consequences

* The tests meet the same rows as the explorer, so a check of a page's content can be added.
* `SeedRows` writes the changesets, and `ChangelogDeltasTest` checks they are written once and appended for a table
  found later.
* A column found later in a table with a seed row is added with no value in that row.

## More Information

* Builds on: [Each system's fixtures are generated with the tests and adopted with them](0072-each-systems-fixtures-are-generated-with-the-tests-and-adopted-with-them-the-schema-as-liquibase-changesets-the-tests-run-and-the-loop-reads-the-same-files.md),
  [An inferred schema is also written as a Liquibase changelog in formatted SQL](0040-an-inferred-schema-is-also-written-as-a-liquibase-changelog-in-formatted-sql-its-made-up-rows-in-a-changeset-of-their-own.md)
* Later decisions that build on this: none yet
