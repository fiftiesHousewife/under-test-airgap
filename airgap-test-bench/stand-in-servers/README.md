# airgap-test-bench/stand-in-servers

Chooses a stand-in for each system a start reaches, and starts it: H2 in a dialect or a real Postgres for a database, a
server for an HTTP or mail system, and stubs for stored procedures. A module of the local-start loop: the Gradle plugin
and the Maven plugin each build it into their jar, so it
isn't published on its own. It compiles to Java 8.

## What's in it

Packages under `io.github.fiftieshousewife.airgap.localstart`:

| Package | What |
|---|---|
| the main package | `StandIns` and `StandIn`: what stands in for each system, and the values the application is given for it |
| `choosing` | `Choosing` picks a stand-in for a system the settings don't list, as far as `automatic` allows |
| `databases` | `DialectStandIns` (H2 in a dialect) and `DatabaseServers` (a real Postgres) |
| `servers` | `StandInServers`, `ResponseServer` and `RecordedResponses` for HTTP systems, and mail servers |
| `procedures` | Stored procedures' stubs and their drafts |
| `h2check` | Whether each statement the application sent compiles in H2 |

## Build and test

```
./gradlew :airgap-test-bench:stand-in-servers:check
```

The `postgresChecksums` task records the SHA-256 of each jar a database stand-in may fetch, and the loop checks each
fetched jar against it before running it. Its test fixtures hold `RecordedSystems` and `StandInsSettings`. Not the same
as [stand-ins](../../airgap-h2/README.md), which is the published JDBC driver that runs inside the application.

## In this repo

- Depends on: [schema-inference](../schema-inference/README.md), [stand-ins](../../airgap-h2/README.md).
- Used by: the modules above it in [local-start](../loop/README.md)'s list, and built into the jars of the
  [airgap-gradle-plugin](../../airgap-gradle-plugin/README.md) and the [airgap-maven-plugin](../../airgap-maven-plugin/README.md).
