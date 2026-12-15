# airgap-maven-plugin

The Maven plugin, published as `airgap-maven-plugin`, with one goal: `test-bench`. It runs the test bench around the
application a Maven module builds. A core extension can't run a loop around a goal, so this is a plugin of its own,
beside the [airgap-maven-extension](../airgap-maven-extension/README.md).

It compiles to Java 8 against the oldest Maven API supported. Its descriptor is written by hand, in
`src/main/resources/META-INF/maven/plugin.xml`, so building it needs no Maven. The classes of
[loop](../airgap-test-bench/loop/README.md) and [shared](../airgap-agent-api/README.md) travel inside its jar.

## What's in it

Classes in `io.github.fiftieshousewife.airgap.mavenplugin`:

| Class | What |
|---|---|
| `TestBenchMojo` | The `test-bench` goal: launches the module's main class under the agent until it starts on its own, with the local profile under `target/airgap/test-bench` |
| `MavenStartCommand` | The command each launch runs: the main class on the module's runtime class path, with the agent refusing |
| `MainClasses` | Finds the main class: the one annotated `@SpringBootApplication`, or else the only class with a `main` method |
| `Agents` | Finds the agent's jar among the plugin's dependencies |
| `MavenLibraries` | Fetches what a database stand-in runs on, with Maven's own resolver |

## Build and test

```
./gradlew :airgap-maven-plugin:test
./gradlew :airgap-maven-plugin:check
```

The unit tests launch small applications (`RatesApplication`, `FeignRatesApplication`, `WebClientRatesApplication`
and others) that read a service's answer with each HTTP client and JSON library the test bench reads. The
[airgap-maven-extension](../airgap-maven-extension/README.md)'s integration tests run the goal in real Maven builds.

## In this repo

- Depends on: [shared](../airgap-agent-api/README.md) and [loop](../airgap-test-bench/loop/README.md), built into its jar, and the
  [airgap-agent](../airgap-agent/README.md), as an ordinary dependency.
- Used by: the [airgap-maven-extension](../airgap-maven-extension/README.md)'s integration tests.

## Read more

- [The test bench guide](../docs/guides/test-bench.md)
- [The end-to-end automation plan](../docs/end-to-end-automation-plan.md)
- [The Gradle plugin makes an application start on its own, by a loop that stands in for each system a start reaches](../docs/decisions/0031-the-gradle-plugin-makes-an-application-start-on-its-own-by-a-loop-that-stands-in-for-each-system-a-start-reaches.md)
