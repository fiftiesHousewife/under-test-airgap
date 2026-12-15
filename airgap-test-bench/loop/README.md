# airgap-test-bench/loop

The core of the test bench. It launches the application under the agent, writes a stand-in for each system a launch
reaches, and launches it again, until the application launches with no call refused or a person is needed. The
Gradle plugin's `airgapTestBench` task and the Maven plugin's `test-bench` goal each build it, and the modules below,
into their jar, so none is published on its own. Each compiles to Java 8.

## What's in it

Packages under `io.github.fiftieshousewife.airgap.testbench`:

| Package | What |
|---|---|
| the main package | `TestBench` (launches, stands in, and launches again), `Outcome`, `LoopRun` |
| `starting` | `Starter` launches the application once and says how it went |
| `answers` | Builds an answer for the type the application reads it into, with Jackson, Jackson 3 or Gson |
| `accepting` | `Acceptance`: puts what a finished, clean run built into the project's `testing/` folder |
| `secondstart` | `SecondStart`: starts the application a second time, for the start check |

## Build and test

```
./gradlew :airgap-test-bench:loop:check
```

## In this repo

- Depends on: [generated-tests](../generated-tests/README.md) and so every module listed before it in
  [airgap-test-bench](../README.md). Runs the
  [dialects](../../airgap-h2/rules/README.md) module's statement check by class name.
- Used by: the [airgap-gradle-plugin](../../airgap-gradle-plugin/README.md) and the [airgap-maven-plugin](../../airgap-maven-plugin/README.md), which
  build it into their jars. The [examples](../../example-applications/README.md) run it on Petclinic and an Oracle application.

## Read more

- [The test bench guide](../../docs/guides/test-bench.md) and [the design](../../docs/design.md)
- [The end-to-end automation plan](../../docs/end-to-end-automation-plan.md) and
  [its research](../../docs/end-to-end-automation-research.md)
- [The database stand-in plan](../../docs/database-stand-in-plan.md) and
  [the schema discovery plan](../../docs/schema-discovery-plan.md)
- [Discovering an application's database](../../docs/discovering-an-applications-database.md)
- [The stored procedure stubs plan](../../docs/stored-procedure-stubs-plan.md)
- [The Gradle plugin makes an application start on its own, by a loop that stands in for each system a start reaches](../../docs/decisions/0031-the-gradle-plugin-makes-an-application-start-on-its-own-by-a-loop-that-stands-in-for-each-system-a-start-reaches.md)
