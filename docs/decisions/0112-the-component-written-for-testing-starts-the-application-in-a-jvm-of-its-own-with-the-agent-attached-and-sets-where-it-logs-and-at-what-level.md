---
status: proposed
decision-makers: Airgap maintainers
group: How it works
---

# The component written for testing starts the application in a JVM of its own with the agent attached, and sets where it logs and at what level

## Context and Problem Statement

The component written for testing, `<Application>ForTesting`, starts the application inside the JVM that runs the
generated tests. `ForTesting.running()` starts it once for the run, resets its H2 databases before each test class,
and reads each table's rows for the tests' checks of the rows a request wrote. The agent guards the run only if the
build attaches it, as
[A component for testing needs the agent only as a guard, and warns when it runs without one](0064-a-component-for-testing-needs-the-agent-only-as-a-guard-and-warns-when-it-runs-without-one.md)
decided. A test run from the IDE, or from a build the plugins don't set up, runs unguarded, with a warning.

The agent now does more than guard. In a start by the local-start loop it keeps the exceptions each request meets, by
an id the explorer sends, so the loop can say why a request got a server error. The generated tests need the same
evidence when one fails.

Where the application logs, and at what level, is the application's own choice today:

* in the loop, each start's console goes to `build/airgap/local-start/start.log`, at whatever level the application's
  logging is set to;
* in the generated tests, `AirgapOutput` sends the test JVM's console to `build/airgap/application-output.log`, mixed
  with the tests' own output.

On one application tried, the loop read its log for each request's stack trace and found none, though the log held
thousands of exceptions. Neither the loop nor a person reading a failed test knows in advance where to look.

Should the component start the application in a JVM of its own, with the agent attached, and should it set where the
application logs and at what level?

## Considered Options

* **Keep the application in the test JVM, guarded only when the build attaches the agent**  
  What 0064 decided. A test debugs like any other, and resetting and reading H2 is a method call. A run the build
  doesn't set up is unguarded, the agent's evidence is missing from it, and the application's console is mixed with
  the tests'.
* **Start the application in a JVM of its own, with `-javaagent`**  
  `ForTesting` finds the agent jar on the test class path, starts `java -javaagent:<jar>=<settings> -cp <class path>
  <main class>` once for the run, waits until the application responds, and stops it when the run ends. Every run is
  guarded, from the IDE too, and the agent's evidence is always there. The process's standard output and error go to
  one file, so any logging framework's console output lands there. The tests can't reach H2 in memory, so the
  application's JVM serves its H2 databases on a loopback port only it opens, and the tests reset and read them over
  JDBC. A debugger doesn't follow into the new JVM by itself.
* **Attach the agent to the test JVM at run time**  
  The tests stay in one JVM, but the agent arrives after the JDK's own classes have loaded, so its hooks on them need
  every class retransformed. JDK 21 warns on an agent loaded this way, and [JEP 451](https://openjdk.org/jeps/451)
  plans to stop it unless the JVM is started with `-XX:+EnableDynamicAgentLoading`. The attach API is in `tools.jar`
  on JDK 8, which a JRE lacks.
* **Refuse to start without the agent**  
  Every run is guarded, but every IDE run configuration needs `-javaagent` added by hand. 0064 ruled it out for that.

## Decision Outcome

Proposed: the component starts the application in a JVM of its own, with the agent attached, and sets where it logs
and at what level.

* **The process.**
  * `ForTesting.running()` starts it once for a test run and stops it with a shutdown hook.
  * The agent jar comes from the test class path, where the plugins put `airgap-agent`, with the settings the
    loop's run used.
  * The JVM is the one running the tests, unless the settings name another.
  * A JaCoCo agent on the test JVM is passed on with its own arguments unchanged, so coverage still counts.
* **Its databases.**
  * Each H2 database is served on a loopback port the application's JVM opens and writes to a file in the build's
    folder.
  * The agent lets that port through as the run's own.
  * The tests reset each database and read its rows over JDBC, as they do today in one JVM.
* **Its log.**
  * Standard output and error go to `build/airgap/application.log`, or `target/airgap/application.log` with Maven.
  * A Spring Boot application also gets `logging.file.name` set to that file and `logging.level.root` set to `INFO`,
    as command-line arguments, as the loop's starts do.
  * `airgap-for-testing.properties` can set another level, for the root or for a package.
  * The loop's starts write to the same name in their folder, so the exception reader looks in one known place,
    and picks out SQL exceptions by their causes, SQL state and vendor code.
* **Debugging.**
  * `-Dairgap.debug=<port>` starts the application's JVM waiting for a debugger on that loopback port.
  * `-Dairgap.inProcess=true` runs it in the test JVM, as today, unguarded and with 0064's warning.

### Consequences

* Good: every run of the generated tests is guarded and keeps the agent's evidence, from the IDE as from the build.
* Good: the application's output is in one file at a known level, apart from the tests', whatever its logging
  framework. `AirgapOutput`'s redirect of the test JVM's console is no longer needed.
* Good: the loop and the tests start the application the same way, so a test that fails where the explorer's request
  succeeded has fewer differences left to explain.
* Bad: each run starts a second JVM, which takes as long as the application's start, once a run.
* Bad: a debugger needs a remote run configuration, or the in-process setting.
* Bad: H2 is reached over a loopback connection, a little slower than in memory, and its port is one more thing the
  agent lets through.
* Files: the `ForTesting` writer and its parts (`ForTestingSource`, `StartedType`, `RunningType`, `ApplicationOutput`),
  `SetupType`'s reset and table reads, the loop's start command, the Gradle plugin and the Maven extension (the agent
  on the test class path), the local-start guide, the README's limits and [the design](../design.md).

## More Information

* Builds on: [A component for testing needs the agent only as a guard, and warns when it runs without one](0064-a-component-for-testing-needs-the-agent-only-as-a-guard-and-warns-when-it-runs-without-one.md),
  which this replaces once accepted.
* Builds on: [A component for testing reaches H2 in a database's dialect through airgap's own JDBC driver, published in airgap-stand-ins, not the agent](0063-a-component-for-testing-reaches-h2-in-a-databases-dialect-through-airgaps-own-jdbc-driver-published-in-airgap-stand-ins-not-the-agent.md)
* Builds on: [A component for testing has the agent stand in for a database whose address the application builds in code](0069-a-component-for-testing-has-the-agent-stand-in-for-a-database-whose-address-the-application-builds-in-code.md)
* Later decisions that build on this: none yet.
* Background: [Server errors](../explorer-plan.md#server-errors), in the explorer's plan, for the agent's record of each request's exceptions.
