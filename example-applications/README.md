# example-applications

Old services run end to end under the agent. Each run must match what is saved and approved in
`example-applications/<example>/approved/`. A change that alters what an example reaches, or what the test bench builds for it,
shows here first.

## What's in it

| Folder | What |
|---|---|
| `spring-orders/` | A Spring Boot service, built with Gradle and with Maven. Its approved files are `gradle-calls-summary.json` and `maven-calls-summary.json` |
| `plain-billing/` | A plain Java batch job, built with Gradle |
| `petclinic/` | Spring Petclinic, kept with no schema. The test bench launches it, replays its approved behaviours, and infers its schema as DDL and as a Liquibase changelog. `on-postgres/` replays the behaviours on a real Postgres made by that changelog. `chosen/` leaves its database out of the settings, so the test bench chooses the stand-in |
| `oracle-hr/` | A small Oracle application of our own, modelled on Oracle's HR schema. The test bench launches it on H2 in Oracle mode and replays its approved behaviours. `chosen/` leaves the database out of the settings |
| `ledger/` | A small ledger application of our own that builds its database's address in code from a host, a port and a name. The agent redirects its connections to H2 in Postgres's dialect, on the test bench and in the component written for testing, which makes the database from its changelog and answers its procedure from a stub on the class path |
| `src/test/java/example/airgap/examples/` | `ExamplesTest`, with `ExampleRuns` (runs one example build in a folder of its own) and `LoopRuns` (runs the test bench on an example and reads what it wrote) |

## Build and test

```
./gradlew :example-applications:test
./gradlew :example-applications:test -PapproveExamples    # approve what a run made, after reading what changed
```

`./gradlew check` fails if a run's report summary differs from the approved one, if Petclinic's inferred schema or
changelog differs, or if Petclinic answers a behaviour otherwise than approved, on H2 or on Postgres.

The Gradle examples run through TestKit with this repo's plugin, agent and listener, published to the build's
integration repository. The Maven example runs on the Maven 3.9 that the
[airgap-maven-extension](../airgap-maven-extension/README.md)'s tasks unpack, with the extension. The examples run on JDK 17.

## In this repo

- Depends on: the published [airgap-agent](../airgap-agent/README.md), [airgap-junit](../airgap-junit/README.md) and
  [airgap-gradle-plugin](../airgap-gradle-plugin/README.md), and the [airgap-maven-extension](../airgap-maven-extension/README.md)'s installed jars
  and unpacked Maven.
- Used by: nothing. It runs as part of `./gradlew check`.

## Read more

- [The test bench guide](../docs/guides/test-bench.md)
- [The schema discovery plan](../docs/schema-discovery-plan.md)
- [The end-to-end automation plan](../docs/end-to-end-automation-plan.md)
- [What H2 does in each database's dialect](../docs/database-dialects.md)
