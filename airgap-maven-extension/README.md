# airgap-maven-extension

The Maven core extension, published as `airgap-maven-extension`. A project names it in `.mvn/extensions.xml`, or for
one run in `-Dmaven.ext.class.path`. It adds the agent to every module's Surefire, Failsafe, `spring-boot:run` and
`exec:exec` runs, and the JUnit listener to its tests, without editing any pom.

It runs inside old projects' builds, so it compiles to Java 8 against the oldest Maven API it supports.

## What's in it

Classes in `io.github.fiftieshousewife.airgap.maven`:

| Class | What |
|---|---|
| `AirgapLifecycle` | The extension Maven calls: adds the agent to each module's runs, and names each report with calls when the build ends |
| `TestPlugins` | Adds the agent to Surefire and Failsafe, after any `argLine` the module sets, and the listener to their class path |
| `RunPlugins` | Adds the agent to Spring Boot's run and to `exec:exec`, and warns about `exec:java` |
| `GuardedRun`, `Guarding` | One run under the agent, and what every run in a build shares |
| `BaselineReports` | The calls the baseline doesn't list, and with `-Dairgap.baseline=update`, adds them |
| `Jars` | Finds the agent's and the listener's jars on the extension's class path |
| `Configs`, `SurefireVersions`, `TestFrameworks` | Read and change a plugin's configuration, what a Surefire version can do, and which test frameworks a module has |

## Build and test

```
./gradlew :airgap-maven-extension:test
./gradlew :airgap-maven-extension:integrationTest
./gradlew :airgap-maven-extension:check
```

`integrationTest` runs the sample builds in `src/integrationTest/resources/samples/` on the latest Maven 3.6, 3.8, 3.9
and 4, on JDK 17. Each Maven comes from Maven Central as an ordinary artifact. The samples' plugins download into
`airgap-maven-extension/build/maven-it-repo`. Each build's log is in `airgap-maven-extension/build/maven-it-work/<version>/<sample>/`.
The `test-bench-ready` and `test-bench-stops` samples run the [airgap-maven-plugin](../airgap-maven-plugin/README.md)'s goal.

## In this repo

- Depends on: [shared](../airgap-agent-api/README.md), built into its jar, and [airgap-agent](../airgap-agent/README.md) and
  [airgap-junit](../airgap-junit/README.md), as its ordinary dependencies. Its integration tests use the
  [airgap-maven-plugin](../airgap-maven-plugin/README.md).
- Used by: the [examples](../example-applications/README.md), which run the Maven example on the Maven these tests unpack.

## Read more

- [The README's Maven section](../README.md#with-maven)
- [Running the build itself with the agent](../docs/guides/running-it-yourself.md#running-the-build-itself-with-the-agent)
- [The baseline](../docs/guides/baseline.md)
- [Maven builds get the agent through a Maven core extension, without editing the pom](../docs/decisions/0020-maven-builds-get-the-agent-through-a-maven-core-extension-without-editing-the-pom.md)
