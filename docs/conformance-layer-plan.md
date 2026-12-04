# Plan: the conformance layer for Oracle, SQL Server and Sybase

Draft, for the maintainers. How H2, flipped to the dialect of Oracle, Microsoft SQL Server or SAP Adaptive Server
Enterprise (here Sybase), stands in for that database under the local-start loop, so an old Java application that
uses one of them starts and is tested on a machine with no database; and how every claim the stand-in makes is
**proven against the real database**. The research behind it is in
[the Oracle, SQL Server and Sybase research](oracle-sql-server-and-sybase-research.md); what the flip does for Postgres
and MySQL today is in [what H2 does in each database's dialect](database-dialects.md); the ladder of stand-ins it
belongs to is in [the database stand-in plan](database-stand-in-plan.md). Two parts have plans of their own:
[stubbing stored procedures](stored-procedure-stubs-plan.md) and [the transaction behaviour plan](transaction-behaviour-plan.md).

## The criterion

**The stand-in claims an aspect of a database only when every case for that aspect gives the same outcome on H2 in
the dialect and on the real database.** Everything else is either a known difference, approved by a person with its
reason, or unproven. The claims are published, so a user reads exactly what is proven for their database, and what
isn't, before trusting a test that ran on the stand-in.

The real database runs in a container, through Testcontainers, for the maintainers and in continuous integration
(CI) only: GitHub Actions on Linux, which has Docker. Users' locked-down machines never need Docker, a container or a
real database; they get the stand-in and its published claims.
[It runs on JDK 8 and later, needing no administrator rights or containers](decisions/0005-it-runs-on-jdk-8-and-later-needing-no-administrator-rights-or-containers.md)
still holds for them.

"Every aspect" has limits, set out in [what "every aspect" leaves out](#what-every-aspect-leaves-out): timing under
concurrency, performance, query plans, and the bodies of stored procedures, which are stubbed rather than run.

## Where it starts

What exists, and what each piece needs for these databases:

| Piece | Today | Needed |
|---|---|---|
| [`Dialect`](../dialects/src/main/java/io/github/fiftieshousewife/airgap/dialects/Dialect.java), [`RuleFiles`](../dialects/src/main/java/io/github/fiftieshousewife/airgap/dialects/RuleFiles.java) | `dialect.properties`, `pack.sql`, `rewrites.txt`, `skips.txt`, built in then the project's | Three new folders; `errors.txt`; named settings a project may change; stable rule ids |
| [`Metadata`](../dialects/src/main/java/io/github/fiftieshousewife/airgap/dialects/Metadata.java) | Product name from the dialect; version fixed at Postgres's 16.0 | Version, major, minor and driver name per dialect; procedure metadata from stubs |
| [`StandInConnection`](../dialects/src/main/java/io/github/fiftieshousewife/airgap/dialects/StandInConnection.java), [`Statements`](../dialects/src/main/java/io/github/fiftieshousewife/airgap/dialects/Statements.java) | Skips, rewrites, rewrites after an H2 error, constraint naming | Error translation; calls answered by stubs; transaction statements followed; parse rules |
| [`H2StandIns`](../dialects/src/main/java/io/github/fiftieshousewife/airgap/dialects/H2StandIns.java) | Connects as the application's user, which makes it H2's administrator, then runs the pack | Pack as an administrator of its own; the application as a user without administrator rights |
| [`lexing`](../dialects/src/main/java/io/github/fiftieshousewife/airgap/dialects/lexing/LexerRules.java) | Postgres, MySQL and H2's literals | Oracle's `q'[...]'`, `N'...'`; brackets; `0x` literals; `@` variables; `GO` and `/` between batches |
| [`JdbcUrls`](../agent/src/main/java/io/github/fiftieshousewife/airgap/agent/jdbc/JdbcUrls.java) (agent), [`JdbcAddresses`](../local-start/src/main/java/io/github/fiftieshousewife/airgap/localstart/databases/JdbcAddresses.java) and [`Dialects`](../local-start/src/main/java/io/github/fiftieshousewife/airgap/localstart/settings/Dialects.java) (loop) | Two readers of `jdbc:<driver>://host:port/database`, Postgres and MySQL | One reader for every driver's forms, in `dialects` |
| [`SqlDialects`](../agent/src/main/java/io/github/fiftieshousewife/airgap/agent/jdbc/SqlDialects.java) | jTDS always SQL Server; no jConnect | jTDS by its URL; `com.sybase.` |
| [`CaseRunner`](../dialects/src/main/java/io/github/fiftieshousewife/airgap/dialects/CaseRunner.java), `.case` files | One statement, its rewrite, a query's first column | Several steps, JDBC calls, errors, a no-change kind and a known-gap kind |
| `dialect-contracts`: [`ScriptCorpus`](../dialect-contracts/src/main/java/io/github/fiftieshousewife/airgap/dialectcontracts/ScriptCorpus.java), `LiquibaseCorpus`, `Ledger`, `Snapshot`, `Differences`, [`RealPostgres`](../dialect-contracts/src/main/java/io/github/fiftieshousewife/airgap/dialectcontracts/RealPostgres.java) | Layer 2 (ledgers) and layer 3 (H2's schema against one recorded from a real Postgres) | Statements split by `GO` and `/`; type names per dialect; a fourth layer comparing live with real databases in containers |

## The aspects

An **aspect** is one thing an application can depend on the database doing: a function's answer to its edge cases,
what a unique violation raises, how many rows a batch reports. The inventory lists them for each dialect, organised
as the vendor's own reference is, so a reader can find any feature and see whether it is claimed. It is data, in
`dialect-contracts/aspects/<dialect>.txt`, one line an aspect, with a stable id (`functions/string/substr/negative-start`)
that never changes once written, as backlog keys never do.

| Area | Aspects, for example | Where its cases come from |
|---|---|---|
| Data types and literals | Each type's range, precision and scale; `NUMBER` with none; `DATE` holding a time; `DATETIME`'s rounding; `N'...'`, `q'[...]'`, `0x...`; `CHAR` padding | Vendor reference examples; the probe suite; the generator |
| Nulls and empty strings | Oracle's `''` as null; `NULL` in concatenation; Sybase's `= NULL` with `ansinull` off; nulls in unique indexes; null ordering | Probe suite; vendor examples |
| Operators and conversions | Integer division; `+` on text; comparisons of text with numbers; implicit conversions and the errors they raise | Generator; vendor examples |
| Built-in functions | Every function in the vendor's list, with edge cases: null, empty, negative, out of range, leap days, the ends of months; format models (`TO_CHAR`'s elements, `CONVERT`'s styles) under one fixed session language | Vendor examples; SQLGlot's and Babelfish's cases; generator |
| Expressions | `CASE`, `DECODE`, `IIF`, `COALESCE`'s laziness | Generator |
| Queries | Joins, `(+)`, `*=`, `APPLY`, grouping, window functions, set operators, paging in each form Hibernate writes, `CONNECT BY`, `WITH` | Corpora; framework strings; generator |
| Data changes | `INSERT`, `UPDATE`, `DELETE` and their update counts; `MERGE`; `RETURNING` and `OUTPUT`; `INSERT ALL`; `SELECT INTO` | Corpora; generator |
| Definitions | `CREATE`, `ALTER`, `DROP` of each object; the clauses stripped; catalog views and dictionary queries | Spring Batch's, Quartz's and the other corpora; vendor examples |
| Constraints | Each kind, and the error each raises when broken | Probe suite; generator |
| Sequences and identity | `NEXTVAL`, `CURRVAL`, `IDENTITY`, `SCOPE_IDENTITY`, `@@identity`, gaps after rollback | Probe suite |
| Transactions and isolation | What starts and ends one, DDL inside one, errors inside one, nesting, savepoints, isolation levels requested | [The transaction behaviour plan](transaction-behaviour-plan.md)'s scripts |
| Errors | Each error's vendor code, SQL state and exception class after translation | Probe suite; every failing generated statement |
| JDBC and the driver | Product name and version; `getGeneratedKeys`; batch update counts; result set types and scrolling; `getObject`'s Java class for each type; column labels' case; `getProcedureColumns`; warnings | Probe suite; framework start-ups |
| Procedure calls | Each call form, OUT parameters, cursors, several results, return status | [Stub cases](stored-procedure-stubs-plan.md) |

The inventory starts from the research's catalogues and from each vendor reference's table of contents (names of
features and functions are facts, copied as names only), and grows as the generator, a trial or a user finds an
aspect nobody listed.

## The levels

Each case is judged at levels, each including the one before. A case states the highest it is held to.

| Level | Means | Without the real database? |
|---|---|---|
| Lexes | The lexer reads it to its end and makes a shape | Yes |
| Compiles | H2, after the rules, prepares it | Yes |
| Runs | H2 runs it without an error the real database wouldn't give | Only that H2 runs it |
| Same rows | The same rows, compared by [the value rules](#comparing-values) | No |
| Same counts and keys | The same update counts, batch counts and generated keys | No |
| Same error | After translation, the same vendor code, SQL state class and exception class | No |
| Same transaction outcome | The same rows visible afterwards, in each session, after the same commits, rollbacks and errors | No |

Only the first two, and half the third, can be measured without the real database: that is why the real database is
the criterion, and why Sybase, which has none, claims only those.

## The cases

Four kinds of input, all run the same way on both engines:

1. **The probe suite.** Short cases, one for each fact the research left unconfirmed and one for each switch of H2's
   modes, so an H2 upgrade that changes a switch fails loudly. Written first, run against H2 alone at first.
2. **Curated cases for each aspect:** every rule's contract case; vendor documentation examples (re-typed as our own
   statements, the documented answer noted as the expected value); cases borrowed with their licences from SQLGlot's
   Oracle and Transact-SQL tests (MIT), Babelfish's JDBC tests (Apache 2.0) and IvorySQL's Oracle tests (Apache 2.0),
   each naming its source.
3. **The corpora:** each migration corpus replayed whole (below).
4. **The end-to-end examples' approved behaviours,** replayed against the application started on the stand-in and on
   the real database, as Petclinic's already are on H2 and on Postgres.

The case format grows from `.case` to cover what a single statement can't, borrowing Babelfish's command files: a
`.steps` file, one step a line, each a command and its arguments (`statement`, `prepare`, `bind`, `batch`, `call`,
`commit`, `rollback`, `savepoint`, `autocommit off`, `session 2`), with the expected outcome after `-- expect` where a
person states one. A case may say `-- leaves alone` (a rewrite that must not change this statement: OpenRewrite's
case with no "after") or `-- known gap <reason>` (a miss recorded, reported, not failed: Semgrep's `todoruleid`).

## Generated cases: differential testing

Curated cases find only what someone thought of. A generator writes statements and data within the inventory, runs
each on both engines, and keeps every difference, so differences nobody wrote a case for are found.

**What was considered for reuse:**

| Tool | Licence, language | Fit | Choice |
|---|---|---|---|
| SQLancer | MIT, Java | Generators and oracles written per database; it tests one engine against itself (ternary logic partitioning, NoREC). Not on Maven Central, and believed to have no Oracle, SQL Server or Sybase generators *(to confirm)* | Borrow its design (a random schema, typed expressions, an oracle per check) and its partitioning oracle, as a second check on our rewrites; don't depend on it |
| Random Query Generator, go-randgen | GPL 2 (Perl), Apache 2.0 (Go) | Grammar files drive generation, for MySQL | Borrow the idea: the generator's grammar is data |
| SQLsmith, Squirrel | GPL 3 and others, C++ | Postgres and SQLite | No |
| grammars-v4's PL/SQL and Transact-SQL grammars | MIT | Generating from a full grammar gives mostly invalid statements | No |
| jqwik | EPL 2.0, Java, Maven Central *(to confirm version and Java floor)* | Property-based tests with shrinking: a failing case is made as small as it can be | Use, in `dialect-contracts`' tests only, never shipped |

**The generator, built:** a small one in `dialect-contracts`' tests, driven by a grammar per dialect kept as data
(`dialect-contracts/generator/<dialect>.grammar`): a random schema of a few tables with columns of each type, rows
drawn from pools of edge values for each type (null, empty, zero, negative, the type's limits, leap days, the ends of
months), then expressions typed by the types they take and give, each built-in function in the inventory called with
values from its arguments' pools, predicates, joins, grouping, ordering and paging. A statement the real database
rejects is the generator's fault and is dropped; one H2 rejects and the real database accepts is a difference at
"compiles"; otherwise rows, counts or errors are compared. jqwik shrinks each difference to its smallest statement
and writes it as a candidate `.case` in the build folder for a person. Each run has a fixed seed, written in the
report, so a run can be repeated, and a budget (a count or minutes) so CI's time is bounded.

## Comparing values

Two answers are the same when:

| What | Rule |
|---|---|
| Rows | Compared as a multiset, unless the statement's outer query has `ORDER BY`: then in that order, rows tied on its keys compared as a multiset |
| Numbers | By value (`BigDecimal.compareTo`), so `1.0` equals `1`; the scale reported is a separate metadata aspect. Floating-point results of functions within a relative 1e-15 |
| Text | Exactly, trailing spaces included; `CHAR` padding is an aspect of its own |
| Dates and times | Both sessions and JVMs in UTC; compared exactly, to the finer precision of the two: a difference in rounding (`DATETIME`'s 1/300 second) is a difference, not noise |
| Time zones | `TIMESTAMP WITH TIME ZONE` as an instant and an offset, both compared |
| Values that change each run | `SYSDATE`, `GETDATE`, `NEWID`, `SYS_GUID`: compared by Java class, type and shape, never value |
| Column labels | Without case for the rows; the case itself is a metadata aspect, since applications read `getString("NAME")` without case |
| Java classes | `getObject`'s class for each column compared, as its own aspect: an application casting to `BigDecimal` breaks on `Integer` |
| Errors | After translation: vendor code, the SQL state's first two characters and the exception's JDBC subclass; never the message, beyond the vendor's prefix (`ORA-00001`) |
| Update counts | Exactly, batch counts included (`SUCCESS_NO_INFO` too) |

## The claims ledger

For each dialect, `dialect-contracts/approved/<dialect>/claims.txt` holds one line for each aspect in the
inventory: its id, its state, and the cases that decide it.

| State | When |
|---|---|
| `proven` | It has at least one case, and every case for it gave the same outcome on both engines at the case's level |
| `differs` | A case differed, and a person approved the difference with a reason in `differences.txt`; the same reason is published |
| `unproven` | No case yet, or its cases haven't run against the real database |
| `out of scope` | One of [what "every aspect" leaves out](#what-every-aspect-leaves-out), named |

The ledger is written by the comparison run and approved, like the existing ledgers, with
`-PapproveDialectContracts`, after reading what changed; a fix shows as a line moving from `differs` to `proven`. A
claim depends on H2's version: the ledger names the H2 it was proven on, and a stand-in running a different H2 (an
application's own, on its class path) reports its claims as unproven.

**Published.** [What H2 does in each database's dialect](database-dialects.md) gets a section for each dialect,
written from its ledger by a task, as `buildDecisionIndexes` writes the decision index: the coverage, then every
aspect that differs with its reason, then the areas' counts of unproven aspects. `./gradlew check` fails if the page
and the ledger disagree.

**Coverage** is reported for each dialect and each area as aspects proven out of aspects in the inventory, never
one headline percentage. A second measure follows Babelfish Compass's lead: for an application, the aspects its
recorded statements touch (the functions and keywords its shapes name), and how many of those are proven. That one
tells a team what their own tests rest on.

## The real-database layer

A fourth layer of `dialect-contracts`, after layer 2 (ledgers on H2) and layer 3 (H2's schema against a recorded
real Postgres's). It runs every input above on H2 in the dialect and on the real database, live, side by side, and
compares at every level.

**Engines.** A small interface, `RealDatabase`, gives a connection to a new database and closes it:

| Dialect | Real database | Image or source |
|---|---|---|
| Postgres | Zonky's embedded Postgres, as `RealPostgres` and the loop's `local-postgres-server` already use | Maven Central; no container |
| Oracle | Oracle Database Free in a container | `gvenzl/oracle-free`, through Testcontainers' Oracle Free module |
| SQL Server | SQL Server Developer edition in a container | `mcr.microsoft.com/mssql/server`, through Testcontainers' SQL Server module |
| Sybase | **None usable.** No image was found but SAP's ABAP trial, whose ASE licence expires and must be renewed from SAP, and which is far too large for CI | A team with its own licensed server may name it by URL (below) |
| Any | A database the person names, by `-PrealDatabaseUrl` and a credentials file outside the repository | For a company proving its own rules on its own licensed server; its results stay in its build |

**Sybase, plainly:** with no real database, Sybase claims only "lexes", "compiles" and the parts of "runs" H2 alone
shows; every other aspect stays `unproven`, published as such. Its cases still run on H2, and its rules are checked
against SAP's documentation examples and against scripts known to run on ASE (Quartz's, Spring Batch's). Running
them against the SQL Server container would be no proof: the two have diverged. If SAP publishes a usable developer
image, or a maintainer gains a licensed server, the same layer runs against it by URL.

**Testcontainers.** The Java library that starts databases in containers for tests: MIT, on Maven Central
(`org.testcontainers:testcontainers` and its database modules). Version and Java floor *(to confirm)*: its 1.x line
runs on Java 8, and its 2.x line is believed to need Java 17 and to rename its modules. `dialect-contracts` is never
published and builds on the repo's JDK 25 toolchain, so either fits; the catalog pins one.

**Licences of what is pulled:**

| Image | Terms | May CI pull it? | May its answers be committed? |
|---|---|---|---|
| `gvenzl/oracle-free` | Its build scripts open source *(to confirm which licence)*; the database inside under Oracle's Free Use Terms, which allow internal use for development and testing | Yes, for testing *(to confirm the terms' text, which Oracle's site refused to serve)* | Unclear: older Oracle developer licences forbid disclosing benchmark results without consent |
| `mcr.microsoft.com/mssql/server` | Microsoft's licence, accepted with `ACCEPT_EULA=Y`; Developer edition for non-production use | Yes, for testing; runs on x86-64 Linux only, as GitHub's Linux runners are | Unclear, for the same reason |
| Zonky's Postgres binaries | The PostgreSQL licence | Yes | Yes, as today |

So the layer **compares live and commits no recorded answers** from Oracle or SQL Server: what is committed is our
own ledger and differences, each naming a case, a level and what H2 gave, with the real database's answer only as an
error code (which the vendors publish) or "rows differ"; the full answers stay in the CI run's artifacts, kept a short
time. Whether publishing "proven against Oracle" is itself disclosing a benchmark is for the maintainers to settle
before the first publication (an open question below). Postgres keeps its recorded schemas, which its licence allows.

**Under the agent.** This repo runs its builds under its own agent
([This repo runs its own builds under its own agent, and fails on any risky call](decisions/0009-this-repo-runs-its-own-builds-under-its-own-agent-and-fails-on-any-risky-call.md)),
and the container engine's socket is refused unless allowed
([connections to other programs on the machine are allowed and reported, and container engines' sockets are refused unless allowed](decisions/0027-connections-to-other-programs-on-the-machine-are-allowed-and-reported-and-container-engines-sockets-are-refused-unless-allowed.md)).
The layer's task allows Docker's socket and the containers' ports on this machine in its own settings only, and
nothing else; image pulls go through Docker, outside the JVM.

**Run time, and where it runs.** Not in `./gradlew check`: a task of its own, `./gradlew :dialect-contracts:compareWithRealDatabases`,
and a CI job for each database, run on a change to `dialects/` or `dialect-contracts/`, nightly, and before each
release. Its time *(to confirm by the first runs)*: a container's start (Oracle Free's "faststart" images are believed
to start in well under a minute; SQL Server in about half a minute), then every case twice; the generator's budget is
set so each job ends in about ten minutes. Maintainers on Apple silicon can run Oracle locally if the image has an
arm64 build *(to confirm)*, but not SQL Server, whose containers run only on x86-64; they use CI.

**What it checks beyond statements:**

* **Procedure stubs against the real procedures.** Each stub case is a call with arguments and an answer. Where the
  procedure's source is in a corpus (Oracle's HR schema, WideWorldImporters, the end-to-end examples), the layer
  creates it in the container, makes the same call, and compares every result, OUT value, update count and return
  status with the stub's. A stub whose answer differs from its procedure's fails. See
  [stubbing stored procedures](stored-procedure-stubs-plan.md#proving-a-stub-against-its-procedure).
* **The transaction model against the real database.** Each transaction script runs on the container; the model's
  prediction (the state after each step, which steps fail, what each session sees at the end) is compared with what
  the container did. A wrong prediction is a bug in the model. See
  [the transaction behaviour plan](transaction-behaviour-plan.md#proving-the-model).
* **The examples.** Each end-to-end example starts once on the stand-in and once with its connection redirected to
  the container (the loop's redirect, pointed at the container's port in this one job); their approved behaviours
  must answer the same on both, as Petclinic's do on H2 and Postgres.

## From a difference to a rule or a known difference

Every difference found, by a curated case, a corpus or the generator, ends in one of three places:

1. **A rule and its case.** If a rule can make H2 give the real answer without changing any other statement's meaning,
   the maintainer (or the add-a-dialect-rule skill, for a project) writes the rule and the shrunk statement becomes
   its case, with a `-- leaves alone` case beside it. The aspect moves to `proven` when the layer next runs.
2. **An approved known difference.** If no rule can (Oracle's integer division needs types; `DATETIME`'s rounding),
   a person writes the reason in `differences.txt`; the aspect becomes `differs` and the reason is published.
3. **Out of scope,** where it falls under the next section, named as such.

Nothing is fixed silently: the difference, its case and its decision are in the same commit.

## What "every aspect" leaves out

| Left out | Why |
|---|---|
| Timing under concurrency: lock waits, timeouts, deadlock victims, serialization failures | They depend on scheduling, and H2's locking is not the vendors'. Two-session scripts prove what is visible after deterministic steps; who waits for whom is not claimed |
| Performance, query plans, hints' effects, statistics | The stand-in is for starting and testing behaviour, not speed |
| The code inside stored procedures, functions, triggers and packages | Not run: stubbed. Each stub's answers are proven equal to the real procedure's for its cases, nothing more |
| Physical storage, tablespaces, partitions | Stripped by rules; nothing to compare |
| Users, roles, grants, auditing | The stand-in has one user |
| Session languages and character sets beyond one fixed setting | One is proven (English, UTC, UTF-8); others are aspects added only when a trial needs them |
| Database links, replication, distributed (XA) recovery | Not stood in for |
| Error messages' text beyond the vendor's prefix | Codes are compared; wording isn't |
| Behaviour of the vendors' drivers on the wire | The stand-in answers above the driver |

## Recognising a connection

**One reader of database addresses**, in `dialects` (Java 8, no libraries), replacing the agent's `JdbcUrls` and the
loop's `JdbcAddresses`, so the loop's redirect lines and the agent's matching can never disagree. It gives the
dialect, every host and port the URL names, and the database or service name, and has a case file for each form
(`dialects/src/test/resources/urls/<dialect>.urls`: a URL, then what it names). The forms, each *(to confirm against
the driver's documentation)* by the probe suite's first step:

| Driver, class | Forms | Usual port |
|---|---|---|
| Oracle thin, `oracle.jdbc.OracleDriver` (older `oracle.jdbc.driver.OracleDriver`) | `@host:port:SID`; `@//host:port/service`; `@host[:port][/service]`; a TNS descriptor, `@(DESCRIPTION=...(ADDRESS=(PROTOCOL=TCP)(HOST=..)(PORT=..))...)`, every address in it read; `user/password@...`, the password removed as [the redirect decision](decisions/0032-under-the-local-start-loop-a-jdbc-connection-to-a-systems-host-goes-to-its-stand-in-however-the-url-was-built.md) requires | 1521 |
| Oracle `@alias` with `tnsnames.ora` | The host is only in that file: the system's settings name the alias as its address (`tns:<alias>`), and the redirect matches it | |
| Microsoft, `com.microsoft.sqlserver.jdbc.SQLServerDriver` | `jdbc:sqlserver://host[\instance][:port][;databaseName=db]`, the host also in `serverName`, the database in `databaseName` or `database` | 1433; a named instance with no port is matched by `host\instance` |
| jTDS, `net.sourceforge.jtds.jdbc.Driver` | `jdbc:jtds:sqlserver://...` is SQL Server; `jdbc:jtds:sybase://...` is Sybase | 1433; 7100 for Sybase |
| jConnect, `com.sybase.jdbc4.jdbc.SybDriver` (and `jdbc3`, `jdbc2`) | `jdbc:sybase:Tds:host:port[/db]` | 5000, or 4100 |

The loop's `Dialects` learns the schemes, and port 1521 and 1433 as signs; port 5000 is too common to mean Sybase on
its own, so Sybase is recognised by its schemes or named by the system's settings (`"dialect": "sybase"`), which
also overrides any guess. `SqlDialects` decides jTDS's dialect from the connection's URL, and knows `com.sybase.`.

**Connections that may pass no `Driver.connect`.** Vendors' `DataSource` and XA data source classes
(`OracleDataSource`, `SQLServerDataSource`, `SQLServerXADataSource`, jTDS's `JtdsDataSource`, jConnect's
`SybDataSource`), as old J2EE applications configure them, may build their connection without calling the driver's
`connect` *(to confirm, for each)*. The probe suite's agent test finds out with each driver from Maven Central; where
one bypasses it, the hook is added on that class's `getConnection` too, by name, as an application hook. jConnect
isn't on Maven Central, so its hook is proved with a test driver in a `com.sybase` package of the agent's tests.

## Each dialect

Each is a folder of rules under `dialects/src/main/resources/.../<dialect>/`, as Postgres's is. The first rules come
from the probe suite and the corpora, and each needs a case; the catalogues in
[the research](oracle-sql-server-and-sybase-research.md#everyday-sql-each-database-is-sent) are the queue, not a
promise.

| | Oracle (`oracle`) | SQL Server (`sqlserver`) | Sybase (`sybase`) |
|---|---|---|---|
| H2's mode and settings | `MODE=Oracle;DEFAULT_NULL_ORDERING=HIGH`; names upper-cased, H2's default | `MODE=MSSQLServer;DATABASE_TO_UPPER=FALSE;CASE_INSENSITIVE_IDENTIFIERS=TRUE`; schema `dbo` made and the default | As SQL Server's |
| Named settings a project may change | none at first | `ignore_case` (on by default, as most installations' collation; it sets `IGNORECASE=TRUE`) | `ignore_case` (off by default); `ddl_in_tran`; `chained`; `ansinull` |
| Product name, version, driver name | `Oracle`, `Oracle Database 19c` 19.0; `Oracle JDBC driver` | `Microsoft SQL Server`, 15.0 (2019); `Microsoft JDBC Driver for SQL Server`, or jTDS's name when jTDS made the call | `Adaptive Server Enterprise`, 16.0; jConnect's or jTDS's name, as the application's driver |
| Pack, first entries | Views `user_tables`, `all_tab_columns`, `user_sequences`, `user_constraints`, `v$version` over `INFORMATION_SCHEMA`; functions `TO_NUMBER`, `MONTHS_BETWEEN`, `NEXT_DAY`; domain `LONG` | Schema `dbo`; functions `DATEPART`, `DATENAME`, `EOMONTH`, `SYSDATETIME`, `GETUTCDATE`, `IIF`, `STUFF`, `REPLICATE`, `OBJECT_ID`, `DB_NAME`; views `sys.tables`, `sys.columns` | Domains `unichar`, `univarchar`, `unitext`, `sysname`, `bigdatetime`; functions `char_length`, `str_replace`, `datalength`; views `sysobjects`, `syscolumns`; `current_bigdatetime` |
| Rewrites, first entries | Strip `TABLESPACE`, `STORAGE (...)`, `PCTFREE`, `LOGGING`, `NOCOMPRESS`, `ENABLE`, `NOVALIDATE`, `USING INDEX TABLESPACE`; `CASCADE CONSTRAINTS` to `CASCADE`; `ORDER`/`NOORDER` off sequences; `SET CURRENT_SCHEMA` to `SET SCHEMA`; `ROWID` to `_ROWID_`; `CONNECT BY LEVEL <= n` alone to `SYSTEM_RANGE` | Strip `ON [PRIMARY]`, `CLUSTERED`, `NONCLUSTERED`, `WITH (PAD_INDEX ...)`, `TEXTIMAGE_ON`, bare `(NOLOCK)`, `OPTION (...)`; `(MAX)` sizes; `@@IDENTITY` to `SCOPE_IDENTITY()`; `DATEPART(yy, d)` to `EXTRACT`; the `OBJECT_ID` and `sys.tables` guards to `IF [NOT] EXISTS`; `#t` to a local temporary table; the `FOR XML PATH('')` string aggregation to `LISTAGG` | SQL Server's, plus `numeric(p,0) identity`; `@@identity`; `= NULL` to `IS NULL` where `ansinull` is off; strip `holdlock`, `noholdlock`, `readpast`, `lock datarows`; the `sysobjects` guard |
| Skips, first entries | `ALTER SESSION SET NLS_...`, `PURGE RECYCLEBIN`, `ANALYZE`, `GRANT`; PL/SQL triggers, with the sequence default rewritten onto the column | `SET NOCOUNT`, `SET ANSI_...`, `SET XACT_ABORT` (the transaction model reads it first), `SET IDENTITY_INSERT`, `GRANT` | The settings drivers send at connect: `set textsize`, `set quoted_identifier`, `set clientname`, `use <db>`; `set chained` read by the transaction model first |
| Lexer | `'...'` doubled quotes; `q'[...]'` with any delimiter; `N'...'`; `"names"`; `--`, `/* */`, hints as comments; sized types `varchar2`, `nvarchar2`, `number`, `raw`, `char`, `timestamp`; a PL/SQL block kept whole; `/` alone on a line between script statements | `[names]` with `]]` inside; `N'...'`; `0x` literals; `@variables`; `#temp` names; nested `/* */` *(to confirm)*; `GO` alone on a line between batches | As SQL Server's; `"..."` a string when `quoted_identifier` is off |
| Needs a parser | `(+)` joins; `CONNECT BY` beyond the row generator; `INSERT ALL` | `APPLY`; `SELECT ... INTO`; `OUTPUT` beyond `INSERTED.id` | `*=` and `=*`; `SELECT ... INTO` |
| Statements the stand-in itself answers | Procedure calls and anonymous blocks with a stub | `EXEC` and `{call}` with a stub; `BEGIN TRAN`, `COMMIT TRAN`, `ROLLBACK TRAN`, `SAVE TRAN`, `@@TRANCOUNT` | The same, and `SET ROWCOUNT n`, remembered for the session and applied to the next queries |

Pack functions are Java methods in a class shipped in `dialects` (`OracleFunctions`, `TransactSqlFunctions`), named
by `CREATE ALIAS ... FOR 'class.method'`, never Java source in the pack: see [security](#security). Postgres's
`SETVAL`, defined from source today, moves to `PostgresFunctions` in the same step.

**Which parser.** Most rules stay regular expressions over text, outside strings, as they are. The forms above need
the statement's structure. Considered:

| Option | Licence, Java | Choice |
|---|---|---|
| JSqlParser | Apache 2.0 or LGPL 2.1; 5.x on Java 11, 4.9 believed the last on Java 8 *(to confirm)*; claims Oracle, SQL Server and Sybase | **Use**, under Apache 2.0, for the parse rules only |
| jOOQ's parser | Oracle and SQL Server only in paid editions, Sybase only in Enterprise; per-developer licences | No: every adopter's developers would need a licence |
| Calcite's Babel parser | Apache 2.0, Java 8 | A validator, not a translator; heavier |
| ShardingSphere's Oracle parser | Apache 2.0 | Oracle only |
| Our own on the lexer's tokens | | Only for `*=` and `=*`, turned into the `(+)` form JSqlParser reads, if JSqlParser doesn't read them *(to confirm)* |

A **parse rule** is a rewrite that names a transform instead of a replacement (`[parse] \(\+\) => outer-joins`): its
pattern decides cheaply which statements to parse, so JSqlParser parses only those. The transforms are ours, in
`dialects`; the algorithm and test cases for `(+)` are borrowed from SQLGlot's (MIT) handling of Oracle's join marks
*(to confirm its name and location)*. JSqlParser runs in the application's JVM, where statements are rewritten, loaded
from its class path as jOOQ's translation already is
([`Translating`](../dialects/src/main/java/io/github/fiftieshousewife/airgap/dialects/Translating.java)), and put
there by the loop, fetched and checked as H2 is. Its Java floor is the same as H2 2.x's, Java 11; an application JVM
on Java 8 gets no parse rules, and its verdict names each statement that needed one.

## Translating errors: a new rule kind

Spring's `SQLErrorCodeSQLExceptionTranslator` chooses its exceptions by the vendor code of the database named in the
metadata; Hibernate's dialects convert exceptions by vendor code; and old code tests `getErrorCode() == 1` itself.
Once the stand-in says it is Oracle, H2's own codes match nothing. So each dialect gets `errors.txt`, one line a
translation:

```
# H2's code [when <regular expression on H2's message>] => <vendor code> <SQL state> [<message prefix>]
23505 => 1 23000 ORA-00001:
23506 => 2291 23000 ORA-02291:
23503 => 2292 23000 ORA-02292:
```

The stand-in connection translates whatever H2 throws, once its rules after errors have had their turn: a new
exception of the same JDBC subclass (`SQLIntegrityConstraintViolationException` and the rest, from `java.sql`), with
the vendor's code, SQL state and message prefix before H2's message, H2's exception as its cause, and a
`BatchUpdateException`'s update counts kept. An H2 code with no line is left as it is and counted in the report, so
gaps are visible.

A first table, every cell *(to confirm)*: the layer's error aspects prove each line against the real database, and
the line is shipped only then.

| H2 | Meaning | Oracle | SQL Server | Sybase |
|---|---|---|---|---|
| 23505 | Duplicate key | 1 | 2627 (2601 for a unique index) | 2601 |
| 23502 | Null into a not-null column | 1400 | 515 | 233 |
| 23506 | Parent row missing | 2291 | 547 | 546 |
| 23503 | Child rows exist | 2292 | 547 | 547 |
| 22001 | Value too long | 12899 | 8152 | *(to find)* |
| 22012 | Division by zero | 1476 | 8134 | 3607 |
| 42102 | Table not found | 942 | 208 | 208 |
| 42122 | Column not found | 904 | 207 | 207 |
| 42001 | Syntax error | 900 and others | 102 | 102 |
| 40001 | Deadlock | 60 | 1205 | 1205 |
| 50200 | Lock timeout | 30006 | 1222 | 12205 |

## Corpora and end-to-end subjects

**Layer 2 and the real-database layer** replay, through the flipper, every corpus below; the readers learn the
separators (`ScriptCorpus` gains `GO`, `go` and `/` alone on a line, and keeps a PL/SQL block whole):

| Corpus | Coordinates or source, licence | Oracle | SQL Server | Sybase |
|---|---|---|---|---|
| Spring Batch | `org.springframework.batch:spring-batch-core` (pinned), Apache 2.0 | Yes | Yes | Yes |
| Quartz | `org.quartz-scheduler:quartz` (pinned), Apache 2.0 | Yes | Yes, `GO` | Yes, `go` |
| Spring Integration JDBC | `org.springframework.integration:spring-integration-jdbc:6.4.0`, Apache 2.0 | Yes | Yes | Yes |
| Spring Session JDBC | `org.springframework.session:spring-session-jdbc:3.4.0`, Apache 2.0 | Yes, its drop script a PL/SQL block | Yes | Yes |
| Spring Security ACL | `org.springframework.security:spring-security-acl:6.4.0`, Apache 2.0 | Yes, four triggers | Yes | |
| Keycloak's changelogs | `org.keycloak:keycloak-model-jpa:26.0.0`, Apache 2.0, through Liquibase | Yes | Yes | Yes |
| Camunda 7, Flowable, Activiti | `org.camunda.bpm:camunda-engine:7.22.0`, `org.flowable:flowable-engine:7.1.0`, `org.activiti:activiti-engine:5.22.0`, Apache 2.0 | Large | Large | |
| Openfire's scripts | GitHub, Apache 2.0, copied with licence and notice as Fineract's are | Yes | Yes | Yes |
| Oracle's HR schema | GitHub, MIT, copied | Tables, sequences, two procedures, two triggers | | |
| WideWorldImporters | GitHub, MIT, copied | | 122 procedures | |
| utPLSQL's tests, tSQLt's tests | GitHub, Apache 2.0, copied | Packages (lexer and stub-drafting input) | Procedures | |
| Babelfish's JDBC tests, IvorySQL's Oracle tests | GitHub, Apache 2.0, chosen cases copied with their sources | | Statement, procedure and transaction cases | Statement and PL/SQL cases |

iDempiere's PL/SQL is GPL: for a trial, never copied in. Sybase has no procedure corpus; `pubs` stands nearest.

**End-to-end examples,** each started on the stand-in by the loop with approved behaviours, and in the real-database
job on the container:

| Example | Licence | Proves |
|---|---|---|
| Openfire, on each of its three scripts | Apache 2.0 | One plain-JDBC application on all three dialects, through jTDS, mssql-jdbc and ojdbc. Whether its Sybase support still works *(to confirm)* |
| Oracle's HRWebApp with the HR schema | Apache 2.0, MIT | An anonymous block calling a package function that returns a `REF CURSOR`, answered by a stub |
| Guacamole's JDBC authentication on SQL Server | Apache 2.0 | MyBatis on SQL Server, a real administration screen |
| A small Spring 3 or 4 application of our own over WideWorldImporters' `WebApi` procedures through `SimpleJdbcCall` | Ours | Transact-SQL procedures with metadata, several results and return status: no open application does this |

## Ground truth without the real database

For what the container can't reach (Sybase, and cases before the layer exists), second-hand truth is used and
labelled so: vendor documentation examples that state their answer; Babelfish's and IvorySQL's expected outputs, which
record those engines' answers approved by people, not Oracle's or SQL Server's; SQLGlot's fixtures, which say only that
a statement parses and what it means. A case from one of them names its source and counts towards "lexes",
"compiles" and "runs", never towards `proven`. Agreement among emulators (H2, HSQLDB in its modes, IvorySQL,
Babelfish) is weaker still, and used only to choose which differences a person looks at first.

## What is reused, and what is built

| Component | Considered | Licence, Java, Maven Central | Choice |
|---|---|---|---|
| The engine | H2's modes; HSQLDB's; IvorySQL; Babelfish; the vendors' free editions | H2 MPL 2.0 or EPL 1.0; HSQLDB BSD-style; the others native | **Reuse H2.** HSQLDB measured later, as [choosing the engine by measuring](decisions/0036-the-engine-that-stands-in-for-a-database-is-chosen-by-measuring-each-on-the-same-corpora-h2-until-another-measures-better.md) proposes |
| Statement rewriting | jOOQ's parsing connection; JSqlParser; Calcite; SQLGlot | jOOQ paid for these databases; JSqlParser Apache 2.0, Java 11; SQLGlot Python | **Build** regular-expression rules (exist); **reuse** JSqlParser for parse rules; **borrow** SQLGlot's join-mark algorithm and cases |
| Missing functions | orafce; AWS SCT's extension packs; oujesky/h2-compatibility | orafce C for Postgres; SCT proprietary; the last MIT, for MySQL | **Build** compiled Java functions; **borrow** the lists of what to emulate |
| Error translation | Spring's `sql-error-codes.xml`; Babelfish's error mapping | Apache 2.0 | **Borrow the data**: the vendor codes come from Spring's file; **build** the translator (a few lines) |
| Procedure answers | Mockrunner-JDBC; jOOQ's `MockDataProvider`; Acolyte; Parasoft | Mockrunner believed Apache 2.0, Java 8; jOOQ Java 21; Acolyte LGPL; Parasoft commercial | **Borrow shapes**, build in the stand-in connection, which already sees every call: [stubbing stored procedures](stored-procedure-stubs-plan.md) |
| Transaction model | Hermitage; Elle; IsoVista; TxCheck; Babelfish; pgjdbc's `autosave` | Various | **Borrow** Hermitage's per-database expectations and `autosave`'s savepoint idea; **build** the small model: [the transaction behaviour plan](transaction-behaviour-plan.md) |
| Real databases in CI | Testcontainers; hand-written Docker calls | MIT, Maven Central | **Reuse Testcontainers** |
| Differential generation | SQLancer; Random Query Generator; SQLsmith; jqwik | MIT Java not on Central; GPL; GPL; EPL 2.0 Java | **Build** a small grammar-driven generator; **reuse** jqwik for shrinking; **borrow** SQLancer's design and partitioning oracle |
| Case formats | Babelfish's `.txt`; sqllogictest; Semgrep; OpenRewrite | | **Borrow** the command-file shape, "leaves alone" and "known gap" |
| Address reading | The drivers' own parsers | ojdbc's Free Use Terms forbid reverse engineering; jTDS LGPL | **Build**: a few patterns, with a case per form |

## Extending the conformance layer

When a user's application sends something the shipped rules miss, the user extends the layer in their own project
first, and the extension can flow back. Four extension points, cheapest first; a user reaches for the next only when
the one before can't do it:

| Extension point | What it is | Proved by a case of the kind |
|---|---|---|
| **Data rules** | Rewrites, parse rules naming a shipped transform, skips, pack views and domains, error translations, procedure stubs, transaction settings, lexer entries | Rewrite: before, after and a `-- leaves alone` case. Skip: the statement and why it changes nothing. Error: H2's error and the expected code, class and SQL state through JDBC. Stub: a call and its answers. Transaction setting: a script and its outcome. Lexer: a `.lex` case |
| **Java function libraries** | Functions named in a pack by `CREATE ALIAS ... FOR 'class.method'`, from a jar the project or company reviewed, on the loop's class path; the package prefixes allowed are listed in the dialect's settings | Calls and their answers, ideally proved on the real database |
| **A declining callback** | A Java interface, `StatementRule`, given a statement and its tokens, which returns a rewritten statement or `null` for "not mine", as jOOQ's `ParseListener` does; found through `ServiceLoader` in a reviewed jar | As a rewrite |
| **Named escape hatches** | `accept <name>` (a statement H2 can't run, accepted by a person for one system, as [H2 stands in for a database only if every statement compiles](decisions/0033-h2-stands-in-for-a-database-only-if-every-sql-statement-the-application-is-known-to-send-compiles-in-h2.md) allows) and `ignore <difference>` (a known difference the project agrees to live with), each with a reason, as Babelfish's escape hatches are strict or ignore by name | A `-- known gap` case |

**Layers.** Shipped (in `dialects`, versioned with the agent), then a company's pack (a versioned artifact holding
`airgap-dialects/<dialect>/`, fetched by coordinates like any dependency), then the project's
(`testing/airgap-dialects/<dialect>/`). Each rule has a stable id (`# id: oracle/strip-tablespace` above it); a later
layer may replace or turn off a rule by its id, and only by its id. The SQL record and the verdict name, for each
statement, every rule applied, its id and its layer, so no override is silent. A project rule whose id matches a newer
shipped rule is reported at upgrade: "now shipped; remove yours?".

**Sharing back.** The add-a-dialect-rule skill writes a rule in the shipped layout, with its case and the H2 error that
prompted it, ready to open as an issue or pull request: data, so cheap to review. A company with a licensed Oracle,
SQL Server or Sybase can run the real-database layer against it by URL and attach which claims its run proved.

**Each pack says what it was proven on:** the agent's and H2's versions, so an H2 upgrade re-runs every layer's cases.

## Security

The flip runs inside the application's JVM, under the agent. H2 can run Java (`CREATE ALIAS`), read files and URLs
(`RUNSCRIPT FROM`, `LINK`), and before 2.1.210 ran a script named in its URL
([CVE-2022-23221](https://nvd.nist.gov/vuln/detail/CVE-2022-23221)). Guards, in the order they're built:

* **No Java source in packs.** `CREATE ALIAS ... AS` is refused when a pack is read, shipped or project's; only
  `FOR 'class.method'` naming an allowed package. The shipped Postgres pack's `SETVAL` moves to a compiled class, and
  the add-a-dialect-rule skill stops suggesting source.
* **The application is not H2's administrator.** `H2StandIns` today connects with the application's user and
  password, so the application creates the database and is its administrator. It will create each database as an
  administrator of its own (a random password per JVM), run the pack, then make the application's user with the rights
  to create and change tables in its schemas but not `ADMIN`, so the application's SQL, or a rule's output, can't run
  `CREATE ALIAS`, `RUNSCRIPT` or `LINK` *(the rights H2 needs for this to confirm in the probe suite)*.
* **Rules can't add code.** A rewrite or parse rule whose output contains `CREATE ALIAS`, `RUNSCRIPT`, `LINK`,
  `CALL` of an alias, or a JNDI name is refused when the rules are read and when it fires; a case checks it.
* **No raw URL settings from a project.** A project changes only named settings; the dialect builds H2's URL, and a
  value that isn't a plain word or number is refused, so `INIT=` and the like can't be added.
* **H2 at 2.1.210 or later.** The loop uses an H2 already on the application's class path; one older than 2.1.210 is
  refused, saying why. Claims are proven only on the H2 the ledger names.
* **Never a console or a server.** The stand-in is in memory; the agent refuses JNDI and network calls anyway, so a
  rule that tried the console's JNDI trick would be refused and reported.
* **Stubs are data.** They can't run code: [stubbing stored procedures](stored-procedure-stubs-plan.md#safety).
* **The real-database layer's credentials** are made per run, never committed; it runs only in the maintainers' CI
  and on maintainers' machines.

## Steps

Each step is small, ends with `./gradlew check` passing, and is recorded in the backlog; a step that adds rules ends
with a trial on a real application. Code in `agent`, `dialects`, `shared` and `local-start` uses Java 8's APIs only;
on the agent's hook path (everything the JDBC redirect runs inside the application's driver calls) and wherever a
loop's body throws a checked exception, leaves early, keeps a running value or only appends to a `StringBuilder`, it
is a for-each loop; a stream only where it plainly maps, filters, collects or joins.

1. **The probe suite, on H2.** Cases in `dialects/src/test/resources/probes/<dialect>/`, run by `CaseRunner`, one for
   each fact the research left unconfirmed ([the list](#facts-the-probe-suite-must-settle)) and one for each switch of
   H2's Oracle and MSSQLServer modes; what H2 gives is approved as it is. No rule may rest on a fact until its probe
   passes. An agent test, on every supported JDK, finds which vendors' `DataSource` classes pass `Driver.connect`.
2. **The aspects inventory and the case format:** `aspects/<dialect>.txt` from the research's catalogues; `.steps`
   files; `-- leaves alone` and `-- known gap`.
3. **The real-database layer, for Postgres first:** `RealDatabase` over Zonky; the comparison at every level; the
   claims ledger and its approval; `compareWithRealDatabases` as a task and a CI job. The existing recordings stay.
4. **Oracle and SQL Server containers** in the same layer, through Testcontainers, running the probe suite: the first
   claims ledgers, every aspect `unproven` but those the probes prove. The maintainers settle the licence question
   before any claim is published.
5. **The address reader** in `dialects`, its URL cases, used by the agent and the loop; `SqlDialects` by URL for jTDS.
6. **Per-dialect metadata:** version, major, minor and driver name in `dialect.properties`.
7. **Pack functions as compiled classes;** `SETVAL` moved; Java source in packs refused; the skill updated.
8. **The administrator split** in `H2StandIns`, and the refusal of old H2 and raw URL settings.
9. **The Oracle dialect,** rules driven by Spring Batch's, Quartz's, Spring Integration's and Spring Session's Oracle
   scripts through layer 2 and the real-database layer; then Camunda's, Flowable's and Keycloak's.
10. **Error translation,** `errors.txt`, each line proven against the container.
11. **The SQL Server dialect,** the `GO` separator first, the same corpora.
12. **The Sybase dialect** on H2's MSSQLServer mode, its connect-time skips first; claims at "compiles" only.
13. **Publishing the claims** in [what H2 does in each database's dialect](database-dialects.md), written from the
    ledgers, checked by `check`.
14. **The generator,** with jqwik, run in the real-database job; its first differences triaged into rules or known
    differences.
15. **Stubs for procedure calls,** as [stubbing stored procedures](stored-procedure-stubs-plan.md) orders them.
16. **The transaction model,** as [the transaction behaviour plan](transaction-behaviour-plan.md) orders it.
17. **Parse rules** with JSqlParser: `(+)` first, then `*=`, `SELECT INTO`, `APPLY`, `CONNECT BY`, each when a corpus
    or trial shows it.
18. **End-to-end examples:** HRWebApp, then Openfire on all three, then Guacamole; each replayed on the container.
19. **Extension points beyond data:** function libraries, the declining callback, company packs and rule ids, once a
    trial needs one.

Steps 9 to 12 follow [the decision to publish the rules](decisions/0035-the-dialect-rules-are-published-as-test-stand-ins-a-library-of-their-own-once-schema-discovery-has-shaped-them-postgres-first.md)'s
condition that a dialect is added only when a trial needs one: each starts with its trial application named.

## Facts the probe suite must settle

From the research, every one unconfirmed; the probe's outcome decides the rule.

* **H2 in Oracle mode:** `FROM DUAL`; bare `ROWNUM` and Hibernate's nested paging; `OFFSET ... FETCH`; unbounded
  `NUMBER`; `LONG` as a type; `TIMESTAMP + n` and `d1 - d2`; `SUBSTR` with a negative start; `INSTR` with four
  arguments; `TO_CHAR`'s and `TO_DATE`'s format elements (`RR`, `FF`, `AM`, `TZH`); `MERGE`'s `DELETE WHERE`;
  `INSERT ALL`; `CREATE SYNONYM`; `CONNECT BY`; `(+)`; `FOR UPDATE NOWAIT`, `WAIT n`, `SKIP LOCKED`; `ORDER` and
  `NOORDER` on sequences; window functions and `LISTAGG`; `COMMENT ON`; global temporary tables; `LIKE ... ESCAPE ''`.
* **H2 in MSSQLServer mode:** `CONVERT` with a style; `VARCHAR(MAX)`; bare `(NOLOCK)` and `OPTION (...)`; `TOP ...
  PERCENT` and `WITH TIES`; `@@IDENTITY`; `N'...'`; `IIF`, `TRY_CAST`; `SET IDENTITY_INSERT`; explicit ids into an
  identity column; `DATEDIFF`'s boundaries; `#temp` and `SELECT ... INTO`; `OUTPUT INSERTED`; `MERGE ... BY SOURCE`;
  `APPLY` and `LATERAL`; `DATETIME`'s precision; nested block comments; `BEGIN TRAN` (expected refused).
* **H2 itself:** whether a failed statement rolls back only itself and leaves the transaction open; how its modes
  change transactions; `registerOutParameter` on its callable statements; whether a user without `ADMIN` can create
  tables and call an administrator's aliases; `IGNORECASE` applying only to tables made after it; `CHAR` padding; the
  first user of an in-memory database becoming its administrator.
* **Drivers:** every URL form and port in [recognising a connection](#recognising-a-connection); which `DataSource`
  and XA classes pass `Driver.connect`; the product names and versions jConnect and jTDS report; what ojdbc, jTDS and
  jConnect send for `setAutoCommit(false)`; what jTDS and jConnect send at connect.
* **Frameworks:** Hibernate 6's minimum versions per dialect and its Sybase dialect's use of the driver's name;
  Liquibase's and Flyway's detection and dictionary queries for each; Spring 6's translator order; what ojdbc returns
  from `getProcedureColumns` for packages and overloads; how mssql-jdbc and jTDS surface `PRINT` and `RAISERROR`.
* **Libraries:** JSqlParser's last Java 8 version and whether it reads `(+)` and `*=`; Testcontainers' versions and
  Java floors; jqwik's; Mockrunner's licence; the `gvenzl/oracle-free` image's licence and an arm64 build.
* **Sybase:** ASE's `NULL + 'a'`, default sort order, datetime range, `*=`, `str_replace`, `ansinull` default, from
  SAP's manuals.

## Risks

* **The real database runs only in CI,** so a maintainer may write a rule the container then rejects. The probe suite
  and the layer catch it before release; a rule is shipped only with its aspect proven.
* **The licence question** may forbid publishing claims against Oracle or SQL Server; then the ledger stays a
  maintainers' tool and users see only "compiles" levels and known differences.
* **Sybase stays unproven** beyond compiling, possibly for good.
* **H2 upgrades** can move many claims; each is re-proven, which is the point, but costs a release's time.
* **The inventory's size:** Oracle's function list alone is hundreds of entries. Coverage will be low at first, and
  must be read area by area, with the application's own coverage beside it.
* **Applications with their own old H2** get no claims; the loop says so.

## Open questions

* Whether publishing "proven against Oracle Database Free" or "against SQL Server Developer" is a benchmark result
  under either vendor's terms, and whether a maintainer must ask first.
* Whether the claims are part of [Test Stand-Ins](decisions/0035-the-dialect-rules-are-published-as-test-stand-ins-a-library-of-their-own-once-schema-discovery-has-shaped-them-postgres-first.md)'s
  published compatibility report, and whether a dialect may be published with low coverage.
* Which session language and character set the proven claims assume, and whether a project may prove others.
* Whether HSQLDB is measured for Oracle before Oracle rules grow, since it does more of Oracle's functions natively.
* Whether a company's run against its own licensed database may add to the published claims, and how that is
  reviewed.
