---
status: accepted
decision-makers: Airgap maintainers
group: How it works
---

# The stand-in rejects rules, schema files and checked statements that would run code, read files or reach a URL, and hands out only its own objects

## Context and Problem Statement

H2 can do much more than store tables. A statement can run a script (`RUNSCRIPT`), link a table in another database,
read and write files (`FILE_READ`, `CSVWRITE`), make a trigger or function from Java code, or look up a JNDI name. The
stand-in runs statements from several places: a project's dialect rules, a schema file, and the statement check, which
runs H2 without the agent. Any of these can come from a repository a developer cloned. The stand-in also wraps H2's
connection so its rules apply, but JDBC objects such as a statement or a result set lead back to their connection,
and `unwrap` reaches the object underneath. What may these statements do, and what may the stand-in hand out?

## Considered Options

* **Reject every way to run code, read files or reach a URL, and wrap every object handed out**  
  The stand-in checks each statement from a rule, a schema file or the check before H2 sees it. Every JDBC object it
  returns leads back to the stand-in.
* **Allow named Java functions by setting**  
  A project could list the classes its functions use. A list in a cloned repository can name any class, and a
  developer seldom reads it.
* **Trust project files**  
  The simplest, but a schema file or a rule from a cloned repository could start programs on the developer's machine
  when the check runs H2 without the agent.

## Decision Outcome

Accepted, as the maintainers chose in conversation: the stand-in rejects any dialect rule, schema file or checked
statement that would run code, read files or reach a URL, and hands out only its own objects.

* **Rejected statements:** `RUNSCRIPT`, linked tables, H2's file functions, `SCRIPT TO`, `BACKUP TO`, triggers and
  aggregates of Java, table engines, JNDI names, `INIT=`, and functions made of the JDK's ways to start programs, load
  code, or reach files and the network. A function written as Java source is rejected in a schema file and a checked
  statement. A project's own pack, which has a case for each function, may hold one.
* **When:** a project's pack and rewrites, and a schema file, are rejected as they are read, naming the file. The
  check writes a rejected statement as refused, with why, before H2 sees it.
* **Functions:** H2 makes functions only from classes on the bootstrap class path that name no `java.sql` type. The
  `bootstrapAliasProbe` task, part of `check`, holds this on JDK 11.
* **Objects handed out:** a statement's `getConnection`, a result set's `getStatement` and the metadata's
  `getConnection` return the stand-in's own objects. `unwrap` and `isWrapperFor` work for the stand-in alone, so
  unwrapping to H2's connection throws, as on a real database's connection.

### Consequences

* Good: cloning a repository and running local start on it can't run code through the stand-in, even where H2 runs
  without the agent.
* Good: the dialect rules apply however the application reaches a statement.
* Bad: a dialect rule that needs a function naming a `java.sql` type, such as Postgres's `setval`, needs a jar of its
  own on the launch's class path.
* Bad: each call on a result set goes through reflection once more.
* Files: `airgap-h2/rules/.../Refusals.java`, `airgap-h2/rules/.../Dialect.java`, `airgap-h2/rules/.../Rule.java`,
  `airgap-h2/rules/.../cases/StatementCheck.java`, `airgap-h2/rules/.../jdbc/BackReferences.java`,
  `airgap-h2/rules/.../jdbc/StandInConnection.java`, `airgap-h2/rules/src/probes/.../BootstrapAliasProbe.java`,
  `airgap-h2/rules/build.gradle.kts`, and [the database dialects page](../database-dialects.md).

## More Information

* Builds on: [H2 stands in for Oracle, SQL Server and Sybase ASE through its own modes and airgap's dialect rules, each mode probed on every JDK and each dialect held to approved ledgers](0050-h2-stands-in-for-oracle-sql-server-and-sybase-ase-through-its-own-modes-and-airgaps-dialect-rules-each-mode-probed-on-every-jdk-and-each-dialect-held-to-approved-ledgers.md);
  [Under the local-start loop, a JDBC connection to a system's host goes to its stand-in, however the URL was built](0032-under-the-local-start-loop-a-jdbc-connection-to-a-systems-host-goes-to-its-stand-in-however-the-url-was-built.md);
  [The airgap agent guards against accidental calls from old code, not against hostile code](0002-the-airgap-agent-guards-against-accidental-calls-from-old-code-not-against-hostile-code.md)
* Later decisions that build on this: [The stand-in returns a stored procedure call's results from a stub kept as data, matched on the call's arguments, and runs no stub code](0057-the-stand-in-returns-a-stored-procedure-calls-results-from-a-stub-kept-as-data-matched-on-the-calls-arguments-and-runs-no-stub-code.md)
* Background: [the security plan](../security-plan.md);
  [the conformance layer plan](../conformance-layer-plan.md#security).
