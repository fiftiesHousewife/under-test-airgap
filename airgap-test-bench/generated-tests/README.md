# airgap-test-bench/generated-tests

Writes what the explorer found as tests the project keeps: a RestAssured test for each behaviour, with JavaPoet, the
support classes they run with, and the start check that compares a second start with the first. A module of the
local-start loop: the Gradle plugin and the Maven plugin each build it into their jar, so it
isn't published on its own. It compiles to Java 8.

## What's in it

Packages under `io.github.fiftieshousewife.airgap.localstart`:

| Package | What |
|---|---|
| `behaviourtests` | `BehaviourTests` writes the explorer's behaviours as tests, a class for each first two words of the path |
| `fortesting` | The test source set and dependencies added to the project's build |
| `secondstart` | `StartChecks`: the columns set at start, and whether a second start starts alike |

## Build and test

```
./gradlew :airgap-test-bench:generated-tests:check
```

The `writeGeneratedSamples` task writes the tests for the examples' approved behaviours into the source set
`generatedSamples`, which `check` compiles and lints like hand-written code.

## In this repo

- Depends on: [explorer](../api-explorer/README.md).
- Used by: the modules above it in [local-start](../loop/README.md)'s list, and built into the jars of the
  [airgap-gradle-plugin](../../airgap-gradle-plugin/README.md) and the [airgap-maven-plugin](../../airgap-maven-plugin/README.md).
