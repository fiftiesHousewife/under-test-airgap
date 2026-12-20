# airgap-test-bench/constraints

What the application's own code and data say a value must be: read from its bytecode, its entities, its validators and
its reference data, and from the comparisons the agent records the code making. A module of the test bench: the
Gradle plugin and the Maven plugin each build it into their jar, so it
isn't published on its own. It compiles to Java 8.

## What's in it

Packages under `io.github.fiftieshousewife.airgap.testbench`:

| Package | What |
|---|---|
| `explore.nullkeys` | The values the code nearest a failure looks a value up among |
| `explore.guards` | The checks a method makes before it fails, read from its bytecode, and `ClassPathFiles` |
| `explore.validators`, `explore.declared` | Validators' checks and the constraints a request's body class declares |
| `explore.entities`, `explore.referencedata` | Entities' columns and enums, and reference data the code holds |
| `explore.types`, `explore.optionalcheck`, `explore.sqlrows` | The types the explorer types a body's fields by, and the values of a table's columns |
| `explore.comparisons` | The comparisons the agent recorded in each request, mapped to the fields sent |
| `explore.paths` and the packages under it | The analysis of [the explorer's new core](../../docs/explorer-core-plan.md), which finds each way to an error site a request's handler reaches before the first request. `expressions`: each value as an expression over the request, and the conditions a branch holds. `bytecode`: reading them, and a method's sites, from its bytecode. `calls`: following calls, so each way is in the request's terms, through interfaces, a command bus's handlers, objects passed and values returned, with errors collected in a list or reported as the application's error type as sites. `json`: Gson's and Jackson's reads of the request's JSON, and the sites where a value of the wrong kind is read. `classes`: what holds across the application's classes, such as its error types and its exception mappers' codes. `kinds`: what each condition compares (a field present, against a constant or a set, against another field, a row that exists or its state, a computed value, the application's state), and why a way is undecided. `evaluate`: whether each way fires, is clear or is undecided for a body, with the rows the chain made, and why an undecided one is. `run`: running a call only the application's code decides, in a JVM of its own on its class path. `choose`: choosing the body from the ways, starting from the API document's example |
| `explore.rules` | The model of one create's fields, which every source adds ranked rules to, as [the explorer simplification plan](../../docs/explorer-simplification-plan.md) sets out. Nothing reads it yet |

## Build and test

```
./gradlew :airgap-test-bench:constraints:check
```

Its tests' fixtures, small applications' classes read as compiled code, are shared with the explorer's and schema
inference's tests as the configuration `fixtureClasses`.

## In this repo

- Depends on: [stand-in-servers](../stand-in-servers/README.md), [api-document](../api-document/README.md).
- Used by: the modules above it in [test-bench](../loop/README.md)'s list, and built into the jars of the
  [airgap-gradle-plugin](../../airgap-gradle-plugin/README.md) and the [airgap-maven-plugin](../../airgap-maven-plugin/README.md).
