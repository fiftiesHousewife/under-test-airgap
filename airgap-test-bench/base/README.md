# airgap-test-bench/base

What every module of the local-start loop shares: reading text and JSON files, the console's progress, reading the
application's class path, the Java types a value can have, the words the loop reads in names and messages, the
class-file reader, the settings, the explore settings, and how a start runs (`Round`, `StartResult`, `Processes`,
`FileProgram`). A module of the local-start loop: the Gradle plugin and the Maven plugin each build it into their jar,
so it
isn't published on its own. It compiles to Java 8.

## What's in it

Packages under `io.github.fiftieshousewife.airgap.localstart`:

| Package | What |
|---|---|
| `files`, `console` | Text and JSON files, and progress for the console |
| `classpath`, `classfile` | Reads files and classes from the application's folders, jars and wars |
| `types`, `words` | The Java types a value can have, and the words read in names and messages |
| `settings` | `LocalStartSettings`, read from `testing/airgap-local-start.json`, and `ExternalSystem` |
| `explore.routes` | `ExploreSettings`, the explorer's part of the settings |
| `starting` | How one start runs: `Round`, `StartResult`, `Processes`, `FileProgram` |
| `web` | The application's web settings |

## Build and test

```
./gradlew :airgap-test-bench:base:check
```

Its test fixtures hold `TestFiles`, which the other modules' tests write files with.

## In this repo

- Depends on: [shared](../../shared/README.md).
- Used by: the modules above it in [local-start](../loop/README.md)'s list, and built into the jars of the
  [airgap-gradle-plugin](../../airgap-gradle-plugin/README.md) and the [airgap-maven-plugin](../../airgap-maven-plugin/README.md).
