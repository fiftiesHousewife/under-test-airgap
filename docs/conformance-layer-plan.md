# Plan: the conformance layer for Oracle, SQL Server and Sybase

Draft, for the maintainers. How H2, in the dialect of Oracle, Microsoft SQL Server or SAP Adaptive Server
Enterprise (here Sybase), stands in for that database under the local-start loop, so an old Java application that
uses one of them starts and is tested on a machine with no database; and how each thing the stand-in claims is
**compared with the real database**, and what that comparison can and can't show. The research behind it is in
[the Oracle, SQL Server and Sybase research](oracle-sql-server-and-sybase-research.md); what the dialect rules do for Postgres
and MySQL today is in [what H2 does in each database's dialect](database-dialects.md); the ladder of stand-ins it
belongs to is in [the database stand-in plan](database-stand-in-plan.md). Two parts have plans of their own:
[stubbing stored procedures](stored-procedure-stubs-plan.md) and [the transaction behaviour plan](transaction-behaviour-plan.md).
The reviews that shaped this version are listed in [what review changed](#what-review-changed).

## The criterion

**The stand-in claims an aspect of a database only when it agrees with the real database on a stated set of inputs,
under stated conditions.** Agreement on finite cases is evidence, not proof: an aspect `agrees` when every class of
input listed for it has a case and every case gave the same outcome on both. Everything else is a known difference,
approved by a person with its reason, or unproven. Sybase, with no real database to compare with, has a weaker,
labelled gate of its own: [stand-in only](#sybase-stand-in-only).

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
| [`Metadata`](../dialects/src/main/java/io/github/fiftieshousewife/airgap/dialects/jdbc/Metadata.java) | Version fixed at Postgres's 16.0 | Version a setting per system; driver name as the application's driver gives it |
| [`StandInConnection`](../dialects/src/main/java/io/github/fiftieshousewife/airgap/dialects/jdbc/StandInConnection.java), [`Statements`](../dialects/src/main/java/io/github/fiftieshousewife/airgap/dialects/jdbc/Statements.java) | Skips, rewrites, rewrites after an H2 error, constraint naming; only `Connection`, its statements and `getMetaData` wrapped | The three fixes below; batches split and answered as one result stream; transaction statements and session settings taken before H2; stubs; errors translated at the outer edge |
| [`H2StandIns`](../dialects/src/main/java/io/github/fiftieshousewife/airgap/dialects/jdbc/H2StandIns.java) | Connects as the application's user, making it H2's administrator, then packs | Oracle's user as its schema (step 2); the administrator split, [deferred](#the-administrator-split-deferred) |
| [`lexing`](../dialects/src/main/java/io/github/fiftieshousewife/airgap/dialects/lexing/LexerRules.java), [`Strings`](../dialects/src/main/java/io/github/fiftieshousewife/airgap/dialects/Strings.java) | Postgres, MySQL and H2's literals; `Strings` hides only `'...'` from rules | Oracle and Transact-SQL lexers. Without one, no statement is shaped, so none is recorded, and [H2 stands in only if every statement compiles](decisions/0033-h2-stands-in-for-a-database-only-if-every-sql-statement-the-application-is-known-to-send-compiles-in-h2.md) can't pass. `Strings` driven by the lexer |
| [`JdbcUrls`](../agent/src/main/java/io/github/fiftieshousewife/airgap/agent/jdbc/JdbcUrls.java), [`JdbcAddresses`](../local-start/src/main/java/io/github/fiftieshousewife/airgap/localstart/databases/JdbcAddresses.java), [`JdbcRedirects`](../agent/src/main/java/io/github/fiftieshousewife/airgap/agent/jdbc/JdbcRedirects.java), [`RedirectLines`](../agent/src/main/java/io/github/fiftieshousewife/airgap/agent/jdbc/RedirectLines.java) | Two readers of `jdbc:<driver>://host:port/database` (the agent's needs `://` and a `/` after the host, so it reads no Oracle thin, `jdbc:sqlserver:` or jConnect URL, only jTDS's); redirects keyed by host and port; no agent test of the redirect itself (only `examples/`, on Postgres) | In step 1, a stopgap in the agent's `JdbcUrls` for the three forms the driver probe uses; in step 2, one reader, rewritten from OpenTelemetry's; [the redirect line](#the-redirect-line) defined once; two more hook matches for `DataSource`s; the redirect's first agent test |
| [`Dialects`](../local-start/src/main/java/io/github/fiftieshousewife/airgap/localstart/settings/Dialects.java), [`DialectStandIns`](../local-start/src/main/java/io/github/fiftieshousewife/airgap/localstart/databases/DialectStandIns.java) | `Dialects.of` knows Postgres and MySQL by scheme and port; `withH2` fetches H2 2.5.252 for every start that lacks H2 | Oracle, SQL Server, jTDS and jConnect schemes; [H2 chosen by the start's Java](#h2-for-java-8-applications) |
| [`SqlDialects`](../agent/src/main/java/io/github/fiftieshousewife/airgap/agent/jdbc/SqlDialects.java) | jTDS always SQL Server; no jConnect | jTDS by its connection's URL, remembered per connection (`SqlRecord` calls it with a class name only); `com.sybase.` |
| `dialect-contracts`: [`Replay`](../dialect-contracts/src/main/java/io/github/fiftieshousewife/airgap/dialectcontracts/Replay.java), [`ScriptCorpus`](../dialect-contracts/src/main/java/io/github/fiftieshousewife/airgap/dialectcontracts/ScriptCorpus.java), `Ledger`, [`RealPostgres`](../dialect-contracts/src/main/java/io/github/fiftieshousewife/airgap/dialectcontracts/RealPostgres.java) | `Replay` fixed to `postgresql`; `ScriptCorpus` splits on every `;`; its tests run without the agent | A dialect per corpus; scripts split by Liquibase 4.x; a layer comparing live with real databases |

### Three existing bugs, fixed first

Each would show as a false difference in every comparison, and two are wrong on the Postgres path today.

| Bug | Where | Fix |
|---|---|---|
| An `UPDATE` or `DELETE` prepared while its table is empty is skipped, and the prepared statement does nothing for its whole life, even after rows arrive; pools and data access objects that cache prepared statements keep it. And because every table is empty in `StatementCheck`, the check reports every `UPDATE` and `DELETE` as compiling, whether or not H2 can compile it | `StandInConnection.answer` decides at `prepareStatement`; `Statements.isSkippedWhole` and `NoOps.changesNoRows` | At `prepareStatement`, rules apply but no emptiness skip, and H2 prepares the statement. If H2 accepts it, the ordinary proxy: it changes nothing while the table is empty and changes rows once they arrive. If H2 rejects it (the case the skip exists for: Fineract's `json_array_elements` backfill, rejected at prepare with 90022), and it is an `UPDATE` or `DELETE` of an empty table, a **deferred statement**: it takes `set*` and `addBatch`, and at each `execute*` answers 0, recorded "skipped: it changes no rows", while the table is empty, and throws the error H2 gave at prepare once it has rows. `Statement.execute(sql)` keeps today's check at execute. `StatementCheck` writes such a statement, and every other skip, as **skipped**, not as compiling: [the skipped verdict](#the-skipped-verdict-end-to-end) below |
| `Lookups` asks `SELECT 1 FROM t LIMIT 1`, which H2's Oracle and MSSQLServer modes refuse (42000, on both pinned H2 versions), so in those modes the skip never fires; its statements are never closed | `Lookups.java` | `SELECT 1 FROM t FETCH FIRST 1 ROW ONLY`, which every mode accepts on both versions, closing its statement and result. **On the application's own session, as now:** H2 at read committed doesn't show another session rows this one inserted in its open transaction, so a lookup elsewhere would skip the `UPDATE` after an `INSERT` in one transaction and lose data |
| The raw H2 connection escapes: `Statement.getConnection()`, `ResultSet.getStatement()`, `DatabaseMetaData.getConnection()` and `unwrap` reach H2's objects, whose statements pass no rule, skip or listener | `StandInConnection` wraps only `Connection`, its statements and `getMetaData` | Wrap the back-references (results and metadata always proxied); `unwrap` and `isWrapperFor` answer for the proxy's interfaces only, so `unwrap(JdbcConnection.class)` throws, a choice recorded since tools that test for H2 then see none, as on the real database. Time Fineract's replay before and after: every result getter gains a `Method.invoke` |

Each bug gets JUnit tests (a `.case` runs one statement, not a prepared statement's life), among them: an update
prepared on an empty table changes rows added before it runs; one H2 can't compile is skipped while its table is
empty and fails once it has rows; the check writes it as skipped; rows inserted in the open transaction are seen;
a skip rule fires through `statement.getConnection().createStatement()`.

#### The skipped verdict, end to end

`StatementCheck` runs in a JVM of its own and writes one line a statement, `id \t H2 code \t message`, `0` meaning
compiled; the loop reads it in `Checked` and counts `compiled` in `Verdicts`, `SchemaRound` and `NamedByH2`. With the
fix, an un-compilable `UPDATE` comes back from `prepareStatement` as a deferred statement, not an exception, so the
check would see no error and write `0`. And the skips that exist today (a `skips.txt` match, `insertsNoRows` after an
H2 rejection) are written as compiled too, which [the stand-in plan](database-stand-in-plan.md) forbids: "statements
skipped as no-ops, and those a person accepted, must be in the verdict as skipped, not as passed". So, in one commit
with `CheckCommand.CHECK`:

1. **How the check learns of a skip:** from the `Outcomes` that `Statements` already records for the statement
   ("skipped by `<skip>`", "skipped: it changes no rows", "skipped after H2 rejected it"), never from the type of the
   answer `prepareStatement` gave. A deferred statement records "skipped: it changes no rows" as it is made.
2. **The line:** the word `skipped` in place of the H2 code, and the outcome as the message:
   `id \t skipped \t skipped by ^GRANT `.
3. **The schema:** [the check's schema](../schema/airgap-h2-compatibility.schema.json) gains, per statement,
   `verdict: compiled | skipped | rejected`, and a `skipped` count beside `compiled`; `compiled: boolean` stays, true
   only for `compiled`, until the schema's version is raised.
4. **The ladder:** a skipped statement passes the ladder's check, as
   [the ladder's decision](decisions/0034-a-database-gets-the-first-stand-in-on-a-ladder-whose-check-passes-h2-flipped-to-its-dialect-first.md)
   counts skipping towards what let Fineract pass, and is listed in the verdict with the skip or rule it needed.
5. **Every kind of skip** is written so: a `skips.txt` match, an emptiness skip, an `INSERT` skipped after H2
   rejected it, and the deferred statement.

`Checked`, `Verdicts`, `SchemaRound` and `NamedByH2` read the word and count it apart, with a test each.

### Package layout

`dialects` is loaded from the bootstrap class path (`AirgapAgent.onTheBootstrapClassPath`), takes no library, and
can't name `java.sql` types at run time. Its main package held exactly 20 classes, the limit; `dialect-contracts`
holds 17. So the split came **first** in step 1, before the fixes add classes, and new work goes in sub-packages.

**Done.** The packages depend one way, `cases` → `jdbc` → the main package, nothing back: splitting only the JDBC
classes out would have left the main package and `dialects.jdbc` depending on each other, since `StandInConnection`
uses `Statements` and `H2StandIns` makes `StandInConnection`.

| Where | What |
|---|---|
| The main package, `dialects` | The rules model only: `Dialect`, `Rule`, `RuleFiles` (public only for its static `statements(String)` splitter), `Outcomes`, `StatementListener`, `Strings`. Six classes |
| `dialects.jdbc` | Everything that runs statements on H2: `H2StandIns` (public; the agent's `JdbcRedirects` and `dialect-contracts`' `Replay` import it from here), `StandInConnection`, `Calls`, `ListenedCall`, `Metadata`, `Errors` (H2's error codes), `Translating`, `Statements`, `NoOps`, `Lookups`, `ConstraintNaming`. Eleven classes; `DeferredStatement` and `BackReferences` come with the fixes |
| `dialects.cases` | `CaseRunner`, `ContractCase`, `StatementCheck`: programs that run in their own JVM. `local-start`'s `CheckCommand.CHECK` names `io.github.fiftieshousewife.airgap.dialects.cases.StatementCheck` as text and changed in the same commit; a loop and an agent from different releases then don't mix, said in the release notes |

A type is public only where another package needs it: every public type in a bootstrap-loaded jar is visible to every
application, so each is listed in its commit message.

| Where | What |
|---|---|
| `dialects.functions` | Pack functions whose classes name only `java.base` types (`String`, `Long`, `BigDecimal`, `java.time`): measured, H2 aliases such a class from the bootstrap class path on JDK 11 and 21, but fails a whole class if **any** of its methods names `java.sql` (`NoClassDefFoundError`). A test fails if any method there names `java.sql`, `java.sql.Date` and `Timestamp` included. Oracle's first functions (`TO_NUMBER`, `MONTHS_BETWEEN`, `NEXT_DAY`) live here |
| `dialects.urls`, `dialects.streams`, `dialects.translation`, `dialects.calls`, `dialects.transactions` | The address reader, the result stream, error translation (named so to keep it apart from `dialects.jdbc.Errors`, which only reads H2's codes), stubs, the transaction model |
| The functions jar, not published | Only functions taking `java.sql` types (`SETVAL`, taking a `Connection`), with [the administrator split](#the-administrator-split-deferred). Built into both plugins' jars as a resource, as they bundle `:shared`; the loop writes it to its folder and puts it on the start's class path, also when the application brings its own H2. Never fetched, so no checksum or release entry |
| `airgap-dialect-parsing`, a separate jar, only when a trial needs a parse rule | Transforms compiled against JSqlParser, relocated inside the jar, loaded by the stand-in in a class loader of its own whose parent is the platform loader, through one entry point, `String transform(String name, String sql)`. Text in, text out: no JDBC type crosses, and an application's own JSqlParser (MyBatis-Plus, PageHelper) never clashes |
| `dialect-contracts.real`, `dialect-contracts.claims` | Real databases and the comparison; the claims ledger |

`local-start` gains `api(project(":dialects"))`, and both plugins bundle it (whether `bundled` is transitive is
checked; `:shared` is bundled explicitly today): `dialects` is dependency-free Java 8, and this keeps
[the loop's packages depending one way](decisions/0038-code-the-build-tools-share-is-one-module-each-builds-into-its-jar-and-the-loops-packages-depend-one-way.md).

## The aspects

An **aspect** is one thing an application can depend on the database doing: a function's answer to its edge cases,
what a unique violation raises, how many rows a batch reports. **An aspect is a folder of cases, and its path is its
id**, under `dialect-contracts/aspects/<dialect>/` (`aspects/oracle/functions/string/substr/`), apart from the rule
cases in `dialects/src/test/resources/cases/`. Each folder has an `aspect.txt` listing its **input classes**, the
kinds of input it must be tried on (for a function: null, empty, negative, the type's limits, multibyte; for a
statement form: its variants), one `class <name>: <what>` a line; each case names the class it covers. No separate
inventory file, and no id-stability rule beyond "don't move a folder without moving its ledger lines".

When SQL Server starts, its folder names are seeded from [Babelfish Compass](https://github.com/babelfish-for-postgresql/babelfish_compass)'s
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
| Errors | Each error's vendor code, SQL state and exception classes, per driver |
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
| Both reject | Both raise an error, compared by its kind only. Used only until [error translation](#translating-errors) exists, when every such case is raised to "same error"; an aspect resting on it is `some agreement` at most |
| Same error | The same vendor code, full SQL state, `java.sql` class **and the driver's own exception class**, per driver; or both succeed |
| Same transaction outcome | The same rows visible in each session at quiescent points, after the same steps |

**Both directions count.** When the real database rejects a statement and H2 accepts it, that is a difference
labelled **stand-in too permissive**: the dangerous kind, where tests pass on the stand-in and fail in production. H2
in Oracle mode accepts a `LIMIT`, mixed join syntaxes and implicit conversions Oracle refuses; on 21 and older,
`BOOLEAN`. Every rule's cases include a statement the target rejects, which the stand-in must reject too, or carry an
approved difference; before step 5 that is "both reject". A case's level may be lowered only with an approved reason.

## The cases

| Kind | Where, and in what form |
|---|---|
| **Probes** of H2's own behaviour, one per fact and per switch of each mode, so an H2 upgrade that changes one fails loudly | JUnit tests in a source set of their own in `dialects`, `probes`, compiled with `options.release = 8` on JUnit 5 (`libs.junit5.bom`; the test sources' JUnit 6 needs Java 17), as the agent's `agentTest` and `jdkRoutes` are; one assertion each. `probesOnJdk<version>` runs them on JDK 8, 11, 17, 21 and 25: on JDK 8 with `libs.h2forjava8` (2.1.214), its class path built as the agent's `withJava8H2` is, and from 11 with `libs.h2` (2.5.252). Driver probes in `agentTest`. Started from H2's own `compatibility.sql` and mode scripts (MPL 2.0 or EPL 1.0, headers kept) |
| **Rule cases** | `.case` files, as today, beside the rules |
| **Comparison cases**, for each aspect's input classes | [Quidem](https://github.com/julianhyde/quidem) scripts in `dialect-contracts/aspects/` (below), from: the vendor's documented examples, re-typed as our own; SQLGlot's tests (MIT), Babelfish's JDBC tests and IvorySQL's Oracle tests (Apache 2.0); orafce's expected files and HSQLDB's own cases for function edge cases (BSD-style); Hermitage's isolation tests (CC BY 4.0), each naming its source |
| **The corpora**, each replayed whole | [Below](#corpora-and-end-to-end-subjects) |
| **Recorded application statements** | Every statement a trial's SQL record holds, replayed on both engines: what real applications send, cheaper than a generator |
| **The end-to-end examples' approved behaviours** | Approved on the real database first, then the stand-in compared with them |

**Quidem as the format and runner.** Calcite's script runner: Apache 2.0, class version 52,
`net.hydromatic:quidem:0.12` on Maven Central, depending on Guava and checker-qual, no driver of its own (all read).
It gives `!ok` (output; unordered queries matched in any order), `!error`, `!update`, `!type`, `!if`, `!skip` and
custom commands through its `CommandHandler`, which get `connection()`, `refConnection()` and the previous SQL. Three
things it can't do as written, each a custom command:

* **A PL/SQL block or Transact-SQL batch.** Its parser ends a statement at the first line ending in `;` and strips
  that `;`, and stops at a line starting with `#`, so `END;` and `#t` break. `!block <terminator>` takes every line up
  to one holding only `/` (Oracle) or `GO` (Transact-SQL) and sends it as one string, nothing stripped. Needed in
  step 3 for HR's procedures and stubs' procedures of our own, and for any `BEGIN ... END;` call.
* **Two sessions.** `!use x` closes the current connection and its reference before opening `x`'s, so two never
  coexist. Step 3 is single-session; [the transaction scripts](transaction-behaviour-plan.md#testing-it) get
  `!session <name>`, which keeps a pair of connections (stand-in and real) per name.
* **Comparison.** `!verify` runs only queries on the reference, compares formatted text and fails on any error; nothing
  relies on it.

Ours are then `!agrees <level>` (run on H2 and the real database, compare by the value rules, write a ledger line),
`!block`, `!session`, the JDBC steps (`!bind`, `!batch`, `!call`, `!autocommit off`, `!commit`, `!rollback`,
`!savepoint`), `!leaves-alone` and `!known-gap <reason>`. A batch, the isolation unit below, is one script file. It
runs only in `dialect-contracts`, never shipped.

## Comparing values

| What | Rule |
|---|---|
| Rows | A multiset, unless the outer query has `ORDER BY`: then in order, ties as a multiset. **Whenever a case pages** (`ROWNUM`, `TOP`, `OFFSET ... FETCH`), or uses `LISTAGG`, `STRING_AGG` or `ROW_NUMBER()`, it orders by a unique key, or it isn't compared |
| Numbers | Exact decimals (`NUMBER`, `DECIMAL`) by value (`BigDecimal.compareTo`), never with a tolerance: Oracle's 38-digit `1/3` against H2's scale is a real difference. Scale is its own aspect, so the value rules are a class of their own, not `Values`, which strips trailing zeros. Floating point within a few units in the last place, or a relative tolerance with an absolute floor near zero; NaN and infinity exactly |
| Text | Exactly, trailing spaces included |
| Dates and times | To the finer precision of the two; a rounding difference (`DATETIME`'s 1/300 second) is a difference. The dates area runs twice: in UTC, and with the JVM and session in a zone with daylight saving (Europe/London), the zone part of the claim |
| Time zones | `TIMESTAMP WITH TIME ZONE` as an instant and an offset |
| Values that change each run | `SYSDATE`, `GETDATE`, `NEWID`: by Java class, type and shape; arithmetic on them compared as a difference within one statement (`SYSDATE + 1 - SYSDATE`) |
| Column labels | Without case for rows; the case itself a metadata aspect |
| Java classes | `getObject`'s class per column, its own aspect |
| Errors | Vendor code, full SQL state, which `java.sql` class the exception is an instance of, and the driver's own class (`SQLServerException`). Never the message beyond the vendor's prefix. Syntax errors by SQL state and classes only: Oracle's code depends on where parsing stops |
| Update counts | Exactly, batch counts included; and how many counts a failed batch returns, since drivers differ on carrying on |
| Not compared | Outcomes that depend on caching or a victim's choice: identity and sequence gaps across restarts, deadlock victims |

## The claims ledger

For each dialect and target, one line per aspect folder: its state, its cases with their text hashes, and their
classes.

| State | When |
|---|---|
| `agrees` | Every input class listed has a case, and every case agreed at its level |
| `some agreement` | Every case agreed, but some classes have none, or some only at "both reject": thin, and shown as thin |
| `differs` | A case differed, and a person approved the difference, with its kind (stand-in too permissive, too strict, a different answer) and reason |
| `stand-in only` | Sybase: every case passes on H2 and the rule cites its source ([below](#sybase-stand-in-only)) |
| `unproven` | No case, or not run against the real database |
| `out of scope` | One of [what agreement leaves out](#what-agreement-leaves-out) |

**Each run writes a settings header** and checks it against the expected settings: the image digest;
`COMPATIBILITY_LEVEL`; the server's and database's collation; `READ_COMMITTED_SNAPSHOT`; NLS parameters read back
from `nls_session_parameters`; `@@OPTIONS` after connect; the JVM's locale and zone; the driver and its version; H2's
version; the version of the comparison rules; and the run's id. The banner is read on the administrator's (`SYSTEM`,
`sa`) connection, since a fresh user may lack `SELECT` on `v$version`.

### What is committed, while the licence question is open

The question is settled:
[results measured on Oracle's and SQL Server's free editions are committed and shown in CI](decisions/0107-results-measured-on-oracles-and-sql-servers-free-editions-are-committed-and-shown-in-ci-with-no-licence-notice.md),
with no notice of either vendor's licence. An approval commits `compared.txt` and `differences.txt` for each target,
the real database's side included, and the CI job may log counts and a failing case's values. What follows is what
held before, and is to be changed as the comparison is built.

The XE licence forbids disclosing "results of any program benchmark tests without our prior consent", and SQL
Server's terms on publishing results haven't been read in full. A committed line saying that on XE 21 aspect Y agrees
is exactly such a result, and on a public repository **a workflow run's artifacts and logs are public too**: any
signed-in GitHub user can download them, and a failing Gradle task prints expected and actual values into the log. So
**the maintainers have chosen, for now, to keep every result measured on a vendor's database out of the repository**
(the final choice is [an open decision](#open-questions), with a backlog item of its own): nothing recording an
outcome on Oracle or SQL Server is committed, uploaded or logged in the public repository, and the two lists below
that would be committed at an approval are kept, for now, in maintainers' build folders instead:

| Kept where | What |
|---|---|
| A maintainer's own build folder only, `dialect-contracts/build/real-databases/<target>/` | `claims.txt` with its states, each difference's kind and the settings header as read back; the real side's codes, rows and messages; the full answers |
| The public CI log | A pass or a fail only: no count, case path, value, code or message. The CI job uploads **no artifact** |
| Committed from step 3's start, `dialect-contracts/approved/<dialect>/<target>/` | Our own cases (in `dialect-contracts/aspects/`); `settings.txt`, the expected settings, configuration rather than output |
| Committed at an approval only once the decision allows; for now kept in a maintainer's build folder beside `claims.txt` | `compared.txt`, each case's path and hash, the run that last compared it, and the [stale-case header](#approving-a-run), no outcome; `differences.txt`, each approved difference as the case, its level, what the stand-in gave, and a reference for its reason (a page of the vendor's manual or a backlog key), **never the real database's answer, code or message, nor the difference's kind or a reason in words**, since "stand-in too permissive" beside the stand-in's rows says the real database rejects the case, and a reason naming the vendor's behaviour states it. Each run derives the kind again from both sides, so nothing needs keeping it |

Committed, those two lists together would imply that every compared case not named as a difference agreed, and
counts per aspect in the CI log would say as much, so both are disclosed results too. For now, then, the two files
stay in maintainers' build folders, the CI log keeps only a pass or a fail, and `check` keeps only the case hashes.
The alternatives the decision weighs, with their costs: running the comparison in a private repository's CI (a
private mirror, or a company's own CI), the public repository holding only cases, `settings.txt` and hashes; or
encrypting each artifact to the maintainers' keys (`age`, in the job). A fork's run is public whatever is chosen. A
company running the comparison on its own licensed database keeps everything in its own build.

**Keeping claims honest:**

* Images are pinned by digest in [`gradle/libs.versions.toml`](../gradle/libs.versions.toml), the one place a digest
  is written by hand, so a moved tag can't re-base every claim.
* `./gradlew check`, which runs without databases, **fails on a stale case**: one whose hash differs from
  `compared.txt`, a case on disk with no line there (new), or a line there with no case on disk (deleted), naming its
  aspect and case; and **on a stale target**: `compared.txt`'s header, per dialect and target, holds a hash of the
  dialect's rule folder, H2's version, the drivers' versions, the image digest and the comparison rules' version, and
  `check` fails when any differs from the working tree. So a changed rule, an H2 bump or a digest bump is caught as an
  edited case is. A dialect and target with no `compared.txt` (before its first approval) claims nothing and is
  passed over. The comparison run fails when a case's outcome differs and no approved difference names it, or when an
  approved difference no longer occurs; before the first approval it fails only when it can't run.
* A change to the comparison rules makes every case stale: it is re-measured, never re-approved by hand.
* H2 2.1.214, for Java 8 applications, is measured on the probes, on layer 2's Oracle corpora (replayed on both H2
  versions, the ledgers required equal, from step 2) and on the first increment's area, until a Java 8 trial needs
  more. An application carrying another H2 gets no measured claims; whether the loop should run its own H2 in a class
  loader of its own instead is an open question.
* A statement touched by a project's rule (the SQL record names each rule and its layer) marks the aspects it touches
  `unproven here` in the verdict.

### Approving a run

**Built so far:** a first piece of this step. `compareWithRealDatabases` runs each of Oracle's dialect cases on Oracle
Database Free 23 in a container, sends each statement as written, and holds the cases where Oracle gives other than
the case's `-- gives`, or rejects a statement, to `approved/real-databases/oracle-free-23/differences.txt`. It runs in
[the real databases workflow](../.github/workflows/real-databases.yml). Aspects, claims, the stale-case hashes,
`settings.txt`, XE 21, XE 11 and SQL Server are still to come.

The comparison runs in its own task, `compareWithRealDatabases`, which writes the detail to
`dialect-contracts/build/real-databases/<target>/` and prints only counts and case paths, in CI or not. Until the
licence decision, the detail is made only on a maintainer's machine. Oracle Free runs on arm64 and amd64, so on any
machine with Docker, Apple silicon included; XE 21, XE 11 and SQL Server are amd64 only, so a maintainer on Apple
silicon runs them on an amd64 machine, or in a private repository's CI, never the public one's. Then:

1. Run the comparison (`./gradlew :dialect-contracts:compareWithRealDatabases`), from a person's own terminal: an
   agent's sandbox blocks image pulls. From a private repository's CI, whose jobs upload one artifact per target,
   `real-databases-<target>` (artifact names are unique within a run), fetch them with
   `gh run download <run id> -p 'real-databases-*' -D dialect-contracts/build/real-databases`.
2. Read `claims.txt` and each new or changed difference.
3. `./gradlew :dialect-contracts:check -PapproveRealDatabases` copies `compared.txt` and the stand-in's side of each
   difference into `approved/`, refusing a run whose settings differ from `settings.txt` or that compared other
   rules or cases than the working tree's.
4. Commit, with the run's id in the message.

`settings.txt` takes the image digests, the drivers' versions and H2's from the version catalog, written by the build
and checked by `check`, so a digest bump is one edit; only the settings we set (collation, compatibility level, NLS
parameters, zone) are kept in it by hand.

So editing a case and pushing needs one comparison run first; for SQL Server cases that is a run on an amd64 machine.
Coverage is reported per area, with its denominator, beside the aspects every statement touches without naming them
(bind typing, nulls, collation, time zone, update counts), never as one figure, and only once the licence decision
allows.

## The real-database layer

A fourth layer of `dialect-contracts`, after layer 2 (ledgers on H2) and layer 3 (H2's schema against a recorded real
Postgres's). An engine interface, `RealDatabase`, gives connections; H2 in a dialect and HSQLDB in a mode are engines
too, so the same comparison measures them, as
[the engine is chosen by measuring each on the same corpora](decisions/0036-the-engine-that-stands-in-for-a-database-is-chosen-by-measuring-each-on-the-same-corpora-h2-until-another-measures-better.md)
proposes.

| Dialect | Targets | Isolation |
|---|---|---|
| Oracle | From GitHub's registry, `ghcr.io/gvenzl/...`, pinned by digest: `oracle-xe:21-slim-faststart` as the baseline nearest 19c (amd64 only); `oracle-free:23-slim-faststart` to see what 23ai changed (amd64 and arm64, so maintainers on Apple silicon run it locally); and `oracle-xe:11-slim` (amd64 only) as the **old-application profile**: 11g rejects `FETCH FIRST` and `OFFSET`, identity columns, names over 30 characters and `LISTAGG ... ON OVERFLOW`, so only it can show the stand-in too permissive for them, and Hibernate before 5 still pages it with `ROWNUM`. Through `testcontainers-oracle-xe` (whose default tag is 18, so the tag is always given) and `testcontainers-oracle-free`. Drivers: ojdbc11 on 23 and 21; ojdbc6 (11.2.0.4) on 11, which can't log on to 12c and later (ORA-28040) | A user (schema) per script, dropped with `DROP USER ... CASCADE`; cases that leave no state inside a rolled-back transaction; DDL cases in a fresh schema. A new pluggable database per case would take minutes |
| SQL Server | `mcr.microsoft.com/mssql/server:2019-latest` pinned by digest, through `testcontainers-mssqlserver`, x86-64 only. Its test database's `COMPATIBILITY_LEVEL` is set and recorded, but approximates query semantics only: 2019 accepts levels 100 to 150, and `IIF`, `CONCAT`, `TRY_CONVERT`, `FORMAT` and `OFFSET ... FETCH` work at every level, so it **can't show the stand-in too permissive for SQL Server 2008-era code**, and levels 90 and 80 can't be set at all. A claim reads "SQL Server 2019 at compatibility level 100", never "SQL Server 2008". The 2017 image (levels 100 and up too) is added only if a trial's production server is 2012 to 2016 | A schema per script; cases in rolled-back transactions, which SQL Server's DDL allows |
| Postgres | Zonky's embedded Postgres, as `RealPostgres` already is | A database per case, as today |
| Sybase | **None used.** Community images exist (`datagrip/sybase`, ASE 15.7 and 16.0, pushed by JetBrains for its own tests; `nguoianphu/docker-sybase`, stating ASE 16.0 Developer Edition). Their right to redistribute SAP's binaries is doubtful and they are unmaintained, so this repo's public CI doesn't pull them | A team with a licensed server names it by URL |
| Any | `-PrealDatabaseUrl` and a credentials file outside the repository | For a company checking its own rules on its own licensed server; results stay in its build |

Digests read so far, from Docker Hub's index (GHCR's are read and confirmed equal in step 3, with XE 11's):
`oracle-free:23-slim-faststart` `sha256:cebd977833411a42170777d8e9ccf616a028a2bb137ae96498354ab6c7510268` (the tag
moves); `oracle-xe:21-slim-faststart` `sha256:f82bccdf6020d27373fdf0e93046b63eb3f777a0289e329d9839feebaf4555de`.

### Sybase: stand-in only

Sybase's cases run on H2 alone. A Sybase rule ships when its cases pass on H2 **and** it cites its source: a page of
SAP's manuals, or a script known to run on ASE (Quartz's, Spring Batch's). Its aspects show as `stand-in only` in the
ledger, never `agrees`, and a start's verdict repeats the label: "compiles on the stand-in; unproven against
Sybase". Running the same cases on the SQL Server container may pick which differences to look at first, labelled
so, never as a claim. Every gate in these plans reads "agrees, or for Sybase, stand-in only with a cited source".

**Testcontainers** 2.0.5: class version 52, so Java 8 (read); its modules are now `testcontainers-<name>`, with JUnit
4 support removed, depending on SLF4J 1.7.36 and docker-java. 2.x is needed anyway: Docker Engine 29 raised its
minimum API version to 1.44. ojdbc and mssql-jdbc come from Maven Central.

**Licences of what is pulled:**

| Image | Terms | May CI pull it? | May its outcomes be committed? |
|---|---|---|---|
| `gvenzl/oracle-free`, `gvenzl/oracle-xe` | Build scripts Apache 2.0; the database under Oracle's Free Use Terms (Free), or the older XE licence (XE 21, 18 and 11), which forbids disclosing "results of any program benchmark tests without our prior consent" | Yes, for testing; the Free Use Terms' own page refuses automated fetches, so a maintainer reads it | **Not until the maintainers decide**: [what is committed](#what-is-committed-while-the-licence-question-is-open) |
| `mcr.microsoft.com/mssql/server` | `ACCEPT_EULA=Y`; Developer edition for non-production use; its terms on publishing results to be read in full before step 4's first run | Yes, for testing | Not until the maintainers decide |
| Zonky's Postgres | The PostgreSQL licence | Yes | Yes |

**Not under the agent.** `dialect-contracts`' tests run without the agent today, and `compareWithRealDatabases`
stays so, as the Gradle plugin's TestKit tests do: it talks to the Docker socket and to containers, which
[container engines' sockets are refused unless allowed](decisions/0027-connections-to-other-programs-on-the-machine-are-allowed-and-reported-and-container-engines-sockets-are-refused-unless-allowed.md)
would have to allow, giving that JVM a route to anything. It is a task and JVM of its own, never beside airgapped
tests, and not in `check`. The task sets `-Duser.language=en -Duser.country=US -Duser.timezone=UTC`,
`TESTCONTAINERS_RYUK_DISABLED=false` and the image strings explicitly, so a maintainer's
`~/.testcontainers.properties` can't change the run.

**In CI.** `.github/workflows/real-databases.yml`: one job per database on `ubuntu-latest` (4 CPUs, 16 GB; Oracle
Free is limited to 2 CPU threads and 2 GB, SQL Server needs 2 GB), on a push changing `dialects/`,
`dialect-contracts/` or `gradle/libs.versions.toml` (H2's, the drivers' and the images' versions), but not one
changing only `dialect-contracts/approved/**`, so committing an approval doesn't start another full comparison;
nightly, by `workflow_dispatch`, and by `workflow_call` from the release workflow, which needs it to pass. Images come
from GHCR and Microsoft's registry, so no login and no secret is needed. In the public repository the jobs upload no
artifact and log only a pass or a fail
([what is committed](#what-is-committed-while-the-licence-question-is-open)); a fork's pull request runs the same
jobs, whose log is as public as any. A private repository's CI, where the maintainers run one, uploads
`real-databases-<target>` per job. Oracle's start
gets three minutes and SQL Server's one; a start is retried once and never a case; a failed start fails as "no
comparison" without writing the ledger. Each corpus's time is measured in the first increment before any budget is
promised.

**Beyond statements:**

* **Stubs:** a real procedure created in the container, its calls recorded by the comparison itself, turned into a
  stub mechanically, replayed on the stand-in and compared:
  [checking the stub engine](stored-procedure-stubs-plan.md#checking-the-stub-engine).
* **The transaction model:** scripts run on the container and on H2, Hermitage-style:
  [checking the model](transaction-behaviour-plan.md#checking-the-model).
* **The examples:** each example's container gets its real vendor script and seed data, named in the example; its
  behaviours are approved on the real database, then the stand-in compared with them.

## From a difference to a rule or a known difference

Every difference ends in one of three places, in the same commit as its case:

1. **A rule and its case,** if a rule can make H2 give the real answer without changing any other statement's
   meaning, with a `!leaves-alone` case beside it.
2. **An approved known difference** in `differences.txt`, with a reference for its reason (Oracle's integer division
   needs types; `DATETIME`'s rounding, each as a page of the vendor's manual or a backlog key while
   [the licence question is open](#what-is-committed-while-the-licence-question-is-open)); its kind is derived again
   by each run.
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
| Error messages beyond the vendor's prefix | Codes and classes compared |
| The vendors' drivers on the wire | The stand-in answers above the driver, so a driver's connect-time SQL never reaches it |

## Recognising a connection

**One reader of database addresses**, in `dialects.urls`, replacing the agent's `JdbcUrls` and the loop's
`JdbcAddresses`. It is **rewritten from OpenTelemetry's Java instrumentation** (`OracleUrlParser`, `MssqlUrlParser`,
`JtdsUrlParser`; Apache 2.0, read): about 1,300 lines leaning on `java.util.logging` (forbidden here), `ParseContext`,
`DbInfo` and `ServerTarget`, so it is budgeted as a rewrite to this repo's limits, with a NOTICE line and their test
URLs as the check. Those URLs, about 70 for Oracle, SQL Server and jTDS, go into `dialects/src/test/resources/urls/`,
`<url>`, tab, the address token, tab, the database, a line; the agent's and the loop's existing cases, step 1's
`JdbcUrls` stopgap cases included, move there too. Added: jConnect's form, `jdbc:jtds:sybase:` with port 7100, and the old forms below.

| Driver | Forms | Usual port |
|---|---|---|
| Oracle thin and OCI | `@host:port:SID`; `@//host:port/service`; EZConnect with `?key=value`; a TNS descriptor with several addresses; `@ldap://...`; `user/password@...`, the password removed as [the redirect decision](decisions/0032-under-the-local-start-loop-a-jdbc-connection-to-a-systems-host-goes-to-its-stand-in-however-the-url-was-built.md) requires; `@alias` from `tnsnames.ora`, named by the system's settings as `tns:<alias>` | 1521 |
| Microsoft, `com.microsoft.sqlserver.jdbc.SQLServerDriver` | `jdbc:sqlserver://host[\instance][:port][;databaseName=db]`; `serverName`, `portNumber`, `instanceName` properties | 1433 |
| Microsoft's SQL Server 2000 and 2005 driver | `jdbc:microsoft:sqlserver://host:1433;DatabaseName=db` | 1433 |
| DataDirect, WebLogic | `jdbc:datadirect:sqlserver:`, `jdbc:weblogic:sqlserver:`, `jdbc:datadirect:sybase:` | |
| jTDS | `jdbc:jtds:sqlserver://...`, `jdbc:jtds:sybase://...` | 1433; 7100 |
| jConnect, `com.sybase.jdbc4.jdbc.SybDriver` (and `jdbc3`, `jdbc2`) | `jdbc:sybase:Tds:host:port[/db]` | 5000 or 4100; too common to mean Sybase alone, so recognised by scheme or named by the system's `"dialect": "sybase"` |

`Dialects.of` in the loop learns `jdbc:oracle:`, `:1521`, `jdbc:sqlserver:`, `jdbc:jtds:` and `jdbc:sybase:`, and
its message stops saying "Postgres or MySQL, for now". The system's new `dialect` and `version` fields go into
[the loop's settings schema](../schema/airgap-local-start.schema.json) and `LocalStartSettings` in the same step.

### The redirect line

Defined once, in step 2, for every later use. `jdbc-redirects.txt`, one system a line, fields separated by tabs (so
paths may hold spaces):

```
<system> \t <address> \t <dialect> [\t <key>=<value>]...
```

`<address>` is `host:port`, `tns:<alias>` or `host\instance`. A SQL Server URL or set of properties giving both an
instance and a port makes `host:port`, since mssql-jdbc then connects to the port and ignores the instance;
`host\instance` only when no port is given. The keys are `schema=<file>`, `stubs=<file>` (from
[the stubs plan](stored-procedure-stubs-plan.md)) and `version=<version>`; an unknown key refuses the line, so from
step 2's agent on, an older agent can't misread a newer loop's. Before that, today's agent splits a line on
whitespace into `<host> <port> <dialect> [schema]`, so a step-2 line read by it gives a key that matches nothing, and
a new agent refuses an old loop's line: either way the connection fails closed to the network hooks. So that this is
never silent, **the agent reports each line it refuses**, one report line of kind database naming the file, the
line's number and the reason, and a person sees why nothing was redirected. Files stay limited to the project's
`testing/` folder and the report's folder, as today. `RedirectLines.read` and `DialectStandIns.lineFor` change
together; the driver isn't in the line, since the hook knows it at connect.

### Connections without a URL

The only entry today is `JdbcRedirects.connect(driver, url, info)`, from advice matching a driver's two-argument
`connect`. Read in the drivers' bytecode:

| Entry point | Reaches the hook today? |
|---|---|
| ojdbc's `DriverManager` path | Yes |
| ojdbc's `OracleDataSource` (and its pooled and XA kinds) | **No:** calls `OracleDriver.connect(String, Properties, AbstractConnectionBuilder)`, the three-argument overload, which the two-argument one calls, not the reverse |
| mssql-jdbc's data sources | **No:** `getConnectionInternal` merges the URL into `Properties` and calls `SQLServerConnection.connect(Properties, SQLServerPooledConnection)`, bypassing `Driver.connect` |
| jTDS's `JtdsDataSource` | Yes, through `Driver.connect(String, Properties)` |
| jConnect | Unknown: not on Maven Central, so it can't be probed; a test driver in a `com.sybase` package shows only that the hook doesn't pass the package over |

So the fix is likely two more advice matches, a few days' work: the three-argument `OracleDriver.connect`, which still
carries a URL and goes to today's entry; and `SQLServerConnection.connect(Properties, ...)`, whose address is in
`serverName`, `portNumber`, `instanceName` and `databaseName`. That one gets a second entry,
`JdbcRedirects.connect(RedirectRequest)`: a small value object holding the address token, the database, the
`Properties` and the driver's loader, since the rule allows three parameters. Step 1's probe confirms the table by
outcome before step 2 builds on it. `getXAConnection().getConnection()` is probed only to record what happens: XA and
application servers stay out of scope until a trial needs them.

## Each dialect

Each is a folder of rules under `dialects/src/main/resources/.../<dialect>/`. The first rules come from the probes,
the corpora and a trial; the research's catalogues are the queue, not a promise.

| | Oracle (`oracle`) | SQL Server (`sqlserver`) | Sybase (`sybase`) |
|---|---|---|---|
| H2's mode | `MODE=Oracle;DEFAULT_NULL_ORDERING=HIGH` | `MODE=MSSQLServer;DATABASE_TO_UPPER=FALSE;CASE_INSENSITIVE_IDENTIFIERS=TRUE` | `MODE=MSSQLServer;DATABASE_TO_UPPER=FALSE`, its own `dialect.properties`: ASE's default sort order is binary (to confirm in SAP's manual), so names are case-sensitive too |
| Named settings | `version` | `version`; `ignore_case` (on, as most installations; `IGNORECASE=TRUE` changes only `VARCHAR` columns made after it) | `version`; `ignore_case` (off); `ddl_in_tran`; `chained`; `ansinull`; `string_rtruncation` |
| Reported product and version | `Oracle`, a banner of the real shape, from `version` | `Microsoft SQL Server`, `15.00.xxxx` from `version`; driver name as the application's driver gives it (`Microsoft JDBC Driver 12.4 for SQL Server`) | `Adaptive Server Enterprise`, from `version`; jTDS's service pack in the minor version, as Hibernate unpacks it |
| Schemas | The connecting user's own schema, made on first connect (`CREATE SCHEMA IF NOT EXISTS`) and set per session; `SET CURRENT_SCHEMA` to `SET SCHEMA`; catalog lookups qualified with the session's `CURRENT_SCHEMA` | `dbo`, made and the default; `db.schema.t` to an H2 schema `db_schema`; `USE db` to `SET SCHEMA`, never skipped | As SQL Server's |
| Start-up queries the pack answers | `database_properties` (`MAX_STRING_SIZE`), `SYS_CONTEXT('USERENV', ...)`, `v$version` | `sys.databases(name, compatibility_level)` and `DB_NAME()`: Hibernate 6.6 and later rethrow this query's failure, so start-up fails without it; its answer, built from `version`, *is* Hibernate's dialect version | `@@options`, `@@maxpagesize` |
| Pack, first entries | `user_tables`, `all_tab_columns`, `user_sequences`, `all_sequences` (which Hibernate's Oracle dialects query; to confirm), `user_constraints`; `TO_NUMBER`, `MONTHS_BETWEEN`, `NEXT_DAY` in `dialects.functions`, written after reading HSQLDB's (BSD-style) | `DATEPART`, `DATENAME`, `EOMONTH`, `SYSDATETIME`, `GETUTCDATE`, `IIF`, `STUFF`, `REPLICATE`, `OBJECT_ID`; `sys.tables`, `sys.columns`, `sys.databases` with Babelfish's `sys_views.sql` (Apache 2.0) as their column contract | Domains `unichar`, `univarchar`, `unitext`, `sysname`, `bigdatetime`; `char_length`, `str_replace`, `datalength`; `sysobjects`, `syscolumns` |
| Rewrites, first entries | Strip storage clauses; `CASCADE CONSTRAINTS` to `CASCADE`; `NOORDER`, `NOKEEP`, `NOSCALE`, `GLOBAL`, `SESSION` off sequences; `NUMBER(*,0)` to `NUMBER(38,0)`; column type `LONG` to `CLOB` (H2 reads `LONG` as `BIGINT`), `LONG RAW` left alone; global temporary tables to `LOCAL TEMPORARY ... TRANSACTIONAL`, made per session (H2's temporary tables are shared by default); `ROWID` to `_ROWID_`; `CONNECT BY LEVEL <= n` alone to `SYSTEM_RANGE` | Strip `ON [PRIMARY]`, `CLUSTERED`, `WITH (PAD_INDEX ...)`, bare `(NOLOCK)`, `OPTION (...)`; `@@IDENTITY` to `SCOPE_IDENTITY()`; the `OBJECT_ID` guards to `IF [NOT] EXISTS`; `#t` to `LOCAL TEMPORARY ... TRANSACTIONAL`; `OUTPUT INSERTED.x` to `SELECT x FROM FINAL TABLE (INSERT ...)`; `FOR XML PATH('')` aggregation to `LISTAGG` | SQL Server's, plus `numeric(p,0) identity`; `= NULL` to `IS NULL` where `ansinull` is off; strip `holdlock`, `noholdlock`, `readpast`, `lock datarows` |
| Skips, first entries | `ALTER SESSION SET NLS_...`, `PURGE RECYCLEBIN`, `ANALYZE`, `GRANT`; PL/SQL triggers, the sequence default put on the column | `SET ANSI_NULLS ON`, `SET ANSI_PADDING ON`, `SET ANSI_WARNINGS ON`, `SET QUOTED_IDENTIFIER ON` (the defaults), `GRANT`, each anchored at the start of one statement of a split batch, never found anywhere in a batch | `set textsize`, `set clientname`, when the application or its pool sends them (a driver's own connect-time SQL never reaches the stand-in) |
| Refused by name, with a verdict line | | `SET ANSI_NULLS OFF`, `SET QUOTED_IDENTIFIER OFF` and the other `ANSI_` options off, which change what later statements mean (`= NULL`; `"..."` as a string); `IF`, `DECLARE` and `@var` batches, until a trial shows a shape worth a rule | As SQL Server's, except `ansinull` and `quoted_identifier`, which are its settings |
| Taken before H2 | Procedure calls and anonymous blocks with a stub | `SET NOCOUNT ON\|OFF`, kept per session and read by the result stream, which drops DML counts while it is on; `BEGIN [TRAN]`, `COMMIT [TRAN] [name]`, `ROLLBACK [TRAN] [name]`, `SAVE TRAN`, `@@TRANCOUNT` (H2 parses `BEGIN`, and reads `COMMIT TRANSACTION x` as its own two-phase commit, 90129); `SET IDENTITY_INSERT`, remembered per table (explicit ids refused with 544 when off; on `OFF`, the identity restarted past the largest); `SET XACT_ABORT`; `EXEC` and `{call}` with a stub | The same; `set quoted_identifier`, kept per session and read by the lexer; `set chained` (226 inside a transaction); `SET ROWCOUNT n`, applied to later queries |
| Batches | | One `execute` may carry `SET NOCOUNT ON; INSERT ...; SELECT SCOPE_IDENTITY()`. H2 would run all three but return only the first count (measured), so the batch is split on the lexer's tokens and answered as **one result stream** (`execute`, `getResultSet`, `getUpdateCount`, `getMoreResults`), filtered per driver (jTDS's `lastUpdateCount`), in `dialects.streams`; stubs reuse it. With `NOCOUNT` on, that batch's first result is the result set, as on the server | As SQL Server's |
| Lexer | `'...'`; `q'[...]'` with any delimiter; `N'...'`; `"names"`; block comments **not** nested; a PL/SQL block kept whole; `/` alone on a line. Flyway's `OracleParser` (Apache 2.0) the reference, its cases copied with attribution | `[names]` with `]]`; `N'...'`; `0x`; `@variables`; `#temp`; nested block comments; `GO` alone on a line, matched as Flyway's `SQLServerParser` does | As SQL Server's; `"..."` a string when `quoted_identifier` is off, its default |
| Known gaps until a parse rule | `(+)`; `CONNECT BY` beyond the row generator; `INSERT ALL`; `MERGE`'s `DELETE WHERE`; `INSTR` with four arguments (a syntax error in H2) until a pack function and rewrite | `APPLY` (H2 has no `LATERAL`, so only a one-column, one-row shape could become a subquery); `SELECT ... INTO`; `MERGE ... BY SOURCE`; `CONVERT` with a style (a pack function, after Babelfish's `sys.babelfish_conv_*` helpers); `SUBSTRING` with a start below 1, which H2 counts from the end in every mode; `LEN` of a `VARCHAR` with trailing spaces | `*=` and `=*` (gone from SQL Server, so never compared); `SELECT ... INTO` |

`NoOps`' aggregate list and constraint naming become per-dialect data: `names_constraints=false` for Oracle and SQL
Server, whose generated names can't be predicted.

**Parse rules** wait for a trial that needs one. Then: JSqlParser in the parsing jar above, 4.9 the last on Java 8 so
the jar works for Java 8 applications too; `(+)` first, after SQLGlot's `eliminate_join_marks` (MIT) and
JSQLTranspiler's visitor structure (Apache 2.0). No open converter for `CONNECT BY`, `*=` or `SET ROWCOUNT` was found.

### H2 for Java 8 applications

H2 from 2.2 needs Java 11, and an old Oracle application is often on Java 8, yet `DialectStandIns.withH2` fetches
2.5.252 for every start. Decided: **the application's own H2 when it has one** (as today, with no measured claims
unless it is a pinned version); otherwise the loop reads the start's Java version and fetches 2.1.214 for Java 8 to
10, 2.5.252 from 11.

* **One choice, for the start and the check.** `H2Jars.fetched` serves both the start (`DialectStandIns.withH2`) and
  the statement check (`H2Jars.of`, from `LoopRun`), and `CheckCommand` runs the check on the start's own java. So the
  choice goes in `H2Jars.fetched(libraries, java)`, used by both: if only `withH2` learned it, the check on JDK 8 would
  load 2.5.252 and fail with `UnsupportedClassVersionError`, and the ladder's gate would decide on another H2 than the
  start runs. `airgap-postgres.properties` gains `h2forjava8=com.h2database:h2:${h2forjava8}` beside `h2`, and
  `postgresJars` gains `libs.h2forjava8`, so `airgap-postgres-sha256.properties` carries its jar's SHA-256. A test
  shows the check's command and the start's class path get the same H2, on a Java 8 start and a Java 11 one.
* **Reading the Java version.** From the `release` file of the JDK that `bin/java` belongs to: in `bin/java`'s
  parent's parent, then one folder further up, since on JDK 8 `java.home` is `<jdk>/jre` (the Maven side's java is
  `java.home/bin/java`, by `RunningJava`) and the file is in `<jdk>`. With no `release` file (a JRE, or a vendor's
  layout), 2.1.214, which runs on every JDK, and the start's report says so.
* **An application whose own H2 is older than 2.1.210** is refused by [the security rule](#security), whatever its
  Java: the loop can't add a second H2 beside it on one class path, so the start's report says "H2 `<version>` on the
  class path is older than 2.1.210, which runs a script named in its URL (CVE-2022-23221): upgrade it, to 2.1.214 on
  Java 8". Whether the loop should instead run its own H2 in a class loader of its own is
  [an open question](#open-questions).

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

**The driver's own class.** Where the application's driver is on its class path, the stand-in makes the driver's
class too, reflectively through the driver's loader (the driver's jar is on the class path, unnamed, so this works on
every JDK): for mssql-jdbc, `SQLServerException` through its one public constructor,
`SQLServerException(SQLServerError)`, the `SQLServerError` made through its package-private constructor and given
its number and severity by its public setters (read in mssql-jdbc 12.8.1's jar), so `catch (SQLServerException e)`
fires and `getSQLServerError()` answers; for ojdbc, its `java.sql` subclass with an
`oracle.jdbc.OracleDatabaseException` as the cause (to confirm). Without the driver, the `java.sql` class alone. "Same error" compares the driver's class, so an aspect can't agree while the
application's `catch` of the vendor's class would miss.

**Where it runs:** only at the outermost edge, after `ListenedCall`, with H2's exception as the cause. `[on <code>]`
rules, the SQL record and `StatementCheck` all key on H2's codes, so they read H2's code from the cause; the record
keeps both (`h2_code`, `vendor_code`), and its schema gains the field in the same step. The exception is made
reflectively through the application's loader. The driver is the one `SqlDialects` already knows. A
`BatchUpdateException`'s counts are kept. An H2 code with no line is left as it is and counted in the report, errors
from `ResultSet` getters included.

**Sources, and the first table.** SQL Server's codes come from Babelfish's `error_mapping.txt` (Apache 2.0): about
170 lines from a Postgres SQL state (the same standard states H2 uses) and a message pattern to a Transact-SQL number,
so it maps onto H2 almost line for line, and is the starting point for Sybase's shared numbers. mssql-jdbc's state
table is copied with attribution (MIT). Oracle's and Sybase's codes come from Spring's `sql-error-codes.xml`. Which
errors end the statement, the batch or the transaction comes from Babelfish's explicit lists, not severities:
[the transaction model's error classes](transaction-behaviour-plan.md#error-classes). In `dialect-contracts`,
Spring's `SQLErrorCodeSQLExceptionTranslator` and Hibernate's dialects serve as test oracles: the stand-in's exception
and the container's must translate to the same class. Each line ships once it agrees on the container, or for Sybase,
stand-in only with a cited source.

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

## Corpora and end-to-end subjects

Layer 2 and the real-database layer replay each corpus through the dialect rules. Scripts are split by Liquibase 4.x's
`StringUtil.processMultiLineSQL(text, true, true, delimiter)` (already a dependency of `dialect-contracts`, respecting
quotes and comments, with an end delimiter such as `\nGO` or `\n/`). Liquibase is **held below 5.0** by a rich
version, `strictly("[4.33,5.0)")`, with a note: 5.x is under the Functional Source License (5.0.4's POM, read), which
isn't open source. Flyway 9.22.3's parsers (Apache 2.0, Java 8) are the fallback where PL/SQL blocks defeat it.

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
| **`examples/oracle-hr`, our own, step 2's subject** | Ours (MIT), over HR's tables and sequences (MIT) | A Java 8 Spring Boot 2.7 application with Hibernate 5.6 (nested `ROWNUM` paging) and Liquibase 4.x, through ojdbc8, started under the loop on JDK 8: Hibernate's Oracle start-up queries, the 2.1.214 path, and no procedures, so no stubs. Chosen because the candidates below don't fit step 2: HRWebApp needs a `REF CURSOR` stub, and Openfire configures its database through a setup wizard and `openfire.xml` |
| Openfire, on each of its three scripts | Apache 2.0 | Plain JDBC on all three, through jTDS, mssql-jdbc and ojdbc; whether its Sybase support still works is to confirm |
| Oracle's HRWebApp with the HR schema | Apache 2.0, MIT | An anonymous block calling a package function that returns a `REF CURSOR` (step 6) |
| Guacamole's JDBC authentication | Apache 2.0 | MyBatis on SQL Server (step 4) |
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

"Borrow" means read and re-implemented to this repo's limits, nothing copied.

| Component | Choice | Licence, Java, where |
|---|---|---|
| The engine | **Reuse H2**; HSQLDB measured as an engine in the same layer | MPL 2.0 or EPL 1.0; BSD-style |
| Case format, runner, live comparison | **Reuse Quidem** in `dialect-contracts`; build the custom commands and the value rules | Apache 2.0, Java 8, `net.hydromatic:quidem:0.12` |
| Probes | **Copy** H2's `compatibility.sql` and mode scripts as the start; write as JUnit tests | MPL 2.0 or EPL 1.0, headers kept |
| Address reading | **Borrow** OpenTelemetry's three URL parsers; **copy** their test URLs | Apache 2.0, Java 8 |
| Script splitting | **Reuse** Liquibase 4.x's splitter (held below 5.0); Flyway 9.22.3 as fallback | Apache 2.0, Java 8 |
| Lexers | **Build**; **borrow** Flyway's `OracleParser` and `SQLServerParser` rules, **copy** their cases | Apache 2.0 |
| Error translation | **Copy data**: Babelfish's `error_mapping.txt` and `err_handler.c`'s lists, mssql-jdbc's state table, Spring's `sql-error-codes.xml`; **reuse** Spring's and Hibernate's translators as test oracles; **build** the translator | Apache 2.0, MIT |
| Catalog views for SQL Server | **Borrow** Babelfish's `sys_views.sql` column lists and types | Apache 2.0 |
| Aspect names for SQL Server and Sybase | **Copy** Babelfish Compass's `BabelfishFeatures.cfg` section names | Apache 2.0 |
| Missing functions | **Borrow** HSQLDB's `MONTHS_BETWEEN`, `NEXT_DAY`, `TO_NUMBER` (they lean on its `Session` and types); **build** the simple Transact-SQL ones; orafce's expected files as cases | BSD-style |
| Parse rules, when a trial needs one | **Reuse** JSqlParser 4.9 in an isolated jar; **borrow** SQLGlot's `eliminate_join_marks` and JSQLTranspiler's structure | Apache 2.0; MIT |
| The result stream and procedure answers | **Build** in `dialects.streams` and `dialects.calls` (reflective proxies, 150-line files); **borrow** Mockrunner's result-stream rules and jOOQ's `MockFileDatabase` format: [stubbing stored procedures](stored-procedure-stubs-plan.md) | Mockrunner License; Apache 2.0 |
| Recording answers, in the comparison | **Reuse** the JDK's `CachedRowSet`, in `dialect-contracts` only | The JDK |
| Transaction model | **Build**; **copy** Hermitage's cases with attribution and Babelfish's error classes | CC BY 4.0; Apache 2.0 |
| Real databases in CI | **Reuse Testcontainers 2.0.5**: `testcontainers-oracle-free`, `testcontainers-oracle-xe`, `testcontainers-mssqlserver` | MIT, Java 8 |
| The claims ledger | **Build**, extending `Ledger` | |

## Extending the conformance layer

For now, two layers: shipped (in `dialects`) and the project's (`testing/airgap-dialects/<dialect>/`), both data,
each rule with its case. The add-a-dialect-rule skill writes a project rule in the shipped layout, ready to share
back. Company packs fetched by coordinates, stable rule ids with override by id, Java function libraries from a
project, and a declining callback found through `ServiceLoader` wait for a trial that needs one; so rule ids aren't
imposed on every rule now.

## Security

The dialect rules run inside the application's JVM. H2 can run Java (`CREATE ALIAS ... AS`, `CREATE TRIGGER ... AS`), load
classes (`CREATE AGGREGATE ... FOR`, `CREATE TABLE ... ENGINE`, `SET JAVA_OBJECT_SERIALIZER`), reach another database
by URL (`CREATE LINKED TABLE`, `LINK_SCHEMA`), read and write files and URLs (`RUNSCRIPT FROM`, `SCRIPT TO`,
`BACKUP TO`, `FILE_READ`, `FILE_WRITE`, `CSVREAD`, `CSVWRITE`), and before 2.1.210 ran a script named in its URL
([CVE-2022-23221](https://nvd.nist.gov/vuln/detail/CVE-2022-23221)), as its URL's `INIT` setting still does.

**Two JVMs run H2, guarded differently.** In the start, H2 runs in the application's JVM under the agent, whose
network and file hooks see what H2 does, as [the security plan](security-plan.md) has it for migrations. The
statement check runs in a JVM of its own **without the agent** (`CheckCommand`), as H2's administrator, running the
pack, the schema file, the rules' output and the application's recorded statements; there the refusals below are the
only guard. So, from step 2, the check refuses every statement it would run that holds a refused token before running
it, writing it `rejected` with the token as its message, and the start refuses the same in what packs and rules add.
Running the check's JVM under the agent too, in refuse mode as the loop's starts are, would remove the gap at its
root, and is the alternative recorded: it needs the agent's settings and report in the check, whose JVM today keeps
the agent's classes where JDBC's can't be seen.

* **Rules can't add code, reach a host or touch files** (step 2). Refused by token, after lexing, wherever read (a
  project's pack, a rule's output, a schema file, and every statement the check runs): `CREATE ALIAS ... AS` (Java
  source), `CREATE TRIGGER ... AS` (source), `CREATE LINKED TABLE`, `LINK_SCHEMA`, `CREATE AGGREGATE`, `ENGINE`,
  `JAVA_OBJECT_SERIALIZER`, `RUNSCRIPT`, `SCRIPT ... TO`, `BACKUP`, `FILE_READ`, `FILE_WRITE`, `CSVREAD`, `CSVWRITE`,
  `INIT` in any URL a rule or setting gives, and JNDI names; refused when read and when a rule fires, each with a
  probe case. `CREATE ALIAS ... FOR 'class.method'` and a trigger's class are allowed only from `dialects.functions`,
  the functions jar's package, and a listed JDK method whose class names only `java.base` types
  (`java.util.UUID.randomUUID`, which the Postgres pack's `UUID_GENERATE_V4` uses). A rule's output **may call** an
  alias the shipped pack or a reviewed project pack defines (`INSTR` with four arguments, `CONVERT` with a style, once
  they are pack functions); what is refused is rule output that defines code or touches files or URLs. The
  add-a-dialect-rule skill stops suggesting source.
* **No raw URL settings** (step 2). A project changes only named settings, each a plain word or number.
* **H2 at 2.1.210 or later,** or refused, saying why ([H2 for Java 8 applications](#h2-for-java-8-applications)).
* **Never a console or a server;** stubs are data ([safety](stored-procedure-stubs-plan.md#safety)).
* **The comparison's credentials** are made per run, never committed; it never runs under the agent beside airgapped
  tests.

### The administrator split, deferred

The aim was that the application is not H2's administrator, so neither its SQL nor a rule's output could run
`CREATE ALIAS`, `RUNSCRIPT` or `CREATE LINKED TABLE` (a non-administrator gets 90040 for all three, measured). Measured too: **a
non-administrator can't connect with `DB_CLOSE_DELAY=-1` in its URL** (90040), which every dialect's URL carries, and
can't read `PUBLIC` tables without a grant (90096). So the split needs each dialect's URL divided into database
settings, given only on the administrator's first connection (`DB_CLOSE_DELAY`), and session settings any user may
give (`MODE`, `DEFAULT_NULL_ORDERING`, `DATABASE_TO_UPPER`, `CASE_INSENSITIVE_IDENTIFIERS`, measured accepted; the
Postgres URL's `NON_KEYWORDS` and `SCHEMA_SEARCH_PATH` to probe); pack views granted to `PUBLIC`; each user made on
first connect with a schema it owns; and the set of packed databases keyed by database and user.

**Deferred to a step of its own (9), for every dialect at once,** because:

* on Postgres and MySQL it changes the user model under every approved ledger, Fineract's included, Petclinic's
  behaviours and JHipster's start: their applications write to `public`, which a non-administrator would own only by
  a grant to be probed, or lose for a schema of its own. Doing it for the new dialects only would leave two user
  models in `H2StandIns`;
* [the agent guards against accidental calls, not hostile code](decisions/0002-the-airgap-agent-guards-against-accidental-calls-from-old-code-not-against-hostile-code.md);
  in the start, H2 runs under the agent, whose hooks see any host or file it reaches; and in the check's JVM, which
  runs without the agent, the refusals above stop the routes by which a rule, pack or statement adds code, reaches a
  host or touches a file;
* Oracle's user-as-schema needs no split: the administrator session makes and sets the schema.

Until then, Postgres and MySQL keep today's model unchanged, and `Lookups` stays on the application's session in
every dialect, as [the bug fix](#three-existing-bugs-fixed-first) requires; the administrator's connection, when it
comes, is only for packing and making users. The functions jar and `SETVAL`'s move out of Java source come in the same
step. If a company's security review asks for it sooner, it moves before step 4.

## Steps

Each step ends with `./gradlew check` passing, is a deliverable in [the backlog](../plan/airgap-backlog.yaml), and
updates [what H2 does in each database's dialect](database-dialects.md) and [the design](design.md) where users see a
change. Code in `agent`, `dialects`, `shared` and `local-start` uses Java 8's APIs only; on the agent's hook path, and
wherever a loop's body throws a checked exception, leaves early, keeps a running value or only appends to a
`StringBuilder`, it is a for-each loop.

**1. The de-risking week.** Ready to start: it needs nothing still open under
the-local-start-loop-redirects-jdbc-urls-built-in-code (the database report line, redirects to child processes, the
`;` split).
* [The package split](#package-layout) first, with `CheckCommand.CHECK` (done); `RuleFiles` as a map from file name
  to reader (`LinkedHashMap<String, BiConsumer<RuleFiles, String>>`).
* `:dialects:mutationTests`, run weekly and before a release, as
  [mutation testing runs weekly and before a release](decisions/0106-mutation-testing-runs-weekly-and-before-a-release-not-in-the-full-check-or-on-each-push.md)
  has it: the skip, the deferred statement and the back-references are deciding code.
* [The three bug fixes](#three-existing-bugs-fixed-first), with their JUnit tests, and
  [the skipped verdict](#the-skipped-verdict-end-to-end) for every kind of skip, through `StatementCheck`'s line,
  the check's schema, `Checked`, `Verdicts`, `SchemaRound` and `NamedByH2`; then `:dialect-contracts:test` and
  `:examples:check`. Fineract's 94 "changes no rows" lines come from plain statements, so expect no change; the check's
  verdicts change honestly (skips now read `skipped`, not `compiled`), and are read before approving.
* H2 fact probes, in `dialects`' `probes` source set ([the cases](#the-cases)), with minimal `oracle/` and `sqlserver/`
  `dialect.properties` **without `product=`** (or Hibernate would see Oracle 16.0): paging (`LIMIT` refused in Oracle
  and MSSQLServer modes, `FETCH FIRST` everywhere, `TOP` only in MSSQLServer), a multi-statement `execute` (all run,
  one count back), a non-administrator's rights, the transaction words, empty strings in Oracle mode, then
  [the rest](#facts-the-probes-must-settle) and the transaction plan's H2 probes, so they live in one place. The
  source set is `probes`, compiled to release 8 on `libs.junit5.bom`, and `probesOnJdk<version>` runs it on JDK 8
  (with `libs.h2forjava8`, its class path built as `agent/build.gradle.kts`' `withJava8H2` is), 11, 17, 21 and 25 (with
  `libs.h2`), each a dependency of `check`, as `agentTestOnJdk<version>` is. The bootstrap alias probe (a
  `java.base`-only class aliases; one naming `java.sql` anywhere doesn't) is in the same source set, run by a task of
  its own, `bootstrapAliasProbe`, on JDK 11 with `-Xbootclasspath/a:` its jar.
* A stopgap in the agent's `JdbcUrls`, so the driver probe can show a redirect: it reads the three forms the probe
  uses, Oracle thin's `@//host:port/service` and `@host:port:SID`, `jdbc:sqlserver://host:port;...` and jConnect's
  `jdbc:sybase:Tds:host:port[/db]`, giving `host:port` and the database, with unit cases for each. Without it every
  ojdbc, mssql-jdbc and jConnect entry point shows "not redirected", the `DriverManager` path included, and the probe
  can't tell "the hook isn't entered" from "the URL isn't read". Step 2's reader replaces it, its cases moving to
  `dialects/src/test/resources/urls/`.
* The driver and `DataSource` probe, the redirect hook's **first agent test**:
  `agentTest/.../JdbcEntryPointsTest`, one test per driver, each an `assertAll` over its entry points, named for what
  they show today (`oracleDataSourcesAreNotRedirectedToday`), so the fix renames them. A child JVM under the agent with
  `run=local-start` and a `jdbc-redirects.txt` sending `192.0.2.1` on 1521, 1433 and 5000 to the `postgresql`
  stand-in; each driver's `connect` and data source called directly, never through `DriverManager` (whose Postgres
  driver would redirect first), built by name with bean setters by reflection, `loginTimeout=1` and mssql-jdbc's
  `connectRetryCount=0`, each URL in a form the stopgap reads. "Reached" means the connection's product name is
  `PostgreSQL`, observed by outcome, since a frame can't tell `connect`'s overloads apart; with the URL read, "not
  reached" can only mean the hook wasn't entered. Drivers: **ojdbc8** 23.26.4.0.0, **mssql-jdbc 13.6.3.jre8** and jTDS
  1.3.1 on every JDK the agent's tests run on (ojdbc11 is class version 55 and can't load on JDK 8); a `SybDriver`
  in a `com.sybase.jdbc4.jdbc` test package, not registered as a service.

**2. An Oracle application starts, end to end.** Its subject is `examples/oracle-hr`
([above](#corpora-and-end-to-end-subjects)), on JDK 8.
* The address reader in `dialects.urls`, used by the agent and the loop; [the redirect line](#the-redirect-line);
  the two `DataSource` hook matches and `RedirectRequest`; `Dialects.of` and the settings schema's `dialect` and
  `version`; `SqlDialects` by URL.
* Oracle's lexer (`q_quotes`, `national_prefix`, `nested_comments=false`, `slash_line_ends_a_block` in
  `lexer.properties`; each new literal form its own class, `Tokenizer` being at 139 lines) with `.lex` cases;
  `Strings` by lexer; corpus splitting by Liquibase 4.x; `Replay` by the corpus's dialect.
* Metadata with the `version` setting; the start-up queries in the pack; Oracle's user as its schema.
* [H2 by the start's Java](#h2-for-java-8-applications), in `H2Jars.fetched(libraries, java)`, so the check and the
  start get the same H2; `dialects.functions` for Oracle's first functions; the refusals of
  [rules adding code](#security), in project packs, rule output, schema files and every statement the check runs; the
  agent reporting each redirect line it refuses.
* Oracle's rules from Spring Batch's, Quartz's and Spring Session's scripts through layer 2, ledgers under
  `approved/<corpus>-oracle/`, replayed on both H2 2.5.252 and 2.1.214 and required equal, so one approved ledger holds
  for both; then `examples/oracle-hr` starting under the loop and replaying its behaviours.

**3. The first real-database increment.** Oracle only, single-session; one area, **nulls, empty strings and string
functions**: `''` as null, `NVL`, `NVL2`, `COALESCE`, `||` with nulls, `SUBSTR` (negative and out-of-range starts),
`INSTR` with four arguments, `LENGTH('')`, `TRIM`, `LPAD`, `RPAD`, `UPPER` and `LOWER` on non-ASCII text
(`UPPER('straße')`). About 20 aspects with their input classes, about 60 Quidem cases, including statements Oracle
rejects, compared at "both reject". On Free 23 and XE 21 through ojdbc11, and XE 11 through ojdbc6; one user per
script; `!agrees`, `!block`, `!leaves-alone`, `!known-gap`; the settings header; `compared.txt`, `differences.txt` and
`settings.txt` with `check`'s stale-case test; the approval workflow; `compareWithRealDatabases` in its own JVM; the
CI workflow. The step's code doesn't wait for [the licence decision](#open-questions); its **first approval** does,
so until then nothing goes under `approved/<dialect>/<target>/` but `settings.txt`, and `check`'s stale-case test is
proved on its own test fixtures. Its settled-fact probes predict most of the area agrees in Oracle mode, `INSTR` with four arguments is
"too strict", and `SELECT` without `FROM` is "too permissive" on 21 and 11 only, which is the version effect the step
wants to show. It settles the isolation unit, the settings header, the version question and the time per case for one
area before anything else queues behind them. Optionally, a half-day pass of the same comparison over Zonky's
Postgres as a shakedown without Docker.

Then the increment grows: errors and constraints (with ojdbc6 on XE 11); the corpora; dates in UTC and in a
daylight-saving zone; recorded statements from trials.

**4. SQL Server.** Its lexer; the batch splitter and **the result stream**, built once here in `dialects.streams`
with `SET NOCOUNT` and per-driver filtering, reused by stubs; the `ANSI_` refusals; `USE` and three-part names;
transaction statements taken before H2, with the count and autocommit kept by the stand-in
([the transaction plan](transaction-behaviour-plan.md#following-transact-sql-from-the-start)); `IDENTITY_INSERT`;
`sys.databases`; its rules from the corpora; a trial (Guacamole). The first increment's area on SQL Server 2019 at
compatibility level 100, through mssql-jdbc and jTDS, with collation as a second settings profile (case-insensitive,
then case-sensitive), and an aspect case for `SET NOCOUNT ON; INSERT ...; SELECT SCOPE_IDENTITY()` through both
drivers.

**5. Error translation,** at the outer edge, both codes in the record, per driver, the drivers' own classes made
where the driver is present; each "both reject" case raised to "same error"; each line agreeing on the containers.

**6. Stubs, in slices,** as [stubbing stored procedures](stored-procedure-stubs-plan.md#steps) orders them.

**7. The transaction model,** report only, SQL Server then Oracle, as
[the transaction behaviour plan](transaction-behaviour-plan.md#steps) orders it.

**8. Sybase,** on H2's MSSQLServer mode, with its [stand-in only](#sybase-stand-in-only) gate.

**9. The administrator split,** [deferred above](#the-administrator-split-deferred), for every dialect: URLs split,
users and schemas made, the functions jar, `SETVAL` out of Java source, Postgres's and MySQL's corpora and examples
re-approved; every route on [the refusal list](#security) shown refused to the application's user by H2 itself, as
well as by the token refusals.

**Waiting for a trial:** parse rules; a generator (SQLancer's H2 provider; nightly only, its differences grouped by
signature, so one root cause is one group); publishing the claims, after the licence decision; XA and application
servers; company packs, rule ids and callbacks; a full vendor inventory, if the maintainers want a public coverage
number; the jTDS columns of the transaction model.

Each dialect step starts with its trial application named, as
[the dialect rules are published as Test Stand-Ins](decisions/0035-the-dialect-rules-are-published-as-test-stand-ins-a-library-of-their-own-once-schema-discovery-has-shaped-them-postgres-first.md)
asks: a dialect is added only when a trial needs one.

## Facts the probes must settle

**Measured in step 1** (the probes in `dialects/src/probes/`, on H2 2.5.252, JDK 11 to 25): Oracle mode reads `DUAL`,
`ROWNUM`, `FETCH FIRST`, a sequence's `NEXTVAL`, `NVL`, `DECODE`, `MINUS` and `''` as NULL, and refuses `LIMIT`,
`TO_NUMBER`, `MONTHS_BETWEEN`, `(+)` and `CONNECT BY`; `LONG` is `BIGINT`. SQL Server mode reads `TOP`, brackets,
`SCOPE_IDENTITY()`, `+` on text, `ISNULL`, `LEN`, `CHARINDEX`, `WITH (NOLOCK)` and `OFFSET ... FETCH`, and refuses
`LIMIT`, `DATEPART`, `STUFF` and `CONVERT` with a style; **a `[bracketed]` name is case-sensitive, unlike SQL
Server's**, so a rule must read brackets as SQL Server does. H2 rolls back only a failed statement, commits the open
transaction at `CREATE TABLE`, reads `BEGIN TRANSACTION` as turning autocommit off, and runs every statement of a
string in one `execute`, one count back. A class on the bootstrap class path becomes a function only if no method of it
names `java.sql`. Of the drivers' entry points, each driver's own `connect` reaches the stand-in; **no data source
does**, jTDS's included, which never calls its driver.

Many of the research's open questions were settled by reading H2's and the drivers' source, and some by running them
(see [the research's settled facts](oracle-sql-server-and-sybase-research.md#settled-by-review)); a probe still
confirms each before a rule rests on it.

| Family | Probes |
|---|---|
| H2, both modes | Each switch of each mode; `LIMIT`, `FETCH FIRST` and `TOP`; `BEGIN`, `COMMIT TRANSACTION x` and `EXEC` in MSSQLServer mode; a multi-statement `execute`; `ON COMMIT DELETE ROWS` on local temporary tables; `SET SCHEMA` per session; `TO_CHAR`'s and `TO_DATE`'s format elements (`RR`, `FF`, `AM`, `TZH`); `TIMESTAMP + n` and `d1 - d2`; `LIKE ... ESCAPE ''`; `COMMENT ON`; `LISTAGG`; `java.time` parameters on an alias |
| H2 itself | A non-administrator's rights: connecting with each dialect's URL settings, DDL in its own schema, calling the administrator's aliases, reading `PUBLIC`; an alias on a bootstrap-loaded class; `registerOutParameter` on its callable statements; `CHAR` padding; statement-level rollback and the deadlock exception; DDL committing even when it fails; `TRUNCATE`; `close()` with work open |
| Drivers | Which entry points reach the stand-in, per driver; the product names and versions jTDS reports; ojdbc's exception class and state per code; ojdbc's `close()` with uncommitted work (an old guide says it commits); `commit()` with autocommit on (ORA-17273, to confirm); isolation levels ojdbc refuses; `releaseSavepoint` on ojdbc; how mssql-jdbc and jTDS surface `PRINT` and `RAISERROR` |
| Frameworks | The start-up queries of Hibernate, Liquibase and Flyway, for each dialect and version; `getProcedureColumns` for overloaded package procedures |
| Real servers | Whether `VERBOSE_TRUNCATION_WARNINGS` is on in the 2019 container; `sp_stored_procedures`' `;1` suffix; `DBMS_TRANSACTION` granted to `PUBLIC` on Free and XE; ojdbc6 against XE 11 |
| Sybase, from SAP's manuals | `NULL + 'a'`, default sort order, datetime range, `raiserror`'s severities, whether `create table #t` is allowed in a transaction without `ddl in tran`; whether SAP still offers an ASE Developer Edition, and on what terms |

## Risks

* **The real database runs only in CI** for most targets, so a rule may fail on the container; a rule ships only once
  its aspect agrees, or for Sybase, stand-in only with a cited source.
* **The licence question** may forbid publishing anything measured; the comparison then stays a maintainers' gate
  whose results live in maintainers' build folders, or a private repository's CI.
* **Old targets are approximations:** XE 11 is the oldest Oracle image, and SQL Server 2019 at level 100 is not SQL
  Server 2008, so older applications' "too permissive" differences may go unseen.
* **H2 upgrades** move many claims; each is re-measured, which is the point.
* **Applications with their own old H2** get no measured claims.
* **Triage cost:** one root cause shows in many cases; differences are grouped before a person sees them.

## Open questions

* **For the maintainers, before step 3's first approval** (step 3's code doesn't wait): whether anything recording an
  outcome on Oracle or SQL Server may be committed or published (agreements, differences with their kinds and
  reasons, the list of compared cases, CI artifacts and the counts in CI logs), under the XE licence's benchmark clause
  and SQL Server's terms; and if not in public, which of the alternatives: a private repository's CI, or artifacts
  encrypted to the maintainers' keys. For now the maintainers keep every vendor result
  [out of the repository](#what-is-committed-while-the-licence-question-is-open), and the detail is made only on a
  maintainer's machine.
* Whether the loop should run its own H2 in a class loader of its own, so every application gets measured claims.
* Whether the claims are part of [Test Stand-Ins](decisions/0035-the-dialect-rules-are-published-as-test-stand-ins-a-library-of-their-own-once-schema-discovery-has-shaped-them-postgres-first.md)'s
  published compatibility report.
* Which settings profiles beyond the first two are worth measuring, and whether a project may add its own.
* Whether HSQLDB, measured in the same layer, should stand in for Oracle before Oracle's rules grow.
* Whether a company's run against its own licensed database may add to published claims.

## What review changed

**Round 1.** Four reviews (whether the comparison shows what it claims, the architecture against the code, reuse,
and database semantics) changed this plan:

* **"Proven" became `agrees`**, defined over each aspect's input classes, with `some agreement` for thin evidence;
  "stand-in too permissive" is recorded; the two ladders of levels are separated.
* **Every claim is keyed** by the target's version and digest, a settings header checked each run, the driver, H2's
  version and the rule layers; claims go stale visibly (case hashes, versioned comparison rules).
* **The inventory** became case folders with their paths as ids, and gained collation, trailing spaces, binding,
  assignment, large objects, batches, names, defaults, result metadata, connection calls and start-up queries.
* **Reuse:** Quidem for cases and live comparison; OpenTelemetry's URL parsers; Liquibase 4.x for splitting;
  Babelfish's error mapping, mssql-jdbc's states and Compass's feature names; HSQLDB's and orafce's functions;
  Hermitage's cases; Testcontainers 2.0.5 on Java 8.
* **Architecture:** new code in sub-packages; JSqlParser isolated and deferred; probes as JUnit tests; errors
  translated at the outer edge with both codes kept; three existing bugs fixed first; batches, schemas, `USE`,
  `DataSource`s and lexers planned where they were missing.
* **Semantics:** H2's own `BEGIN` and two-phase `COMMIT TRANSACTION x` intercepted; per-driver exception classes and
  SQL states; framework start-up queries answered by the pack; the reported version a setting; `LONG`, global
  temporary tables, `#t`, `APPLY`, `OUTPUT` and `(MAX)` corrected; the error table extended and corrected.
* **Order:** a de-risking week, then an Oracle application starting, then one real-database area, before SQL Server,
  errors, stubs, transactions and Sybase.
* **Rejected:** a separate aspects inventory with stable ids; a new database per case; comparing errors only by SQL
  state class; the stand-in always reporting the measured version; a `.steps` format of our own; a Postgres-first
  comparison as a gate.

**Round 2.** An adversarial review and a readiness review, the second measuring H2, the drivers, Quidem,
Testcontainers and the images, changed:

* **Step 1's fixes:** emptiness stays on the application's session, asked with `FETCH FIRST 1 ROW ONLY`; an
  un-compilable prepared statement is deferred, not decided at execute, and the check writes it as skipped instead of
  compiling; the package split comes first, with `CheckCommand`; PIT reaches `dialects` in step 1, not step 5.
* **The driver probe** is by outcome, under `run=local-start`, with ojdbc8 and mssql-jdbc's `jre8` build on every JDK,
  and is the redirect's first agent test; the `DataSource` routes read in bytecode make the fix two advice matches; the
  second entry takes a value object.
* **Functions** naming only `java.base` stay in `dialects`; only those naming `java.sql` need a jar, which is bundled
  in the plugins, not published.
* **The administrator split** is deferred to a step of its own for every dialect, since a non-administrator can't
  connect with `DB_CLOSE_DELAY=-1` and Postgres's and MySQL's user model would change.
* **SQL Server batches:** `SET NOCOUNT` is session state read by one result stream, built in step 4 and reused by
  stubs; the `ANSI_` options off are refused by name; Sybase gets case-sensitive names.
* **Errors:** "same error" compares the driver's own class, which the stand-in makes where the driver is present
  (reversing round 1's "can't be made"); error classes come from Babelfish's `err_handler.c` lists.
* **Quidem** gets `!block` and `!session`; step 3 is single-session; "both reject" stands until translation exists.
* **Targets:** XE 11 as the old-application profile; SQL Server 2019's level 100 is named for what it is; images from
  GHCR, pinned by digest; no Docker Hub login; the comparison runs without the agent.
* **Licence:** the maintainers keep every vendor result out of the repository for now; CI keeps the ledgers;
  the approval workflow from a CI artifact is defined, and `check` fails on stale cases.
* **Sybase** ships behind a labelled "stand-in only" gate instead of never.
* **Step 2** has a subject, `examples/oracle-hr`, and H2 chosen by the start's Java; the redirect line is defined once.
* **Rejected:** `check` warning on a stale case instead of failing (a warning is ignored; a re-run on a branch in CI
  is the cost of editing a case); stale cases failing only on `main` (the same); aspects under
  `dialect-contracts/src/test/resources/` (they are data the comparison and `check` both read, like `corpora/`, so
  `dialect-contracts/aspects/`); the bootstrap alias probe in `agentTest` (it needs only `-Xbootclasspath/a`, not the
  agent).

**Round 3.** A targeted review against the code, of what is committed, the administrator split's deferral, the
redirect line, H2 for Java 8 and step 1's brief, changed:

* **Step 1:** a stopgap in the agent's `JdbcUrls` for Oracle thin, `jdbc:sqlserver:` and jConnect URLs, so the
  driver probe can show a redirect; the probes in a `probes` source set of their own, compiled to release 8 on
  JUnit 5 and run on every JDK; [the skipped verdict](#the-skipped-verdict-end-to-end) defined end to end, for every
  kind of skip; no wait on the redirect item's open parts.
* **Packages:** the split, done, depends one way, `cases` → `jdbc` → the rules model; error translation becomes
  `dialects.translation`, apart from `dialects.jdbc.Errors`.
* **Publishing:** on a public repository CI artifacts and logs are public, so for now the CI job uploads nothing and
  logs only a pass or a fail, the detail is made on a maintainer's machine, and `compared.txt` and
  `differences.txt` stay there too. The decision blocks step 3's first approval, not its code.
* **Stale claims:** `compared.txt` carries the rules', H2's, the drivers', the image's and the comparison rules'
  hashes and versions, so `check` catches more than an edited case, and a missing case either way; per-target
  artifact names; an approval doesn't start another run; digests written in one place.
* **Security:** the deferral rests on H2 running under the agent in the start and on token refusals in the check's
  un-agented JVM, with the list corrected (`CREATE LINKED TABLE`, `CREATE TRIGGER ... AS`, `CREATE AGGREGATE`,
  `ENGINE`, `JAVA_OBJECT_SERIALIZER`, the file functions, `SCRIPT TO`, `BACKUP`, `INIT`); rules may call pack aliases.
* **H2 for Java 8:** chosen in `H2Jars.fetched` for both the start and the check, with a fallback when the JDK has no
  `release` file; Oracle's corpora replayed on both H2 versions.
* **The redirect line:** each refused line is reported; an instance with a port makes `host:port`.
* **Rejected:** making `real-databases.yml` a required pull-request check instead of `check` reading the hashes (it
  needs containers and minutes a run, while `check` reading hashes is cheap and runs on every machine).
