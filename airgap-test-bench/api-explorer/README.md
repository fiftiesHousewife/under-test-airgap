# airgap-test-bench/api-explorer

Explores the running application: its routes, pages and forms, and each POST endpoint's creates, until each reaches a
2xx, and keeps the behaviours it finds. A module of the test bench: the Gradle plugin and the Maven plugin each
build it into their jar, so it
isn't published on its own. It compiles to Java 8.

## What's in it

Packages under `io.github.fiftieshousewife.airgap.testbench`:

| Package | What |
|---|---|
| `explore` | `Explorer` and `Browser` |
| `explore.routes` | The routes it finds, and `SentRoutes`, which decides which it may send |
| `explore.creates` | Sends each create, choosing each field's value from the evidence |
| `explore.graph` | `GraphCreate`, which sends one create through the handler's graph to the application kept running, choosing its body from the graph and editing it at the gates nearest each throw |
| `explore.servererrors` | Server errors and their causes |

## Build and test

```
./gradlew :airgap-test-bench:api-explorer:check
```

`SmallLendingEndpointsTest` compares each POST endpoint of the small lending API with the approved outcomes in
`approved/`, beside the test in its resources. A run writes its outcomes to `build/endpoints/`; after reading them,
`-PapproveEndpoints` approves them.

## In this repo

- Depends on: [constraints](../constraints/README.md), [dialects](../../airgap-h2/rules/README.md),
[stand-ins](../../airgap-h2/README.md).
- Used by: the modules above it in [test-bench](../loop/README.md)'s list, and built into the jars of the
  [airgap-gradle-plugin](../../airgap-gradle-plugin/README.md) and the [airgap-maven-plugin](../../airgap-maven-plugin/README.md).
