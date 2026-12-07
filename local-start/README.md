# local-start

The core of local start. It launches the application under the agent, writes a stand-in for each system a launch
reaches, and launches it again, until the application launches with no call refused or a person is needed. The
Gradle plugin's `airgapLocalStart` task and the Maven plugin's `local-start` goal each build these classes into their
jar, so this module isn't published on its own. It compiles to Java 8 and has no library of its own.

## What's in it

Packages under `io.github.fiftieshousewife.airgap.localstart`:

| Package | What |
|---|---|
| the main package | `LocalStart` (launches, stands in, and launches again), `StandIns`, `Outcome`, `RefusedCall` |
| `settings` | `LocalStartSettings`, read from `testing/airgap-local-start.json`, and `ExternalSystem` |
| `starting` | `Starter` launches the application once and says how it went. A `Round` builds something for the next launch, such as answers or a schema |
| `choosing` | `Choosing`: picks stand-ins for systems the settings don't list, as far as `automatic` allows |
| `servers` | Stand-in servers for HTTP systems: `StandInServers`, `ResponseServer`, `RecordedResponses` |
| `answers` | Builds an answer for the type the application reads it into, with Jackson, Jackson 3 or Gson |
| `databases` | Database stand-ins: H2 in a dialect (`DialectStandIns`), a real Postgres (`DatabaseServers`), and procedure stubs (`ProcedureStubs`) |
| `schemas`, `schemas.reading`, `schemas.sources`, `schemas.check` | Infers a database's schema from the recorded SQL (`InferSchema`), tells whether the application makes its own (`SchemaSources`), and checks the statements against it (`StatementChecks`) |
| `explore` | `Explorer`: tries the application's pages and routes, and keeps the behaviours it finds |
| `behaviourtests` | `BehaviourTests`: writes the explorer's behaviours as RestAssured tests, with JavaPoet, a class for each first two words of the path, each within this repo's checks |
| `accepting` | `Acceptance`: puts what a finished, clean run built into the project's `testing/` folder |
| `classpath` | Reads files from the application's folders, jars and wars |
| `console`, `files` | Progress for the console, and text files |

## Build and test

```
./gradlew :local-start:test
./gradlew :local-start:check
```

Some tests start a real Postgres from Zonky's embedded Postgres, and run Liquibase on an inferred changelog. The
`postgresChecksums` task records the SHA-256 of each jar a database stand-in may fetch. Local start checks each
fetched jar against it before running it.

## In this repo

- Depends on: [shared](../shared/README.md). Runs the [dialects](../dialects/README.md) module's statement check by
  class name.
- Used by: the [gradle-plugin](../gradle-plugin/README.md) and the [maven-plugin](../maven-plugin/README.md), which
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
