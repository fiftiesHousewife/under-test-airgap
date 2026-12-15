# Plan: standing in for an application's database

Draft, for the maintainers. How the [local-start loop](guides/local-start.md) stands in for a database, so that an
old application starts on a developer's machine with no database it reaches being real, and how each choice of
stand-in is made the same way every time.

## Where we are

* `in-process-server` stands in with H2 in memory, in the mode of the database the address names. Chosen from the
  address alone, it is right for many applications and silently wrong for the rest.
* `local-postgres-server` stands in with a real Postgres, from Zonky's embedded Postgres, which the build fetches
  only when a system needs it. Written and tested, and being hardened after the security review (its own user and
  password, checksums, its files in the build folder, host and port settings as a pair): see
  [the security plan](security-plan.md).
* A prototype hook on each JDBC driver's `connect` sends a connection to a system's host to its stand-in, however the
  URL was built, as [decision 0032](decisions/0032-under-the-local-start-loop-a-jdbc-connection-to-a-systems-host-goes-to-its-stand-in-however-the-url-was-built.md)
  describes. Not yet committed: it lacks the record's safeguards, its report line and its tests.
* [Decision 0033](decisions/0033-h2-stands-in-for-a-database-only-if-every-sql-statement-the-application-is-known-to-send-compiles-in-h2.md)
  says when H2 may be used: only if every statement the application is known to send compiles in H2.

What Fineract (apache/fineract, Postgres, about 45 modules) has shown so far:

| Try | What happened | What it taught |
|---|---|---|
| H2 written into the settings | Couldn't: each tenant's JDBC URL is built in code from a host and a port | A database stand-in needs the connection hook, not only settings |
| The hook, H2 in `MODE=PostgreSQL` | Every connection reached H2; Liquibase failed on its first changeset | Liquibase saw "H2", wrote H2's own SQL (`TINYINT`), which H2's Postgres mode refuses, and skipped the changesets marked for Postgres |
| The same, the connection saying it is PostgreSQL | Liquibase wrote Postgres's SQL, and failed further on: `setval` | A connection that names the database it stands in for makes each tool write that database's SQL |
| Rounds of rules, each with a contract case | All ~2,400 changesets ran or were skipped; Fineract started, stayed ready and ran its jobs, no SQL error | Five functions and views, four rewrites (two only after an H2 error), skipping what can change nothing, and one statement a person accepted, were enough |
| `h2-in-dialect` in the loop, one system entry, H2 taken off its class path | The same: the loop wrote the redirect and put H2 on the class path | The dialect rules work as a product, with no hand-written files |

## The rule: a ladder of stand-ins

The loop tries each stand-in in order and takes the first whose check passes; it writes down why each earlier one
failed. The check is 0033's: strict (one statement that doesn't compile rules a stand-in out, unless a person lists
it for that system), on both the migrations and the statements recorded at run time.

| Rung | Stand-in | What makes it pass more applications |
|---|---|---|
| 1 | H2 in memory, in the database's mode, the connection saying it is that database | A compatibility pack for each dialect, run when the database is made: `CREATE ALIAS` for missing functions, `CREATE DOMAIN` for missing type names |
| 2 | H2 in its own mode, behind a translation of each statement | jOOQ's parsing connection for Postgres, MySQL and MariaDB (its free edition), with our own `ParseListener` hooks for syntax it doesn't parse; our own rewrites, on JSqlParser, for Oracle and SQL Server |
| 3 | HSQLDB in the database's mode (`sql.syntax_pgs`, `sql.syntax_ora`, `sql.syntax_mys`) | A second, independent set of compatibility rules, sometimes passing where H2 fails |
| 4 | The real database on this machine | Postgres from Zonky today; others when a free embedded build exists. With none, the system stays `not-chosen`, for a person |

Every alias, rewrite or listener a statement needed is named in the verdict, so a reviewer sees exactly what was
changed to make it run. A statement no rewrite touches passes through unchanged.

The ladder replaces 0033's single choice, so it needs a record of its own, replacing 0033, before it is built.

Which engine fills each rung is measured, not assumed: [decision 0036](decisions/0036-the-engine-that-stands-in-for-a-database-is-chosen-by-measuring-each-on-the-same-corpora-h2-until-another-measures-better.md)
proposes measuring HSQLDB, DuckDB and a WebAssembly build of Postgres on the same corpora and conformance levels as
H2, which stands in meanwhile.

## Built so far

