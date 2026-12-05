# build-logic

This repo's own Gradle build code, included by `settings.gradle.kts` as `pluginManagement { includeBuild("build-logic") }`.
It reads the version catalog in `gradle/libs.versions.toml`. Maintainers change it to change how the published parts
are published, or how a task runs with this build's agent.

## What's in it

| File | What |
|---|---|
| `src/main/kotlin/io.github.fiftieshousewife.airgap-publishing.gradle.kts` | The plugin `io.github.fiftieshousewife.airgap-publishing`. Publishes a part to Maven Central through the Central Portal (by nmcp), with sources, Javadoc (from the sources after delombok), a CycloneDX software bill of materials and PGP signatures. Also publishes to `build/integration-repo`, which the integration tests and the examples read |
| `src/main/kotlin/io/github/fiftieshousewife/airgap/build/OwnAgent.kt` | `runWithOwnAgent`: starts a task's JVM with the agent this build makes, as the Gradle plugin would, and keeps its report and summary as the task's outputs |

Signing needs the Gradle properties `signingInMemoryKey` and `signingInMemoryKeyPassword`. Without them, publications
go unsigned, which only the integration repository accepts.

## Build and test

Gradle builds it as part of any build of this repo. To check a release without publishing it:

```
./gradlew nmcpZipAggregation                          # the Maven Central bundle, in build/nmcp/zip/
./gradlew :gradle-plugin:publishPlugins --validate-only
```

## In this repo

- Depends on: nothing in this repo but the version catalog.
- Used by: the publishing plugin is applied by [agent](../agent/README.md), [junit](../junit/README.md),
  [gradle-plugin](../gradle-plugin/README.md), [maven-extension](../maven-extension/README.md) and
  [maven-plugin](../maven-plugin/README.md). `runWithOwnAgent` is used by [agent](../agent/README.md),
  [junit](../junit/README.md) and [maintainer-tools/repo-checks](../maintainer-tools/repo-checks/README.md).

## Read more

- [Releasing, in the agent guide](../AGENTS.md#releasing)
- [This repo runs its own builds under its own agent, and fails on any risky call](../docs/decisions/0009-this-repo-runs-its-own-builds-under-its-own-agent-and-fails-on-any-risky-call.md)
