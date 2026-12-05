# under-test-airgap

[![build](https://img.shields.io/github/actions/workflow/status/fiftiesHousewife/under-test-airgap/build.yml?branch=main&label=build)](https://github.com/fiftiesHousewife/under-test-airgap/actions/workflows/build.yml)
[![maven central](https://img.shields.io/maven-central/v/io.github.fiftieshousewife.airgap/airgap-agent?label=maven%20central)](https://central.sonatype.com/artifact/io.github.fiftieshousewife.airgap/airgap-agent)
[![runs on: Java 8+](https://img.shields.io/badge/runs%20on-Java%208%2B-blue)](#what-the-airgap-agent-does)
[![licence: Apache-2.0](https://img.shields.io/badge/licence-Apache--2.0-blue)](LICENSE)
[![decisions: MADR](https://img.shields.io/badge/decisions-MADR-informational)](docs/decisions/README.md)

**Run old Java code without letting it reach other machines, and get a list of everything it tried to reach.**

## The problem it solves

You are given an old Java service to test, and you have not seen it run. Its tests don't pass. Its
`application.properties` may point at the production database. A scheduled job in it may send email to customers, or
write to a shared drive. You need to run the code to test it, but running it could change real systems.

The usual ways to stop a program reaching the network are containers, operating-system sandboxes, firewall rules and
packet capture. Each one needs administrator rights or software installed, and most corporate laptops allow neither.
Inside the JVM, the Security Manager could refuse connections by policy, but recent JDKs disable it. No maintained
tool does this job for the JVM, as WebMock does for Ruby or pytest-socket for Python.

## What the airgap agent does

The airgap agent is a Java agent: a jar named on the JVM's command line. It needs nothing installed and no rights
beyond running Java, and it works on JDK 8 and every later version.

When the JVM loads its own classes, the agent changes the few places in the JDK where risky calls happen. Every
library goes through those places, from old JDBC drivers to Netty, so every library's calls are checked. Calls to the
same machine go ahead. Calls to any other machine are refused with the exception a machine without a network would
throw (`UnknownHostException`, `ConnectException`), so the code fails the way it would offline. Each refused call is
written to a report.

![A test calls your code, which calls a JDBC driver, an HTTP client and a file; under the agent each call to the database, the payments service and the credentials file is refused: as a network that's down, a host that won't resolve and a missing file](docs/diagrams/a-test-run-under-the-agent.svg)

[How it works](docs/how-it-works.md) explains what a Java agent is, how this one changes the JVM, and what happens to
each call, with diagrams.

| Refused and reported now | Coming |
|---|---|
| Host lookups, and reverse lookups of an address's name | Opening files on shared drives: `\\server\share` paths and mapped network drives |
| TCP connections, through sockets, NIO channels and asynchronous channels | Opening a browser or mail program, and printing |
| UDP traffic | Database, HTTP and mail calls named as such in the report |
| Starting other programs | |
| JNDI lookups of LDAP, RMI, DNS and CORBA directories on other machines | |
| Loading native libraries, other than the JDK's and the build tool's own: reported, and refused if the settings say so | |
| Reading files a fresh checkout wouldn't have, such as ones git doesn't track or credentials in the home folder | |
| `System.exit` and `Runtime.halt` while a test is running, so the test fails instead of the run ending | |
| Writing, deleting, renaming or moving files, and making folders, outside the project: reported, and refused if the settings say so | |

[The design](docs/design.md) describes each of these.

## Getting started

You need a Gradle build (Gradle 5.6 or later) or a Maven build (Maven 3.6 or later) whose tests you want to run. For
Maven, see [With Maven](#with-maven).

### 1. Add the plugin and run the tests

In the project's `build.gradle.kts`:

```kotlin
plugins {
    id("io.github.fiftieshousewife.airgap") version "..." // the version your company approved
}

airgap {
    packages.add("com.example.")       // your code's packages, so the report names your line of code
    // guardJavaExec = false           // to start `run` and `bootRun` without the agent; tests stay guarded
}
```

Then run `./gradlew test` as usual.

Gradle finds the plugin on the Gradle Plugin Portal, where the `plugins` block looks by default. The plugin is also on
Maven Central. If your builds can reach only Maven Central, or only a company repository that copies it, name that
repository in `settings.gradle.kts`:

```kotlin
pluginManagement {
    repositories {
        mavenCentral() // or maven { url = uri("<your company's repository URL>") }
    }
}
```

The plugin fetches the agent and the JUnit listener through the project's own `repositories`, so that list needs
`mavenCentral()` or a company copy of it.

To try the agent without editing the build, use [`airgap.init.gradle`](tools/try-it/airgap.init.gradle) instead.
It adds the agent, and the JUnit listener that names each call's test, to the build's tests for one run:
`./gradlew test --init-script /path/to/airgap.init.gradle -Dairgap.project=com.example.`. It fetches both from Maven
Central; add `-Dairgap.repository=<repository URL>` to fetch them from your company's repository instead, or
`-Dairgap.agent=<path>` and `-Dairgap.junit=<path>` to use jars you already have. Other options:

| Option | What it does |
|---|---|
| `-Dairgap.project=com.example.` | Your code's packages, comma-separated, so the report names your line rather than a library's |
| `-Dairgap.mode=report` | The mode, as the agent's `mode` setting; otherwise the project's `testing/airgap.yaml`, or `refuse` |
| `-Dairgap.ignoreFailures=true` | Every test runs, and failing ones don't fail the build, so one run shows every call |
| `-Dairgap.enableDisabled=true` | Tests marked `@Disabled` run too (JUnit 5 and later), so their calls are seen |
| `-Dairgap.javaagents=<jars>` | Other agents to load at start, comma-separated: Mockito's, on a machine that refuses the socket it attaches through |
| `-Dairgap.headless=true` | Runs the tests headless, for code that draws images, which can stall on macOS |

#### With Maven

The Maven extension adds the agent to every module's Surefire, Failsafe, `spring-boot:run` and `exec:exec` runs, and
the JUnit listener to its tests, without changing any pom. It keeps whatever `argLine` a module already sets, such as
JaCoCo's. To keep it for good, name it in `.mvn/extensions.xml`:

```xml
<extensions>
  <extension>
    <groupId>io.github.fiftieshousewife.airgap</groupId>
    <artifactId>airgap-maven-extension</artifactId>
    <version>...</version> <!-- the version your company approved -->
  </extension>
</extensions>
```

To try it for one run, use [`airgap-mvn.sh`](tools/try-it/airgap-mvn.sh) in place of `mvn`, from the project's
folder: `/path/to/airgap-mvn.sh test`. It fetches the three jars with Maven, then runs the project's `./mvnw` (or
`mvn`) with them named in `-Dmaven.ext.class.path`. Set `AIRGAP_REPOSITORY=<repository URL>` to fetch from your
company's repository too.

Each run's report goes to `target/airgap/<plugin>-<execution>/calls.jsonl`, for example
`target/airgap/surefire-default-test/calls.jsonl`, and Maven names each report with calls in it as the build ends. With
Maven, name your code's packages in `testing/airgap.yaml` (`packages: [com.example.]`).
Tests that Maven runs in its own JVM (`forkCount=0`) and `exec:java` can't get the agent this way; the extension warns
about each. For those, run Maven itself with the agent: see
[Running the build itself with the agent](docs/guides/running-it-yourself.md#running-the-build-itself-with-the-agent).

### 2. Read the report

Each test task's report is written to `build/airgap/<task name>/calls.jsonl`, for example
`build/airgap/test/calls.jsonl`, and is cleared when the task starts, with the plugin or the init script. If there is
no report, the tests made no risky calls.

Beside it, `calls-summary.json` lists each system the code tried to reach once, with how many calls there were, how
they ended, and which tests and lines of your code made them
([the summary's schema](schema/airgap-summary.schema.json)). Start from it: it is the list of everything your code
depends on. It is rebuilt as each test JVM ends, so it covers every JVM that wrote the report.

A test that made a refused call fails with an ordinary exception:

```text
OrderServiceTest > placesAnOrder() FAILED
    java.net.UnknownHostException: db.orders.example.com: refused by the airgap agent
```

### 3. Decide what to do about each line

Each line in the report is a system the code tried to reach. The agent only finds them: how a test replaces one
(a mock, a fake, an in-memory database, a WireMock server) is up to you and the tools you already use. Run the tests
again after each change, until the report is empty.

To let a call go ahead, for a stand-in under its own host name or a program a test starts on purpose: `@AllowCalls`
on a test class or method (from `airgap-junit`), an entry in `testing/airgap.yaml` for the whole project, or the
agent's `allow` setting for one run. [Allowing calls](docs/guides/allowing-calls.md) says how, and covers Spring
settings, native libraries, file writes and reads, and seeing every call.

### Applications

The plugin also starts every `JavaExec` task with the agent, including Spring Boot's `bootRun`; its report goes to
`build/airgap/<task name>/calls.jsonl` too. The `airgap` block's `allow` adds anything besides `localhost` that every
run may reach, such as `allow.add("wiremock.test:8089")`.

### Builds with several modules

One `testing/airgap.yaml` at the build's root serves every module: a module without its own uses the nearest one
above it, up to the root. With Gradle, apply the plugin to the root project and it guards every project, each starting
from the root's `airgap { }` block; a project's own block wins. Each module still writes its own reports, and the
build's output names each one with calls in it.

### Guides

- [Allowing calls, and files outside source control](docs/guides/allowing-calls.md): `@AllowCalls`, the project's
  settings file, native libraries, file writes and reads, TIBCO Rendezvous, and `log` mode.
- [Refusing only new calls: the baseline](docs/guides/baseline.md): for a project with calls it can't yet stand in
  for, so it can't gain new ones.
- [Making the application start on its own](docs/guides/local-start.md): `airgapLocalStart` and the Maven plugin's
  `local-start` goal, stand-in databases and servers, and responses built from your code.
- [Running the agent yourself](docs/guides/running-it-yourself.md): without the plugin, running the build itself
  under the agent, and every setting.
- [How it works](docs/how-it-works.md): what a Java agent is, and what happens to each call.

### With an AI assistant

This repo is also an [APM](https://github.com/microsoft/apm) (Agent Package Manager) package of skills for Claude Code
and GitHub Copilot. Name it in your project's `apm.yml`, at a release tag, and `apm install` installs
three skills for your assistant: **adopt-airgap** adds the agent to your build; **triage-airgap-refusals** goes through a run's reports
and says, for each call, whether to stand in for it, allow it, keep it refused or fix the test; and
**make-the-application-start-locally** sets up and runs local start. None of them allows a production host, a
file of credentials or the end of the JVM, or runs your tests in a mode that lets calls through.

```yaml
dependencies:
  apm:
    - fiftiesHousewife/under-test-airgap#v<version>
```

## An example report

Two lines from the first run of an old order service's tests. Each line is one call, as JSON
([the report's schema](schema/airgap-report.schema.json)); the stacks are shortened here.

```json
{"kind":"host-lookup","target":"db.orders.example.com","outcome":"refused","run":{"kind":"test","java_version":"17.0.12"},"thread":"main","test":"com.example.orders.OrderServiceTest.placesAnOrder","caller":"com.example.orders.OrderRepository.connect(OrderRepository.java:41)","stack":["java.base/java.net.InetAddress.getByName(InetAddress.java:1301)","com.example.orders.OrderRepository.connect(OrderRepository.java:41)"]}
{"kind":"process","target":"sendmail","outcome":"refused","run":{"kind":"test","java_version":"17.0.12"},"thread":"main","test":"com.example.orders.NightlyReportJobTest.runsTheJob","caller":"com.example.orders.NightlyReportJob.mailReport(NightlyReportJob.java:77)","stack":["java.base/java.lang.ProcessBuilder.start(ProcessBuilder.java:1089)","com.example.orders.NightlyReportJob.mailReport(NightlyReportJob.java:77)"]}
```

Each line names the test that was running, its tags and the thread, and the line of the service's code that made the
call. A call from a thread a library started, such as a cluster's or a cache's, names the test it was started during
and the tests running at the time. Cucumber scenarios are named by feature file and line. The test is named
on the JUnit Platform (JUnit 5 and later, or JUnit 4 through its Vintage engine) when `airgap-junit` is on the
class path, as the plugin arranges, and for JUnit 3 and 4 tests however they're run.

## What it doesn't catch

The agent runs inside the JVM it checks. It is for code that makes risky calls by accident, for example because a
configuration file names a production server. Code written to get round it, with native code or the JDK's internals,
can do so. For code you can't trust that far, use real network separation, such as CI runners that can't reach
production. See
[The airgap agent guards against accidental calls from old code, not against hostile code](docs/decisions/0002-the-airgap-agent-guards-against-accidental-calls-from-old-code-not-against-hostile-code.md).

Until shared drives are covered, files on `\\server\share` paths and mapped network drives can be read, and writing
to them is only reported: Windows opens them itself, outside the JVM's network code.

A connection to another program on your machine goes ahead, even when that program passes it on: an SSH tunnel or
`kubectl port-forward` to a production database, or a local proxy. It is reported, with `allowed_by: this-machine`,
so check the report for those lines, and close tunnels before a run. TIBCO Rendezvous's daemon is caught, by hooking
Rendezvous itself.

If you allow an HTTP proxy, the JDK's own HTTP clients are still checked by the address behind it, but other clients
(Apache HttpClient, OkHttp, Netty) are seen only as the proxy, so everything they reach through it goes ahead. A
SOCKS proxy is checked by its own address, so one on another machine is refused. A JDK socket going through an allowed
SOCKS proxy is still checked by its destination; a client that speaks SOCKS itself is seen only as the proxy.

## When a run goes wrong

| What you see | Why | What to do |
|---|---|---|
| A test fails with `UnknownHostException`, `ConnectException` or a missing file that worked before | The agent refused a call the test makes to another machine, or a file a fresh checkout wouldn't have | Find the call in the report, then [decide what to do about it](#3-decide-what-to-do-about-each-line) |
| Calls in the report name no test | The JUnit listener isn't on the tests' class path | The Gradle plugin and the Maven extension add it; without them, add `airgap-junit` as a test dependency |
| "Failed to load JUnit Platform" after adding `airgap-junit` by hand | The test task's class path was replaced, dropping JUnit's launcher | Add `airgap-junit` as a `testRuntimeOnly` dependency rather than replacing the class path |
| Mockito fails with `AttachNotSupportedException` | The machine refuses the socket Mockito attaches itself through | Load Mockito as an agent at start: `-javaagent:<mockito-core jar>` on the test JVM, or `-Dairgap.javaagents=<mockito-core jar>` with the try-it script |
| A run stops making progress on macOS, with window-server messages | Code that draws images starts AWT | Run the tests with `-Djava.awt.headless=true`, or `-Dairgap.headless=true` with the try-it script |
| Tests can't find their settings files when run outside the build | They find files through `ClassLoader.getSystemResource`, and the classes are on a launcher's class path, not the JVM's | Put everything on the JVM's own `-cp` |
| The JVM won't start, naming hooks it couldn't put in place | The JDK has changed where the agent hooks in | See [the check at start](#the-check-at-start) |

## The check at start

The agent changes a few classes inside the JDK, and a JDK update could change one so the agent's change no longer
fits, letting calls through unseen. So each JVM started with the agent first makes one harmless test call of each
kind (a lookup of `airgap-self-check.invalid`, a start of a program that doesn't exist, and so on), none of which can
reach another machine, and confirms each was caught. If one isn't, the JVM stops before the program starts:

```text
The airgap agent couldn't put its hooks in place for [tcp-socket] on Java 26-ea, so it won't start: this JDK isn't
supported yet. Nothing was run unguarded.
```

## How it is tested

- Each of the agent's changes to the JDK is tested on every supported JDK.
- Each kind of call is tested through the JDK's own routes to it: sockets, NIO and asynchronous channels,
  `HttpURLConnection`, the JDK's HTTP client, JNDI. And through the libraries old code most often uses: Apache
  HttpClient 4 and 5, OkHttp, Netty, and the PostgreSQL and MySQL JDBC drivers.
- A test reads every class in each supported JDK and fails if any public route to a risky call misses the hooks.
- In CI, the tests run again under the operating system's own trace, which must show nothing the agent didn't report.
- Each test checks the call was refused before a connection could start.
- The check at start is tested to fail when one of the agent's changes is left out.
- It is tested alongside JaCoCo, Mockito's inline mock maker and PIT.
- The Gradle plugin runs sample builds on each supported Gradle, and the Maven extension on each supported Maven.
- Before each release, real open-source projects' tests are run under it, on the JDKs they were written for, and
  compared with a run without it; what each release was tried on is in [its notes](docs/releases/).

## For a security review

The agent, `airgap-junit`, the Gradle plugin, the Maven extension and the Maven plugin are on Maven Central under
`io.github.fiftieshousewife.airgap`. Each jar is signed, and published with its sources and a CycloneDX software bill
of materials (classifier `cyclonedx`, type `json`). The agent's jar holds the agent and one library, Byte Buddy, moved
under the agent's own package. `airgap-junit` and the Gradle plugin have no dependencies; the Maven extension and the
Maven plugin depend only on this repo's own jars. The two plugins carry the local-start loop's classes inside their
own jars.

## More information

- [How it works](docs/how-it-works.md): what a Java agent is and what happens to each call, with diagrams.
- [The design](docs/design.md): each risky call and where it's caught, the report, the allowlist, Spring, other
  agents, approval inside a company, testing and limits.
- [The decision records](docs/decisions/README.md): the reasons behind each choice.
- [GLOSSARY.md](GLOSSARY.md): the words used here.
- To work on the agent, start with [AGENTS.md](AGENTS.md).

## Licence

Apache License 2.0. See [LICENSE](LICENSE) and [NOTICE](NOTICE).
