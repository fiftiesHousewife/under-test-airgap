# Fineract's changelogs, as a corpus

The Liquibase changelogs of [Apache Fineract](https://github.com/apache/fineract), commit `3e5c26aa93`, copied
unchanged from each module's `src/main/resources/db/` into one `db/` folder, as Fineract's class path joins them. Apache
License 2.0: its licence and notice are `LICENSE` and `NOTICE` beside this file.

The dialect rules' contract tests replay them as Fineract does for a new tenant (see `Corpora` in
`dialect-contracts`), through H2 standing in for Postgres and into a real Postgres. `airgap-dialects/postgresql/` is the
one rule Fineract needs of its own, kept as a project keeps it. It is not part of Fineract.

To take a newer Fineract: copy each module's `src/main/resources/db/` over `db/` again, change the commit above, run
`./gradlew :airgap-h2:contracts:test`, read what changed in `airgap-h2/contracts/build/dialect-contracts/`, and approve it
with `-PapproveDialectContracts`.
