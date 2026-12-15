# airgap-agent

The airgap agent itself: the Java agent that refuses risky calls and reports every call. A project attaches its jar
with `-javaagent:`, through the Gradle plugin, the Maven extension or by hand. It compiles to Java 8 and runs on JDK 8
and every later version.

## What's in it

Packages under `io.github.fiftieshousewife.airgap.agent`:

| Package | What |
|---|---|
| the main package | The core every hook shares. `AirgapAgent` is the entry point, `Gate` is where each hook's call is decided, with `Decider`, `Target`, `Kind`, `Report`, `Summary`, `Settings`, `Baseline`, `Hook` and `SelfCheck` |
| `network`, `network.advice` | Host lookups, TCP, UDP, SCTP, Unix sockets, proxies and JNDI: their gates, and the advice copied into the JDK |
| `files`, `files.advice` | File writes and reads, the files this JVM wrote, and source control (`GitIndex`, `FreshMachine`) |
| `system`, `system.advice` | Starting programs, loading native libraries, ending the JVM |
| `hooks`, `probes` | Each hook's JDK class and methods, by kind, and the self-check's probe for each |
| `jdbc` | The JDBC hook: sends a database's connections to its stand-in in a test bench run (`JdbcRedirects`), and records the SQL an application sends (`SqlRecord`) |
| `advice.application`, `spring`, `tibco`, `cucumber`, `junit4`, `tests` | Hooks in application classes, loaded only if the application loads them, and the running test |
| `settings`, `text` | The reader for `testing/airgap.yaml`, and ASCII text |

The JDK internals the hooks rewrite are named only as text, in the tables in `hooks/`.

## Source sets

| Source set | What it proves |
|---|---|
| `test` | Unit tests of the agent's logic, run without the agent attached |
| `agentTest` | One class per behaviour (`FileReadsTest`, `OtherProgramsTest`, `TestContextTest`), run with the agent attached on every supported JDK |
| `jdkRoutes` | Every public route in each JDK to a risky call passes a hook, or is in `src/jdkRoutes/resources/example/airgap/routes/reviewed-routes.txt` |
| `pitUnderAgent` | PIT, the mutation tester, runs a small sample with the agent in every JVM it starts |

## Build and test

```
./gradlew :airgap-agent:shadowJar                 # the jar to attach, with Byte Buddy inside it
./gradlew :airgap-agent:check                     # unit tests, agentTest and jdkRoutes on every JDK, report schemas
./gradlew :airgap-agent:agentTestOnJdk25          # the agent's own tests on one JDK
./gradlew :airgap-agent:check -Pairgap.testJdks=25
./gradlew :airgap-agent:mutationTests             # PIT on the deciding code, and PIT under the agent; not part of check
```

`:airgap-agent:jar` builds only the `-plain` jar. Point a task at a JDK Gradle can't find with
`-Pairgap.jdk<version>=<JDK home>`. In CI, `:airgap-agent:checkOsTrace -Pairgap.osTrace=<folder>` compares an strace record
of the agent's tests with its reports (see [os-trace](../maintainer-tools/os-trace/README.md)).

Classes that run only with the agent attached are left out of coverage and mutation testing by name, in
`attachedOnly` and `excludedClasses` in `build.gradle.kts`. Moving one means updating both lists.

## In this repo

- Depends on: [dialects](../airgap-h2/rules/README.md), carried inside its jar.
- Used by: [airgap-junit](../airgap-junit/README.md) (its tests run under the agent), [airgap-maven-extension](../airgap-maven-extension/README.md)
  and [airgap-maven-plugin](../airgap-maven-plugin/README.md) (as a dependency), [maintainer-tools/repo-checks](../maintainer-tools/repo-checks/README.md)
  (runs under it), and the [airgap-gradle-plugin](../airgap-gradle-plugin/README.md) and [examples](../example-applications/README.md) tests
  (through the build's integration repository).

## Read more

- [The design](../docs/design.md) and [how it works](../docs/how-it-works.md)
- [Allowing calls](../docs/guides/allowing-calls.md) and [the baseline](../docs/guides/baseline.md)
- [Running the agent yourself](../docs/guides/running-it-yourself.md)
- [The security plan](../docs/security-plan.md)
- [Every hook is proved on every supported JDK, and the agent checks its own hooks at start](../docs/decisions/0008-every-hook-is-proved-on-every-supported-jdk-and-the-agent-checks-its-own-hooks-at-start.md)
