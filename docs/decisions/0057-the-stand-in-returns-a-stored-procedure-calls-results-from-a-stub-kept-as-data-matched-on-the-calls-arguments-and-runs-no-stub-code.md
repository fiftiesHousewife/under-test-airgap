---
status: accepted
decision-makers: Airgap maintainers
group: How it works
---

# The stand-in returns a stored procedure call's results from a stub kept as data, matched on the call's arguments, and runs no stub code

## Context and Problem Statement

Many old applications call stored procedures on Oracle, SQL Server or Sybase. H2 has none of an application's
procedures, and can't run their code, which is in each database's own language (PL/SQL, Transact-SQL). An application
calls a procedure through JDBC's escape form, `{call p(?, ?)}`, a function's form, `{? = call f(?)}`, or an Oracle
anonymous block. It reads out parameters, a function's return value, rows, or a cursor. How should the stand-in
respond to such a call?

## Considered Options

* **A stub kept as data**  
  A person writes, for each procedure, cases: the in parameters' values a case matches, and what the call returns.
  The stand-in reads the stub and returns the case's results. It runs no code from the stub.
* **Stubs as Java code**  
  A stub can compute its results, but a team needs a build to change one, and the stand-in runs a project's code.
* **Translating the procedure to H2**  
  Closest to the real procedure, but each database's procedural language is large, and H2's own procedures are Java.

## Decision Outcome

Accepted, as the maintainers chose in conversation: the stand-in returns a stored procedure call's results from a
stub kept as data, matched on the call's arguments, and runs no stub code.

* **The stub:** one file per procedure, `testing/airgap-procedures/<system>/<procedure>.json`, with its name, its
  parameters in order, and its cases. The schema is `schema/airgap-procedure-stub.schema.json`.
* **A case** lists the in parameters' values it matches, and one or more of:
  * each out parameter's value;
  * a function's return value;
  * rows, as a result set or into an out parameter as a cursor;
  * an error with the database's own code.
* **Matching:** the first case whose values match the call's in parameters, set by position or name or written in
  the call, wins. A call that matches no case fails, naming the procedure. A procedure with no stub goes to H2.
* **Reading the results:** out parameters read by index or by name, as the getter's type. A cursor reads as a result
  set through `getObject`. H2 makes the rows from a cast `SELECT`, so each column has H2's own type, and the stand-in
  checks names and types so a stub can't make H2 run other SQL.
* **Oracle's anonymous block** of one call, such as `BEGIN pkg.p(?, ?); END;`, is that call. A block of several calls
  goes to H2.
* Local start checks each stub and writes it as a text file for the agent, which reads no JSON.

### Consequences

* Good: an application that calls procedures launches on H2, with each call returning what a person wrote for it.
* Good: a stub is reviewed as data, and can't run code on the developer's machine.
* Bad: a procedure's side effects, such as rows it would write, don't happen.
* Bad: a person writes each case, and a call outside every case fails.
* Files: `airgap-h2/rules/.../calls/` (`Stubs`, `Stub`, `StubCase`, `StubbedCall`, `CallText`, `OutParameters`, `OutValues`,
  `RowsSql`), `airgap-h2/rules/.../jdbc/StubbedCalls.java`, `airgap-test-bench/loop/.../databases/` (`StubLines`, `StubFields`),
  `airgap-agent/.../jdbc/RedirectLines.java`, `schema/airgap-procedure-stub.schema.json`, and the local-start guide.

## More Information

* Builds on: [H2 stands in for Oracle, SQL Server and Sybase ASE through its own modes and airgap's dialect rules, each mode probed on every JDK and each dialect held to approved ledgers](0050-h2-stands-in-for-oracle-sql-server-and-sybase-ase-through-its-own-modes-and-airgaps-dialect-rules-each-mode-probed-on-every-jdk-and-each-dialect-held-to-approved-ledgers.md);
  [The stand-in rejects rules, schema files and checked statements that would run code, read files or reach a URL, and hands out only its own objects](0051-the-stand-in-rejects-rules-schema-files-and-checked-statements-that-would-run-code-read-files-or-reach-a-url-and-hands-out-only-its-own-objects.md);
  [A database gets the first stand-in on a ladder whose check passes, H2 flipped to its dialect first](0034-a-database-gets-the-first-stand-in-on-a-ladder-whose-check-passes-h2-flipped-to-its-dialect-first.md)
* Later decisions that build on this: none yet.
* Background: [the stored-procedure stubs plan](../stored-procedure-stubs-plan.md);
  [the end-to-end automation plan](../end-to-end-automation-plan.md#stored-procedures-drafts-and-recorded-answers).
