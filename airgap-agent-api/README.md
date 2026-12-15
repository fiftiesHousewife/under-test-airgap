# airgap-agent-api

The agent's API for the tools that run it: how to put it on a JVM's command line, where its settings and baseline
are, and the names and formats of the files it writes. The agent, the Gradle plugin, the Maven extension, the Maven
plugin and the test bench all use it. Each plugin builds these classes into its own jar, and the agent builds in only
the secrets package, so this module isn't published on its own. It compiles to Java 8 and uses no library, since it
runs inside old projects' builds.

It also holds the JSON reading and writing and the secret masking that everything using it needs.

## What's in it

Classes under `io.github.fiftieshousewife.airgap.agentapi`:

| Class | What |
|---|---|
| `AgentCommandLine` | The agent's arguments on a JVM's command line, in one order |
| `BaselineFile`, `BaselineEntries` | Reads and writes a baseline file, and compares a run's entries with the project's |
| `SettingsFiles` | Where a project's `testing/airgap.yaml` may be: its own, then each folder above it up to the build's root |
| `ReportFiles` | The names of the agent's report files in a build's output folder |
| `RunningJava` | The java program of the JVM the build tool runs on |
| `json.JsonText`, `json.JsonWriting` | Reads JSON into maps, lists and values, and writes it back |
| `json.Values`, `json.JsonCursor` | Typed reads of read JSON, which stop at a wrong type or an unread key |

## Build and test

```
./gradlew :airgap-agent-api:test
./gradlew :airgap-agent-api:check
```

## In this repo

- Depends on: nothing in this repo.
- Used by: the [airgap-agent](../airgap-agent/README.md) (its secrets package),
  [airgap-test-bench/base](../airgap-test-bench/base/README.md) (as its API), and built into the jars of the
  [airgap-gradle-plugin](../airgap-gradle-plugin/README.md), the [airgap-maven-extension](../airgap-maven-extension/README.md) and the
  [airgap-maven-plugin](../airgap-maven-plugin/README.md).

## Read more

- [The baseline](../docs/guides/baseline.md)
- The schemas it reads and writes: [the baseline](../schema/airgap-baseline.schema.json),
  [the report](../schema/airgap-report.schema.json) and [the summary](../schema/airgap-summary.schema.json)
