---
status: accepted
decision-makers: Airgap maintainers
group: How it works
---

# Each generated test class loads the data its tests read, as the explorer met it, and reverts to the reference data after

## Context and Problem Statement

Local start writes a RestAssured test for each behaviour the explorer kept. A behaviour's outcome depends on the data
the explorer's earlier requests left: a client it made, a row it deleted, a permission it changed. The tests have to
meet that data to be repeatable, whatever order they run in.

Replaying every earlier write before each test made them repeatable, but slow: about 3 s a test on a large API, three
hours for 1,969 tests. Re-sending only the creates whose ids a test names was fast, but 60 of 1,983 tests then got a
different status from the explorer's: rows found by a list or a search, rows deleted, settings changed by requests the
test didn't know it needed.

The stand-in databases are H2, in the application's JVM. H2 says when each table was last changed. The agent records
each statement the application runs, and local start reads which tables each reads and writes.

## Considered Options

* **Re-send the explorer's requests a test depends on**  
  Each test sends first every earlier write it depends on, found from the tables they wrote and it read, and those
  writes' own. It goes through the application's own code, but each create must still work, and a chain reaches back
  through every write to a table many requests read, which comes near the whole replay again.
* **Load the data, inserted with jOOQ**  
  Fast and typed, but jOOQ's open-source edition needs Java 21 since 3.20, and the tests run in the application's
  own test JVM, often Java 8 or 11; older jOOQ versions are years out of date, and the commercial editions are paid.
* **Load the data with H2's own commands, from airgap's stand-in jar**  
  The stand-in jar is already on the tests' class path, built for Java 8. H2's `CSVWRITE` and `CSVREAD` write and
  read a table's rows in every mode.
* **Keep only the rows that differ from the reference data, or each table whole**  
  The rows that differ are fewer, and say what a test needs; but finding them while exploring needs a copy of the
  reference data taken as the application has started, and an application, such as one that runs scheduled jobs
  as it starts, keeps writing after its server is up. Each table whole needs no such moment, but saved whole after
  each change it grows with the square of the requests: on one application tried, a log of every command the
  application ran, read after each write, made 4,878 copies and 7.4 GB.
* **Keep each version of a row once, and a state as the versions a table held**  
  Needs no moment like the rows that differ, and a table that only grows costs a few bytes a state, since its state is
  a range of numbers. H2 compares rows whole, text and binary columns too, so finding the new versions is an
  `EXCEPT`, and a state a join.

## Decision Outcome

Accepted, as the maintainers chose in conversation: **each class loads the data its tests read with H2's own commands,
each table as the explorer met it, each version of a row kept once, and reverts to the reference data after.**

* **Captured while exploring.** Once the explorer has made its data folder, the stand-in marks a table when a statement
  writes to it, and keeps its state the first time a statement names it after, before that statement runs: so a
  request's first state for a table is the data it met. Each version of a row is kept once, numbered, in a table of
  the same name in the schema `AIRGAP_DATA`, and the versions each save adds are written out as a CSV file. A state is
  the numbers of the versions the table held, as ranges, `bank/clients@1-11,14`, a line in the data folder's log. Tables nothing reads again, such as an audit log, are never written out.
* **Kept with each behaviour.** The explorer gives each behaviour the data of each table it read: the first state
  kept for it during the request, or else the last before it. A table never written out is at its reference
  data, and is named by none.
* **Loaded by each test.** The class's `@BeforeAll` signs in. Each test loads the data its request met, as
  `requests.meeting(...)`, before it sends the request. Loading a table deletes its rows, copies in the versions the state names, and
  starts its identity columns past the highest id loaded, with checks of foreign keys off.
* **Reverted after.** The class's `@AfterAll` puts back only the tables H2 says changed since the reference data, the
  rows the application had once started, from a copy of each kept beside it; after a change to the schema, the whole
  database from a copy.
* **Ids as the explorer met them.** The loaded rows hold the explorer's ids, so a test sends the ids the explorer sent.
  No create is sent again, and the `{made.<place>.<key>}` tokens are gone.

### Consequences

* Good: each test meets the data the explorer met, the same in every run and in any order of classes.
* Good: a test's setup is a line naming the versions of each table it loads, with no request but the sign-in.
* Good: the files are CSV, read and edited by hand; a failing test names the versions it started from.
* Bad: a loaded row skips the application's own code, so a cache the application keeps of its data, such as its
  settings, may still hold what it read before. The revert has the same limit.
* Bad: the files hold the explorer's data, made-up values and the application's own seed rows, never production's;
  but a password's hash the application stored for a user the explorer made is in them, readable by anyone with the
  repository.
* Bad: a state is found by joining the table with every version kept, each time it is read after a change, which takes
  longer as the versions grow; and a test's first load of a table reads every version of it from its file.
* Affected: `dialects`' `StartedCopies` and the stand-in's capture and load, the agent's start under local start, the
  explorer's `Behaviour` and its log, local start's `behaviourtests` and `fortesting`, the behaviours' schema, the
  local-start guide, [the design](../design.md) and [the word list](../../GLOSSARY.md).

## More Information

* Replaces: [Generated tests start from the application's reference data, reset only after a write, and create the rows they need, rather than replay the explorer's run](0091-generated-tests-start-from-the-applications-reference-data-reset-only-after-a-write-and-create-the-rows-they-need-rather-than-replay-the-explorers-run.md)
* Builds on: [Generated tests are named for their operation and outcome, and each sends the request the explorer kept, exactly](0089-generated-tests-are-named-for-their-operation-and-outcome-and-each-sends-the-request-the-explorer-kept-exactly.md)
* Builds on: [Generated tests send each behaviour with RestAssured](0071-generated-tests-send-each-behaviour-with-restassured-check-the-whole-approved-response-and-start-the-application-once-a-run.md)
