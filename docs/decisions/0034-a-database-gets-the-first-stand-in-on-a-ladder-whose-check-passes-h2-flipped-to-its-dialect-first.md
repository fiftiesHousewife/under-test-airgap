---
status: accepted
decision-makers: Airgap maintainers
group: How it works
---

# A database gets the first stand-in on a ladder whose check passes, H2 flipped to its dialect first

**Decided by:** Airgap maintainers · **Status:** accepted, in conversation; replaces the single choice in [H2 stands in for a database only if every SQL statement the application is known to send compiles in H2](0033-h2-stands-in-for-a-database-only-if-every-sql-statement-the-application-is-known-to-send-compiles-in-h2.md), keeping its check

## Context and Problem Statement

[0033](0033-h2-stands-in-for-a-database-only-if-every-sql-statement-the-application-is-known-to-send-compiles-in-h2.md)
lets H2 stand in for a database only when every statement the application sends compiles in H2, and otherwise falls
back to a real database. On Fineract, an application written for Postgres with about 2,400 Liquibase changesets, H2 in
its Postgres mode failed on the first changeset: Liquibase found H2 and wrote H2's own SQL, which H2's Postgres mode
refuses. Most databases also can't be run on a developer's machine at all (Oracle, SQL Server, DB2), least of all on
locked-down Windows machines, where native servers and containers are the first things refused; an in-memory Java
database runs wherever the application's JVM does.

Trying harder on Fineract found that a small set of rules closes the gap: the stand-in connection saying it is
Postgres, so Liquibase writes Postgres's SQL; five functions and views H2 lacks; four textual rewrites, two of them
applied only after H2 rejects a statement; skipping statements that can change nothing in a new database; and one
statement a person accepted. With them, all of Fineract's changesets run, and it starts and stays ready with no errors.

## Considered Options

* **A ladder of stand-ins, each judged by 0033's check, the first that passes taken**  
  1: H2 in the database's mode, the connection naming that database, with the dialect's rules (a pack of functions,
  views and types run on each new stand-in, rewrites, and skips). 2: H2 behind a translation of each statement
  (jOOQ's parsing connection for the open-source databases, with our own hooks; our own rewrites, on a SQL parser,
  for Oracle and SQL Server). 3: HSQLDB in the database's mode, if a trial shows it passing where 1 and 2 fail. 4: the
  real database on this machine, where there is one (Postgres today). Deterministic: the same statements, rules and
  versions give the same choice, and why each earlier rung failed is written down.
* **H2 or the real database, as 0033 has it**  
  Simple, but Fineract would never get H2, and an application on Oracle would get nothing.
* **Always the real database**  
  Faithful, but there is none to start for most databases, and on Windows often not even Postgres.

## Decision Outcome

Chosen in conversation: the ladder. Its first rung, the dialect flippers, are a module of their own, `dialects`,
carried in the agent's jar, since they run where its JDBC hook does
([0032](0032-under-the-local-start-loop-a-jdbc-connection-to-a-systems-host-goes-to-its-stand-in-however-the-url-was-built.md)):

* **Each dialect's rules are data,** in `airgap-h2/rules/src/main/resources/.../<dialect>/`: `dialect.properties` (H2's URL
  and mode, the database the stand-in names itself, whether that database names its own constraints), `pack.sql`,
  `rewrites.txt` (`<regular expression> => <replacement>`, or `[on <H2 error>]` for one applied only after H2 rejects
  a statement) and `skips.txt`. Two rules hold for every dialect and are code: a statement that can change nothing in
  the database as it is (an `UPDATE` or `DELETE` of a table with no rows, an `INSERT` from a query of tables with no
  rows) is skipped, and a constraint dropped by its database's own name for it is dropped by H2's.
* **A project adds its own,** in the same files, in `testing/airgap-dialects/<dialect>/`, read after the built-in
  ones. A person accepting a statement H2 can't run, as 0033 allows, writes it in that folder's `skips.txt`.
* **Every rule has a contract case,** a `.case` file in `airgap-h2/rules/src/test/resources/cases/<dialect>/`: what the
  database has first, the statement as the application sends it, what the rules make of it, and what a query then
  answers. The build runs every case on a new H2 stand-in in the dialect's mode; a rule with no case, or a case that
  fails, fails the build. A project's own rules get the same check from its own cases.
* **Users extend the flippers through a skill,** add-a-dialect-rule, which turns a statement H2 rejected, from the
  loop's start log, into a rule and its case, and keeps the rule only if its case and every other pass.

### Consequences

* The verdict names, for each statement, the rule or skip it needed, so a reviewer sees what was changed.
* Rules are regular expressions over SQL text, which is enough for everything Fineract needed; a rule that needs the
  statement's structure waits for rung 2's parser.
* A statement that compiles can still behave differently in H2 (collation, empty strings, timestamp precision): the
  ladder is for starting an application locally, as 0033 says, and the guide says so.
* A replay of a whole schema (a migration corpus run through the flipper into H2, and into the real database where
  there is one, comparing the schemas they leave) is the next test, after the rule-level cases.

## More Information

* Builds on: [Under the local-start loop, a JDBC connection to a system's host goes to its stand-in, however the URL was built](0032-under-the-local-start-loop-a-jdbc-connection-to-a-systems-host-goes-to-its-stand-in-however-the-url-was-built.md),
  [H2 stands in for a database only if every SQL statement the application is known to send compiles in H2](0033-h2-stands-in-for-a-database-only-if-every-sql-statement-the-application-is-known-to-send-compiles-in-h2.md)
* Later decisions that build on this: none yet
* Background: [the database stand-in plan](../database-stand-in-plan.md); the Fineract trial, in the backlog item
  the-local-start-loop-redirects-jdbc-urls-built-in-code
