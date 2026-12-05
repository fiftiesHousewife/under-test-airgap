# under-test-airgap

[![build](https://img.shields.io/github/actions/workflow/status/fiftiesHousewife/under-test-airgap/build.yml?branch=main&label=build)](https://github.com/fiftiesHousewife/under-test-airgap/actions/workflows/build.yml)
[![maven central](https://img.shields.io/maven-central/v/io.github.fiftieshousewife.airgap/airgap-agent?label=maven%20central)](https://central.sonatype.com/artifact/io.github.fiftieshousewife.airgap/airgap-agent)
[![runs on: Java 8+](https://img.shields.io/badge/runs%20on-Java%208%2B-blue)](#what-it-does)
[![licence: Apache-2.0](https://img.shields.io/badge/licence-Apache--2.0-blue)](LICENSE)
[![decisions: MADR](https://img.shields.io/badge/decisions-MADR-informational)](docs/decisions/README.md)

**Run old Java code without letting it reach other machines, get a list of everything it tried to reach, and launch
it on your own machine with a stand-in for each system.**

## What it does

You are given an old Java service. Its tests don't pass, its settings may point at the production database, and a job
in it may email customers. You need to run it to test it, but running it could change real systems. Containers,
firewalls and operating-system sandboxes need rights most company laptops don't give.

The airgap agent is a Java agent: a jar named on the JVM's command line. It needs nothing installed, and works on JDK 8
and every later version.

| Part | What it does |
|---|---|
| **The agent** | Refuses every call to another machine, with the exception an offline machine would throw. Writes each call to a report that names the test and your line of code |
| **Local start** | Launches the application again and again, standing in for each system it reaches, until it starts with nothing refused. It infers a database's schema from the SQL sent, explores the application's pages, and writes Playwright tests from what it found |
| **The Gradle plugin, the Maven extension and plugin** | Put the agent on every test run, `bootRun` and `exec`, and run local start, without other changes to the build |

![A test calls your code, which calls a JDBC driver, an HTTP client and a file; under the agent each call to the database, the payments service and the credentials file is refused: as a network that's down, a host that won't resolve and a missing file](docs/diagrams/a-test-run-under-the-agent.svg)

What the agent refuses and reports:

| Kind | What |
|---|---|
| Network | Host lookups, TCP (sockets, NIO and asynchronous channels), UDP, JNDI lookups of LDAP, RMI, DNS and CORBA on other machines |
| Programs | Starting other programs; loading native libraries other than the JDK's and the build tool's (reported, refused if the settings say so) |
| Files | Reading files a fresh checkout wouldn't have, such as credentials in the home folder; writing outside the project (reported, refused if the settings say so) |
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

A test that made a refused call fails with an ordinary exception:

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

The agent replaces each credential it recognises in a line with `***`, such as a password in a URL. It can't
recognise every secret, so treat reports as confidential.

Beside the report, `calls-summary.json` lists each system once, with its calls, tests and lines of your code
([its schema](schema/airgap-summary.schema.json)). It is the list of everything your code depends on.

After each run the plugin prints the mode it ran in, its settings file and what the settings allow, so a mode
switched off or a wide allow entry is seen in every build:

```text
airgap: test ran in mode refuse; settings file: /work/orders/testing/airgap.yaml; allowed: localhost:8089
```

1. For each line, stand in for the system with the tools you already use: a mock, a fake, an in-memory database.
   Or [allow the call](docs/guides/allowing-calls.md).
2. Run again until the report is empty.

## Launching the application

```sh
./gradlew airgapLocalStart                                                     # Gradle
mvn compile io.github.fiftieshousewife.airgap:airgap-maven-plugin:local-start    # Maven
```

Local start reads `testing/airgap-local-start.json`, launches the application under the agent, and stands in for each
system a launch reaches:

| System | Stand-in |
|---|---|
| A database | H2 in memory in the database's mode, inside the application, or a real Postgres on this machine |
| Postgres, MySQL, Oracle, Microsoft SQL Server, Sybase ASE | H2 in that database's dialect, with dialect rules where H2's mode falls short, and stored procedures answered from stubs |
| HTTP services | A server on this machine, sending the responses you recorded, or ones built from your code's own types |
| Calls the application was ready without | Kept refused |

What else local start does:

| When | What it does |
|---|---|
| The project keeps no schema | Infers one from the SQL the application sends and its JPA entities, as DDL and as a Liquibase changelog |
| `automatic` is set | Chooses each stand-in itself, by rules kept as data |
| A launch is clean | Explores the application's pages, keeps what it found as behaviours you approve, and writes them as Playwright tests |
| At the end | Writes `<Application>ForTesting` into `src/test`: your application with its stand-ins, which those tests start with no agent needed |

[Making the application start on its own](docs/guides/local-start.md) covers each step.

To run the application on H2 in its database's dialect without the agent, add `airgap-stand-ins` as a test
dependency and name its driver in the application's settings: `jdbc:airgap:postgresql:orders`.

## Guides

| Guide | For |
|---|---|
| [Allowing calls](docs/guides/allowing-calls.md) | `@AllowCalls`, `testing/airgap.yaml`, native libraries, file writes and reads, `log` mode |
| [The baseline](docs/guides/baseline.md) | Refusing only new calls, in a project with calls it can't yet stand in for |
| [Making the application start on its own](docs/guides/local-start.md) | Local start: settings, stand-ins, schemas, exploring, Playwright tests |
| [Running the agent yourself](docs/guides/running-it-yourself.md) | The try-it scripts, the agent without the plugins, and every setting |
| [Keeping the guard on](docs/guides/keeping-the-guard-on.md) | What every run prints, a CI step that fails on any mode but `refuse`, and the files to protect in review |
| [When a run goes wrong](docs/guides/when-a-run-goes-wrong.md) | What each failure means, and the check the agent makes at start |
| [How it works](docs/how-it-works.md) | What a Java agent is, and what happens to each call |

### With an AI assistant

This repo is an [APM](https://github.com/microsoft/apm) package of skills for Claude Code and GitHub Copilot:

| Skill | What it does |
|---|---|
| adopt-airgap | Adds the agent to your build, with its `testing/airgap.yaml` |
| triage-airgap-refusals | Goes through a run's reports and says, for each call, whether to stand in, allow, keep refused or fix the test |
| make-the-application-start-locally | Sets up and runs local start, and acts on why it stopped |

```yaml
dependencies:
  apm:
    - fiftiesHousewife/under-test-airgap#v<version>
```

Each skill keeps production hosts, credentials files and the end of the JVM refused.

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

## Testing and security

Every hook is tested on JDK 8, 11, 17, 21 and 25, and a test reads every class in each JDK and fails if a public route
to a risky call misses the hooks. In CI the tests run again under the operating system's trace, which must show
nothing the agent didn't report. Before each release, real open-source projects' tests run under it.

Every jar is on Maven Central under `io.github.fiftieshousewife.airgap`, signed, with its sources and a CycloneDX
software bill of materials. The agent's jar holds one library, Byte Buddy, moved under the agent's own package.
[The security plan](docs/security-plan.md) is written for a company's security reviewer.

## More

- [The design](docs/design.md), [the decision records](docs/decisions/README.md) and [the glossary](GLOSSARY.md).
- To work on the agent, start with [AGENTS.md](AGENTS.md).

## Licence

Apache License 2.0. See [LICENSE](LICENSE) and [NOTICE](NOTICE).
