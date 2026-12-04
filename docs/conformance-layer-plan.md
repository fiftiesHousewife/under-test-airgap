# Plan: the conformance layer for Oracle, SQL Server and Sybase

Draft, for the maintainers. How H2, flipped to the dialect of Oracle, Microsoft SQL Server or SAP Adaptive Server
Enterprise (here Sybase), stands in for that database under the local-start loop, so an old Java application that
uses one of them starts and is tested on a machine with no database; and how each thing the stand-in claims is
**compared with the real database**, and what that comparison can and can't show. The research behind it is in
[the Oracle, SQL Server and Sybase research](oracle-sql-server-and-sybase-research.md); what the flip does for Postgres
and MySQL today is in [what H2 does in each database's dialect](database-dialects.md); the ladder of stand-ins it
belongs to is in [the database stand-in plan](database-stand-in-plan.md). Two parts have plans of their own:
[stubbing stored procedures](stored-procedure-stubs-plan.md) and [the transaction behaviour plan](transaction-behaviour-plan.md).
The reviews that shaped this version are listed in [what review changed](#what-review-changed).

## The criterion

**The stand-in claims an aspect of a database only when it agrees with the real database on a stated set of inputs,
under stated conditions.** Agreement on finite cases is evidence, not proof: an aspect `agrees` when every class of
input listed for it has a case and every case gave the same outcome on both. Everything else is a known difference,
approved by a person with its reason, or unproven.

A claim holds only for what it was measured on, and says so:

| Part of every claim | Why |
|---|---|
| The real database's version, banner and image digest | Oracle 23ai accepts `SELECT` without `FROM`, `BOOLEAN`, `IF EXISTS` and `GROUP BY` an alias; an old application's 11g or 19c doesn't |
| The session and server settings, read back after connect | Oracle's National Language Support (NLS) settings, collation, `READ_COMMITTED_SNAPSHOT` and `@@OPTIONS` change answers as much as the SQL does |
| The driver and its version | Exception classes and SQL states come from the driver, not the server |
| H2's version | Old applications carry their own H2 |
| The rule layers applied | A project's rule replacing a shipped one changes every aspect it touches |

The real database runs in a container, through Testcontainers, for maintainers and in continuous integration (CI)
only. Users' locked-down machines never need Docker or a real database;
[it runs on JDK 8 and later, needing no administrator rights or containers](decisions/0005-it-runs-on-jdk-8-and-later-needing-no-administrator-rights-or-containers.md)
still holds for them. Stand-ins exist only under the loop
([a JDBC connection to a system's host goes to its stand-in, however the URL was built](decisions/0032-under-the-local-start-loop-a-jdbc-connection-to-a-systems-host-goes-to-its-stand-in-however-the-url-was-built.md)),
so a claim is read before trusting a start or a replayed behaviour, not a test run.

## Where it starts

| Piece | Today | Needed |
|---|---|---|
| [`Dialect`](../dialects/src/main/java/io/github/fiftieshousewife/airgap/dialects/Dialect.java), [`RuleFiles`](../dialects/src/main/java/io/github/fiftieshousewife/airgap/dialects/RuleFiles.java) | `dialect.properties`, `pack.sql`, `rewrites.txt`, `skips.txt`; `RuleFiles` reads three files through one constructor | Three new folders; `errors.txt`; named settings; `RuleFiles` as a map of file name to reader, so new kinds fit the size limits |
| [`Metadata`](../dialects/src/main/java/io/github/fiftieshousewife/airgap/dialects/Metadata.java) | Version fixed at Postgres's 16.0 | Version a setting per system; driver name as the application's driver gives it |
| [`StandInConnection`](../dialects/src/main/java/io/github/fiftieshousewife/airgap/dialects/StandInConnection.java), [`Statements`](../dialects/src/main/java/io/github/fiftieshousewife/airgap/dialects/Statements.java) | Skips, rewrites, rewrites after an H2 error, constraint naming; only `Connection`, its statements and `getMetaData` wrapped | The three fixes below; batches split; transaction statements taken before H2; stubs; errors translated at the outer edge |
| [`H2StandIns`](../dialects/src/main/java/io/github/fiftieshousewife/airgap/dialects/H2StandIns.java) | Connects as the application's user, making it H2's administrator, then packs | Packs as its own administrator; each application user made on first connect, owning its own schema |
| [`lexing`](../dialects/src/main/java/io/github/fiftieshousewife/airgap/dialects/lexing/LexerRules.java), [`Strings`](../dialects/src/main/java/io/github/fiftieshousewife/airgap/dialects/Strings.java) | Postgres, MySQL and H2's literals; `Strings` hides only `'...'` from rules | Oracle and Transact-SQL lexers. Without one, no statement is shaped, so none is recorded, and [H2 stands in only if every statement compiles](decisions/0033-h2-stands-in-for-a-database-only-if-every-sql-statement-the-application-is-known-to-send-compiles-in-h2.md) can't pass. `Strings` driven by the lexer |
| [`JdbcUrls`](../agent/src/main/java/io/github/fiftieshousewife/airgap/agent/jdbc/JdbcUrls.java), [`JdbcAddresses`](../local-start/src/main/java/io/github/fiftieshousewife/airgap/localstart/databases/JdbcAddresses.java), [`JdbcRedirects`](../agent/src/main/java/io/github/fiftieshousewife/airgap/agent/jdbc/JdbcRedirects.java) | Two readers of `jdbc:<driver>://host:port/database`; redirects keyed by host and port from a URL | One reader, ported; a second redirect entry for a `DataSource` configured by setters |
| [`SqlDialects`](../agent/src/main/java/io/github/fiftieshousewife/airgap/agent/jdbc/SqlDialects.java) | jTDS always SQL Server; no jConnect | jTDS by its URL; `com.sybase.` |
| `dialect-contracts`: [`Replay`](../dialect-contracts/src/main/java/io/github/fiftieshousewife/airgap/dialectcontracts/Replay.java), [`ScriptCorpus`](../dialect-contracts/src/main/java/io/github/fiftieshousewife/airgap/dialectcontracts/ScriptCorpus.java), `Ledger`, [`RealPostgres`](../dialect-contracts/src/main/java/io/github/fiftieshousewife/airgap/dialectcontracts/RealPostgres.java) | `Replay` fixed to `postgresql`; `ScriptCorpus` splits on every `;` | A dialect per corpus; scripts split by Liquibase 4.x; a layer comparing live with real databases |

### Three existing bugs, fixed first

Each would show as a false difference in every comparison, and two are wrong on the Postgres path today.

| Bug | Where | Fix |
|---|---|---|
| An `UPDATE` or `DELETE` prepared while its table is empty is skipped, and the prepared statement does nothing for its whole life, even after rows arrive; pools and data access objects that cache prepared statements keep it | `StandInConnection.answer` decides at `prepareStatement`; `Statements.isSkippedWhole` and `NoOps.changesNoRows` | Decide the no-change skip at `execute`, not `prepare`; make it a dialect setting the comparison turns off |
| `Lookups` asks `SELECT 1 FROM t LIMIT 1`, which H2's Oracle and MSSQLServer modes refuse, so the skip never fires and a failing statement is sent on the application's connection, inside its transaction | `Lookups.java`, line 21 | `FETCH FIRST 1 ROW ONLY`, on the administrator's connection |
| The raw H2 connection escapes: `Statement.getConnection()`, `ResultSet.getStatement()`, `DatabaseMetaData.getConnection()` and `unwrap` reach H2's objects, whose statements pass no rule, skip or listener | `StandInConnection` wraps only `Connection`, its statements and `getMetaData` | Wrap the back-references; answer `unwrap` and `isWrapperFor` for the proxy's interfaces; list errors from `ResultSet` getters as untranslated |

### Package layout

`dialects` is loaded from the bootstrap class path (`AirgapAgent.onTheBootstrapClassPath`), takes no library, and
can't name `java.sql` types at run time. Its main package holds exactly 20 classes, the limit; `dialect-contracts`
holds 17. So new work goes in sub-packages, and two pieces can't live in `dialects` at all:

| Where | What |
|---|---|
| `dialects.jdbc` | `Calls`, `ListenedCall`, `StandInConnection`, with the seams other sub-packages need made public. Every public type in a bootstrap-loaded jar is visible to every application, so each is chosen |
| `dialects.cases` | `CaseRunner`, `ContractCase`, `StatementCheck`: programs that run in their own JVM, kept apart from the hook path |
| `dialects.urls`, `dialects.errors`, `dialects.calls`, `dialects.transactions` | The address reader, error translation, stubs, the transaction model |
| `airgap-dialect-functions`, a small jar | Compiled pack functions (`OracleFunctions`, `TransactSqlFunctions`, `PostgresFunctions`). H2 resolves `CREATE ALIAS ... FOR 'class.method'` through its own loader, which reaches the bootstrap copy of `dialects`; on JDK 9 and later the bootstrap loader can't see `java.sql`, so a function taking a `Connection` (`SETVAL`) fails to link there. The loop puts this jar on the start's class path beside H2, as `DialectStandIns` already does for H2 |
| `airgap-dialect-parsing`, a separate jar, only when a trial needs a parse rule | Transforms compiled against JSqlParser, relocated inside the jar, loaded by the stand-in in a class loader of its own whose parent is the platform loader, through one entry point, `String transform(String name, String sql)`. Text in, text out: no JDBC type crosses, and an application's own JSqlParser (MyBatis-Plus, PageHelper) never clashes |
| `dialect-contracts.real`, `dialect-contracts.claims` | Real databases and the comparison; the claims ledger |

`local-start` gains `api(project(":dialects"))`, and both plugins bundle it: `dialects` is dependency-free Java 8, and
this keeps [the loop's packages depending one way](decisions/0038-code-the-build-tools-share-is-one-module-each-builds-into-its-jar-and-the-loops-packages-depend-one-way.md).

## The aspects

An **aspect** is one thing an application can depend on the database doing: a function's answer to its edge cases,
what a unique violation raises, how many rows a batch reports. **An aspect is a folder of cases, and its path is its
id** (`cases/oracle/functions/string/substr/`). Each folder has an `aspect.txt` listing its **input classes**, the
kinds of input it must be tried on (for a function: null, empty, negative, the type's limits, multibyte; for a
statement form: its variants); each case names the class it covers. No separate inventory file, and no id-stability
rule beyond "don't move a folder without moving its ledger line".

A full inventory from each vendor's table of contents is deferred until the maintainers want a public coverage
number. When SQL Server starts, its folder names are seeded from [Babelfish Compass](https://github.com/babelfish-for-postgresql/babelfish_compass)'s
`BabelfishFeatures.cfg` (Apache 2.0): 258 sections naming every Transact-SQL feature, which also serves Sybase's
shared core. Oracle has no open equivalent; its folders grow from the first increment.

| Area | Aspects, for example |
|---|---|
| Data types and literals | Ranges, precision and scale; `NUMBER` with none; `DATE` holding a time; `DATETIME`'s rounding; `N'...'`, `q'[...]'`, `0x...`; scale as returned (`toPlainString()`) |
| Nulls and empty strings | Oracle's `''` as null; `NULL` in concatenation; Sybase's `''` read back as one space and `= NULL` with `ansinull` off; nulls in unique indexes; null ordering; `EMPTY_CLOB()` not null |
| **Collation and text comparison** | Case and accent sensitivity; `ORDER BY` of mixed case and digits; `DISTINCT` and `GROUP BY` merging; unique indexes under a case-insensitive collation |
| **Trailing spaces** | SQL Server ignores them in `=` (not in `LIKE`); Oracle's `VARCHAR2` doesn't; `CHAR` comparisons are blank-padded; `LEN` |
| **Binding** | `setString` on a `NUMBER`; `setTimestamp` against a `DATE`; `sendStringParametersAsUnicode`; `setNull` with `Types.NULL` or `OTHER`; `setObject` without a type |
| **Assignment** | Rounding and truncation on write: `NUMBER(5,2)` given `1.005`; `10 CHAR` against `10 BYTE`; values at the edge of `DATETIME`'s range; Sybase's silent truncation |
| **Large objects** | `CLOB` and `BLOB` reads and writes; `getClob` against `getString`; `TEXT` and `IMAGE` |
| Operators and conversions | Integer division; `+` on text; text compared with numbers; implicit conversions and their errors |
| Built-in functions | Edge cases, format models (`TO_CHAR`'s elements, `CONVERT`'s styles) |
| Expressions | `CASE`, `DECODE`, `IIF`, `COALESCE`'s laziness |
| Queries | Joins, `(+)`, `*=`, `APPLY`, grouping, window functions, set operators, paging in each form Hibernate writes, `CONNECT BY`, `WITH` |
| Data changes | Update counts; `MERGE`; `RETURNING` and `OUTPUT`; `INSERT ALL`; `SELECT INTO` |
| **Transact-SQL batches** | Several statements in one `execute`; the sequence of results and update counts; `SET NOCOUNT` outside procedures |
| **Names** | Quoting and folding; reserved words as columns (`LEVEL`, `SIZE`, `USER`, `DATE`, `KEY`); length limits (30 on Oracle before 12.2); Oracle's user as its schema; three-part names and `USE` |
| **Defaults and computed values** | Column defaults, `DEFAULT ON NULL`, virtual and computed columns, `rowversion` |
| Definitions, constraints, sequences and identity | `CREATE`, `ALTER`, `DROP` of each object; catalog views; each constraint's error; `NEXTVAL`, `SCOPE_IDENTITY`, `IDENTITY_INSERT`, gaps after rollback |
| Transactions | [The transaction behaviour plan](transaction-behaviour-plan.md)'s scripts |
| Errors | Each error's vendor code, SQL state and exception class, per driver |
| JDBC and the driver | Product name and version; `getGeneratedKeys`; batch counts and whether a batch stops at a failure; **result metadata** (precision, scale, nullability, type names, which Hibernate and MyBatis read); `getObject`'s Java class; labels' case; **connection calls** (`setReadOnly`, `setCatalog`, `setSchema`, `getSchema`: the user on Oracle, `dbo` on SQL Server); warnings |
| Framework start-ups | The queries Hibernate, Liquibase and Flyway send at start (below) |
| Procedure calls | [Stub cases](stored-procedure-stubs-plan.md) |

Areas are ordered by the vendor's reference, which says nothing of how often old applications use each; the counts
of the SQL record from trials order the work.

## The levels

Two ladders, kept in separate columns so they never add into one picture:

| The stand-in's own checks | Means | Needs the real database? |
|---|---|---|
| Lexes | The lexer reads it to its end and makes a shape | No |
| Compiles | H2, after the rules, prepares it | No |
| Runs | H2 runs it | No |

| Agreement | Means |
|---|---|
| Same rows | The same rows, by [the value rules](#comparing-values) |
| Same counts and keys | The same update counts, batch counts and generated keys |
| Same error | The same vendor code, full SQL state and `java.sql` class, per driver; or both succeed |
| Same transaction outcome | The same rows visible in each session at quiescent points, after the same steps |

**Both directions count.** When the real database rejects a statement and H2 accepts it, that is a difference
labelled **stand-in too permissive**: the dangerous kind, where tests pass on the stand-in and fail in production. H2
in Oracle mode accepts a `LIMIT`, mixed join syntaxes and implicit conversions Oracle refuses; on 21 and older,
`BOOLEAN`. Every rule's cases include a statement the target rejects, which the stand-in must reject too, or carry an
approved difference. A case's level may be lowered only with an approved reason.

## The cases

| Kind | Where, and in what form |
|---|---|
| **Probes** of H2's own behaviour, one per fact and per switch of each mode, so an H2 upgrade that changes one fails loudly | Plain JUnit tests in `dialects`' test sources, one assertion each, run over H2 2.5.252 and 2.1.214; driver probes in `agentTest`. Started from H2's own `compatibility.sql` and mode scripts (MPL 2.0 or EPL 1.0, headers kept) |
| **Rule cases** | `.case` files, as today, beside the rules |
| **Comparison cases**, for each aspect's input classes | [Quidem](https://github.com/julianhyde/quidem) scripts in `dialect-contracts` (below), from: the vendor's documented examples, re-typed as our own; SQLGlot's tests (MIT), Babelfish's JDBC tests and IvorySQL's Oracle tests (Apache 2.0); orafce's expected files and HSQLDB's own cases for function edge cases (BSD-style); Hermitage's isolation tests (CC BY 4.0), each naming its source |
| **The corpora**, each replayed whole | [Below](#corpora-and-end-to-end-subjects) |
| **Recorded application statements** | Every statement a trial's SQL record holds, replayed on both engines: what real applications send, cheaper than a generator |
| **The end-to-end examples' approved behaviours** | Approved on the real database first, then the stand-in compared with them |

**Quidem as the format and runner.** Calcite's script runner: Apache 2.0, compiled for Java 8 (class version 52),
`net.hydromatic:quidem:0.12` on Maven Central (all read). Its commands cover most of what a multi-step case needs:
`!use <connection>` (so two sessions are two named connections), `!ok` (output, unordered queries matched in any
order), `!error`, `!update` (update counts), `!type` (column types), `!if`, `!skip`, and custom commands through its
`CommandHandler`. `!verify` runs the statement on a reference connection and compares. Ours are custom commands:
`!agrees <level>` (run on H2 and the real database, compare by the value rules, write a ledger line), the JDBC steps
(`!bind`, `!batch`, `!call`, `!autocommit off`, `!commit`, `!rollback`, `!savepoint`), `!leaves-alone` and
`!known-gap <reason>`. It runs only in `dialect-contracts`, never shipped.

## Comparing values

| What | Rule |
|---|---|
| Rows | A multiset, unless the outer query has `ORDER BY`: then in order, ties as a multiset. **Whenever a case pages** (`ROWNUM`, `TOP`, `OFFSET ... FETCH`), or uses `LISTAGG`, `STRING_AGG` or `ROW_NUMBER()`, it orders by a unique key, or it isn't compared |
| Numbers | Exact decimals (`NUMBER`, `DECIMAL`) by value (`BigDecimal.compareTo`), never with a tolerance: Oracle's 38-digit `1/3` against H2's scale is a real difference. Scale is its own aspect. Floating point within a few units in the last place, or a relative tolerance with an absolute floor near zero; NaN and infinity exactly |
| Text | Exactly, trailing spaces included |
| Dates and times | To the finer precision of the two; a rounding difference (`DATETIME`'s 1/300 second) is a difference. The dates area runs twice: in UTC, and with the JVM and session in a zone with daylight saving (Europe/London), the zone part of the claim |
| Time zones | `TIMESTAMP WITH TIME ZONE` as an instant and an offset |
| Values that change each run | `SYSDATE`, `GETDATE`, `NEWID`: by Java class, type and shape; arithmetic on them compared as a difference within one statement (`SYSDATE + 1 - SYSDATE`) |
| Column labels | Without case for rows; the case itself a metadata aspect |
| Java classes | `getObject`'s class per column, its own aspect |
| Errors | Vendor code, full SQL state, and which `java.sql` class the exception is an instance of; the driver's own class name recorded in the ledger. Never the message beyond the vendor's prefix. Syntax errors by SQL state and class only: Oracle's code depends on where parsing stops |
| Update counts | Exactly, batch counts included; and how many counts a failed batch returns, since drivers differ on carrying on |
| Not compared | Outcomes that depend on caching or a victim's choice: identity and sequence gaps across restarts, deadlock victims |

## The claims ledger

For each dialect and target, `dialect-contracts/approved/<dialect>/<target>/claims.txt`, one line per aspect folder:
its state, its cases with their text hashes, and their classes.

| State | When |
|---|---|
| `agrees` | Every input class listed has a case, and every case agreed at its level |
| `some agreement` | Every case agreed, but some classes have none: thin, and shown as thin |
| `differs` | A case differed, and a person approved the difference, with its kind (stand-in too permissive, too strict, a different answer) and reason, in `differences.txt` |
| `unproven` | No case, or not run against the real database |
| `out of scope` | One of [what agreement leaves out](#what-agreement-leaves-out) |

**Each ledger has a settings header**, written by the run and checked at the start of the next, which fails if any
differs from the approved one: the server's banner (`v$version`, `@@VERSION`) and image digest; `COMPATIBILITY_LEVEL`;
the server's and database's collation; `READ_COMMITTED_SNAPSHOT`; NLS parameters read back from
`nls_session_parameters`; `@@OPTIONS` after connect; the JVM's locale and zone; the driver and its version; H2's
version; the version of the comparison rules; and the run's id.

**Keeping claims honest:**

* Images are pinned by digest in [`gradle/libs.versions.toml`](../gradle/libs.versions.toml), so a moved tag can't
  re-base every claim.
* `./gradlew check`, which runs without databases, verifies that each `agrees` names cases that exist with the hashes
  recorded; a changed or missing case turns its aspect back to `unproven` until the next run.
* A change to the comparison rules invalidates the ledger: it is re-measured, never re-approved by hand.
* Claims are measured on both pinned H2 versions (2.5.252, and 2.1.214 for Java 8 applications). An application
  carrying another H2 gets none; whether the loop should run its own H2 in a class loader of its own instead is an
  open question.
* A statement touched by a project's rule (the SQL record names each rule and its layer) marks the aspects it touches
  `unproven here` in the verdict.
* Sybase's ledger has no `agrees` state at all, so no page can show a Sybase figure beside Oracle's.

Approved with `-PapproveDialectContracts`, like the existing ledgers. **Coverage** is reported per area, with its
denominator, beside the aspects every statement touches without naming them (bind typing, nulls, collation, time
zone, update counts), never as one figure. Publishing claims on [what H2 does in each database's dialect](database-dialects.md)
waits for the licence question and a trial that wants it.

## The real-database layer

A fourth layer of `dialect-contracts`, after layer 2 (ledgers on H2) and layer 3 (H2's schema against a recorded real
Postgres's). An engine interface, `RealDatabase`, gives connections; H2 in a dialect and HSQLDB in a mode are engines
too, so the same comparison measures them, as
[the engine is chosen by measuring each on the same corpora](decisions/0036-the-engine-that-stands-in-for-a-database-is-chosen-by-measuring-each-on-the-same-corpora-h2-until-another-measures-better.md)
proposes.

| Dialect | Targets | Isolation |
|---|---|---|
| Oracle | `gvenzl/oracle-xe:21-slim-faststart` as the baseline nearest 19c, and `gvenzl/oracle-free:23-slim-faststart` to see what 23ai changed, through `testcontainers-oracle-xe` and `testcontainers-oracle-free`. Every Oracle Free tag has amd64 and arm64 builds, so maintainers on Apple silicon run it locally. The stand-in reports the version its claims were measured on unless the system's settings name another | A user (schema) per batch, dropped with `DROP USER ... CASCADE`; cases that leave no state inside a rolled-back transaction; DDL cases in a fresh schema. A new pluggable database per case would take minutes |
| SQL Server | `mcr.microsoft.com/mssql/server:2019-latest` pinned by digest, through `testcontainers-mssqlserver`, its test database's `COMPATIBILITY_LEVEL` set to the claimed version and recorded. x86-64 only: maintainers on Apple silicon use CI | A schema per batch; cases in rolled-back transactions, which SQL Server's DDL allows |
| Postgres | Zonky's embedded Postgres, as `RealPostgres` already is | A database per case, as today |
| Sybase | **None used.** Community images exist (`datagrip/sybase`, ASE 15.7 and 16.0, pushed by JetBrains for its own tests; `nguoianphu/docker-sybase`, stating ASE 16.0 Developer Edition). Their right to redistribute SAP's binaries is doubtful and they are unmaintained, so this repo's public CI doesn't pull them | A team with a licensed server names it by URL |
| Any | `-PrealDatabaseUrl` and a credentials file outside the repository | For a company checking its own rules on its own licensed server; results stay in its build |

**Sybase, plainly:** its cases run on H2 and say only "H2 compiles it after the Sybase rules", a claim about the
stand-in, not about Sybase. SAP's documentation examples and scripts known to run on ASE (Quartz's, Spring Batch's)
check its rules. Running them on the SQL Server container may be used to pick which differences to look at first,
labelled so, never as a claim.

**Testcontainers** 2.0.5: class version 52, so Java 8 (read); its modules are now `testcontainers-<name>`, with JUnit
4 support removed. 2.x is needed anyway: Docker Engine 29 raised its minimum API version to 1.44. ojdbc and mssql-jdbc
come from Maven Central.

**Licences of what is pulled:**

| Image | Terms | May CI pull it? | May its answers be committed? |
|---|---|---|---|
| `gvenzl/oracle-free`, `gvenzl/oracle-xe` | Build scripts Apache 2.0; the database under Oracle's Free Use Terms (Free), or the older XE licence (XE 21 and 18), which forbids disclosing "results of any program benchmark tests without our prior consent" | Yes, for testing; the Free Use Terms' own page refuses automated fetches, so a maintainer reads it | Unclear |
| `mcr.microsoft.com/mssql/server` | `ACCEPT_EULA=Y`; Developer edition for non-production use; the engine's terms on publishing results not yet read in full | Yes, for testing | Unclear |
| Zonky's Postgres | The PostgreSQL licence | Yes | Yes |

So the layer **compares live and commits no recorded answers** from Oracle or SQL Server: only our ledger and
differences, each naming a case, a level and what H2 gave, the real answer only as an error code or "rows differ".
Full answers stay in the CI run's artifacts, kept a short time.

**Under the agent.** Testcontainers talks to the Docker socket, which
[container engines' sockets are refused unless allowed](decisions/0027-connections-to-other-programs-on-the-machine-are-allowed-and-reported-and-container-engines-sockets-are-refused-unless-allowed.md)
covers, then to the containers' ports on this machine, which are allowed and reported. Allowing the socket gives that
JVM a route to anything, so the comparison runs in a task and JVM of its own,
`./gradlew :dialect-contracts:compareWithRealDatabases`, never beside airgapped tests. The task sets
`-Duser.language=en -Duser.country=US -Duser.timezone=UTC`, `TESTCONTAINERS_RYUK_DISABLED=false` and image
substitution explicitly, so a maintainer's `~/.testcontainers.properties` can't change the run.

**In CI.** One job per database on `ubuntu-latest` (4 CPUs, 16 GB; Oracle Free is limited to 2 CPU threads and 2 GB,
SQL Server needs 2 GB), run on a change to `dialects/`, `dialect-contracts/` or `gradle/libs.versions.toml` (H2's,
the drivers' and the images' versions), nightly, and before a release. It logs in to Docker Hub, gives Oracle's start
three minutes and SQL Server's one, retries a start once and never a case, and fails as "no comparison" without
writing the ledger when a start fails. Each corpus's time is measured in the first increment before any budget is
promised.

**Beyond statements:**

* **Stubs:** recording a real procedure in the container, turning it into a stub mechanically, replaying it on the
  stand-in and comparing: [checking the stub engine](stored-procedure-stubs-plan.md#checking-the-stub-engine).
* **The transaction model:** scripts run on the container and on H2, Hermitage-style:
  [checking the model](transaction-behaviour-plan.md#checking-the-model).
* **The examples:** each example's container gets its real vendor script and seed data, named in the example; its
  behaviours are approved on the real database, then the stand-in compared with them.

## From a difference to a rule or a known difference

Every difference ends in one of three places, in the same commit as its case:

1. **A rule and its case,** if a rule can make H2 give the real answer without changing any other statement's
   meaning, with a `!leaves-alone` case beside it.
2. **An approved known difference** in `differences.txt`, with its kind and reason (Oracle's integer division needs
   types; `DATETIME`'s rounding).
3. **Out of scope,** named.

A project accepting a statement H2 can't run uses [the stand-in ladder](decisions/0034-a-database-gets-the-first-stand-in-on-a-ladder-whose-check-passes-h2-flipped-to-its-dialect-first.md)'s
existing mechanism, a line in that folder's `skips.txt` with its reason; no second mechanism is added.

## What agreement leaves out

| Left out | Why |
|---|---|
| Timing under concurrency: lock waits, timeouts, deadlock victims | Scheduling, and H2's locking isn't the vendors'. Scripts compare what is visible at quiescent points; "would block" is recorded on the real side, never compared |
| Performance, plans, hints, statistics | The stand-in is for behaviour, not speed |
| The code inside procedures, functions, triggers and packages | Stubbed: [stubbing stored procedures](stored-procedure-stubs-plan.md) |
| Physical storage, tablespaces, partitions | Stripped by rules |
| Roles, grants, auditing | Users exist only as schemas |
| Settings other than the profiles measured | Each profile (UTC and a daylight-saving zone; case-insensitive then case-sensitive collation) is part of the claim; others are added when a trial needs them |
| Database links, replication, XA (two-phase commit across systems) and its recovery, application servers | Not stood in for: H2 isn't on a server's loader, and the loop doesn't launch the server |
| Error messages beyond the vendor's prefix; `catch (SQLServerException e)` and `getSQLServerError()` | Codes and classes compared; the vendor's own class can't be made without its driver |
| The vendors' drivers on the wire | The stand-in answers above the driver, so a driver's connect-time SQL never reaches it |

## Recognising a connection

**One reader of database addresses**, in `dialects.urls`, replacing the agent's `JdbcUrls` and the loop's
`JdbcAddresses`. It is **ported from OpenTelemetry's Java instrumentation** (`OracleUrlParser`, `MssqlUrlParser`,
`JtdsUrlParser`; Apache 2.0, read), with a NOTICE line, split to fit the size limits and without its logging. Its
test URLs, about 70 for Oracle, SQL Server and jTDS, come with it into `dialects/src/test/resources/urls/`, each with
the host, port and name it gives. Added: jConnect's form, `jdbc:jtds:sybase:` with port 7100, and the old forms below.

| Driver | Forms | Usual port |
|---|---|---|
| Oracle thin and OCI | `@host:port:SID`; `@//host:port/service`; EZConnect with `?key=value`; a TNS descriptor with several addresses; `@ldap://...`; `user/password@...`, the password removed as [the redirect decision](decisions/0032-under-the-local-start-loop-a-jdbc-connection-to-a-systems-host-goes-to-its-stand-in-however-the-url-was-built.md) requires; `@alias` from `tnsnames.ora`, named by the system's settings as `tns:<alias>` | 1521 |
| Microsoft, `com.microsoft.sqlserver.jdbc.SQLServerDriver` | `jdbc:sqlserver://host[\instance][:port][;databaseName=db]`; `serverName`, `portNumber`, `instanceName` properties | 1433 |
| Microsoft's SQL Server 2000 and 2005 driver | `jdbc:microsoft:sqlserver://host:1433;DatabaseName=db` | 1433 |
| DataDirect, WebLogic | `jdbc:datadirect:sqlserver:`, `jdbc:weblogic:sqlserver:`, `jdbc:datadirect:sybase:` | |
| jTDS | `jdbc:jtds:sqlserver://...`, `jdbc:jtds:sybase://...` | 1433; 7100 |
| jConnect, `com.sybase.jdbc4.jdbc.SybDriver` (and `jdbc3`, `jdbc2`) | `jdbc:sybase:Tds:host:port[/db]` | 5000 or 4100; too common to mean Sybase alone, so recognised by scheme or named (`"dialect": "sybase"`) |

The redirect line (`RedirectLines`, `DialectStandIns.lineFor`) changes in the same step to name the system and an
address token (`tns:alias`, `host\instance`), since `<host> <port> <dialect>` can't carry them.

**Connections without a URL.** The only entry today is `JdbcRedirects.connect(driver, url, info)`. Vendors'
`DataSource` classes configured by setters (`setServerName`, `setPortNumber`) may build no URL, and
`getXAConnection` and `getPooledConnection` return types the proxy doesn't wrap. The first step's probe finds, for
ojdbc11, mssql-jdbc and jTDS from Maven Central and a test driver in a `com.sybase` package, through `DriverManager`,
`DataSource`, `ConnectionPoolDataSource` and `XADataSource`, whether the driver's `connect` is reached and which
loader loaded it. Where it isn't, `JdbcRedirects` gains a second entry, `connect(host, port, database, loader)`, called
by a hook that reads the bean's properties. The list of each vendor's XA data source class comes from Spring Boot's
`DatabaseDriver` (Apache 2.0). XA and application servers are out of scope until a trial needs them.

## Each dialect

Each is a folder of rules under `dialects/src/main/resources/.../<dialect>/`. The first rules come from the probes,
the corpora and a trial; the research's catalogues are the queue, not a promise.

| | Oracle (`oracle`) | SQL Server (`sqlserver`) | Sybase (`sybase`) |
|---|---|---|---|
| H2's mode | `MODE=Oracle;DEFAULT_NULL_ORDERING=HIGH` | `MODE=MSSQLServer;DATABASE_TO_UPPER=FALSE;CASE_INSENSITIVE_IDENTIFIERS=TRUE` | As SQL Server's |
| Named settings | `version` | `version`; `ignore_case` (on, as most installations; `IGNORECASE=TRUE` changes only `VARCHAR` columns made after it) | `version`; `ignore_case` (off); `ddl_in_tran`; `chained`; `ansinull`; `string_rtruncation` |
| Reported product and version | `Oracle`, a banner of the real shape, from `version` | `Microsoft SQL Server`, `15.00.xxxx` from `version`; driver name as the application's driver gives it (`Microsoft JDBC Driver 12.4 for SQL Server`) | `Adaptive Server Enterprise`, from `version`; jTDS's service pack in the minor version, as Hibernate unpacks it |
| Schemas | The connecting user's own schema, made on first connect and set per session; `SET CURRENT_SCHEMA` to `SET SCHEMA` | `dbo`, made and the default; `db.schema.t` to an H2 schema `db_schema`; `USE db` to `SET SCHEMA`, never skipped | As SQL Server's |
| Start-up queries the pack answers | `database_properties` (`MAX_STRING_SIZE`), `SYS_CONTEXT('USERENV', ...)`, `v$version` | `sys.databases(name, compatibility_level)` and `DB_NAME()`: Hibernate 6.6 and later rethrow this query's failure, so start-up fails without it; its answer, built from `version`, *is* Hibernate's dialect version | `@@options`, `@@maxpagesize` |
| Pack, first entries | `user_tables`, `all_tab_columns`, `user_sequences`, `user_constraints`; `TO_NUMBER`, `MONTHS_BETWEEN`, `NEXT_DAY`, ported from HSQLDB's implementations (BSD-style) with attribution | `DATEPART`, `DATENAME`, `EOMONTH`, `SYSDATETIME`, `GETUTCDATE`, `IIF`, `STUFF`, `REPLICATE`, `OBJECT_ID`; `sys.tables`, `sys.columns` | Domains `unichar`, `univarchar`, `unitext`, `sysname`, `bigdatetime`; `char_length`, `str_replace`, `datalength`; `sysobjects`, `syscolumns` |
| Rewrites, first entries | Strip storage clauses; `CASCADE CONSTRAINTS` to `CASCADE`; `NOORDER`, `NOKEEP`, `NOSCALE`, `GLOBAL`, `SESSION` off sequences; `NUMBER(*,0)` to `NUMBER(38,0)`; column type `LONG` to `CLOB` (H2 reads `LONG` as `BIGINT`), `LONG RAW` left alone; global temporary tables to `LOCAL TEMPORARY ... TRANSACTIONAL`, made per session (H2's temporary tables are shared by default); `ROWID` to `_ROWID_`; `CONNECT BY LEVEL <= n` alone to `SYSTEM_RANGE` | Strip `ON [PRIMARY]`, `CLUSTERED`, `WITH (PAD_INDEX ...)`, bare `(NOLOCK)`, `OPTION (...)`; `@@IDENTITY` to `SCOPE_IDENTITY()`; the `OBJECT_ID` guards to `IF [NOT] EXISTS`; `#t` to `LOCAL TEMPORARY ... TRANSACTIONAL`; `OUTPUT INSERTED.x` to `SELECT x FROM FINAL TABLE (INSERT ...)`; `FOR XML PATH('')` aggregation to `LISTAGG` | SQL Server's, plus `numeric(p,0) identity`; `= NULL` to `IS NULL` where `ansinull` is off; strip `holdlock`, `noholdlock`, `readpast`, `lock datarows` |
| Skips, first entries | `ALTER SESSION SET NLS_...`, `PURGE RECYCLEBIN`, `ANALYZE`, `GRANT`; PL/SQL triggers, the sequence default put on the column | `SET NOCOUNT`, `SET ANSI_...`, `GRANT`, each anchored at the start of one statement of a split batch, never found anywhere in a batch | `set textsize`, `set quoted_identifier`, `set clientname`, when the application or its pool sends them (a driver's own connect-time SQL never reaches the stand-in) |
| Taken before H2 | Procedure calls and anonymous blocks with a stub | `BEGIN [TRAN]`, `COMMIT [TRAN] [name]`, `ROLLBACK [TRAN] [name]`, `SAVE TRAN`, `@@TRANCOUNT` (H2 parses `BEGIN`, and reads `COMMIT TRANSACTION x` as its own two-phase commit); `SET IDENTITY_INSERT`, remembered per table (explicit ids refused with 544 when off; on `OFF`, the identity restarted past the largest); `SET XACT_ABORT`; `EXEC` and `{call}` with a stub | The same; `set chained` (226 inside a transaction); `SET ROWCOUNT n`, applied to later queries |
| Batches | | One `execute` may carry `SET NOCOUNT ON; INSERT ...; SELECT SCOPE_IDENTITY()`: split on the lexer's tokens and answered as one stream of results and counts. `IF`, `DECLARE` and `@var` batches refused by name, with a verdict line, until a trial shows a shape worth a rule | As SQL Server's |
| Lexer | `'...'`; `q'[...]'` with any delimiter; `N'...'`; `"names"`; block comments **not** nested; a PL/SQL block kept whole; `/` alone on a line. Flyway's `OracleParser` (Apache 2.0) the reference, its cases copied with attribution | `[names]` with `]]`; `N'...'`; `0x`; `@variables`; `#temp`; nested block comments; `GO` alone on a line, matched as Flyway's `SQLServerParser` does | As SQL Server's; `"..."` a string when `quoted_identifier` is off |
| Known gaps until a parse rule | `(+)`; `CONNECT BY` beyond the row generator; `INSERT ALL`; `MERGE`'s `DELETE WHERE` | `APPLY` (H2 has no `LATERAL`, so only a one-column, one-row shape could become a subquery); `SELECT ... INTO`; `MERGE ... BY SOURCE`; `CONVERT` with a style (pack function); `SUBSTRING` with a start below 1, which H2 counts from the end in every mode; `LEN` of a `VARCHAR` with trailing spaces | `*=` and `=*` (gone from SQL Server, so never compared); `SELECT ... INTO` |

`NoOps`' aggregate list and constraint naming become per-dialect data: `names_constraints=false` for Oracle and SQL
Server, whose generated names can't be predicted.

**Parse rules** wait for a trial that needs one. Then: JSqlParser in the parsing jar above, 4.9 the last on Java 8 so
the jar works for Java 8 applications too; `(+)` first, after SQLGlot's `eliminate_join_marks` (MIT) and
JSQLTranspiler's visitor structure (Apache 2.0). No open converter for `CONNECT BY`, `*=` or `SET ROWCOUNT` was found.

## Translating errors

Spring, Hibernate and old code choose by vendor code, SQL state and exception class, and all three come from the
**driver**: ojdbc throws `java.sql` subclasses (`SQLIntegrityConstraintViolationException` for ORA-00001, to confirm
per code); mssql-jdbc throws only `SQLServerException`, a final direct subclass of `SQLException`, with SQL states
from its own `generateStateCode` (8152 `22001`; 515, 547, 2601, 2627 `23000`; 208 `S0002`; 1205 `40001`; any other
`S` and the server's state, such as `S0001`); jTDS and jConnect throw plain `SQLException` with states of their own.
A stand-in keeping H2's subclass and a `42xxx` state would make Spring raise `BadSqlGrammarException` where SQL Server
gives `UncategorizedSQLException`, and fire a `catch (SQLIntegrityConstraintViolationException e)` that never fires in
production.

So each line of `errors.txt` gives the vendor code, and, per driver, the SQL state and the `java.sql` class:

```
# H2's code [when <pattern on H2's message>] => <vendor code> [<message prefix>]
#   <driver> <SQL state> <java.sql class>
23505 => 1 ORA-00001:
  ojdbc 23000 SQLIntegrityConstraintViolationException
```

**Where it runs:** only at the outermost edge, after `ListenedCall`, with H2's exception as the cause. `[on <code>]`
rules, the SQL record and `StatementCheck` all key on H2's codes, so they read H2's code from the cause; the record
keeps both (`h2_code`, `vendor_code`), and its schema gains the field in the same step. The exception is made
reflectively through the application's loader. The driver is the one `SqlDialects` already knows. A
`BatchUpdateException`'s counts are kept. An H2 code with no line is left as it is and counted in the report.

**Sources, and the first table.** SQL Server's codes and severities come from Babelfish's `error_mapping.txt`
(Apache 2.0): about 170 lines from a Postgres SQL state (the same standard states H2 uses) and a message pattern to a
Transact-SQL number and severity, so it maps onto H2 almost line for line, and is the starting point for Sybase's
shared numbers. mssql-jdbc's state table is copied with attribution (MIT). Oracle's and Sybase's codes come from
Spring's `sql-error-codes.xml`. In `dialect-contracts`, Spring's `SQLErrorCodeSQLExceptionTranslator` and Hibernate's
dialects serve as test oracles: the stand-in's exception and the container's must translate to the same class. Each
line is shipped only once it agrees on the container.

| H2 | Meaning | Oracle | SQL Server | Sybase |
|---|---|---|---|---|
| 23505 | Duplicate key | 1 | 2627, or 2601 for a unique index (from the violated object's kind) | 2601 |
| 23502 | Null into a not-null column | 1400 on insert, 1407 on update | 515 | 233 |
| 23506 | Parent row missing | 2291 | 547 | 546 |
| 23503 | Child rows exist | 2292 | 547 | 547 |
| 23513 | Check constraint | 2290 | 547 | 548 |
| 22001 | Value too long | 12899 | 8152, or 2628 at compatibility level 150 and later with verbose truncation (to confirm on the container; mssql-jdbc then gives an `S000x` state) | None: silent truncation by default |
| 22003 | Numeric overflow | 1438 | 8115 | to find |
| 22018 | Conversion | 1722 (number); 1858, 1861 (date) | 245, 8114, 241 | 249, 257 |
| 22012 | Division by zero | 1476 | 8134 | 3607 |
| 42101 | Table already exists | 955 | 2714 | 2714 |
| 42102 | Table not found | 942 | 208 | 208 |
| 42122 | Column not found | 904 | 207 | 207 |
| 42000, 42001 | Syntax error | 900 and others, by where parsing stops | 102 | 102 |
| 40001 | Deadlock | 60 | 1205 | 1205 |
| 50200 | Lock timeout | 54 for `NOWAIT` (Oracle has no timeout for plain DML) | 1222 | 12205 |
| 90131 | Concurrent update under serializable | 8177 | | |

The severity column also feeds [the transaction model's error classes](transaction-behaviour-plan.md#error-classes).

## Corpora and end-to-end subjects

Layer 2 and the real-database layer replay each corpus through the flipper. Scripts are split by Liquibase 4.x's
`StringUtil.processMultiLineSQL` (already a dependency of `dialect-contracts`, respecting quotes and comments, with an
end delimiter such as `\nGO` or `\n/`). Liquibase is **pinned below 5.0** in the version catalog with a note: 5.x is
under the Functional Source License (5.0.4's POM, read), which isn't open source. Flyway 9.22.3's parsers (Apache
2.0, Java 8) are the fallback where PL/SQL blocks defeat it.

| Corpus | Coordinates or source, licence | Oracle | SQL Server | Sybase |
|---|---|---|---|---|
| Spring Batch | `org.springframework.batch:spring-batch-core` (pinned), Apache 2.0 | Yes | Yes | Yes |
| Quartz | `org.quartz-scheduler:quartz` (pinned), Apache 2.0 | Yes | Yes, `GO` | Yes, `go` |
| Spring Integration JDBC | `org.springframework.integration:spring-integration-jdbc:6.4.0`, Apache 2.0 | Yes | Yes | Yes |
| Spring Session JDBC | `org.springframework.session:spring-session-jdbc:3.4.0`, Apache 2.0 | Yes, a PL/SQL drop block | Yes | Yes |
| Spring Security ACL | `org.springframework.security:spring-security-acl:6.4.0`, Apache 2.0 | Yes, four triggers | Yes | |
| Keycloak's changelogs | `org.keycloak:keycloak-model-jpa:26.0.0`, Apache 2.0 | Yes | Yes | Yes |
| Camunda 7, Flowable, Activiti | Apache 2.0 | Large | Large | |
| Openfire's scripts | GitHub, Apache 2.0, copied with licence and notice | Yes | Yes | Yes |
| Oracle's HR schema | GitHub, MIT | Tables, sequences, two procedures, two triggers | | |
| WideWorldImporters | GitHub, MIT | | 122 procedures | |
| utPLSQL's and tSQLt's tests | GitHub, Apache 2.0 | Packages | Procedures | |
| Babelfish's JDBC tests, IvorySQL's Oracle tests | GitHub, Apache 2.0, chosen cases with sources | | Statements, procedures, transactions | Statements |

iDempiere's PL/SQL is GPL: for a trial, never copied in. Sybase has no procedure corpus; `pubs` stands nearest.

| Example | Licence | Shows |
|---|---|---|
| Openfire, on each of its three scripts | Apache 2.0 | Plain JDBC on all three, through jTDS, mssql-jdbc and ojdbc; whether its Sybase support still works is to confirm |
| Oracle's HRWebApp with the HR schema | Apache 2.0, MIT | An anonymous block calling a package function that returns a `REF CURSOR` |
| Guacamole's JDBC authentication | Apache 2.0 | MyBatis on SQL Server |
| A small Spring application of our own over WideWorldImporters' `WebApi` procedures | Ours | `SimpleJdbcCall` with metadata, several results and return status |

## Ground truth without the real database

For Sybase, and before the layer exists, second-hand truth is labelled so and counts only towards the stand-in's own
checks: vendor examples that state their answer; Babelfish's and IvorySQL's expected outputs (those engines' answers,
approved by people); SQLGlot's fixtures; orafce's expected files ("verified on Oracle 10g", by its own account).
SQLite's sqllogictest carries `skipif` and `onlyif` per engine and is said to have been checked on SQL Server; if its
cross-engine checking and public-domain status are confirmed, its SQL Server files become committed ground truth for
the operators and expressions areas with no vendor-licence question (Java runner `net.hydromatic:sql-logic-test`,
MIT). Agreement among emulators (H2, HSQLDB, IvorySQL, Babelfish) only orders what a person looks at first.

## What is reused, and what is built

| Component | Choice | Licence, Java, where |
|---|---|---|
| The engine | **Reuse H2**; HSQLDB measured as an engine in the same layer | MPL 2.0 or EPL 1.0; BSD-style |
| Case format, runner, live comparison | **Reuse Quidem** in `dialect-contracts`; build the custom commands and the value rules (extending `Values`) | Apache 2.0, Java 8, `net.hydromatic:quidem:0.12` |
| Probes | **Copy** H2's `compatibility.sql` and mode scripts as the start; write as JUnit tests | MPL 2.0 or EPL 1.0, headers kept |
| Address reading | **Port** OpenTelemetry's three URL parsers and their test URLs; Spring Boot's `DatabaseDriver` for XA class names | Apache 2.0, Java 8 |
| Script splitting | **Reuse** Liquibase 4.x's splitter (pinned below 5.0); Flyway 9.22.3 as fallback | Apache 2.0, Java 8 |
| Lexers | **Build**; **borrow** Flyway's `OracleParser` and `SQLServerParser` rules and cases | Apache 2.0 |
| Error translation | **Copy data**: Babelfish's `error_mapping.txt` (SQL Server, Sybase's start), mssql-jdbc's state table, Spring's `sql-error-codes.xml` (Oracle, Sybase); **reuse** Spring's and Hibernate's translators as test oracles; **build** the translator | Apache 2.0, MIT |
| Aspect names for SQL Server and Sybase | **Copy** Babelfish Compass's `BabelfishFeatures.cfg` section names | Apache 2.0 |
| Missing functions | **Copy** HSQLDB's `MONTHS_BETWEEN`, `NEXT_DAY`, `TO_NUMBER` with attribution; **build** the simple Transact-SQL ones; orafce's expected files as cases | BSD-style |
| Parse rules, when a trial needs one | **Reuse** JSqlParser 4.9 in an isolated jar; **borrow** SQLGlot's `eliminate_join_marks` and JSQLTranspiler's structure | Apache 2.0; MIT |
| Procedure answers | **Copy** Mockrunner's result-stream handling, file by file after checking each header; **borrow** jOOQ's `MockFileDatabase` format: [stubbing stored procedures](stored-procedure-stubs-plan.md) | Mockrunner License (Apache 1.1-style), Java 8 |
| Recording answers | **Reuse** the JDK's `CachedRowSet` | The JDK |
| Transaction model | **Build**; **copy** Hermitage's cases with attribution; Babelfish's severities as error classes | CC BY 4.0; Apache 2.0 |
| Real databases in CI | **Reuse Testcontainers 2.0.5**: `testcontainers-oracle-free`, `testcontainers-oracle-xe`, `testcontainers-mssqlserver` | MIT, Java 8 |
| The claims ledger | **Build**, extending `Ledger` | |
| Differential generation, when a trial needs it | **Copy** SQLancer's H2 provider (MIT, on Maven Central as `com.sqlancer:sqlancer:2.0.0`); jqwik or a small delta-debugging shrinker | MIT; EPL 2.0, Java 8 |

## Extending the conformance layer

For now, two layers: shipped (in `dialects`) and the project's (`testing/airgap-dialects/<dialect>/`), both data,
each rule with its case. The add-a-dialect-rule skill writes a project rule in the shipped layout, ready to share
back. Company packs fetched by coordinates, stable rule ids with override by id, Java function libraries from a
project, and a declining callback found through `ServiceLoader` wait for a trial that needs one; so rule ids aren't
imposed on every rule now.

## Security

The flip runs inside the application's JVM. H2 can run Java (`CREATE ALIAS`), read files and URLs (`RUNSCRIPT FROM`,
`LINK`), and before 2.1.210 ran a script named in its URL ([CVE-2022-23221](https://nvd.nist.gov/vuln/detail/CVE-2022-23221)).

* **No Java source in packs.** `CREATE ALIAS ... AS` is refused when a pack is read; only `FOR 'class.method'` naming
  the functions jar's packages. `SETVAL` moves there; the add-a-dialect-rule skill stops suggesting source.
* **The application is not H2's administrator.** `H2StandIns` connects first as an administrator of its own (a random
  password held in `H2StandIns`), packs, and makes each application user on first connect, owning its own schema, so
  its SQL or a rule's output can't run `CREATE ALIAS`, `RUNSCRIPT` or `LINK`. Lookups run on the administrator's
  connection. The rights a non-administrator needs for Hibernate's, Liquibase's and Flyway's DDL are settled by probe.
  The set of packed databases is keyed by database and user, not by URL alone.
* **Rules can't add code.** A rule whose output contains `CREATE ALIAS`, `RUNSCRIPT`, `LINK`, a call of an alias or a
  JNDI name is refused when read and when it fires.
* **No raw URL settings.** A project changes only named settings, each a plain word or number.
* **H2 at 2.1.210 or later,** or refused, saying why.
* **Never a console or a server;** stubs are data ([safety](stored-procedure-stubs-plan.md#safety)).
* **The comparison's credentials** are made per run, never committed; Docker's socket is allowed only in its own task.

## Steps

Each step ends with `./gradlew check` passing and is recorded in the backlog. Code in `agent`, `dialects`, `shared`
and `local-start` uses Java 8's APIs only; on the agent's hook path, and wherever a loop's body throws a checked
exception, leaves early, keeps a running value or only appends to a `StringBuilder`, it is a for-each loop.

**1. The de-risking week.**
* The driver and `DataSource` probe, in `agentTest` on JDK 8 and 21 ([above](#recognising-a-connection)): it decides
  whether `DataSource`s are a day's work or a fortnight's.
* H2 fact probes as JUnit tests over both pinned H2 versions, with minimal `oracle/` and `sqlserver/`
  `dialect.properties`. First the four that change the design: an alias on a bootstrap-loaded class taking
  `java.sql.Connection` on JDK 11; a non-administrator's DDL; a multi-statement `execute`; `LIMIT` against
  `FETCH FIRST` in each mode. Then [the rest](#facts-the-probes-must-settle).
* [The three bug fixes](#three-existing-bugs-fixed-first), each with a case.
* [The package split](#package-layout), and `RuleFiles` as a map of readers.

**2. An Oracle application starts, end to end.**
* The address reader in `dialects.urls`, used by the agent and the loop; the redirect line's new form; `SqlDialects`
  by URL.
* Oracle's lexer with `.lex` cases, `Strings` by lexer, corpus splitting by Liquibase 4.x, `Replay` by dialect.
* Metadata with the `version` setting; the start-up queries in the pack.
* The administrator split with per-user schemas; the functions jar on the start's class path.
* Oracle's rules from Spring Batch's, Quartz's and Spring Session's scripts through layer 2; then a trial application.

**3. The first real-database increment.** Oracle only; one area, **nulls, empty strings and string functions**:
`''` as null, `NVL`, `NVL2`, `COALESCE`, `||` with nulls, `SUBSTR` (negative and out-of-range starts), `INSTR` with
four arguments, `LENGTH('')`, `TRIM`, `LPAD`, `RPAD`, `UPPER` and `LOWER` on non-ASCII text. About 20 aspects with
their input classes, about 60 Quidem cases, including statements Oracle rejects. On `oracle-free` 23 and `oracle-xe`
21, through ojdbc11; one user per batch; the settings header; the claims ledger with case hashes checked by `check`;
`compareWithRealDatabases` in its own JVM; one CI job. It settles the isolation unit, the settings header, the version
question and the time per case for one area before anything else queues behind them, and the two ledgers' differences
show at once how much the target version matters. Optionally, a half-day pass of the same comparison over Zonky's
Postgres as a shakedown without Docker.

Then the increment grows: errors and constraints with ojdbc6 and ojdbc11; the corpora at "same error"; dates in UTC
and in a daylight-saving zone; recorded statements from trials.

**4. SQL Server.** Its lexer; the batch splitter and result stream; `USE` and three-part names; transaction
statements taken before H2, with the count and autocommit kept by the stand-in
([the transaction plan](transaction-behaviour-plan.md#following-transact-sql-from-the-start)); `IDENTITY_INSERT`;
`sys.databases`; its rules from the corpora; a trial (Guacamole). The first increment's area on SQL Server 2019 with
`COMPATIBILITY_LEVEL` set, through mssql-jdbc and jTDS, with collation as a second settings profile (case-insensitive,
then case-sensitive).

**5. Error translation,** at the outer edge, both codes in the record, per driver, each line agreeing on the
containers. PIT (mutation testing) is added to `dialects` here, with its own task and CI step, as
[mutation testing runs in a task and a CI step of its own](decisions/0037-mutation-testing-runs-in-a-task-and-a-ci-step-of-its-own-not-in-check.md)
has it, since this is the first code there that decides.

**6. Stubs, in slices,** as [stubbing stored procedures](stored-procedure-stubs-plan.md#steps) orders them.

**7. The transaction model,** report only, SQL Server then Oracle, as
[the transaction behaviour plan](transaction-behaviour-plan.md#steps) orders it.

**8. Sybase,** on H2's MSSQLServer mode, with its stand-in-only claims.

**Waiting for a trial:** parse rules; the generator (nightly only, its differences grouped by signature, the aspects
touched, level and pair of outcomes, so one root cause is one group); publishing the claims, after the licence answer;
XA and application servers; company packs, rule ids and callbacks; a full vendor inventory.

Each dialect step starts with its trial application named, as
[the dialect rules are published as Test Stand-Ins](decisions/0035-the-dialect-rules-are-published-as-test-stand-ins-a-library-of-their-own-once-schema-discovery-has-shaped-them-postgres-first.md)
asks: a dialect is added only when a trial needs one.

## Facts the probes must settle

Many of the research's open questions were settled by reading H2's and the drivers' source (see
[the research's settled facts](oracle-sql-server-and-sybase-research.md#settled-by-review)); a probe still confirms
each before a rule rests on it.

| Family | Probes |
|---|---|
| H2, both modes | Each switch of each mode; `LIMIT` and `FETCH FIRST`; `BEGIN`, `COMMIT TRANSACTION x` and `EXEC` in MSSQLServer mode; a multi-statement `execute`; `ON COMMIT DELETE ROWS` on local temporary tables; `SET SCHEMA` per session; `TO_CHAR`'s and `TO_DATE`'s format elements (`RR`, `FF`, `AM`, `TZH`); `TIMESTAMP + n` and `d1 - d2`; `LIKE ... ESCAPE ''`; `COMMENT ON`; `LISTAGG` |
| H2 itself | Rights a non-administrator needs for DDL, and to call the administrator's aliases; an alias with a `java.sql` parameter on a bootstrap-loaded class; `registerOutParameter` on its callable statements; `CHAR` padding |
| Drivers | Which entry points reach `connect`, per driver; the product names and versions jTDS reports; ojdbc's exception class and state per code; ojdbc's `close()` with uncommitted work (an old guide says it commits); `commit()` with autocommit on (ORA-17273, to confirm); isolation levels ojdbc refuses; `releaseSavepoint` on ojdbc; how mssql-jdbc and jTDS surface `PRINT` and `RAISERROR` |
| Frameworks | The start-up queries of Hibernate, Liquibase and Flyway, for each dialect and version; `getProcedureColumns` for overloaded package procedures |
| Real servers | Whether `VERBOSE_TRUNCATION_WARNINGS` is on in the 2019 container; `sp_stored_procedures`' `;1` suffix; `DBMS_TRANSACTION` granted to `PUBLIC` on Free and XE |
| Sybase, from SAP's manuals | `NULL + 'a'`, default sort order, datetime range, `raiserror`'s severities, whether `create table #t` is allowed in a transaction without `ddl in tran`; whether SAP still offers an ASE Developer Edition, and on what terms |

## Risks

* **The real database runs only in CI,** so a rule may fail on the container; a rule ships only once its aspect agrees.
* **The licence question** may forbid publishing; the ledger then stays a maintainers' tool.
* **Sybase never agrees with anything,** unless a licensed server is named by URL.
* **H2 upgrades** move many claims; each is re-measured, which is the point.
* **Applications with their own old H2** get no claims.
* **Triage cost:** one root cause shows in many cases; differences are grouped before a person sees them.

## Open questions

* Whether publishing "agrees with Oracle Database XE 21" is a benchmark result under either vendor's terms.
* Whether the loop should run its own H2 in a class loader of its own, so every application gets measured claims.
* Whether the claims are part of [Test Stand-Ins](decisions/0035-the-dialect-rules-are-published-as-test-stand-ins-a-library-of-their-own-once-schema-discovery-has-shaped-them-postgres-first.md)'s
  published compatibility report.
* Which settings profiles beyond the first two are worth measuring, and whether a project may add its own.
* Whether HSQLDB, measured in the same layer, should stand in for Oracle before Oracle's rules grow.
* Whether a company's run against its own licensed database may add to published claims.

## What review changed

Four reviews (whether the comparison shows what it claims, the architecture against the code, reuse, and database
semantics) changed this plan:

* **"Proven" became `agrees`**, defined over each aspect's input classes, with `some agreement` for thin evidence;
  "stand-in too permissive" is recorded; the two ladders of levels are separated.
* **Every claim is keyed** by the target's version and digest, a settings header checked each run, the driver, H2's
  version and the rule layers; Oracle is measured on XE 21 and Free 23, SQL Server on a pinned 2019 with its
  compatibility level; claims go stale visibly (case hashes, versioned comparison rules).
* **The inventory** became case folders with their paths as ids, and gained collation, trailing spaces, binding,
  assignment, large objects, batches, names, defaults, result metadata, connection calls and start-up queries.
* **Reuse:** Quidem for cases and live comparison; OpenTelemetry's URL parsers; Liquibase 4.x (pinned) for splitting;
  Babelfish's error mapping, mssql-jdbc's states and Compass's feature names; HSQLDB's and orafce's functions;
  Hermitage's cases; `CachedRowSet`; Testcontainers 2.0.5 on Java 8.
* **Architecture:** new code in sub-packages; compiled functions in a jar of their own; JSqlParser isolated and
  deferred; probes as JUnit tests; errors translated at the outer edge with both codes kept; three existing bugs fixed
  first; batches, schemas, `USE`, `DataSource`s and lexers planned where they were missing; `DataSource`s without a
  URL get a second redirect entry, XA and application servers stay out until a trial.
* **Semantics:** H2's own `BEGIN` and two-phase `COMMIT TRANSACTION x` intercepted; per-driver exception classes and
  SQL states; framework start-up queries answered by the pack instead of connect-time skips that never arrive; the
  reported version a setting; `LONG`, global temporary tables, `#t`, `APPLY`, `OUTPUT` and `(MAX)` corrected; the
  error table extended and corrected.
* **Order:** a de-risking week, then an Oracle application starting, then one real-database area, before SQL Server,
  errors, stubs, transactions and Sybase; the generator, parse rules, publishing, XA and extension points wait for a
  trial.
* **Rejected or changed from the reviews:** a separate aspects inventory with stable ids (path-as-id is enough until a
  public figure is wanted); a new database per case (a schema per batch); comparing errors only by SQL state class (the
  full state and `java.sql` class are compared instead, since the vendor's own class can't be made); the stand-in
  always reporting the measured version (it reports the system's `version` setting, the measured one by default, and
  says when they differ); a `.steps` format of our own (Quidem instead); a Postgres-first comparison as a gate (an
  optional shakedown only).
