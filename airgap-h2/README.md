# airgap-h2

H2 that behaves like the database an application was written for, published as
`io.github.fiftieshousewife.airgap:airgap-h2`: a JDBC driver that opens H2 in a database's dialect, from a URL such as
`jdbc:airgap:oracle:orders`. The dialect rules are inside the jar and H2 is its one dependency, so a project needs only
this artifact. The tests the local-start loop writes depend on it. It compiles to Java 8.

## What's in it

| Folder | What |
|---|---|
| `src/` | Under `io.github.fiftieshousewife.airgap.standins`: `AirgapDriver`, the driver, and `StandInUrl`, which reads its URLs |
| [`rules/`](rules/README.md) | The dialect rules, built into this jar and into the agent's |
| [`contracts/`](contracts/README.md) | The rules' contract tests on real migrations and on real databases, never published |

## Build and test

```
./gradlew :airgap-h2:check :airgap-h2:rules:check :airgap-h2:contracts:check
```

## In this repo

- Depends on: [airgap-h2/rules](rules/README.md), built into its jar.
- Used by: the tests the local-start loop writes, by the driver's name, and built into the jars of the
  [airgap-gradle-plugin](../airgap-gradle-plugin/README.md) and the [airgap-maven-plugin](../airgap-maven-plugin/README.md).
- Not the same as [stand-in-servers](../airgap-test-bench/stand-in-servers/README.md), the loop's module that chooses a stand-in for each
  system and starts it.
