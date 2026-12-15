# airgap-test-bench/schema-inference

Infers the schema of a database an application keeps none for, from the SQL it sends and the entities it maps, and
writes it as DDL and as a Liquibase changelog. A module of the local-start loop: the Gradle plugin and the Maven plugin
each build it into their jar, so it
isn't published on its own. It compiles to Java 8.

## What's in it

Packages under `io.github.fiftieshousewife.airgap.localstart`:

| Package | What |
|---|---|
| `schemas`, `schemas.reading`, `schemas.sources`, `schemas.check` | `InferSchema` from the recorded SQL, `SchemaSources` for whether the application makes its own, and `StatementChecks` on the statements |

## Build and test

```
./gradlew :airgap-test-bench:schema-inference:check
```

Some tests start a real Postgres from Zonky's embedded Postgres and run Liquibase on an inferred changelog.

## In this repo

- Depends on: [local-start-base](../base/README.md).
- Used by: the modules above it in [local-start](../loop/README.md)'s list, and built into the jars of the
  [airgap-gradle-plugin](../../airgap-gradle-plugin/README.md) and the [airgap-maven-plugin](../../airgap-maven-plugin/README.md).
