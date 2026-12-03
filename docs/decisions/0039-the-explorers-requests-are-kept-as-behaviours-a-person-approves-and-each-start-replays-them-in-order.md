---
status: proposed
decision-makers: Airgap maintainers
group: How it works
---

# The explorer's requests are kept as behaviours a person approves, and each start replays them in order

## Context and Problem Statement

The local-start loop's explorer makes an application send the SQL it sends only when used, but what it found was
gone at the end of the run: `explore.jsonl` names each request's fields, never their values, and nothing held the
application to what it answered. The cycle the person set out is to stand in for the database, draw out the
application's behaviours, hold them in a suite of tests, and then move to the real database, the suite making the move
safe. The agent's SQL record writes each statement once a run, the first time the application sends it, so a request
can be tied to the SQL it caused only by what the record gained while it was answered.

## Considered Options

* **Keep each request as a behaviour (what was sent, its status, where it ended, the SQL the record gained); a person
  approves a start's behaviours by copying the file into `testing/`; each start then sends them again in the same
  order instead of exploring, and names each that answered otherwise**  
  On a new start, the same requests in the same order make the application send each statement first at the same
  request, so the SQL a request caused is comparable without recording every statement each time. A value the explore
  settings give, such as a password, is named and taken from the settings again, never written. Answers' text isn't
  compared yet, and a hidden value an answer gave, such as a token against forged requests, is sent as approved, so
  an application that checks one differs on replay.
* **Record every statement each time it is sent, and compare each request's SQL in any order**  
  Each request would carry its SQL however the requests were ordered, but the record would grow with every execution,
  the agent would do more work on every statement, and the record is shared with the tests' runs, where that cost
  falls on every build.
* **Write the behaviours as JUnit or Cucumber tests the project runs itself**  
  The project's own test tools would run them, but each request depends on the session and data the ones before it
  left, so they would be one long test; and generating code for each project's test stack is a larger step than the
  slice needs. The approved file can be turned into such tests later.

## Decision Outcome

Proposed: keep each request as a behaviour in `behaviours.json` in the loop's folder; a person approves by copying it
to `testing/airgap-behaviours.json`; each start then replays it in order, writes what it answered in the same form, and
ends `explore.jsonl` with how many answered as approved and how each other differed. A field counts as given by the
settings only when the value sent is the settings' own, so a login tried with other values replays as tried.

### Consequences

* `schema/airgap-behaviours.schema.json` describes the file; `schema/airgap-explore.schema.json` gains the replay's line.
* The Petclinic example keeps its approved behaviours, and its test fails if the last start answers any otherwise.
* The same file is what the next stage replays against the real database, each difference an edge case to name.
* A start with approved behaviours doesn't explore; to explore again, the file is removed.

## More Information

* Builds on: [Under the local-start loop, a JDBC connection to a system's host goes to its stand-in, however the URL was built](0032-under-the-local-start-loop-a-jdbc-connection-to-a-systems-host-goes-to-its-stand-in-however-the-url-was-built.md)
* Later decisions that build on this: [An inferred schema is also written as a Liquibase changelog in formatted SQL, its made-up rows in a changeset of their own](0040-an-inferred-schema-is-also-written-as-a-liquibase-changelog-in-formatted-sql-its-made-up-rows-in-a-changeset-of-their-own.md)
* The guide: [the local-start loop](../guides/local-start.md)
