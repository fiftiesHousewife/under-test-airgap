# airgap-h2/rules

The dialect rules. They let an application written for Postgres, MySQL, Oracle, SQL Server or Sybase run on H2
standing in for its database, on the test bench. The agent carries this module in its jar, so it compiles to Java 8,
uses no library and names no `java.sql` type.

Each dialect's rules are data. The engine applies them to each statement before H2 sees it.

## What's in it

Packages under `io.github.fiftieshousewife.airgap.dialects`:

| Package | What |
|---|---|
| the main package | `Dialect` (one database's rules), `Rule` (one rewrite), `RuleFiles`, `Outcomes` (what the rules did to each statement), `StatementListener`, `Refusals` (functions H2 may not make) |
| `jdbc` | The stand-in connection: `H2StandIns`, `StandInConnection`, `Skips`, `Translating` (through jOOQ, where asked), `Errors` |
| `calls` | Stored procedures answered from a person's stubs: `Stubs`, `StubbedCall`, `StubbedDatabase` |
| `lexing` | Splits a statement into tokens and makes its shape: `Tokenizer`, `Shaper` |
| `cases` | `CaseRunner`, which runs the contract cases, and `StatementCheck`, which the test bench runs to check statements against a schema |
| `functions` | `OracleFunctions`: Oracle functions H2's Oracle mode lacks |

Each dialect's built-in rules are resources in `src/main/resources/io/github/fiftieshousewife/airgap/dialects/<dialect>/`:
`pack.sql`, `rewrites.txt`, `skips.txt`, `dialect.properties` and `lexer.properties`. A project adds its own in
`testing/airgap-dialects/<dialect>/`.

## Source sets

| Source set | What it proves |
|---|---|
| `test` | Unit tests, and a contract case for each rule in `src/test/resources/cases/<dialect>/`, run against H2 in that dialect's mode |
| `probes` | What H2's own modes do with each dialect's SQL, measured on every supported JDK |
| `bootstrapFunctions` | H2 makes functions of classes on the bootstrap class path that name only `java.base` types, and refuses the others |

## Build and test

```
./gradlew :airgap-h2:rules:check                  # unit tests, cases, probes on every JDK, bootstrapAliasProbe
./gradlew :airgap-h2:rules:probesOnJdk25          # the H2 probes on one JDK
./gradlew :airgap-h2:rules:mutationTests          # PIT on the code that decides what reaches H2; not part of check
```

## In this repo

- Depends on: nothing in this repo.
- Used by: [airgap-agent](../../airgap-agent/README.md) (carried inside its jar), [airgap-h2/contracts](../contracts/README.md),
  and [test-bench](../../airgap-test-bench/loop/README.md), which runs `StatementCheck` by name.

## Read more

- [What H2 does in each database's dialect](../../docs/database-dialects.md)
- [The conformance layer plan](../../docs/conformance-layer-plan.md) and
  [its research](../../docs/oracle-sql-server-and-sybase-research.md)
- [The stored procedure stubs plan](../../docs/stored-procedure-stubs-plan.md)
- [The transaction behaviour plan](../../docs/transaction-behaviour-plan.md)
- [The database stand-in plan](../../docs/database-stand-in-plan.md)
