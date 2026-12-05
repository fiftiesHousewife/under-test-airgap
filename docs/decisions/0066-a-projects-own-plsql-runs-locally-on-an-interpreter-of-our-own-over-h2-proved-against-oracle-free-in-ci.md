---
status: accepted
decision-makers: Airgap maintainers
group: How it works
---

# A project's own PL/SQL runs locally on an interpreter of our own over H2, proved against Oracle Free in CI

## Context and Problem Statement

Today a call to a stored procedure is answered from a stub kept as data, and the procedure's code never runs (see
[The stand-in returns a stored procedure call's results from a stub kept as data](0057-the-stand-in-returns-a-stored-procedure-calls-results-from-a-stub-kept-as-data-matched-on-the-calls-arguments-and-runs-no-stub-code.md)).
A team can't test its PL/SQL itself on a laptop with no Oracle, no Docker and nothing installed. Old Oracle
applications keep much of their logic in packages, so stubs alone leave it untested until a real Oracle run.

The research is in [running PL/SQL with no Oracle database: research](../plsql-without-oracle-research.md). No engine
runs Oracle's PL/SQL on the JVM. Apache Hive's HPL/SQL runs a PL/SQL-like dialect of its own, and sqlingpl runs
PL/SQL over SQLite and DuckDB in Python; neither was compared with a real Oracle.

## Considered Options

* **An interpreter of our own, in Java, over H2 in Oracle's dialect**  
  Pure Java from Maven Central, inside `airgap-stand-ins`; the SQL inside a procedure goes through the dialect rules
  already built. The biggest build, with a long tail of constructs.
* **Translating PL/SQL to PL/pgSQL, run on the embedded Postgres with orafce**  
  Still needs code that understands each construct, then adds a second engine's behaviour. Postgres needs native
  binaries and shared memory, which locked-down machines may refuse.
* **Depending on or forking HPL/SQL**  
  Java and Apache 2.0, but its dialect isn't Oracle's, and it depends on `hive-exec`. Read for its structure only.
* **Stubs only, with real PL/SQL tested in CI on Oracle Free**  
  No new engine, but a team's own PL/SQL is still untested locally.

## Decision Outcome

Chosen in conversation by the maintainers: **an interpreter of our own, over H2 in Oracle's dialect**, with these
rules:

1. **Count first.** Step 0, about a week, parses a corpus of real PL/SQL and counts the constructs it uses. It sets
   the order of work, and it may stop the plan if most code needs constructs from the long tail.
2. **Proof is a comparison in CI.** The same calls run on Oracle Free in a container and on the interpreter, and the
   whole answers are compared. A construct is claimed only once it passes. No user's machine needs Oracle.
3. **utPLSQL tests run through a JUnit Platform engine of our own,** reading utPLSQL's annotations and `ut.expect`.
   CI compares each test's result with real utPLSQL on Oracle Free. utPLSQL's own source isn't run.
4. **A stub wins.** A call is answered by a kept stub if there is one, else by the interpreter, else it fails
   naming the construct the interpreter can't run.
5. **Reaching out is refused and reported.** `UTL_HTTP`, `UTL_TCP`, `UTL_SMTP`, `UTL_FILE`, scheduler jobs and
   database links are never implemented: a call to one is refused and reported, and a stub may answer for it.
6. **An unproved construct runs, marked.** A run lists each construct it used that CI hasn't proved, in the report
   and the console, so a pass is never taken for proof.
7. **Order:** step 0 starts after ForTesting's build-file step and the video.

### Consequences

* A new module, `plsql`, published inside `airgap-stand-ins`, with grammars-v4's PL/SQL grammar (its header says
  Apache 2.0) and ANTLR's run-time on Java 8.
* `dialect-contracts` gains the corpus count and, later, the Oracle Free comparison.
* The stubs plan's claim that no engine runs PL/SQL in a JVM is corrected to name HPL/SQL.
* Running a project's own code on a developer's machine stays inside the stand-in: no network, no files, no
  programs.
* A test may pass here and fail on Oracle where a construct is unproved; the marking and the docs say so.

## More Information

* Builds on: [The stand-in returns a stored procedure call's results from a stub kept as data](0057-the-stand-in-returns-a-stored-procedure-calls-results-from-a-stub-kept-as-data-matched-on-the-calls-arguments-and-runs-no-stub-code.md);
  [A component for testing reaches H2 in a database's dialect through airgap's own JDBC driver](0063-a-component-for-testing-reaches-h2-in-a-databases-dialect-through-airgaps-own-jdbc-driver-published-in-airgap-stand-ins-not-the-agent.md)
* Later decisions that build on this: none yet
* Background: [the plan](../plsql-without-oracle-plan.md), [the research](../plsql-without-oracle-research.md),
  [the conformance layer plan](../conformance-layer-plan.md)
