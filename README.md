# under-test-airgap

[![build](https://img.shields.io/github/actions/workflow/status/fiftiesHousewife/under-test-airgap/build.yml?branch=main&label=build)](https://github.com/fiftiesHousewife/under-test-airgap/actions/workflows/build.yml)
[![maven central](https://img.shields.io/maven-central/v/io.github.fiftieshousewife.airgap/airgap-agent?label=maven%20central)](https://central.sonatype.com/artifact/io.github.fiftieshousewife.airgap/airgap-agent)
[![runs on: Java 8+](https://img.shields.io/badge/runs%20on-Java%208%2B-blue)](#what-it-does)
[![licence: Apache-2.0](https://img.shields.io/badge/licence-Apache--2.0-blue)](LICENSE)
[![decisions: MADR](https://img.shields.io/badge/decisions-MADR-informational)](docs/decisions/README.md)

**Run old Java code without letting it reach other machines, get a list of everything it tried to reach, and launch
it on your own machine with a stand-in for each system.**

## What it does

You are given an old Java service. Its settings may point at the production database, and a job in it may email
customers. Running it to test it could change real systems.

The airgap agent is a Java agent: a jar named on the JVM's command line. It needs nothing installed, no container
and no administrator rights, and works on JDK 8 and every later version.

| Part | What it does |
|---|---|
| **The agent** | Blocks every call to another machine, with the exception an offline machine would throw. Writes each call to a report that names the test and your line of code |
| **Local start** | Launches the application again and again, standing in for each system it reaches, until it starts with nothing blocked. It infers a database's schema from the SQL sent, explores the application's pages, and writes RestAssured tests from what it found |
| **The Gradle plugin, the Maven extension and plugin** | Put the agent on every test run, `bootRun` and `exec`, and run local start, without other changes to the build |

![A test calls your code, which calls a JDBC driver, an HTTP client and a file; under the agent each call to the database, the payments service and the credentials file is blocked: as a network that's down, a host that won't resolve and a missing file](docs/diagrams/a-test-run-under-the-agent.svg)

What the agent blocks and reports:

| Kind | What |
|---|---|
| Network | Host lookups, TCP (sockets, NIO and asynchronous channels), UDP, JNDI lookups of LDAP, RMI, DNS and CORBA on other machines |
| Programs | Starting other programs; loading native libraries other than the JDK's and the build tool's (reported, blocked if the settings say so) |
| Files | Reading files a fresh checkout wouldn't have, such as credentials in the home folder; writing outside the project (reported, blocked if the settings say so) |
| The JVM | `System.exit` and `Runtime.halt` during a test, so the test fails instead of the run ending |

[How it works](docs/how-it-works.md) explains, with diagrams, what a Java agent is and what happens to each call.

## Quick start

### Gradle

In `build.gradle.kts`:

```kotlin
plugins {
    id("io.github.fiftieshousewife.airgap") version "..." // the version your company approved
}

airgap {
    packages.add("com.example.") // your code's packages, so the report names your line of code
}
```

Then run the tests as usual:

```sh
./gradlew test
```

The plugin is on the Gradle Plugin Portal and on Maven Central. It fetches the agent through the project's own
`repositories`, so that list needs `mavenCentral()` or a company copy of it.

### Maven

In `.mvn/extensions.xml`:

```xml
<extensions>
  <extension>
    <groupId>io.github.fiftieshousewife.airgap</groupId>
    <artifactId>airgap-maven-extension</artifactId>
    <version>...</version> <!-- the version your company approved -->
  </extension>
</extensions>
```

Then run `./mvnw test`. Name your code's packages in `testing/airgap.yaml`: `packages: [com.example.]`.

### Without changing the build

```sh
./gradlew test --init-script /path/to/airgap.init.gradle -Dairgap.project=com.example.
/path/to/airgap-mvn.sh test
```

[Trying it without changing the build](docs/guides/running-it-yourself.md#trying-it-without-changing-the-build) lists
the scripts' options.

## What you get

A test that made a blocked call fails with an ordinary exception. The exception and the report use the agent's older
word for a blocked call, `refused`:

```text
OrderServiceTest > placesAnOrder() FAILED
    java.net.UnknownHostException: db.orders.example.com: refused by the airgap agent
```

Each call goes to `build/airgap/<task>/calls.jsonl` (Maven: `target/airgap/<plugin>-<execution>/calls.jsonl`), one
JSON line each ([its schema](schema/airgap-report.schema.json)), shortened here:

```json
{"kind":"host-lookup","target":"db.orders.example.com","outcome":"refused","test":"com.example.orders.OrderServiceTest.placesAnOrder","caller":"com.example.orders.OrderRepository.connect(OrderRepository.java:41)"}
{"kind":"process","target":"sendmail","outcome":"refused","test":"com.example.orders.NightlyReportJobTest.runsTheJob","caller":"com.example.orders.NightlyReportJob.mailReport(NightlyReportJob.java:77)"}
```

- `calls-summary.json`, beside the report, lists each system once: everything your code depends on
  ([its schema](schema/airgap-summary.schema.json)).
- The agent replaces each credential it recognises with `***`. Treat reports as confidential all the same.
- After each run the plugin prints the mode in force and what the settings allow
  ([Keeping the guard on](docs/guides/keeping-the-guard-on.md)).

For each line, stand in for the system with the tools you already use, or
[allow the call](docs/guides/allowing-calls.md). Run again until the report is empty.

## Launching the application

```sh
./gradlew airgapLocalStart                                                     # Gradle
mvn compile io.github.fiftieshousewife.airgap:airgap-maven-plugin:local-start    # Maven
```

Local start reads `testing/airgap-local-start.json` and launches the application under the agent until it starts
with nothing blocked.

| What local start does | How |
|---|---|
| Stands in for a database | H2 in the database's dialect (Postgres, MySQL, Oracle, SQL Server, Sybase), or a real Postgres on this machine |
| Stands in for HTTP services | A server on this machine, sending responses you recorded or ones built from your code's types |
| Infers a schema the project doesn't keep | From the SQL sent and the JPA entities, as DDL and as a Liquibase changelog |
| Explores the application's pages | Keeps what it found as behaviours you approve, and writes them as RestAssured tests |
| Writes `<Application>ForTesting` into `src/test` | Your application with its stand-ins, which those tests start with no agent |

[Making the application start on its own](docs/guides/local-start.md) covers each step.

To run on H2 in a database's dialect without the agent, add `airgap-stand-ins` as a test dependency and name its
driver in the application's settings: `jdbc:airgap:postgresql:orders`.

## Guides

| Guide | For |
|---|---|
| [Allowing calls](docs/guides/allowing-calls.md) | `@AllowCalls`, `testing/airgap.yaml`, native libraries, file writes and reads, `log` mode |
| [The baseline](docs/guides/baseline.md) | Blocking only new calls, in a project with calls it can't yet stand in for |
| [Making the application start on its own](docs/guides/local-start.md) | Local start: settings, stand-ins, schemas, exploring, the tests it writes |
| [Running the agent yourself](docs/guides/running-it-yourself.md) | The try-it scripts, the agent without the plugins, and every setting |
| [Keeping the guard on](docs/guides/keeping-the-guard-on.md) | What every run prints, a CI step that fails on any mode but `refuse`, and the files to protect in review |
| [When a run goes wrong](docs/guides/when-a-run-goes-wrong.md) | What each failure means, and the check the agent makes at start |
| [How it works](docs/how-it-works.md) | What a Java agent is, and what happens to each call |

### With an AI assistant

Four skills for Claude Code and GitHub Copilot come with the plugin: `adopt-airgap`, `triage-airgap-refusals`,
`make-the-application-start-locally` and `add-a-dialect-rule`. Each keeps production hosts, credentials files and the
end of the JVM blocked.

- Each airgap run with Gradle or Maven writes them into `.claude/skills/` and `.github/skills/` in the build's root,
  with a line for each it writes. Commit them.
- A later version replaces only a skill still as airgap wrote it. One you changed is left as it is, with the newer one
  in `build/airgap/skills/` (`target/airgap/skills/` with Maven) to compare.
- To turn this off, put `skills: false` in `testing/airgap.yaml`.
- With [APM](https://github.com/microsoft/apm), name this repo instead: `- fiftiesHousewife/under-test-airgap#v<version>`
  under `dependencies: apm:`. A skill APM installed is left alone.

## Limits

- The agent is an accident guard, not a security boundary. It guards against calls old code makes by accident.
  Code written to get round it can: by calling native code, by attaching an agent of its own, which test JVMs allow,
  or through the JDK's internals
  ([the decision](docs/decisions/0002-the-airgap-agent-guards-against-accidental-calls-from-old-code-not-against-hostile-code.md)).
- Files on Windows shared drives (`\\server\share`, mapped drives) can still be read, and writing to them is only
  reported.
- A connection to another program on this machine goes ahead, even when that program passes it on: an SSH tunnel or
  `kubectl port-forward` to production. It is reported with `allowed_by: this-machine`.
- Through an allowed HTTP proxy, clients other than the JDK's are seen only as the proxy.

[The design](docs/design.md) sets out every limit.

## More

- Every hook is tested on JDK 8, 11, 17, 21 and 25, and the agent checks its own hooks at start:
  [the design](docs/design.md).
- Every jar is on Maven Central, signed, with a software bill of materials:
  [the security plan](docs/security-plan.md), written for a company's security reviewer.
- [The decision records](docs/decisions/README.md) and [the glossary](GLOSSARY.md).
- To work on the agent, start with [AGENTS.md](AGENTS.md).

## Licence

Apache License 2.0. See [LICENSE](LICENSE) and [NOTICE](NOTICE).