* Rung 1, as [decision 0034](decisions/0034-a-database-gets-the-first-stand-in-on-a-ladder-whose-check-passes-h2-flipped-to-its-dialect-first.md)
  describes: the `dialects` module (rules as data, a contract case for each, `CaseRunner` for a project's own), the
  agent's hook on each driver's `connect`, and the loop's `h2-in-dialect` approach.
* Rung 4 for Postgres: `local-postgres-server`, hardened after the security review.
* The add-a-dialect-rule skill, shipped.
* Contract testing beyond each rule, in `dialect-contracts` (not published), run by `./gradlew check`. Its corpora are
  Fineract's tenant changelogs (`airgap-h2/contracts/corpora/fineract`, Apache 2.0, with its licence and notice) and the
  Postgres schemas Spring Batch and Quartz publish in their jars. **Layer 2** replays each through the dialect rules into H2
  and holds a ledger of each change and how it ran, with every statement a rule changed or skipped and what did it,
  to the approved one in `airgap-h2/contracts/approved/<corpus>/ledger.txt`. **Layer 3** holds what H2 is left with to
  what a real Postgres was left with, recorded in `approved/<corpus>/postgres-schema.txt` (tables, columns by a shared
  type name, keys, indexes, unique constraints, sequences, every seeded row, and each change's record): their
  differences must be the approved `differences.txt`. It needs no database. Only recording does:
  `-PrecordRealSchemas` replays each corpus into a real Postgres and writes the recordings, on a machine that can
  start one, or in CI, when a corpus changes. So no maintainer needs Oracle, SQL Server or Sybase installed, only
  whoever records each, and a company's database administrator can record its production schema's structure, with no
  data, for its own migrations to be held to. A run writes what it made to `airgap-h2/contracts/build/dialect-contracts/`;
  after reading it, `-PapproveDialectContracts` approves it. Not compared: check constraints, triggers, partial and
  expression indexes' predicates, collations, grants.

What layer 3 found, on its first recording (each is in the approved `differences.txt`, so a fix shows as lines
gone):

* **Spring Batch:** H2 leaves exactly what Postgres does.
* **Constraints Postgres names itself:** an unnamed foreign key or unique constraint is `<table>_<columns>_fkey` or
  `_key` in Postgres, and was `constraint_<n>` in H2, which changed behaviour: Fineract's 0242 looks for
  `m_tellers_name_key`, so H2 kept a teller's name unique across all offices. Fixed: the dialect rules now give each
  constraint H2 names itself Postgres's name once its statement has run, and the index behind a key the key's name;
  Quartz now matches Postgres exactly, and 0242 and 0092 run as on Postgres. One line is left: after 0092 drops
  `m_wc_loan_account_no_key`, H2 keeps a unique index of that name, harmless since 0092 adds a named unique constraint
  on the same column.
* **Indexes H2 makes for itself:** H2 makes an index for every foreign key's columns, so 13 Fineract changesets whose
  precondition is "no index on these columns" are marked ran, and their 15 indexes are missing. Lookups are still
  indexed, by H2's own; only the names differ.
* **Sequences behind identity columns:** four `sequenceExists` preconditions (working capital 0028, 0029) find no
  `<table>_id_seq` in H2, so their `setval`s are marked ran; harmless on a new database.
* **Types:** Postgres's `oid` (large objects: OAuth tokens, credit reports) is `integer` in H2, and `TIME` keeps
  microseconds in Postgres but whole seconds in H2. Both change what the application can store.
* **Identifiers over 63 characters:** Postgres cuts them to 63; H2 keeps them whole (one foreign key's name).
* **H2's catalog after a column is renamed:** a unique constraint still lists the old name (`implementationkey`);
  the constraint itself is on the renamed column.

What the review of Fineract's SQL found still to do (the investigation's report is kept with the trial's results):

* **Run-time SQL:** `INTERVAL '1 day'` has a rule now; `CROSS JOIN LATERAL json_array_elements(...) ->>` (Fineract's
  `JobExecutionRepository`) can't run on H2; `date_part` and `age` in its stored reports need pack functions.
* **Differences nothing reports:** an identity column has no `<table>_<column>_seq` in H2, so a `sequenceExists`
  precondition skips its changeset; text written into a `JSON` column is kept as a JSON string, not parsed; an
  `UPDATE ... FROM` matching two rows fails in H2 where Postgres updates once. Each needs a rule or a known-limits
  list.
* **The record:** statements skipped as no-ops, and those a person accepted, must be in the verdict as skipped, not
  as passed; a `DO` block can be shown to change nothing by reading its body.
* **Contract testing beyond what is built:** each rule's case run on a real Postgres too, proving its statement is
  real Postgres; statements each rule must leave alone; and the corpora's other databases' schemas (Spring Batch's and
  Quartz's jars hold Oracle, SQL Server, MySQL and DB2 versions) through H2 in those modes, once their dialects exist.

## Steps

An application with no schema in source control, and a project with only a dump of its database, are planned in
[the schema discovery plan](schema-discovery-plan.md).


Each step ends with the full check passing and a trial on a real application recorded in the backlog.

1. **Finish the Postgres stand-in's security fixes, and commit it** with 0032 and 0033. Rerun the Fineract trial on
   rung 4, so there is a known-good fallback before anything else.
2. **Record the ladder:** decision 0034, replacing 0033, with the rungs, their order, and what each needs on the
   application's class path. Proposed until the maintainers accept it.
3. **Build the connection hook properly** (0032): its own settings in the agent's arguments, not a system property;
   the safeguards it lists (targets checked by the agent, fail closed, only under the loop in `refuse` mode, no
   passwords written); a `database` report line; tests on every supported JDK; the `;` split fixed first.
4. **Record the application's SQL** (0033): the hook on preparing, calling, running and batching statements; a lexer
   for each dialect that replaces literals with `?` and drops what it can't read; `sql.jsonl` in the build folder;
   `sql: record` in `testing/airgap.yaml` for test runs.
5. **The check:** run the migrations in a stand-in under the agent, compile every recorded statement against the
   schema they built, and write `database-stand-in.json`: each rung tried, each statement's result, and what changed
   it. Fineract is the first case: rung 1 on its own, then with the dialect rules.
6. **Rung 1's compatibility packs,** starting with Postgres, each entry added because a recorded statement needed it,
   with a test.
7. **Rung 2:** jOOQ's parsing connection, fetched through the build's repositories when needed, as Zonky is; then
   `ParseListener` hooks for what Fineract and the next trial show it can't parse.
8. **Rung 3:** HSQLDB, tried only if a trial shows it passing where rungs 1 and 2 fail; otherwise left out.
9. **Our own Oracle rewrites,** on JSqlParser, once an Oracle application's recorded SQL shows which constructs
   appear: `(+)` joins first, then the common shapes of `CONNECT BY`. PL/SQL stays out of scope.
10. **The guide and the skill:** the local-start guide explains the ladder and the verdict file;
    make-the-application-start-locally reads the verdict and never chooses a rung itself.

## Trials

| Application | Database | What it should prove |
|---|---|---|
| Fineract | Postgres, Liquibase, tenants' URLs built in code | The hook, the dialect rules, rungs 1, 2 and 4 |
| spring-petclinic (6b2ad3e, Spring Boot 4.2) | Postgres, `schema.sql` and `data.sql` | Started and stayed ready on rung 1. Found that skipping an `INSERT ... SELECT` of empty tables up front was wrong (a seed's `SELECT ... WHERE NOT EXISTS` inserts into an empty table): now only after H2 rejects one, and only when its result is surely empty. Gave the built-in rule for an index on `LOWER(column)`; keeps one rule of its own, for `ON CONFLICT (columns) DO NOTHING` |
| JHipster's Gradle sample (8bdbaac, JHipster 9.4), moved to Postgres as its generator does | Postgres, Liquibase 5 | Started and stayed ready on rung 1, with no rule of its own once its two findings were built in: `SET LOCAL SEARCH_PATH` and Liquibase's `pg_settings` query |
| An old Oracle application, still to find | Oracle, hand-written SQL | Which rewrites rung 2 needs for Oracle |
| A MySQL application with `ON DUPLICATE KEY` and backticks | MySQL | H2's MySQL mode against jOOQ |

## Open questions

* Which tool's licence each rung brings into an adopter's build: jOOQ's free edition is Apache 2.0 for open-source
  databases; JSqlParser is dual Apache 2.0 and LGPL; H2 is MPL 2.0 or EPL 1.0; HSQLDB is BSD-style.
* Whether a statement that compiles but behaves differently (collation, empty strings as null, timestamp precision)
  should ever be flagged; 0033 says H2 is for starting locally, not for testing data.
* Whether the verdict is kept in the build folder only, or committed under `testing/` so a team shares one.
* How long the check may take on a large application, and whether it runs before every loop or only when the
  migrations or the recorded SQL change.

## Risks

* Every rung but the last can make an application start and then fail later, on a statement nobody recorded. The
  verdict says how many statements it rests on, and the guide says to record SQL from a full test run first.
* The connection hook is the agent's first that changes where an application connects. Its safeguards in 0032 hold,
  or it doesn't ship.
* Each translation library is more code in the application's JVM during a local start; each is fetched only when a
  rung needs it, and checked against the checksums the plugin was built with.
