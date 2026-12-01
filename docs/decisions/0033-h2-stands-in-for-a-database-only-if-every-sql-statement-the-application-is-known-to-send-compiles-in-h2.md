---
status: accepted
decision-makers: Airgap maintainers
group: How it works
---

# H2 stands in for a database only if every SQL statement the application is known to send compiles in H2

**Decided by:** Airgap maintainers · **Status:** accepted, in conversation; its single choice of H2 replaced by [A database gets the first stand-in on a ladder whose check passes, H2 flipped to its dialect first](0034-a-database-gets-the-first-stand-in-on-a-ladder-whose-check-passes-h2-flipped-to-its-dialect-first.md), which keeps its check

## Context and Problem Statement

The local-start loop's `in-process-server` approach stands in for a database with H2 in memory, in the mode of the
database the address names (`MODE=PostgreSQL` for `jdbc:postgresql:`). Choosing it from the address alone is a guess:
H2's modes cover much of each database's SQL, but not all of it. Postgres's `DISTINCT ON`, `jsonb` operators,
`LATERAL` and PL/pgSQL, Oracle's `CONNECT BY` and `(+)` joins, and stored procedures anywhere don't compile in H2.
When the guess is wrong, the application fails at start, or later, on the first screen that sends such a statement,
far from the choice that caused it. Fineract's migrations, written for Postgres and MariaDB, are such a case.

Two people, or one AI assistant on two days, should reach the same choice from the same application, and a reviewer
should be able to check it.

## Considered Options

* **Choose H2 from the address, as now**  
  Simple, and right for many applications, but wrong silently for the rest, and nothing records why.
* **Choose H2 only if every statement the application is known to send compiles in H2, in the database's mode,
  against the schema its own migrations build**  
  Deterministic: the same statements and the same H2 version give the same verdict, written down. Costs a record of
  the application's SQL, and only judges the statements seen.
* **Never use H2; always a real database server**  
  Always faithful, but for databases other than Postgres the loop has no server to start, and a container needs
  Docker, which locked-down machines often don't have and the agent refuses.

## Decision Outcome

Chosen by the maintainers in conversation: H2 only if every statement compiles, with these rules.

* **Strict.** One statement that doesn't compile rules H2 out for the system. A person may accept named failures for
  one system, by listing those statements in its entry in `testing/airgap-local-start.json`; nothing else does.
* **Both sources, or not enough evidence.** The statements are the migrations (Liquibase changelogs, Flyway scripts,
  `schema.sql`), run first, in H2 in the database's mode, and the statements the application was seen to send at run
  time, each compiled with `prepareStatement` against the schema the migrations built, never run. Migrations alone
  aren't enough: a system with no run-time statements on record doesn't get H2.
* **When H2 is ruled out,** a Postgres system gets the loop's real Postgres instead, and says so; any other database
  stays `not-chosen`, for a person. Either way the loop names each statement that failed, where it came from, and
  H2's message.
* **Recording SQL in test runs is opt-in:** `sql: record` in `testing/airgap.yaml`. The loop's own starts always record
  it. Literal values are replaced with `?` before anything is written, so the record holds no data, and each distinct
  statement is recorded once, with the line of the application's code that sent it. The literals are found by a
  lexer for the statement's database (its quoted strings, dollar quotes, `E'...'` and `q'[...]'` strings, numbers and
  comments), and a statement it can't read is left out, not written as it is. The record, `sql.jsonl`, stays in the
  build folder and is never committed.
* **The migrations run in H2 under the agent,** since H2 can run Java code from a migration (`CREATE ALIAS`) and read
  a script from a URL (`RUNSCRIPT FROM`): what they reach is refused and reported like anything else.

### Consequences

* The agent's JDBC hook ([Under the local-start loop, a JDBC connection to a system's host goes to its stand-in, however the URL was built](0032-under-the-local-start-loop-a-jdbc-connection-to-a-systems-host-goes-to-its-stand-in-however-the-url-was-built.md))
  also records the text of each statement prepared, called, run or batched, where recording is on: a new report
  file, `sql.jsonl`, beside `calls.jsonl`, with its own schema, and a new `sql` key in the settings' schema.
* The verdict is written beside the profile, `h2-compatibility.json`: each statement, its source, and whether it
  compiled, with H2's version and how many statements were judged, so a reviewer can see what it rests on.
* It judges syntax, functions, tables and columns, not behaviour: a statement that compiles may still act otherwise
  in H2 (collation, timestamp precision, Oracle's empty string as null). The guide says H2 is for starting an
  application locally, and that tests of data belong on the real database.
* SQL in the code that never ran, such as native queries in annotations, is listed as not judged, not as passing.
* The `in-process-server` approach no longer means H2 whatever happens; existing settings that name it get the check.

## More Information

* Builds on: [Under the local-start loop, a JDBC connection to a system's host goes to its stand-in, however the URL was built](0032-under-the-local-start-loop-a-jdbc-connection-to-a-systems-host-goes-to-its-stand-in-however-the-url-was-built.md),
  [The Gradle plugin makes an application start on its own, by a loop that stands in for each system a start reaches](0031-the-gradle-plugin-makes-an-application-start-on-its-own-by-a-loop-that-stands-in-for-each-system-a-start-reaches.md)
* Later decisions that build on this: [A database gets the first stand-in on a ladder whose check passes, H2 flipped to its dialect first](0034-a-database-gets-the-first-stand-in-on-a-ladder-whose-check-passes-h2-flipped-to-its-dialect-first.md)
* Background: [the design: where it runs](../design.md#where-it-runs); from the Fineract trial, and the person's
  question of when H2 can safely be used
