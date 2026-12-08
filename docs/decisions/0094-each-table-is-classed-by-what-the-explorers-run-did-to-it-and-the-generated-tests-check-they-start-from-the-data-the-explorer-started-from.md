---
status: accepted
decision-makers: Airgap maintainers
group: How it works
---

# Each table is classed by what the explorer's run did to it, and the generated tests check they start from the data the explorer started from

## Context and Problem Statement

[Each generated test class loads the data its tests read, as the explorer met it, and reverts to the reference data after](0092-each-generated-test-class-loads-the-data-its-tests-read-as-the-explorer-met-it-and-reverts-to-the-reference-data-after.md)
loads, for each test, the tables earlier requests wrote. A table no request wrote isn't loaded: the test assumes the
application starts with the same rows in it under test as it did when the explorer ran. Nothing checked that. The
generated tests failed in ways that could have been the application or the data, with no way of telling which.

The stand-in now keeps every table's rows at the explorer's start, as well as each state a request met. On an API
application of about 290 tables and 9,900 requests:

| What the run did to the table | Tables |
|---|---|
| Rows at start, no request wrote it | 32 |
| Rows at start, some requests wrote it | 13 |
| Empty at start, some requests wrote it | 40 |
| Empty at start, no request wrote it | 215 |

Nearly all the rows at start came from the application's own Liquibase migrations, which run at every start.

The [research on the data a generated test needs](../test-data-state-research.md) found:

* Every tool and paper saves the starting data and restores it. None trusts a fresh start of the application to make
  it again.
* No published method classes tables automatically. Tools have a person list the lookup tables to keep; patents use a
  table's keys, size and how often it changes.
* Checking the state a test starts from against the state its request met tells a difference in data from a
  difference in the application.

## Considered Options

* **Class each table from its shape: its name, size, columns and foreign keys**  
  What the patents do. A guess, where the run gives a measurement.
* **A person lists the reference tables**  
  What Respawn and EvoMaster do. Right, but slow for an application of hundreds of tables, and it goes stale.
* **Class each table by what the explorer's run did to it, and check the tables at the test run's start**  
  The run shows which tables had rows at start, and which requests read and wrote each. Reference tables are those no
  request wrote. The check shows, table by table, whether the tests start from the same data.
* **Write every table's rows at start into the Liquibase changelog local start writes**  
  So a test run doesn't depend on the application to make its reference rows. But every row at start was made by one
  of two things, each of which happens again under test:
  * the schema and rows the loop loads before the application starts: for an inferred schema, its changelog, made-up
    and kept rows included; for a kept one, the project's own; the tests load the same;
  * the application, as it starts: its migrations, and its own code. Written into the changelog too, these rows would
    be made twice, and an application whose migrations insert them fails on the second insert.

  So the changelog already holds the reference data the application doesn't make for itself, and nothing more can be
  added safely. What is left is to check that the application makes the rest the same way under test.

## Decision Outcome

Chosen: **class each table by what the explorer's run did to it, and check the tables at the test run's start.** The
maintainers chose this in conversation, after the research and the measurements above. They chose to put the
reference data into the changelog too; building it showed the changelog already holds the part the application doesn't
make (see the last option), so that part needs no change.

* **The classes**, from the explorer's run:

  | Class | Rows at start | Written by a request |
  |---|---|---|
  | Reference | Yes | No |
  | Configuration | Yes | Yes |
  | Transactional | No | Yes |
  | Empty | No | No |

  Each table's class, rows at start, and the number of requests that read and wrote it, are in `<report>-tables.json`
  beside the behaviours.
* **The start check.** The setup fixture holds every table's state at the explorer's start. The first test class to
  start runs the check, before any test: each table's rows against the state. A generated class, `StartingDataTest`,
  has a test for each table, which fails, naming the rows that differ, if its table started differently. A behaviour's
  test that fails while a starting-data test fails is from the data, not the application.
* The data a test loads, per [0092](0092-each-generated-test-class-loads-the-data-its-tests-read-as-the-explorer-met-it-and-reverts-to-the-reference-data-after.md),
  doesn't change.

### Consequences

* Good: whether the tests start from the explorer's data is a test result, not an assumption.
* Good: a difference names its table, so a value the application makes at start from the clock or at random shows
  where it is.
* Good: the classes are measured, not guessed, and need no list kept by a person.
* Bad: a table whose rows the application makes at start from the clock or at random fails its starting-data test on
  every run, until the column is left out of the check. That isn't built yet.
* Bad: the check reads every table's rows at start once a run. On the application above, a few seconds.
* Bad: classes are by table name: two databases with a table of the same name count its reads and writes together.

## More Information

* Builds on: [Each generated test class loads the data its tests read, as the explorer met it, and reverts to the reference data after](0092-each-generated-test-class-loads-the-data-its-tests-read-as-the-explorer-met-it-and-reverts-to-the-reference-data-after.md).
* Background: [the research on the data a generated test needs](../test-data-state-research.md);
  [the design's section on local start](../design.md).
