---
status: accepted
decision-makers: Airgap maintainers
group: How it works
---

# Under the local-start loop, a JDBC connection to a system's host goes to its stand-in, however the URL was built

**Decided by:** Airgap maintainers · **Status:** accepted, in conversation

## Context and Problem Statement

The local-start loop stands in for a database by writing a setting: a JDBC URL into the setting that holds one. Many
old applications don't keep the whole URL in a setting. They build it in code from a host, a port and a name
(`"jdbc:postgresql://" + host + ":" + port + "/" + name`), or read it from a table, as Fineract does for each
tenant's database. The loop then has nothing to write, and stops: "the report names no setting: the address is built
in code". Writing `localhost` into a host setting only helps where a real database server is listening, and an H2
URL can't go into a host setting at all.

Every JDBC connection, however its URL was made, ends in the driver's `connect(url, properties)`: through
`DriverManager.getConnection`, which tries each registered driver, and through connection pools such as HikariCP,
which call the driver themselves. So the finished URL can be seen in one place.

## Considered Options

* **A hook on `java.sql.Driver.connect` in the application's drivers, active only under the loop**  
  When the URL's host and port are a system's, the connection goes to its stand-in instead: H2 in memory, in the
  mode of the database the URL names, through H2's own driver, since the application's driver won't take an H2 URL;
  or the loop's own Postgres, through the same driver, with only the host and port changed. The loop names the
  changes in a file beside its profile, given to the agent at start. It works whatever the code does to build the
  URL, and each connection changed is reported.
* **Keep writing settings, and ask for a stand-in bean where the URL is built in code**  
  Changes nothing in the agent, but every such application needs code written before it can start locally, which is
  the work the loop exists to save.
* **A database server in a container, reached through the real host name**  
  Needs Docker, which locked-down machines often don't have, and which the agent refuses, since a container can reach
  anything; and the host name still has to be pointed at it.

## Decision Outcome

Chosen by the maintainers in conversation: the hook on `Driver.connect`. It is the agent's first hook that changes
where the application connects, rather than only refusing and reporting, so it is active only when the loop names its
changes, never in test runs, and never for a host that isn't one of the loop's systems. Two cases are excepted:

* **A database the application starts itself is never redirected.** Where the application already starts its own
  database process, which the agent guards in turn, connections to it go ahead as they are: it is local, and it is
  already under the agent.
* **A stand-in shared between processes is never H2 in memory.** Where the application starts other processes that
  the agent also guards (workers, batch JVMs) and they connect to the same system, each would get an H2 in memory of
  its own and silently see a different database. The stand-in is then one every process reaches: H2 as a server the
  loop starts, or the loop's Postgres.

The hook also has these safeguards, from the security review in [the security plan](../security-plan.md):

* **The agent checks every target itself:** a redirect may go only to H2 in memory, or to this machine on a port the
  loop opened; any other target in the loop's file is refused, whatever the file says.
* **It fails closed:** a connection that matches no system isn't redirected, and goes on to the network hooks, which
  refuse it.
* **Only under the loop, in `refuse` mode:** never in a test run, nor in any other mode, even with an old file left
  in the build folder; a guarded process the application starts gets the redirects only when it runs under the same
  loop.
* **No password is written:** a redirected connection's line has the password removed from every form of URL
  (`user:password@`, `?password=`, `;password=`, Oracle's `user/password@`) and from the properties given to the
  driver.
* **The agent's arguments can't be split by a path first:** a `;` in a path passed to the agent must be refused before
  the hook ships, so a folder's name can't add or change a setting.

### Consequences

* An application hook, like the Spring and Feign ones: loaded only if the application loads a JDBC driver. Its advice
  skips the driver's own `connect` and returns the stand-in's connection.
* The loop adds H2 to the start's class path, fetched through the build's own repositories, where the application
  lacks it, as it fetches the Postgres stand-in.
* A new kind of report line, `database`, naming the URL a connection was headed for, with any password removed, and
  where it went instead.
* The agent tells a guarded process the application started from the application itself, as it already names each
  program the application starts, and passes the loop's changes on to it; a database it started is known by the
  program and the port it listens on, and left alone.
* "The address is built in code" stops being a reason to stop for a database. Writing a host or port setting stays,
  for a stand-in that listens on this machine.
* Whether H2 may be the stand-in at all is decided by the SQL the application sends:
  [H2 stands in for a database only if every SQL statement the application is known to send compiles in H2](0033-h2-stands-in-for-a-database-only-if-every-sql-statement-the-application-is-known-to-send-compiles-in-h2.md).

## More Information

* Builds on: [The Gradle plugin makes an application start on its own, by a loop that stands in for each system a start reaches](0031-the-gradle-plugin-makes-an-application-start-on-its-own-by-a-loop-that-stands-in-for-each-system-a-start-reaches.md)
* Later decisions that build on this: [A database gets the first stand-in on a ladder whose check passes, H2 flipped to its dialect first](0034-a-database-gets-the-first-stand-in-on-a-ladder-whose-check-passes-h2-flipped-to-its-dialect-first.md), [H2 stands in for a database only if every SQL statement the application is known to send compiles in H2](0033-h2-stands-in-for-a-database-only-if-every-sql-statement-the-application-is-known-to-send-compiles-in-h2.md)
* Background: [the design: where it runs](../design.md#where-it-runs); found by the Fineract trial, in the backlog
  item the-local-start-loop-redirects-jdbc-urls-built-in-code
