# airgap-gradle-plugin

The Gradle plugin, id `io.github.fiftieshousewife.airgap`, published as `airgap-gradle-plugin`. A project applies it to
run every `Test` and `JavaExec` task (and so `bootRun`) with the agent, and to give its tests the JUnit listener. It
also adds the `airgapTestBench` task.

It runs inside old projects' builds, so it compiles to Java 8 against the oldest Gradle API it supports. The classes
of [loop](../airgap-test-bench/loop/README.md) and [shared](../airgap-agent-api/README.md) travel inside its jar, so the plugin
brings no dependency into the builds that apply it.

## What's in it

Classes in `io.github.fiftieshousewife.airgap.gradle`:

| Class | What |
|---|---|
| `AirgapPlugin` | The plugin: guards each task, fetches the agent and the listener, and registers `airgapReports` and `airgapBaseline` |
| `AirgapExtension` | The `airgap { }` block |
| `AgentArguments` | The agent's arguments for a guarded task, and the task's inputs |
| `ClearReport`, `AnnounceReports` | Clear a task's report before it runs, and name each report with calls after it |
| `AddToBaseline` | The `airgapBaseline` task: adds the guarded tasks' calls to `testing/airgap-baseline.json` |
| `TestBenchTask`, `RunTestBench`, `StartCommand`, `JavaProgram` | The `airgapTestBench` task, and the command each launch runs |
| `GradleLibraries` | Fetches what a database stand-in runs on, through the project's own repositories |

## Build and test

```
./gradlew :airgap-gradle-plugin:test
./gradlew :airgap-gradle-plugin:integrationTest
./gradlew :airgap-gradle-plugin:check
```

`integrationTest` runs sample builds (`SampleBuild`, `MultiProjectSample`, `JupiterSample`) through TestKit on the
latest Gradle 5, 6, 7, 8 and 9, each on a JDK it supports. It publishes the agent, the listener and the plugin to the
build's integration repository first. These tests run without this repo's agent attached, since TestKit starts Gradle
and downloads Gradle. The sample builds run under the agent, through the plugin.

Where Gradle can't download its distributions, pass a folder of `gradle-<version>-bin.zip` files:

```
./gradlew :airgap-gradle-plugin:integrationTest -Pairgap.gradleDistributions=<folder>
```

## In this repo

- Depends on: [shared](../airgap-agent-api/README.md) and [loop](../airgap-test-bench/loop/README.md), built into its jar. Its
  integration tests use the published [airgap-agent](../airgap-agent/README.md) and [airgap-junit](../airgap-junit/README.md).
- Used by: the [examples](../example-applications/README.md), which run the Gradle examples with it.

## Read more

- [The README's quick start](../README.md#getting-started)
- [The test bench guide](../docs/guides/test-bench.md) and [the baseline](../docs/guides/baseline.md)
- [The Gradle wiring supports Gradle 5.6 and later, proved on each major version](../docs/decisions/0010-the-gradle-wiring-supports-gradle-5-6-and-later-proved-on-each-major-version.md)
- [The Gradle plugin makes an application start on its own, by a loop that stands in for each system a start reaches](../docs/decisions/0031-the-gradle-plugin-makes-an-application-start-on-its-own-by-a-loop-that-stands-in-for-each-system-a-start-reaches.md)
