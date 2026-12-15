---
name: update-a-database-version
description: Raise the version of a real database the dialect rules are checked against (Postgres, Oracle, SQL Server, Sybase, MySQL), record its function census and schemas again, and act on what changed. Use when a new database version or image is released, when a project needs an older version supported, or when asked to update Postgres, Oracle or SQL Server.
---

# Updating a database version

The dialect rules are checked against real databases. Each dialect's function census is recorded from the oldest
and the newest version supported, and the stand-in accepts every supported version's functions
([the census decision](../../../docs/decisions/0083-each-dialects-function-census-is-recorded-from-the-real-databases-catalog-from-the-oldest-and-newest-versions-supported.md),
[the versions decision](../../../docs/decisions/0084-the-stand-in-accepts-every-versions-functions-and-only-rules-for-behaviour-that-changed-between-versions-name-a-version.md)).

## 1. Raise the version
- In [`gradle/libs.versions.toml`](../../../gradle/libs.versions.toml): Postgres's embedded binaries
  (`postgres-binaries`), or a container image's digest for Oracle, SQL Server or Sybase. Versions live there and
  nowhere else.
- To add an older version as the oldest supported, add it beside the newest; to drop one, say why in the commit.

## 2. Record again
- `./gradlew :airgap-h2:contracts:test -PrecordRealSchemas` starts the real database and records each corpus's schema
  into `airgap-h2/contracts/approved/`.
- It needs shared memory (Postgres) or a container runtime: in a sandbox that blocks either, a person runs it.
- The census files in `airgap-h2/rules/src/test/resources/census/` are kept by hand: list the version's functions from its
  catalog (`pg_proc` for Postgres, `V$SQLFN_METADATA` for Oracle) or its documentation (SQL Server, Sybase), and say
  in the commit where the list came from.

## 3. Read what changed
- `git diff airgap-h2/contracts/approved/ airgap-h2/rules/src/test/resources/census/`: functions the version added, removed
  or changed, and differences in the recorded schemas.
- A new function applications use: fix it as a gap with the fix-a-dialect-gap skill, for every version (the stand-in
  takes the union).
- Behaviour that changed between versions (a function's result, a syntax the old version rejected and the new one
  takes): only then does a rule name a version, from or until which it applies, with a case each side of it.

## 4. Approve
- `./gradlew :airgap-h2:contracts:test -PapproveDialectContracts` and the census's missing lists, after reading them.
- Update [database dialects](../../../docs/database-dialects.md) where it names the version a dialect reports, and
  the version the stand-in's metadata gives (`airgap-h2/rules/.../jdbc/Metadata.java`) if the newest changed.
- `./gradlew check`, then commit, naming the old and new versions.
