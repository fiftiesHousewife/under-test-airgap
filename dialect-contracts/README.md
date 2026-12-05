# dialect-contracts

Contract tests for the [dialect rules](../dialects/README.md) on real migrations. They go beyond each rule's own
case. This module is never published.

- **Ledger contract.** Each corpus is replayed through the dialect rules into H2. What happened to each change and each
  statement must match an approved ledger.
- **Equivalence contract.** The same replay is compared with the schema a real Postgres keeps after the same
  migrations. The differences must match an approved list.

## What's in it

| Path | What |
|---|---|
| `corpora/` | Real migrations kept in this repo: [Fineract's changelogs](corpora/fineract/README.md) |
| `approved/<corpus>/` | The approved `ledger.txt`, `differences.txt` and `postgres-schema.txt` for each corpus, including Spring Batch's and Quartz's schemas read from their jars, in each dialect |
| `src/main/java/.../dialectcontracts/` | `Corpora` (the corpora), `Replay`, `Ledger`, `Snapshot`, `Differences`, `Approved`, `RealPostgres` (Zonky's embedded Postgres) |
| `src/test/java/.../dialectcontracts/` | `LedgerContractTest`, `EquivalenceContractTest`, `RealSchemaRecordingTest`, and unit tests |

## Build and test

```
./gradlew :dialect-contracts:test
./gradlew :dialect-contracts:test -PapproveDialectContracts   # approve what a run wrote, after reading it
./gradlew :dialect-contracts:test -PrecordRealSchemas         # record each corpus's schema from a real Postgres
```

`./gradlew check` fails when a ledger, or the differences from the recorded Postgres schema, differ from the approved
ones. Each run writes what it found to `dialect-contracts/build/dialect-contracts/`. Read it before approving.

Only `-PrecordRealSchemas` needs a real Postgres. It starts one with Zonky's embedded Postgres, which needs shared
memory, and some sandboxes refuse that.

## In this repo

- Depends on: [dialects](../dialects/README.md).
- Used by: nothing. It runs as part of `./gradlew check`.

## Read more

- [What H2 does in each database's dialect](../docs/database-dialects.md)
- [The conformance layer plan](../docs/conformance-layer-plan.md)
- [The database stand-in plan](../docs/database-stand-in-plan.md)
