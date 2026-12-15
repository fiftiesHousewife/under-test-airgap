# airgap-h2/contracts

Contract tests for the [dialect rules](../rules/README.md) on real migrations. They go beyond each rule's own
case. This module is never published.

- **Ledger contract.** Each corpus is replayed through the dialect rules into H2. What happened to each change and each
  statement must match an approved ledger.
- **Equivalence contract.** The same replay is compared with the schema a real Postgres keeps after the same
  migrations. The differences must match an approved list.
- **Real-database comparison.** Each of Oracle's [dialect cases](../rules/src/test/resources/cases/oracle) runs on
  Oracle Database Free in a container, its statements sent as written. Where Oracle gives other than the case's
  `-- gives`, which the stand-in gives, or rejects a statement, the difference must match an approved list.

## What's in it

| Path | What |
|---|---|
| `corpora/` | Real migrations kept in this repo: [Fineract's changelogs](corpora/fineract/README.md) |
| `approved/real-databases/<database>/` | The approved `differences.txt` between each real database and the stand-in, on the dialect's cases |
| `approved/<corpus>/` | The approved `ledger.txt`, `differences.txt` and `postgres-schema.txt` for each corpus, including Spring Batch's and Quartz's schemas read from their jars, in each dialect |
| `src/main/java/.../dialectcontracts/` | `Corpora` (the corpora), `Replay`, `Ledger`, `Snapshot`, `Differences`, `Approved`, `RealPostgres` (Zonky's embedded Postgres) |
| `src/test/java/.../dialectcontracts/` | `LedgerContractTest`, `EquivalenceContractTest`, `RealSchemaRecordingTest`, `RealOracleTest` (tagged `real-database`, run only by `compareWithRealDatabases`), and unit tests |

## Build and test

```
./gradlew :airgap-h2:contracts:test
./gradlew :airgap-h2:contracts:test -PapproveDialectContracts   # approve what a run wrote, after reading it
./gradlew :airgap-h2:contracts:test -PrecordRealSchemas         # record each corpus's schema from a real Postgres
./gradlew :airgap-h2:contracts:compareWithRealDatabases          # the dialects' cases on real databases, with Docker
```

`compareWithRealDatabases` needs Docker, so it is not in `check`, and it runs without the agent, which blocks the
Docker socket. [The real databases workflow](../../.github/workflows/real-databases.yml) runs it and uploads what it
found, `real-databases-oracle-free-23`. To approve, download that, read it, and copy its `differences.txt` into
`approved/real-databases/oracle-free-23/`, or run the task with `-PapproveDialectContracts` where Docker runs. The
image is pinned by digest in the version catalog, `oracle-free-image`.

`./gradlew check` fails when a ledger, or the differences from the recorded Postgres schema, differ from the approved
ones. Each run writes what it found to `airgap-h2/contracts/build/dialect-contracts/`. Read it before approving.

Only `-PrecordRealSchemas` needs a real Postgres. It starts one with Zonky's embedded Postgres, which needs shared
memory, and some sandboxes refuse that.

## In this repo

- Depends on: [airgap-h2/rules](../rules/README.md).
- Used by: nothing. It runs as part of `./gradlew check`.

## Read more

- [What H2 does in each database's dialect](../../docs/database-dialects.md)
- [The conformance layer plan](../../docs/conformance-layer-plan.md)
- [The database stand-in plan](../../docs/database-stand-in-plan.md)
