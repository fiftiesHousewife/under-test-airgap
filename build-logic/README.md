# build-logic

This repo's own Gradle build code, included by `settings.gradle.kts` as `pluginManagement { includeBuild("build-logic") }`.
It reads the version catalog in `gradle/libs.versions.toml`. Maintainers change it to change how the published parts
are published, or how a task runs with this build's agent.

## What's in it

| File | What |
|---|---|
| `src/main/kotlin/io.github.fiftieshousewife.airgap-publishing.gradle.kts` | The plugin `io.github.fiftieshousewife.airgap-publishing`. Publishes a part to Maven Central through the Central Portal (by nmcp), with sources, Javadoc (from the sources after delombok), a CycloneDX software bill of materials and PGP signatures. Also publishes to `build/integration-repo`, which the integration tests and the examples read |
| `src/main/java/io/github/fiftieshousewife/airgap/build/AirgapBuildPlugin.java` | The plugin `io.github.fiftieshousewife.airgap-build`, applied to every project: `-Pquick` leaves out the slow tests and mutation testing, the full check runs mutation testing, `-Psandbox` leaves out the tests tagged `no-sandbox`, javac runs in its own process for Lombok on new JDKs, PMD's advice goes only to its report, and `-PflightRecordings=<folder>` records every test JVM, and each JVM it starts, with Flight Recorder (`FlightRecordings`) |
| `src/main/kotlin/io.github.fiftieshousewife.airgap-central-portal.gradle.kts` | The plugin `io.github.fiftieshousewife.airgap-central-portal`, applied to the root project: every published part goes to Maven Central as one deployment through the Central Portal. Needs `centralPortalUsername` and `centralPortalPassword` (a Central Portal user token) |
| `src/main/kotlin/io/github/fiftieshousewife/airgap/build/OwnAgent.kt` | `runWithOwnAgent`: starts a task's JVM with the agent this build makes, as the Gradle plugin would, and keeps its report and summary as the task's outputs. `withoutRestrictedCallWarnings`: gives a test JVM the options that keep the JDK from warning about the calls the agent's tests make on purpose, on the JDKs that know them |
| `src/main/kotlin/io/github/fiftieshousewife/airgap/build/Coverage.kt` | `leaveOutOfCoverage`: leaves classes out of the unit tests' coverage by name, for code only another suite can run, such as the classes that start a real Postgres |

Signing needs the Gradle properties `signingInMemoryKey` and `signingInMemoryKeyPassword`. Without them, publications
go unsigned, which only the integration repository accepts.

## Build and test

Gradle builds it as part of any build of this repo. To check a release without publishing it:

```
./gradlew nmcpZipAggregation                          # the Maven Central bundle, in build/nmcp/zip/
./gradlew :airgap-gradle-plugin:publishPlugins --validate-only
```

## In this repo

- Depends on: nothing in this repo but the version catalog.
- Used by: the publishing plugin is applied by [airgap-agent](../airgap-agent/README.md), [airgap-junit](../airgap-junit/README.md),
  [airgap-gradle-plugin](../airgap-gradle-plugin/README.md), [airgap-maven-extension](../airgap-maven-extension/README.md) and
  [airgap-maven-plugin](../airgap-maven-plugin/README.md). `runWithOwnAgent` is used by [airgap-agent](../airgap-agent/README.md),
  [airgap-junit](../airgap-junit/README.md) and [maintainer-tools/repo-checks](../maintainer-tools/repo-checks/README.md).

## Read more

- [Releasing, in the agent guide](../AGENTS.md#releasing)
- [This repo runs its own builds under its own agent, and fails on any risky call](../docs/decisions/0009-this-repo-runs-its-own-builds-under-its-own-agent-and-fails-on-any-risky-call.md)
