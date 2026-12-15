# local-start

The core of local start. It launches the application under the agent, writes a stand-in for each system a launch
reaches, and launches it again, until the application launches with no call refused or a person is needed. The
Gradle plugin's `airgapLocalStart` task and the Maven plugin's `local-start` goal each build it, and the modules below,
into their jar, so none is published on its own. Each compiles to Java 8.

## What's in it

Packages## The loop's modules

The loop is split into modules, each using only those above it in this list:

| Module | What |
|---|---|
| [local-start-base](../local-start-base/README.md) | Files, the console, the class path, types, words, the settings, and how a start runs |
| [api-document](../api-document/README.md) | Reads the application's API document |
| [schema-inference](../schema-inference/README.md) | Infers a database's schema from the SQL the application sends |
| [stand-in-servers](../stand-in-servers/README.md) | Chooses and starts a stand-in for each system: databases, HTTP and mail servers, procedure stubs |
| [constraints](../constraints/README.md) | What the application's code and data say a value must be |
| [explorer](../explorer/README.md) | Explores the running application and keeps the behaviours it finds |
| [generated-tests](../generated-tests/README.md) | Writes those behaviours as tests the project keeps |
| local-start, this module | The loop itself |

## What's in it

Packages under `io.github.fiftieshousewife.airgap.localstart`:

| Package | What |
|---|---|
| the main package | `LocalStart` (launches, stands in, and launches again), `Outcome`, `LoopRun` |
| `starting` | `Starter` launches the application once and says how it went |
| `answers` | Builds an answer for the type the application reads it into, with Jackson, Jackson 3 or Gson |
| `accepting` | `Acceptance`: puts what a finished, clean run built into the project's `testing/` folder |
| `secondstart` | `SecondStart`: starts the application a second time, for the start check |

## Build and test

```
./gradlew :local-start:check
```

## In this repo

- Depends on: [generated-tests](../generated-tests/README.md) and so the modules above it in the list. Runs the
  [dialects](../airgap-h2/rules/README.md) module's statement check by class name.
- Used by: the [airgap-gradle-plugin](../airgap-gradle-plugin/README.md) and the [airgap-maven-plugin](../airgap-maven-plugin/README.md), which
  build it into their jars. The [examples](../examples/README.md) run it on Petclinic and an Oracle application.

## Read more

- [The local start guide](../docs/guides/local-start.md) and [the design](../docs/design.md)
- [The end-to-end automation plan](../docs/end-to-end-automation-plan.md) and
  [its research](../docs/end-to-end-automation-research.md)
- [The database stand-in plan](../docs/database-stand-in-plan.md) and
  [the schema discovery plan](../docs/schema-discovery-plan.md)
- [Discovering an application's database](../docs/discovering-an-applications-database.md)
- [The stored procedure stubs plan](../docs/stored-procedure-stubs-plan.md)
- [The Gradle plugin makes an application start on its own, by a loop that stands in for each system a start reaches](../docs/decisions/0031-the-gradle-plugin-makes-an-application-start-on-its-own-by-a-loop-that-stands-in-for-each-system-a-start-reaches.md)
