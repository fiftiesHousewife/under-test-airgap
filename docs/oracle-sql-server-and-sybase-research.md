# Research: standing in for Oracle, SQL Server and Sybase

For the maintainers. What is known about making H2 stand in for Oracle, Microsoft SQL Server and SAP (formerly
Sybase) Adaptive Server Enterprise, here called Sybase, so that an old Java application that uses one of them starts
and is tested on a machine with no database. Gathered by agents from public sources and from Maven Central's jars;
consolidated here by question. The plan built on it is [the conformance layer plan](conformance-layer-plan.md), with
[stubbing stored procedures](stored-procedure-stubs-plan.md) and [the transaction behaviour plan](transaction-behaviour-plan.md).
Earlier research on the approach as a whole is in [the prior-art research](prior-art-research.md), and what H2 does
for Postgres and MySQL today is in [what H2 does in each database's dialect](database-dialects.md).

**How to read it.** A finding with a link was read at that source. A finding marked *(to confirm)* rests on a
researcher's background knowledge, a search engine's summary, or a page that couldn't be fetched; nothing marked so
may become a rule until [the probes](conformance-layer-plan.md#facts-the-probes-must-settle) or a primary source confirms it.
The first researchers couldn't run H2 or HSQLDB, so their claims about what H2 accepts come from its source and
documentation. Where researchers disagreed, or a claim looks wrong, it says so under **Doubts**. Two later rounds of
review read H2's, the drivers' and Hibernate's source, and the second ran H2 and read the drivers' bytecode, settling
many of these; [settled by review](#settled-by-review) lists them, and the tables below are corrected to match.

## Settled by review

Read in source (H2 at `master`, mssql-jdbc at `main`, jTDS's `JtdsConnection`, Hibernate ORM's dialects, Spring's
`sql-error-codes.xml` and translators) or in the vendor's documentation, or, where the table says **measured**, run in
small programs against H2 2.5.252 and 2.1.214 on JDK 11 and 21, or read with `javap` in the drivers' jars. A probe
still confirms each before a rule rests on it, but none is a guess any more.

**Measured**

| Fact | How |
|---|---|
| `SELECT 1 FROM t LIMIT 1` is a syntax error (42000) in Oracle and MSSQLServer modes; `FETCH FIRST 1 ROW ONLY` works in Oracle, MSSQLServer, PostgreSQL, MySQL and the regular mode; `TOP 1` only in MSSQLServer mode. The same on both versions | Run |
| A multi-statement `execute("INSERT ...; SELECT ...; INSERT ...")` runs every statement but returns only the first update count: no result set, nothing from `getMoreResults()`. Both modes, both versions | Run |
| A user who isn't H2's administrator can't connect with `DB_CLOSE_DELAY=-1` in the URL (90040); can connect with `MODE`, `DEFAULT_NULL_ORDERING`, `DATABASE_TO_UPPER` and `CASE_INSENSITIVE_IDENTIFIERS`; in a schema it owns, makes, alters and drops tables, sequences, indexes, views and foreign keys; can't `CREATE ALIAS`, `RUNSCRIPT` or `CREATE LINKED TABLE` (90040); can call an administrator's alias in `PUBLIC`; can't read `PUBLIC` tables without a grant (90096) | Run |
| `CREATE ALIAS ... FOR 'cls.method'` on a class on `-Xbootclasspath/a` fails (`NoClassDefFoundError: java/sql/Connection`, 50000) if **any** method of the class names a `java.sql` type, since H2 reflects over all of them; a class naming only `java.base` types aliases and runs. JDK 11 and 21 | Run |
| `COMMIT TRANSACTION x` gives 90129, a two-phase commit "x" not found; `BEGIN` and `BEGIN TRANSACTION` are accepted as H2's own in every mode | Run |
| A `PreparedStatement` of `UPDATE b SET j = json_build_array(j)` is rejected at `prepareStatement` (90022), not at execute | Run |
| In Oracle mode: `'' IS NULL` is true; `LENGTH('')` null; `NVL('', 'x')` `'x'`; `'a' \|\| NULL \|\| 'b'` `'ab'`; `SUBSTR('hello', 0, 2)` `'he'`; `SUBSTR` out of range null; `LPAD('abc', 0)` null; `TRIM('   ')` null; `UPPER('straße')` `'STRASSE'`; `INSTR` with four arguments a syntax error (42001); `DUMP` and `LENGTHB` missing (90022); `''` into a `NOT NULL` column 23502 | Run |
| `OracleDataSource.getConnection` (ojdbc8 23.26.4.0.0) calls `OracleDriver.connect(String, Properties, AbstractConnectionBuilder)`; the two-argument `connect` calls the three-argument one, not the reverse | `javap` |
| mssql-jdbc 13.6.3.jre8's data sources call `SQLServerConnection.connect(Properties, SQLServerPooledConnection)` directly, never `Driver.connect`; jTDS 1.3.1's `JtdsDataSource` calls its `Driver.connect(String, Properties)` | `javap` |
| mssql-jdbc 12.8.1: `SQLServerException`'s only public constructor is `SQLServerException(SQLServerError)`; `SQLServerError`'s constructor is package-private, its `setErrorNumber` and `setErrorSeverity` public | `javap` |
| Class-file versions: `ojdbc11` 55 (Java 11 only); `ojdbc8`, `mssql-jdbc-*.jre8`, Quidem 0.12 and Testcontainers 2.0.5 52; jTDS 51 | The jars |
| Quidem 0.12 ends a SQL command at a line ending in `;` and strips the `;`, and stops at a line starting with `#`; `!use x` closes the current connection and its reference before opening `x`'s; `!verify` only runs `executeQuery` on the reference and compares text; custom commands get `connection()`, `refConnection()` and the previous SQL | Its jar and source |

**H2**

| Fact | Where read |
|---|---|
| `DUAL` and `SYS.DUAL` in every mode; `ROWNUM` and `ROWNUM()` in every mode | `Parser.isDualTable`; `ParserUtil.ROWNUM` |
| `SYSDATE` and `SYSTIMESTAMP` without brackets only in Oracle mode | `ModeFunction` |
| `FOR UPDATE NOWAIT`, `WAIT n`, `SKIP LOCKED` parsed in every mode | `Parser` |
| Sequences: `ORDER`, `NOCACHE`, `NOCYCLE`, `NOMINVALUE`, `NOMAXVALUE` accepted; `NOORDER`, `NOKEEP`, `NOSCALE`, `GLOBAL`, `SESSION` refused | `parseCreateSequenceOption` |
| `NUMBER` with no precision is `DECFLOAT(40)`; `NUMBER(*,0)` and negative scales refused | `parseNumericType` |
| `LONG` is `BIGINT` in every mode; `LONG RAW` is `VARBINARY` | `DataType` |
| A negative `SUBSTRING` start counts from the end in every mode: right for Oracle, wrong for SQL Server; `INSTR` takes at most three arguments | H2's functions page; `Parser` |
| `CREATE SYNONYM` for tables only; no `PUBLIC SYNONYM` | `parseCreateSynonym` |
| `MERGE`: `WHEN MATCHED ... UPDATE ... WHERE` only; no `DELETE WHERE`, no `BY SOURCE` or `BY TARGET` | `parseWhenMatched`, `parseWhenNotMatched` |
| `TOP n PERCENT` and `WITH TIES` in MSSQLServer mode | `parseSelectExpressions` |
| `(MAX)` accepted for every sized type in every mode: no rewrite needed | The type parser |
| `CONVERT` with a third argument (a style) is a syntax error | `Parser` |
| `N'...'` a string in every mode; block comments nest in every mode (Oracle's don't) | `Tokenizer` |
| Only `WITH (` table hints are discarded; bare `(NOLOCK)` needs a rewrite | `discardWithTableHints` |
| `LEN` trims trailing spaces only for `CHAR`; SQL Server's `LEN('a  ')` is 1 for any string type | `FunctionsMSSQLServer` |
| No `LATERAL`, so `APPLY` has nothing to become; `OUTPUT INSERTED.x` can become `SELECT x FROM FINAL TABLE (INSERT ...)` | `Parser`; `readDataChangeDeltaTable` |
| Temporary tables are global (shared by all connections) by default; `CREATE TABLE` commits unless `TRANSACTIONAL` on a temporary table | H2's commands page |
| `BEGIN`, `BEGIN WORK`, `BEGIN TRANSACTION` turn autocommit off until the next commit, in every mode; `COMMIT TRANSACTION x` and `ROLLBACK TRANSACTION x` resolve an in-doubt two-phase commit and need administrator rights; `EXEC` in MSSQLServer mode calls an alias | `parseBegin`, `parseCommit`, `parseRollback`, `parseExecuteSQLServer` |
| A failed statement rolls back to a savepoint taken before it, except a deadlock, which rolls back the transaction; DDL commits before and after, even when it fails; `TRUNCATE` commits and can't be rolled back | `Command.executeUpdate`, `commitIfNonTransactional`; commands page |
| `close()` rolls back open work; `commit()` with autocommit on just commits | `JdbcConnection` |
| MSSQLServer mode lacks `updateSequenceOnManualIdentityInsertion`, so an explicit id doesn't move the identity past it | `Mode` |
| `IGNORECASE=TRUE` turns only `VARCHAR` columns made afterwards into `VARCHAR_IGNORECASE`; `CHAR`, `CLOB` and literals stay case-sensitive | `Parser` |
| Oracle mode's `''` as null holds for literals, `VARCHAR` values and bound parameters; `SYS_GUID` returns `VARBINARY` | `ValueVarchar`, `Parameter`; `FunctionsOracle` |
| H2 2.1.214 runs on Java 8; from 2.2, H2 needs Java 11 | [`libs.versions.toml`](../gradle/libs.versions.toml) |

**Drivers and frameworks**

| Fact | Where read |
|---|---|
| mssql-jdbc: `setAutoCommit(false)` sends `set implicit_transactions on`; `setAutoCommit(true)` and `commit()` commit one level; `commit()` does nothing with autocommit on; `rollback()` rolls back all and throws with autocommit on; `setSavepoint` opens a transaction if none is; `releaseSavepoint` throws | `SQLServerConnection` |
| jTDS: `SET IMPLICIT_TRANSACTIONS ON/OFF` to SQL Server, `SET CHAINED ON/OFF` to Sybase; at connect, `SET CHAINED OFF` and isolation level 1 to Sybase; `lastUpdateCount` on by default | `JtdsConnection`; jTDS's FAQ |
| jConnect: `setAutoCommit(false)` is chained mode | jConnect's guide |
| mssql-jdbc throws only `SQLServerException`, a final direct subclass of `SQLException`; its SQL states come from `generateStateCode` (8152 `22001`; 515, 547, 2601, 2627 `23000`; 208 `S0002`; 1205 `40001`; others `S` and the server's state) | `SQLServerException` |
| mssql-jdbc answers `getProcedureColumns` from `sp_sproc_columns`, `getProcedures` from `sp_stored_procedures`; its driver name is `Microsoft JDBC Driver <major>.<minor> for SQL Server` | `SQLServerDatabaseMetaData`; `SQLServerDriver` |
| Hibernate's minimum versions: 6.2 needs Oracle 11.2, SQL Server 10.0, ASE 16.0; 6.6 needs Oracle 19, SQL Server 11.0; `main` SQL Server 12.0 | `MINIMUM_VERSION` in each dialect |
| Hibernate 6.6 and later ask SQL Server `SELECT compatibility_level FROM sys.databases where name = db_name()` at start and rethrow a failure; the answer is its dialect version. Sybase: `@@options` and `@@maxpagesize`, failures tolerated. Oracle: `database_properties` and `SYS_CONTEXT`, failures tolerated | `SQLServerDialect`, `SybaseASEDialect`, `OracleServerConfiguration` |
| Oracle 23 is written `select systimestamp` with no `from dual`; Oracle 12 and later page with `OFFSET ... FETCH` | `OracleDialect` |
| Spring 6 maps `23505` to `DuplicateKeyException` by SQL state; its SQL-state fallback has no class `S0` | `SQLStateSQLExceptionTranslator` |
| An old Oracle JDBC guide says closing with autocommit off and work open **commits** it; the current guide doesn't restate it | Oracle's 9i guide, quoted; to probe |

**Databases**

| Fact | Where read |
|---|---|
| SQL Server: DDL is transactional in any transaction; implicit mode decides only whether it starts one; `CREATE`, `ALTER`, `DROP DATABASE`, `BACKUP`, `RESTORE` refused inside one (226); `BEGIN TRANSACTION` in implicit mode at count 0 takes it to 2 | Microsoft's `SET IMPLICIT_TRANSACTIONS` |
| `XACT_ABORT` doesn't cover compile errors; a missing table or column (208, 207) is one; `XACT_ABORT` is on inside triggers | Microsoft's `SET XACT_ABORT`; Sommarskog |
| SQL Server returns 2628, not 8152, for a value too long at compatibility level 150 and later with verbose truncation warnings on (to confirm on the container) | Microsoft |
| Oracle rolls back one statement of a deadlock; SQL Server and ASE the victim's transaction | Oracle's concepts guide |
| ASE: a procedure carries the transaction mode it was created in, and a call in the other mode fails with 7713 unless `sp_procxmode ... 'anymode'`; in chained mode DDL after a `select` fails with 226, and so does `set chained` inside a transaction | SAP's guides |
| ASE: `''` is stored and read as one space in `varchar`; trailing blanks stripped on insert; `arithabort arith_overflow` on by default aborts the transaction; `string_rtruncation` off by default, so truncation is silent | SAP's guides |
| `*=` and `=*` haven't run on SQL Server since compatibility level 90 | Microsoft |

**Libraries and images**

| Fact | Where read |
|---|---|
| Testcontainers 2.0.5 is class version 52 (Java 8); modules `testcontainers-oracle-free`, `testcontainers-oracle-xe`, `testcontainers-mssqlserver`; JUnit 4 support removed | Maven Central jar and metadata |
| Quidem 0.12: Apache 2.0, class version 52, with `!use`, `!ok`, `!error`, `!update`, `!type`, `!verify` and custom commands; it depends on Guava and checker-qual, and names no driver | Maven Central POM and jar |
| Liquibase 5.x is under the Functional Source License, not open source; 4.33.0 is Apache 2.0 | 5.0.4's POM |
| JSqlParser 4.9 is the last for Java 8; 5.x needs Java 11 | Its README |
| jqwik 1.10.2: EPL 2.0, Java 8, in maintenance mode | Maven Central; its README |
| SQLancer is on Maven Central (`com.sqlancer:sqlancer:2.0.0`), MIT, Java 11, with H2 and HSQLDB providers and none for Oracle, SQL Server or Sybase | Maven Central |
| Mockrunner's licence is the Mockrunner License, based on Apache 1.1, not Apache 2.0 | Its POM and `LICENSE.txt` |
| SQLGlot's join-mark transform is `eliminate_join_marks` in `sqlglot/transforms.py` | SQLGlot's source |
| gvenzl's image scripts are Apache 2.0; Oracle Free images are amd64 and arm64 from 23.5; `gvenzl/oracle-xe` has tags 21, 18 and 11, amd64 only; all are also on `ghcr.io/gvenzl/`, so CI needs no Docker Hub login; `testcontainers-oracle-xe` defaults to tag 18; SQL Server images are x86-64 only | Docker Hub; GHCR; Microsoft |
| SQL Server 2019 accepts compatibility levels 100 to 150 only; `IIF`, `CONCAT`, `TRY_CONVERT`, `FORMAT` and `OFFSET ... FETCH` work at every level, so a level approximates an old version's query semantics, not its syntax | Microsoft |
| ojdbc6 (11.2.0.4) fails to log on to 12c and later with ORA-28040 unless the server's `SQLNET.ALLOWED_LOGON_VERSION_SERVER` is lowered *(to confirm)* | Oracle's support notes, quoted |
| Babelfish classifies errors per number, not by severity, in `contrib/babelfishpg_tsql/src/err_handler.c`: `is_ignorable_error`, `is_current_batch_aborting_error`, `is_batch_txn_aborting_error`, `is_txn_aborting_compilation_error`, `ignore_xact_abort_error`; its `sys_views.sql` defines the `sys.*` catalog views' columns | Its source, `BABEL_4_X_DEV` |
| Community ASE images exist (`datagrip/sybase`, `nguoianphu/docker-sybase`), unmaintained, their right to redistribute SAP's binaries doubtful | Docker Hub |
| OpenTelemetry's Java instrumentation has Apache 2.0 URL parsers for Oracle, SQL Server and jTDS, with about 70 test URLs for them | Its source |
| Babelfish's `error_mapping.txt` (Apache 2.0) maps Postgres SQL states to Transact-SQL numbers and severities | Its source |

## What H2 and HSQLDB already do

**Findings**

* H2's compatibility modes are REGULAR, STRICT, LEGACY, DB2, Derby, MariaDB, MSSQLServer, HSQLDB, MySQL, Oracle and
  PostgreSQL. There is no Sybase mode
  ([H2's `Mode.java`](https://raw.githubusercontent.com/h2database/h2database/master/h2/src/main/org/h2/engine/Mode.java)).
* H2's Oracle mode is a fixed list of switches: `aliasColumnName`, `convertOnlyToSmallerScale`,
  `nullsDistinct = ALL_DISTINCT`, `treatEmptyStringsAsNull`, `regexpReplaceBackslashReferences`,
  `supportPoundSymbolForColumnNames`, `supportedClientInfoPropertiesRegEx`, `alterTableModifyColumn`,
  `alterTableModifyColumnPreserveNullability`, `decimalSequences`, `charAndByteLengthUnits`,
  `nextvalAndCurrvalPseudoColumns`, `mergeWhere`, `minusIsExcept`, `expressionNames = ORIGINAL_SQL`,
  `viewExpressionNames = EXCEPTION`, `dateIsTimestamp0`, with `BINARY_FLOAT` read as `REAL` and `BINARY_DOUBLE` as
  `DOUBLE` ([`Mode.java`](https://raw.githubusercontent.com/h2database/h2database/master/h2/src/main/org/h2/engine/Mode.java)).
* H2's MSSQLServer mode: `aliasColumnName`, `squareBracketQuotedNames`, `nullsDistinct = NOT_DISTINCT`,
  `greatestLeastIgnoreNulls`, `allowPlusForStringConcat`, `swapLogFunctionParameters`,
  `swapConvertFunctionParameters`, `supportPoundSymbolForColumnNames`, `discardWithTableHints`,
  `zeroExLiteralsAreBinaryStrings`, `truncateTableRestartIdentity`, `takeInsertedIdentity`, `datetimeTypes`,
  `allowEmptySchemaValuesAsDefaultSchema`, `expressionNames = EMPTY`, `viewExpressionNames` and
  `cteExpressionNames = EXCEPTION`, `topInSelect`, `topInDML`, `identityClause`, `numericWithBooleanComparison`, with
  `MONEY` as `NUMERIC(19,4)`, `SMALLMONEY` as `NUMERIC(10,4)` and `UNIQUEIDENTIFIER` as `UUID`. Neither mode turns on
  `LIMIT` ([`Mode.java`](https://raw.githubusercontent.com/h2database/h2database/master/h2/src/main/org/h2/engine/Mode.java)).
* Functions that exist only in a mode are in their own classes: in Oracle mode `ADD_MONTHS`, `SYS_GUID`, `TO_DATE`
  (its third argument accepted and ignored), `TO_TIMESTAMP`, `TO_TIMESTAMP_TZ`
  ([`FunctionsOracle.java`](https://raw.githubusercontent.com/h2database/h2database/master/h2/src/main/org/h2/mode/FunctionsOracle.java));
  in MSSQLServer mode `CHARINDEX`, `GETDATE` (as `LOCALTIMESTAMP(3)`), `ISNULL`, `LEN`, `NEWID`, `NEWSEQUENTIALID`,
  `SCOPE_IDENTITY` ([`FunctionsMSSQLServer.java`](https://raw.githubusercontent.com/h2database/h2database/master/h2/src/main/org/h2/mode/FunctionsMSSQLServer.java)).
* In every mode H2 has `NVL`, `NVL2`, `DECODE`, `COALESCE`, `TO_CHAR`, `LAST_DAY`, `TRUNC`, `INSTR`, `SUBSTR`,
  `LPAD`, `RPAD`, `DATEADD`, `DATEDIFF`, `ROWNUM()` ("assigned before ORDER BY or GROUP BY"), `REGEXP_LIKE`,
  `REGEXP_SUBSTR`, `TRANSLATE`, `ORA_HASH`, `RAWTOHEX`, `HEXTORAW`, `LEAST`, `GREATEST`, `FORMATDATETIME`, `SPACE`,
  `CHR`, `MOD` and others. Not on its functions page: `TO_NUMBER`, `MONTHS_BETWEEN`, `DATEPART`, `DATENAME`,
  `GETUTCDATE`, `STUFF`, `REPLICATE`, `EOMONTH`, `STR_REPLACE`, `SYS_CONNECT_BY_PATH`, `DB_NAME`, `SUSER_NAME`,
  `OBJECT_ID` ([H2's functions](https://h2database.com/html/functions.html)).
* H2's type names: `VARCHAR2`, `NVARCHAR`, `NVARCHAR2`, `TEXT`, `NTEXT` are `VARCHAR`; `BIT` is `BOOLEAN`; `IMAGE` is
  `BLOB`; `RAW` and `LONG RAW` are `VARBINARY`; `NCLOB` is `CLOB`. `NUMBER` isn't in the alias table, and `DATETIME`
  comes from the `datetimeTypes` switch ([`DataType.java`](https://raw.githubusercontent.com/h2database/h2database/master/h2/src/main/org/h2/value/DataType.java)).
* H2 documents the URLs `MODE=Oracle;DEFAULT_NULL_ORDERING=HIGH` and
  `MODE=MSSQLServer;DATABASE_TO_UPPER=FALSE;CASE_INSENSITIVE_IDENTIFIERS=TRUE`; comparing text without case needs
  `IGNORECASE=TRUE` ([H2's compatibility](https://h2database.com/html/features.html)). A maintainer: Oracle mode is
  not a perfect match, "usually you need to adjust its SQL queries anyway"
  ([h2-database group](https://groups.google.com/g/h2-database/c/W0Gr8n3Toj0)).
* Known Oracle-mode gaps users raised: `LIKE ... ESCAPE ''`, which Hibernate 6.1.7 and later writes, finds no rows,
  and H2 declined to change it ([Hibernate forum](https://discourse.hibernate.org/t/incorrect-escape-added-to-sql-for-h2-in-oracle-mode/8372));
  `trunc(date, part)` regressed between 1.4.197 and 1.4.200 ([h2-database group](https://groups.google.com/g/h2-database/c/sHAGjwNUsms));
  `NUMBER` with no precision ([H2's changelog](https://h2database.github.io/html/changelog.html)); `EMPTY_BLOB()`
  ([h2-database group](https://groups.google.com/g/h2-database/c/WRNEVBvU8No/m/6MudOclgBAAJ)). The mode is still
  patched, such as "Weird syntax error with HAVING clause in Oracle Mode" in 2.1.214
  ([changelog copy](https://sources.debian.org/data/main/h/h2database/2.1.214-1/src/docsrc/html/changelog.html)).
* HSQLDB's `sql.syntax_ora` adds `DUAL`, `ROWNUM`, `NEXTVAL`, `CURRVAL`, `SYSDATE`, `TO_DATE`, `TO_CHAR`, the Oracle
  type names and a `DEFAULT` from a sequence through `DUAL`; `sql.syntax_mss` adds `CONVERT(type, value)`, `+`,
  `SELECT` without `FROM`, the SQL Server type names and, from 2.7, `DATEPART`, `DATENAME`, `EOMONTH`. Its section is
  titled "MS SQLServer and Sybase Compatibility" but says nothing of Sybase, and stored routines need "quite a lot of
  changes" ([HSQLDB's compatibility chapter](https://hsqldb.org/doc/2.0/guide/compatibility-chapt.html)).
* No public interface lets a user define an H2 mode of their own *(to confirm)*; gaps are filled with aliases,
  domains, views and settings such as `NON_KEYWORDS`.

**Doubts**

* One researcher wrote that the modes "define no functions"; true of `Mode.java`, wrong of H2, whose
  `FunctionsOracle` and `FunctionsMSSQLServer` give functions only in those modes.
* The researchers counted the switches differently (17 or 18 for Oracle, 21 to 24 for SQL Server). The probe suite
  makes one case per switch, so the count stops mattering.
* One researcher believed H2 2.x dropped the `ROWNUM` pseudo-column; the other was right: `ROWNUM`, `ROWNUM()` and
  `FROM DUAL` work in every mode ([settled by review](#settled-by-review)).

**What this means for airgap.** The dialect rules for Oracle and SQL Server starts from real modes and grows by rules, as
Postgres did. Sybase starts from MSSQLServer mode with rules of its own on top. HSQLDB is a possible second engine,
stronger on Oracle functions, weaker on SQL Server syntax; it is measured, not assumed, as
[the engine that stands in for a database is chosen by measuring each on the same corpora](decisions/0036-the-engine-that-stands-in-for-a-database-is-chosen-by-measuring-each-on-the-same-corpora-h2-until-another-measures-better.md)
proposes.

## Everyday SQL each database is sent

How often each form appears is reasoned from what Hibernate, Spring and MyBatis write and from typical old code; no
count over real code was found. Whether H2 accepts each form is from its source and documentation, *(to confirm)*
where the cell says so.

### Oracle

**Findings**

* Hibernate 5's Oracle dialects page with nested `ROWNUM`: `select * from ( select row_.*, rownum rownum_ from ( … )
  row_ where rownum <= ?) where rownum_ > ?`; ask the time with `select systimestamp from dual`; lock with `for
  update`, `nowait`, `wait n`; write text columns as `varchar2(n char)`
  ([Hibernate 5.6 `Oracle9iDialect`](https://raw.githubusercontent.com/hibernate/hibernate-orm/5.6/hibernate-core/src/main/java/org/hibernate/dialect/Oracle9iDialect.java)).
* H2 has no `(+)` outer joins; a user's question on its list got no answer that it does
  ([h2-database group](https://groups.google.com/g/h2-database/c/cwrykcHoQEQ/m/z5G6aKjwCAAJ)).

| Form | How common | H2 in Oracle mode | Likely rule |
|---|---|---|---|
| `select 1 from dual`, `select s.nextval from dual` | High | Yes | None |
| Nested `ROWNUM` paging, exactly as Hibernate 5 writes it (Hibernate 6 pages Oracle 12 and later with `OFFSET ... FETCH`) | High in old code | Yes, bare or with brackets | None; a case with the exact text |
| `OFFSET n ROWS FETCH NEXT m ROWS ONLY` | High in newer code | Yes *(to confirm)* | None |
| `s.NEXTVAL`, `s.CURRVAL` | High | Yes, as `DECIMAL` | None |
| `CREATE SEQUENCE ... NOCACHE NOCYCLE ORDER` | High in scripts | `ORDER`, `NOCACHE`, `NOCYCLE` yes; `NOORDER`, `NOKEEP`, `NOSCALE`, `GLOBAL`, `SESSION` no | Rewrite |
| A trigger filling an id from a sequence | Medium in old schemas | No: no PL/SQL | Skip the trigger, give the column `DEFAULT s.NEXTVAL`; a parser case |
| `NVL`, `NVL2`, `DECODE` | High | Yes | None |
| `''` is null; `'a' \|\| NULL` is `'a'` | High, unseen | Yes | None |
| `TO_CHAR(d, 'YYYY-MM-DD HH24:MI:SS')`, `TO_DATE` | High | Yes; which format elements *(to confirm)* | Pack for missing elements |
| `TO_NUMBER(s)`, `MONTHS_BETWEEN`, `NEXT_DAY` | Medium | No | Pack, from a compiled class |
| `sysdate + 1`, `d1 - d2` as a number of days | High in hand SQL | Partly *(to confirm)* | Needs types: a parser, or a known difference |
| `SUBSTR(s, -3)`, `INSTR` with four arguments | Medium | `SUBSTR` yes, from the end; `INSTR` three arguments at most | A pack function under another name, and a rewrite, for `INSTR` |
| `a.id = b.id(+)` | Medium to high in old code | No | Parser: to `LEFT JOIN` |
| `START WITH ... CONNECT BY PRIOR`, `LEVEL` | Low to medium | No *(to confirm)* | Parser: to a recursive query; `CONNECT BY LEVEL <= n` alone, a rewrite to `SYSTEM_RANGE` |
| `MERGE INTO ... USING (select ... from dual)` | Medium | Yes, with `WHERE` on `WHEN MATCHED`; no `DELETE WHERE` | None; `DELETE WHERE` a known gap |
| `INSERT ALL INTO ... INTO ... SELECT` | Low | No *(to confirm)* | Parser |
| `ROWID` | Low | H2's `_ROWID_` *(to confirm)* | Rewrite |
| `NUMBER`, `NUMBER(19,2)`, `NUMBER(1)` as a flag | High | Yes; bare `NUMBER` is `DECFLOAT(40)`; `NUMBER(*,0)` and negative scales no | Rewrite `NUMBER(*,0)` |
| `LONG` | Low | Read as `BIGINT`, so text in it fails | Rewrite the column type to `CLOB` |
| `XMLTYPE`, `TIMESTAMP WITH LOCAL TIME ZONE` | Low | No *(to confirm)* | Domain, or a known difference |
| Global temporary tables | Medium | Parsed, but rows shared by every connection | Rewrite to a local temporary table made per session |
| Synonyms, `@dblink` | Medium, low | Synonyms for tables; no `PUBLIC SYNONYM`; no links | A rewrite; a database link can't be stood in for |
| Hints `/*+ ... */` | Medium | Comments | None |
| Window functions, `LISTAGG ... WITHIN GROUP` | Medium | Yes *(to confirm)* | None |
| `TABLESPACE`, `STORAGE (...)`, `PCTFREE`, `LOGGING`, `ENABLE`, `NOVALIDATE` | High in exported scripts | No | Rewrites that strip them |
| `CASCADE CONSTRAINTS PURGE`, `PURGE RECYCLEBIN`, `ANALYZE`, `GRANT` | Medium in scripts | No, partly | Rewrite, skip |
| `BEGIN ... END;`, `{call pkg.p(?, ?)}` | Medium | No | Stubs: see [stubbing stored procedures](stored-procedure-stubs-plan.md) |
| `ALTER SESSION SET NLS_DATE_FORMAT = ...`, `SET CURRENT_SCHEMA` | Medium, at connect | No | Skip; rewrite to `SET SCHEMA` |
| `user_tables`, `all_tab_columns`, `user_sequences`, `v$version` | Medium (tools) | No | Pack views over `INFORMATION_SCHEMA` |
| `FOR UPDATE NOWAIT`, `WAIT 5`, `SKIP LOCKED` | High (Hibernate) | Yes, parsed; lock outcomes not compared | None |

### SQL Server

**Findings**

* Hibernate 5's SQL Server 2005 paging writes ` top(?)`, or wraps the query in `with query as (select inner_query.*,
  row_number() over (order by current_timestamp) as __row__ from ( … ) inner_query ) select … where __row__ >= ? and
  __row__ < ?` ([`SQLServer2005LimitHandler`](https://raw.githubusercontent.com/hibernate/hibernate-orm/5.6/hibernate-core/src/main/java/org/hibernate/dialect/pagination/SQLServer2005LimitHandler.java)).

| Form | How common | H2 in MSSQLServer mode | Likely rule |
|---|---|---|---|
| `TOP 10`, `TOP (?)`, `UPDATE TOP (n)` | High | Yes | None |
| `TOP n PERCENT`, `WITH TIES` | Low | Yes | None |
| `OFFSET ? ROWS FETCH NEXT ? ROWS ONLY`; Hibernate's `row_number()` wrapper | High | Yes *(to confirm)* | None; a case with the exact text |
| `[dbo].[Order]`, `db..t` | High | Yes; schema `dbo` must exist | Pack: `CREATE SCHEMA dbo` |
| `'a' + col`, `ISNULL`, `GETDATE`, `NEWID`, `LEN`, `CHARINDEX` | High | Yes | None |
| `SYSDATETIME`, `GETUTCDATE`, `IIF`, `TRY_CAST` | Medium | No | Pack |
| `SUBSTRING(s, 0, n)`, a start below 1 | Low | Counted from the end, unlike SQL Server | A known difference until a rule |
| `DATEADD`, `DATEDIFF` | High | Yes; H2's `DATEDIFF` counts crossed boundaries, as SQL Server's does ([H2](https://h2database.com/html/functions.html)) | None |
| `DATEPART(yy, d)`, `DATENAME`, `EOMONTH` | Medium | No | Rewrite to `EXTRACT`; pack |
| `CONVERT(varchar(10), d, 120)` and other styles | Medium to high | Arguments swapped; a style is a syntax error | Pack and rewrite for common styles |
| `IDENTITY(1,1)`, `SCOPE_IDENTITY()` | High | Yes | None |
| `@@IDENTITY`, `IDENT_CURRENT` | Medium | No *(to confirm)* | Rewrite to `SCOPE_IDENTITY()` |
| `SET IDENTITY_INSERT t ON` | Medium in scripts | No; H2 takes explicit ids anyway, without moving the identity past them, so a later insert can collide | The stand-in remembers it per table: explicit ids refused with 544 when off; the identity restarted past the largest on `OFF` |
| `VARCHAR(MAX)`, `NVARCHAR(MAX)`, `VARBINARY(MAX)` | High (Hibernate) | Yes | None |
| `DATETIME` (1/300 s), `DATETIME2(7)`, `DATETIMEOFFSET`, `BIT`, `MONEY` | High | Types yes; precision and rounding not copied | None; a known difference |
| `TINYINT` (0 to 255) | Medium | Signed in H2 | Known difference |
| `ROWVERSION`, `TIMESTAMP` as a row version, `XML`, `SQL_VARIANT` | Low to medium | No | Rewrite to `BINARY(8)`; it can't change on its own |
| `N'text'` | High | Yes | Lexer |
| `#temp`, `SELECT ... INTO #t`, `##global` | Medium | `#` in names yes; scoped to a session no | Rewrite to a local temporary table, `TRANSACTIONAL`; `SELECT INTO` needs a parser |
| `DECLARE @x`, several statements sent at once, `SET NOCOUNT ON` | Medium | No | Split the batch on the lexer's tokens and answer it as one stream; skip the `SET` options per statement; `IF` and `DECLARE` batches refused by name |
| `GO` between batches | Medium in scripts | No | Split in the corpus reader; never sent to a server |
| `WITH (NOLOCK)`; `(NOLOCK)` without `WITH`; `OPTION (RECOMPILE)` | High | `WITH (...)` yes; the others no | Rewrite |
| `OUTPUT INSERTED.id` | Medium | No | Rewrite to `SELECT id FROM FINAL TABLE (INSERT ...)` |
| `MERGE ... WHEN NOT MATCHED BY SOURCE` | Medium | No | Known difference |
| `CROSS APPLY`, `OUTER APPLY` | Low to medium | No, and H2 has no `LATERAL` to rewrite to | Known gap; a one-column, one-row shape could become a subquery |
| `BEGIN TRAN`, `COMMIT TRAN t1` | Medium | `BEGIN` taken as H2's own; `COMMIT TRANSACTION t1` as H2's two-phase commit | Taken by the stand-in before H2 |
| `USE otherdb`, `otherdb.dbo.t` | Medium | No | `USE` to `SET SCHEMA`; three-part names to an H2 schema |
| `STUFF((SELECT ',' + x ... FOR XML PATH('')), 1, 1, '')` | Medium (old string aggregation) | No | Rewrite this one idiom to `LISTAGG` |
| `IF OBJECT_ID('dbo.t','U') IS NOT NULL DROP TABLE dbo.t` and other guards | High in scripts | No | Rewrite the common guards to `IF [NOT] EXISTS` |
| `ON [PRIMARY]`, `CLUSTERED`, `WITH (PAD_INDEX = OFF ...)` | High in generated scripts | No | Rewrites that strip them |
| `sys.tables`, `@@VERSION`, `@@TRANCOUNT`, `@@ROWCOUNT`, `DB_NAME()` | Medium | No | Pack views and functions; `@@x` to a function |
| Comparisons ignoring case by default collation | High, unseen | With `IGNORECASE=TRUE` | A setting |

### Sybase

**Findings**

* ASE 12.5.3 added `TOP n` in an outer `SELECT`, `UPDATE` and `DELETE`, not in a subquery; `SET ROWCOUNT` is
  ignored by `SELECT INTO` while `TOP` limits it ([ASE 12.5.3](https://infocenter.sybase.com/help/topic/com.sybase.help.doc.ase_docs_12.5.3.newfeatures1253_rev/html/newfeatures1253_rev/newfeatures1253_rev11.htm);
  [ASE 15.0.2](https://infocenter-archive.sybase.com/help/topic/com.sybase.infocenter.dc00641.1502/html/nfg1502/CHEHFFJJ.htm)).
* Hibernate's current `SybaseASEDialect` needs ASE 16, pages with `TOP`, maps booleans to `tinyint` because `bit`
  can't be null, uses `bigdatetime` except with jTDS, asks the time with `current_bigdatetime()`, makes tables with
  `lock datarows`, and knows `holdlock`, `noholdlock` and `readpast`
  ([`SybaseASEDialect`](https://raw.githubusercontent.com/hibernate/hibernate-orm/main/hibernate-core/src/main/java/org/hibernate/dialect/SybaseASEDialect.java)).

| Form | How common | H2 in MSSQLServer mode | Likely rule |
|---|---|---|---|
| `SET ROWCOUNT 10` ... `SET ROWCOUNT 0` | Medium in older code | No | The stand-in remembers the count for the session and limits the next queries; otherwise a known difference |
| `numeric(10,0) identity`, `select @@identity` | High | `IDENTITY` yes; these forms no *(to confirm)* | Rewrites |
| `a.id *= b.id`, `=*` | Medium in old code | No | Parser, as Oracle's `(+)` |
| `unichar`, `univarchar`, `unitext`, `sysname`, `bigdatetime` | Medium | No *(to confirm)* | Domains |
| `char_length`, `str_replace`, `datalength`, `str()` | Medium | `CHAR_LENGTH` yes; the rest no | Pack |
| `x = null` true for nulls when `ansinull` is off | Medium | No | Rewrite to `IS NULL` |
| `select * into t2 from t` | Medium | No *(to confirm)* | Rewrite to `CREATE TABLE ... AS SELECT` |
| `holdlock`, `noholdlock`, `readpast`, `at isolation ...`, `lock datarows` | Medium | No | Rewrites that strip them |
| `set chained on`, `begin tran`, `@@trancount`, `@@transtate` | Medium | No | Handled by the stand-in: see [the transaction behaviour plan](transaction-behaviour-plan.md) |
| `set textsize`, `set quoted_identifier`, `set ansinull`, `use db` | High | No | Skips, and `use` to `SET SCHEMA`, for what the application or its pool sends; the drivers' own connect-time SQL never reaches the stand-in, which answers above the driver |
| `select @@options`, `select @@maxpagesize` | Hibernate's start-up | No | Pack |
| `sysobjects`, `syscolumns`, the guard `if exists (select 1 from sysobjects where name = 't') drop table t` | High in scripts | No | Pack views; rewrite the guard |
| `exec sp_help`, `sp_who`, `sp_configure` | Medium | No | Stubs, or skips |

**Doubts.** Whether ASE's default sort order ignores case is in conflict: one researcher believes most installations
ignore case, another that many use a binary, case-sensitive order; a reviewer holds that ASE's default is binary
*(to confirm in SAP's manual)*. It is a project's setting; the plan's default is case-sensitive, for names too, so the
stand-in errs strict.
What `NULL + 'a'` gives in ASE, the datetime range, `*=` and `str_replace` were not read in SAP's own manuals.

**Hibernate's Sybase dialect** writes SQL within these limits ([`SybaseASEDialect`](https://raw.githubusercontent.com/hibernate/hibernate-orm/main/hibernate-core/src/main/java/org/hibernate/dialect/SybaseASEDialect.java)): no cross join, `ON
DELETE` only as `NO ACTION`, no `VALUES` lists, no `INTERSECT`, `EXCEPT` only from ASE 16.0.3, aliases of 30
characters at most, `(select 1 c1)` as its one-row table, and `unitext` for `NCLOB`. A SQL Anywhere forum thread
reports `SET ROWCOUNT` with `ORDER BY` returning one row fewer on some versions
([SQL Anywhere forum](https://sqlanywhere-forum.sap.com/questions/5143/problem-with-set-rowcount)).

**What this means for airgap.** The commonest forms are already in H2's modes; most of the rest are rewrites that
strip clauses a new local database doesn't need, pack functions, and skips of session settings. A handful (`(+)`,
`*=`, `CONNECT BY`, `INSERT ALL`, `APPLY`, `SELECT INTO`) need the statement's structure, which a regular expression
can't safely see. Several differences raise no error and can't be removed cheaply (Oracle's integer division gives
2.5, SQL Server's and H2's 2; `DATETIME`'s rounding; `TINYINT`'s range); they belong on a list of known differences.

## What frameworks look for: names, versions and error codes

**Findings**

* Hibernate chooses Oracle when the product name is `Oracle`, SQL Server when it starts `Microsoft SQL Server`, and
  Sybase for `Sybase SQL Server`, `Adaptive Server Enterprise` or `ASE`; it knows `jdbc:sybase:` and
  `jdbc:sqlanywhere:` URLs ([Hibernate's `Database.java`](https://raw.githubusercontent.com/hibernate/hibernate-orm/main/hibernate-core/src/main/java/org/hibernate/dialect/Database.java)).
* Spring's `sql-error-codes.xml` turns vendor codes into its exceptions
  ([source](https://raw.githubusercontent.com/spring-projects/spring-framework/main/spring-jdbc/src/main/resources/org/springframework/jdbc/support/sql-error-codes.xml)):

  | | Oracle (matched by the entry's name) | Microsoft SQL Server | Sybase |
  |---|---|---|---|
  | Product names | `Oracle` | `Microsoft SQL Server` | `Sybase SQL Server`, `Adaptive Server Enterprise`, `ASE`, `SQL Server`, `sql server` |
  | Duplicate key | 1 | 2601, 2627 | 2601, 2615, 2626 |
  | Bad grammar | 900, 903, 904, 917, 936, 942, 17006, 6550 | 156, 170, 207, 208, 209 | 101 to 113, 116, 120, 121, 123, 207, 208, 213, 257, 512 |
  | Integrity | 1400, 1722, 2291, 2292 | 544, 2628, 8114, 8115 | 233, 511, 515, 530, 546, 547, 2615, 2714 |
  | Lock not acquired | 54, 30006 | 1222 | 12205 |
  | Deadlock | 60 | 1205 | 1205 |
  | Can't serialise | 8177 | | |

  H2's own entry: duplicate key 23001 and 23505, bad grammar 42000 and others, lock 50200.

  The codes the table leaves out ([`sql-error-codes.xml`](https://raw.githubusercontent.com/spring-projects/spring-framework/main/spring-jdbc/src/main/resources/org/springframework/jdbc/support/sql-error-codes.xml)):

  | Spring's kind | Oracle | SQL Server | Sybase |
  |---|---|---|---|
  | Invalid result set access | 17003 | | |
  | Resource failure | 17002, 17447 | 4060 | |
  | Transient resource | | | 921, 1105 |
  | Permission denied | | 229 | |

  HSQLDB's entry has one code: duplicate key -104.
* Unique indexes and nulls differ, and H2 copies them by mode: Oracle mode lets rows null in every column repeat;
  SQL Server mode allows one null ([`Mode.java`](https://raw.githubusercontent.com/h2database/h2database/master/h2/src/main/org/h2/engine/Mode.java)).
* SQL Server mode's `GETDATE` is to the millisecond, while H2's `TIMESTAMP` keeps six digits by default
  ([H2's data types](https://h2database.com/html/datatypes.html)).

**Inferences, to confirm.** Liquibase and Flyway also choose by product name, and Liquibase's Oracle and SQL Server
support then queries the vendors' dictionaries, so naming the database pulls in dictionary views.

**Settled since.** Hibernate 6's minimum versions differ by release (6.2: Oracle 11.2, SQL Server 10.0; 6.6: Oracle
19, SQL Server 11.0; ASE 16.0 throughout), and the version also picks the SQL Hibernate writes, so the reported
version is a setting matching production, not a fixed default. On SQL Server, Hibernate 6.6 and later take the
version from a `compatibility_level` query that must be answered. Hibernate's Sybase dialect reads the driver's kind
(jTDS). Spring 6 maps 23505 to `DuplicateKeyException` by SQL state, so "a weaker classification" holds only for
Spring 5 and earlier. Exception classes and SQL states come from each driver, and differ: see
[settled by review](#settled-by-review).

**What this means for airgap.** The stand-in today reports Postgres's version, 16.0, whatever its dialect
([`Metadata.java`](../airgap-h2/rules/src/main/java/io/github/fiftieshousewife/airgap/dialects/jdbc/Metadata.java)); each dialect
needs its own product name, version and driver name. And it needs a rule kind it doesn't have: turning H2's error
codes into the vendor's, so that Spring's `DuplicateKeyException`, Hibernate's constraint handling and an
application's own `catch (SQLException e) { if (e.getErrorCode() == 1) ... }` behave as on the real database.

## How applications reach each database

**Findings**

* Oracle's drivers `com.oracle.database.jdbc:ojdbc8`, `ojdbc11` and `ojdbc17` are on Maven Central, latest
  23.26.4.0.0, under the Oracle Free Use Terms and Conditions
  ([metadata](https://repo1.maven.org/maven2/com/oracle/database/jdbc/ojdbc11/maven-metadata.xml);
  [POM](https://repo1.maven.org/maven2/com/oracle/database/jdbc/ojdbc11/23.26.4.0.0/ojdbc11-23.26.4.0.0.pom)), which
  allow internal use of unmodified programs for development and testing, and redistribution of unmodified copies with
  the licence ([a copy of the terms](https://open.windriver.com/info/uni-license-list/licenses/oracle-free-2018.html);
  Oracle's own page refused the fetch).
* Microsoft's `com.microsoft.sqlserver:mssql-jdbc` is on Maven Central under the MIT licence; its latest Java 8
  builds are 13.6.x ([metadata](https://repo1.maven.org/maven2/com/microsoft/sqlserver/mssql-jdbc/maven-metadata.xml)).
* jTDS, `net.sourceforge.jtds:jtds:1.3.1`, LGPL, last released in 2013, serves both SQL Server and Sybase with
  `jdbc:jtds:<sqlserver|sybase>://host[:port][/database][;property=value]`
  ([metadata](https://repo1.maven.org/maven2/net/sourceforge/jtds/jtds/maven-metadata.xml);
  [jTDS's FAQ](https://sources.debian.org/src/libjtds-java/1.3.1%2Bdfsg-2/html/faq.html)); its JDBC 4 methods throw
  `AbstractMethodError` ([Atlassian](https://confluence.atlassian.com/bitbucketserver/transitioning-from-jtds-to-microsoft-s-jdbc-driver-776640388.html)).
* SAP's jConnect (`jconn4.jar`) is not on Maven Central; it comes from SAP's portal behind a login
  ([SAP Answers](https://answers.sap.com/questions/676043/is-jconn4jar-still-available.html)).

**Inferences, to confirm against each driver's documentation.**

| Driver | URL forms | Usual port |
|---|---|---|
| Oracle thin | `jdbc:oracle:thin:@host:port:SID`; `@//host:port/service`; `@host[:port][/service]` (EZConnect); `@(DESCRIPTION=(ADDRESS_LIST=(ADDRESS=(PROTOCOL=TCP)(HOST=h)(PORT=p))...)(CONNECT_DATA=(SERVICE_NAME=s)))`, a descriptor that may list several addresses; `@alias`, its host only in `tnsnames.ora`; `scott/tiger@...` with credentials | 1521 |
| Microsoft | `jdbc:sqlserver://host[\instance][:port][;databaseName=db]`; the host also in `serverName`; a named instance with no port asks the SQL Browser on UDP 1434 | 1433 |
| jTDS | `jdbc:jtds:sqlserver://...`, `jdbc:jtds:sybase://...` | 1433; 7100 for Sybase by jTDS's documentation |
| jConnect | `jdbc:sybase:Tds:host:port[/database]`, driver `com.sybase.jdbc4.jdbc.SybDriver` (older `jdbc3`, `jdbc2`) | ASE usually 5000; 4100 in older installations |
| Older and third-party | Microsoft's SQL Server 2000 and 2005 driver, `jdbc:microsoft:sqlserver://host:1433;DatabaseName=db`; DataDirect and WebLogic, `jdbc:datadirect:sqlserver:`, `jdbc:weblogic:sqlserver:`, `jdbc:datadirect:sybase:`; Oracle's OCI driver, `jdbc:oracle:oci:@...`; `@ldap://...`; EZConnect Plus's `?key=value` | |

OpenTelemetry's Java instrumentation already parses the Oracle, SQL Server and jTDS forms (Apache 2.0), with about 70
test URLs; the plan ports them.

**What this means for airgap.** The agent's URL reader takes only `jdbc:<driver>://host:port/database`
([`JdbcUrls.java`](../airgap-agent/src/main/java/io/github/fiftieshousewife/airgap/agent/jdbc/JdbcUrls.java)), and the
loop's has its own pattern ([`JdbcAddresses.java`](../airgap-test-bench/stand-in-servers/src/main/java/io/github/fiftieshousewife/airgap/localstart/databases/JdbcAddresses.java)):
neither reads an Oracle URL, a SQL Server URL with `;databaseName=`, nor jConnect's. jTDS is mapped to SQL Server by
its package ([`SqlDialects.java`](../airgap-agent/src/main/java/io/github/fiftieshousewife/airgap/agent/jdbc/SqlDialects.java)),
though its URL may say Sybase. None of the drivers is needed by the stand-in itself, which answers at the JDBC hook.
Read in their bytecode since ([settled by review](#settled-by-review)): ojdbc's and mssql-jdbc's data sources bypass
the two-argument `Driver.connect` the hook matches, and jTDS's passes it; jConnect's can't be read, since it isn't on
Maven Central.

## Stored procedures without the database

**Findings**

* No PL/SQL or Transact-SQL engine runs in a JVM or comes from Maven Central. IvorySQL (Apache 2.0, PostgreSQL with
  Oracle packages and a PL/SQL-like language) is installed by package, container or a build from source
  ([IvorySQL](https://github.com/IvorySQL/IvorySQL)); Babelfish for PostgreSQL (Apache 2.0 or the PostgreSQL licence)
  needs a patched PostgreSQL built first
  ([Babelfish's build](https://raw.githubusercontent.com/babelfish-for-postgresql/babelfish_extensions/BABEL_5_X_DEV/contrib/README.md))
  and lacks the system procedures drivers use for metadata, such as `sp_sproc_columns`
  ([Babelfish's limits](https://babelfishpg.org/docs/limitations/stored_procedure_limitations/)). Oracle Database Free
  is a native Linux package of about 1.4 GB, limited to 2 CPUs, 2 GB of memory and 12 GB of data
  ([Oracle](https://oracle.com/database/free)); SQL Server installs natively only on x86-64 RHEL and Ubuntu, and its
  containers run only on x86-64 Linux hosts ([Microsoft](https://learn.microsoft.com/en-us/sql/linux/sql-server-linux-setup?view=sql-server-ver17)).
  No current standalone developer edition of Sybase was found; the ASE licence inside SAP's ABAP trials is
  time-limited ([SAP Community](https://community.sap.com/t5/application-development-blog-posts/as-abap-7-5x-ase-license-available/bc-p/13360515/highlight/true)).
* H2 runs Java as functions (`CREATE ALIAS`), which may return one result set, but has no PL/SQL, packages, OUT
  parameters beyond a function's result, `REF CURSOR`, several results or return status
  ([H2's features](https://h2database.com/html/features.html)); Hibernate refuses `REF_CURSOR` on H2 *(to confirm:
  a search summary)*.
* Libraries that answer JDBC calls from scripted data: Mockrunner-JDBC maps a call's SQL and arguments to OUT values
  and result sets ([Javadoc](https://mockrunner.sourceforge.net/doc/api/com/mockrunner/jdbc/CallableStatementResultSetHandler.html)),
  `com.mockrunner:mockrunner-jdbc:2.0.7` (the Mockrunner License, based on Apache 1.1); jOOQ's `MockDataProvider`
  returns a `MockResult[]`, each an update count or rows, one for each result of a call, but its manual advises
  against emulating a whole database ([jOOQ](https://www.jooq.org/doc/latest/manual/sql-execution/mocking-connection/));
  Acolyte routes statements by regular expression, LGPL 2.1 ([Acolyte](https://github.com/cchantep/acolyte)).
* Spring's `OracleCallMetaDataProvider` treats the catalog as the package, defaults the schema to the user, and
  turns a parameter reported as `Types.OTHER` named `REF CURSOR` into SQL type -10, Oracle's cursor
  ([source](https://github.com/spring-projects/spring-framework/blob/main/spring-jdbc/src/main/java/org/springframework/jdbc/core/metadata/OracleCallMetaDataProvider.java)).
  ojdbc returns a `REF CURSOR` as a result set through `getObject` or `getCursor`; it can't scroll, and closes with
  its statement ([Oracle's JDBC guide](https://docs.oracle.com/en/database/oracle/oracle-database/23/jjdbc/Oracle-extensions.html)).
* A Transact-SQL call is read as a stream: `execute()`, then `getResultSet`, `getUpdateCount` and `getMoreResults`
  until there's nothing left ([Microsoft](https://learn.microsoft.com/en-us/sql/connect/jdbc/handling-complex-statements?view=sql-server-ver17));
  the return status is read as the OUT parameter at position 1 of `{? = call p(?)}`
  ([Microsoft](https://learn.microsoft.com/en-us/sql/connect/jdbc/using-a-stored-procedure-with-a-return-status?view=sql-server-2017)).
* tSQLt's `SpyProcedure` replaces a procedure with one that logs each call's parameters and returns 0 and no result
  sets ([tSQLt](https://tsqlt.org/user-guide/isolating-dependencies/spyprocedure/)). utPLSQL runs inside Oracle
  ([utPLSQL](https://raw.githubusercontent.com/utPLSQL/.github/main/profile/README.md)); Oracle offers no mocking of
  its own ([CERN talk](https://indico.cern.ch/event/356354/contributions/843704/attachments/708215/972264/Mocking_in_Oracle_PL_SQL.pdf)).
* Recording real answers at the JDBC layer and replaying them is sold commercially: Parasoft's JDBC driver records
  queries, results and OUT values and replays them, with record, replay, pass-through and fall-back modes
  ([Parasoft](https://docs.parasoft.com/x/3VZdB)). Open-source ones exist but don't fit: DbdaTestDriver (EUPL) and
  JDBCUnit (licence unstated), neither known to record OUT values; the JDK's own `CachedRowSet` captures a result's
  rows and metadata with no library. Open Tabular Data Stream (TDS,
  the SQL Server and Sybase wire protocol) proxies exist in C# and Go
  ([TDSBridge](https://github.com/MindFlavor/TDSBridge), [Rmg.Tds](https://github.com/mgaffigan/Rmg.Tds),
  [haystak-tds-spi](https://github.com/RSKGroup/haystak-tds-spi)); CData and Invantive sell TDS servers. Sybase
  speaks TDS 5.0 and SQL Server TDS 7.x, so one proxy wouldn't serve both.
* ojdbc's other types ([Oracle extensions](https://docs.oracle.com/en/database/oracle/oracle-database/23/jjdbc/Oracle-extensions.html)):
  since 18c, PL/SQL associative arrays pass through `createOracleArray`, with only `PLS_INTEGER` keys from a client;
  `oracle.sql.STRUCT` is deprecated for `OracleStruct`; SQL `BOOLEAN` reports type 16. DataDirect's Oracle driver
  also returns a REF CURSOR OUT parameter as a result set
  ([DataDirect](https://docs.progress.com/bundle/datadirect-oracle-jdbc-60/page/REF-CURSOR-data-type.html)).
* Babelfish lacks more system procedures than `sp_sproc_columns`: `sp_stored_procedures`, `sp_prepare`,
  `sp_prepexec`, `sp_execute`, `sp_cursor%`, `sp_getapplock` and every `xp_%`
  ([Babelfish](https://babelfishpg.org/docs/limitations/stored_procedure_limitations/)). It allows 100 parameters at
  most, reads `READUNCOMMITTED` as `READCOMMITTED`, and formats `@@version` differently
  ([AWS](https://docs.aws.amazon.com/AmazonRDS/latest/AuroraUserGuide/babelfish-compatibility.tsql.limitations.html)).
  [WiltonDB](https://github.com/wiltondb/wiltondb) packages Babelfish as binaries for Windows and Linux, well behind
  upstream.
* grammars-v4 has PL/SQL and Transact-SQL grammars under MIT, the latter "not fully complete"
  ([grammars-v4](https://github.com/antlr/grammars-v4/tree/master/sql/tsql)).

**Doubts.** Whether H2's callable statements support `registerOutParameter` at all, what ojdbc returns from
`getProcedureColumns` for a package's overloaded procedures, how mssql-jdbc and jTDS surface `PRINT` and
low-severity `RAISERROR` (as warnings) and high-severity ones (as exceptions), and Hibernate 6's and MyBatis's exact
handling of cursors were not read at the source. Settled since: mssql-jdbc's procedure metadata comes from
`sp_sproc_columns` and `sp_stored_procedures`; Spring's `SimpleJdbcCall` throws when `getProcedures` returns several
overloads; jTDS's `lastUpdateCount` hides all but the last update count; ASE's `raiserror` always raises an error, so
the severity rule is SQL Server's only (to confirm in SAP's reference).

**What this means for airgap.** Running procedures' code is out of reach on a locked-down machine. Answering calls
from data, in the stand-in connection that already sees every statement, fits every constraint, and is what
[stubbing stored procedures](stored-procedure-stubs-plan.md) plans; the libraries above give the shapes to copy, not
code to depend on. IvorySQL, Babelfish and the vendors' free editions are for checking, by maintainers and in CI.

## Transactions

**Findings**

* **Oracle** starts a transaction at the first executable statement; commits before and after every DDL statement;
  rolls back only the failed statement on a run-time error, and nothing on a parse error; keeps a savepoint rolled
  back to ([Oracle's concepts](https://docs.oracle.com/en/database/oracle/oracle-database/23/cncpt/transactions.html)).
  A client that ends abnormally has its transaction rolled back. A routine marked `PRAGMA AUTONOMOUS_TRANSACTION`
  runs its own transaction: it doesn't see the caller's uncommitted changes or share its locks, and its `COMMIT`
  commits only its own work (same page).
  It never reads uncommitted data, offers read committed and serializable, and fails a serializable update of a row
  changed since with ORA-08177 ([Oracle](https://docs.oracle.com/en/database/oracle/oracle-database/23/cncpt/data-concurrency-and-consistency.html)).
* **SQL Server** counts `BEGIN TRAN` in `@@TRANCOUNT`; `COMMIT` takes one off; `ROLLBACK` sets it to 0 unless to a
  savepoint ([`@@TRANCOUNT`](https://learn.microsoft.com/en-us/sql/t-sql/functions/trancount-transact-sql)). DDL is
  part of any open transaction; `IMPLICIT_TRANSACTIONS ON` only decides whether a DDL or DML statement *starts* one
  ([`SET IMPLICIT_TRANSACTIONS`](https://learn.microsoft.com/en-us/sql/t-sql/statements/set-implicit-transactions-transact-sql)),
  and mssql-jdbc's autocommit is that setting.
  `XACT_ABORT ON` rolls back the whole transaction on a run-time error; off, sometimes only the statement
  ([`SET XACT_ABORT`](https://learn.microsoft.com/en-us/sql/t-sql/statements/set-xact-abort-transact-sql)). Errors
  fall into classes that end the statement, the batch with or without rollback, the scope, or the connection; a
  transaction can be doomed, so only rollback is possible ([Sommarskog](https://www.sommarskog.se/error_handling/Part2.html)).
  From the same source: leaving `CATCH` with a doomed transaction raises error 3998; a procedure that ends with a
  different `@@TRANCOUNT` than it started with raises 266; a batch aborted without rollback leaves an open
  transaction behind; severity 20 and above ends the connection. `THROW` honours `XACT_ABORT`, and `RAISERROR`
  doesn't ([`SET XACT_ABORT`](https://learn.microsoft.com/en-us/sql/t-sql/statements/set-xact-abort-transact-sql)).
  Microsoft's JDBC team advises against mixing JDBC's transaction calls with `BEGIN TRAN` in SQL
  ([JDBC team](https://learn.microsoft.com/en-us/archive/blogs/jdbcteam/the-server-failed-to-resume-the-transaction-why)).
* **Sybase** is unchained by default, needing an explicit `begin transaction`; chained mode starts one before
  `select`, `insert`, `update`, `delete`, `open` and `fetch` ([ASE 15.7](https://infocenter.sybase.com/help/topic/com.sybase.infocenter.dc32300.1570/html/sqlug/X82816.htm)).
  `@@transtate` is 0 in progress, 1 committed, 2 statement aborted, 3 transaction aborted
  ([ASE 16](https://infocenter.sybase.com/help/topic/com.sybase.infocenter.dc32300.1600/doc/html/san1390612537510.html)).
  DDL in a transaction fails with error 226 unless the database option `ddl in tran` is on
  ([ASE error 226](https://infocenter-archive.sybase.com/help/topic/com.sybase.dc00729_1500/html/errMessageAdvRes/BABFDFIB.htm)),
  and always under an external transaction manager ([ASE 16](https://infocenter.sybase.com/help/topic/com.sybase.infocenter.dc31644.1600/doc/html/san1371158619397.html)).
* **H2** commits on most DDL, except `CREATE TABLE ... TRANSACTIONAL` for temporary tables and `ALTER SEQUENCE`
  ([H2's commands](https://h2database.com/html/commands.html)); never reuses a sequence value rolled back; offers five
  isolation levels, its serializable not guaranteeing serializability for writes
  ([H2's advanced page](https://www.h2database.com/html/advanced.html)).
* **pgjdbc's `autosave`** imitates statement-level rollback on the client, by a savepoint before each statement
  ([pgjdbc](https://jdbc.postgresql.org/documentation/use/)). Babelfish maps errors it can't translate to 33557097 and
  documents what each kind does to the transaction ([AWS](https://docs.aws.amazon.com/AmazonRDS/latest/AuroraUserGuide/babelfish-strict.html));
  its source lists, per error number, which end the statement, the batch or the transaction (`err_handler.c`), and
  these, not severities, explain SQL Server's conversion error 245, severity 16, rolling back the whole transaction.
* Hermitage's results for each level: Oracle's serializable is snapshot isolation, so it allows write skew, and its
  read committed is monotonic atomic view; SQL Server's read committed, with locks or with snapshots, is monotonic
  atomic view, and its snapshot level is snapshot isolation ([Hermitage](https://github.com/ept/hermitage)).
* Hermitage tests isolation by hand-run sessions for Postgres, MySQL, Oracle and SQL Server, not Sybase or H2
  ([Hermitage](https://github.com/ept/hermitage), CC BY 4.0); Elle, IsoVista and TxCheck find isolation anomalies in histories of
  concurrent transactions ([Elle](https://arxiv.org/abs/2003.10554), [TxCheck](https://github.com/JZuming/TxCheck)).

**Doubts.** Settled since, from source: H2 rolls back only a failed statement, except a deadlock; jConnect and
jTDS send chained mode to Sybase, jTDS and mssql-jdbc implicit transactions to SQL Server; mssql-jdbc's `commit()`
takes one level off the count. Still open: what ojdbc does at `close()` with work open (an old guide says it
commits), and with `commit()` under autocommit; to probe on the container.

**What this means for airgap.** The same calls mean different things: a `CREATE TABLE` after an `INSERT` commits the
insert on Oracle and H2, leaves it in the transaction on SQL Server, and fails on Sybase. No tool checks one
application's transaction control flow against a database's rules; isolation checkers answer a different question.
A state machine for each database, fed by what the stand-in connection already sees, is new and small:
[the transaction behaviour plan](transaction-behaviour-plan.md).

## Translators and parsers

**Findings**

* JSqlParser: Apache 2.0 or LGPL 2.1; 5.0 and later run on Java 11; claims Oracle, SQL Server and, without detail,
  Sybase; `com.github.jsqlparser:jsqlparser` ([JSqlParser](https://github.com/JSQLParser/JSqlParser)); its README
  states 4.9 is the last for Java 8, settling what [the prior-art research](prior-art-research.md#not-confirmed) left
  open. `(+)` has been read since 0.8.
* jOOQ's free edition covers only open-source databases and needs Java 21; Oracle and SQL Server are in paid
  editions, Sybase only in the Enterprise edition; "the parser is jOOQ API and its usage needs to be licensed"
  ([jOOQ's editions](https://www.jooq.org/download/), [licensing](https://www.jooq.org/legal/licensing)).
* SQLGlot (MIT, Python) maintains Oracle and Transact-SQL itself, has no Sybase, and calls itself "a transpiler, not a
  validator" ([SQLGlot](https://sqlglot.com/sqlglot.html)). Calcite's conformance presets include `ORACLE_10`,
  `ORACLE_12` and `SQL_SERVER_2008` ([Calcite](https://raw.githubusercontent.com/apache/calcite/main/core/src/main/java/org/apache/calcite/sql/validate/SqlConformanceEnum.java)).
  ShardingSphere publishes an Oracle parser, `org.apache.shardingsphere:shardingsphere-parser-sql-oracle` 5.5.2
  ([metadata](https://repo1.maven.org/maven2/org/apache/shardingsphere/shardingsphere-parser-sql-oracle/maven-metadata.xml)).

**Doubts.** One researcher recommended running JSqlParser only in the plugins and the loop, never in the agent's
JVM. That doesn't fit how the stand-in works: statements are rewritten in the application's JVM. But loading it from
the application's class path, as jOOQ's translation is
([`Translating.java`](../airgap-h2/rules/src/main/java/io/github/fiftieshousewife/airgap/dialects/jdbc/Translating.java)), doesn't
fit either: a structural rewrite written by reflection from bootstrap-loaded code would be unreviewable, and
applications using MyBatis-Plus or PageHelper carry a JSqlParser of their own. The plan puts the transforms in a jar
of their own, JSqlParser relocated inside it, in a class loader of its own, text in and text out. The Java floor is
not 11: H2 2.1.214 runs on Java 8, and so does JSqlParser 4.9.

**What this means for airgap.** jOOQ can't be the translator for these three databases: an adopter's every developer
would need a paid licence. JSqlParser is the only free JVM parser claiming all three, and is needed for only a few
forms; most of the work stays regular expressions over text.

## Corpora and applications to test with

**Findings, from listing each jar on Maven Central** (all Apache 2.0):

| Artifact | Oracle | SQL Server | Sybase |
|---|---|---|---|
| `org.springframework.batch:spring-batch-core:5.2.2` | `schema-oracle.sql`, migrations | `schema-sqlserver.sql`, migrations | `schema-sybase.sql`, migrations |
| `org.quartz-scheduler:quartz:2.5.0` | `tables_oracle.sql`, `tables_oracle23.sql` | `tables_sqlServer.sql`, split by `GO` | `tables_sybase.sql`, split by `go` |
| `org.springframework.integration:spring-integration-jdbc:6.4.0` | `schema-oracle.sql` | `schema-sqlserver.sql` | `schema-sybase.sql` |
| `org.springframework.session:spring-session-jdbc:3.4.0` | `schema-oracle.sql`; its drop script has a PL/SQL block | `schema-sqlserver.sql` | `schema-sybase.sql` |
| `org.springframework.security:spring-security-acl:6.4.0` | `createAclSchemaOracle.sql`, with four triggers | `createAclSchemaSqlServer.sql` | None |
| `org.keycloak:keycloak-model-jpa:26.0.0` | Liquibase changelogs marked `dbms="oracle"` | `mssql` | `sybase` (five) |
| `org.activiti:activiti-engine:5.22.0`, `org.flowable:flowable-engine:7.1.0`, `org.camunda.bpm:camunda-engine:7.22.0` | Large create and upgrade scripts, a few PL/SQL blocks | Large | None |

The only `CREATE TRIGGER`, `PROCEDURE`, `FUNCTION` or `PACKAGE` for these databases in the jars checked were Spring
Security ACL's four triggers. Procedural code lives in repositories: Oracle's sample HR schema (MIT, with two
procedures and two triggers) ([db-sample-schemas](https://github.com/oracle-samples/db-sample-schemas)); utPLSQL's
tests (Apache 2.0) ([utPLSQL](https://github.com/utPLSQL/utPLSQL)); Microsoft's WideWorldImporters, 122 procedures
one a file (MIT) ([sql-server-samples](https://github.com/microsoft/sql-server-samples/tree/master/samples/databases));
tSQLt's 72 test files (Apache 2.0 in `Build/License.txt`) ([tSQLt](https://github.com/tSQLt-org/tSQLt)); iDempiere's
48 functions and 13 procedures, GPL 2 ([iDempiere](https://github.com/idempiere/idempiere)). No open Sybase procedure
corpus was found; `pubs` in Microsoft's samples is Sybase's heritage.

**Corpora with expected outputs.** Babelfish's JDBC tests: 3,757 inputs (2,902 `.sql` split by `GO`, 674 `.mix`,
171 `.txt` command files with `prepst#!#`, `storedproc#!#`, `cursor#!#` and `dbmeta#!#`), and 4,407 expected `.out`
files, run through Microsoft's driver; new expected output is approved when "it looks correct to you"
([Babelfish's tests](https://github.com/babelfish-for-postgresql/babelfish_extensions/blob/BABEL_6_X_DEV/test/JDBC/README.md)).
IvorySQL's Oracle regression tests: 266 `.sql` and 311 expected files ([IvorySQL](https://github.com/IvorySQL/IvorySQL)).
Neither says its expected outputs were checked against SQL Server or Oracle: they are each engine's own answers,
approved by people.

**Applications** (licence read from each repository):

| Application | Licence | Databases | Why |
|---|---|---|---|
| [Openfire](https://github.com/igniterealtime/Openfire) | Apache 2.0 | Oracle, SQL Server, Sybase scripts; plain JDBC; bundles jTDS, mssql-jdbc, ojdbc11 | One application, all three schemas; the only maintained one with Sybase. Its `DatabaseType` has no Sybase entry, and its guide doesn't mention Sybase *(to confirm whether Sybase still works)* |
| [Oracle's HRWebApp](https://github.com/oracle-samples/oracle-db-examples/tree/main/java/HRWebApp) | Apache 2.0 | Oracle; servlets; Java 8 | Calls `begin ? := refcur_pkg.incrementsalary(?); end;`, a package function returning a `REF CURSOR` |
| [Apache Guacamole](https://github.com/apache/guacamole-client), JDBC authentication | Apache 2.0 | SQL Server through MyBatis | A real administration screen on SQL Server |
| [Apache OFBiz](https://github.com/apache/ofbiz-framework) | Apache 2.0 | Oracle, SQL Server, Sybase data sources | Large; needs JDK 25 and a repository outside Maven Central |
| [jBPM](https://github.com/kiegroup/jbpm) | Apache 2.0 | Sybase, Oracle, SQL Server DDL; JTA | A library needing a host |
| [JForum 2](https://github.com/rafaelsteil/jforum2) | BSD-style | Hand-written queries per database, SQL Server 2000 | Built with Ant |
| [iDempiere](https://github.com/idempiere/idempiere) | GPL | Heavy Oracle PL/SQL | For a trial only, never copied in |

Assessed as well, and weaker:

| Application | Licence | What it has | Why not first |
|---|---|---|---|
| [Apache Ranger](https://github.com/apache/ranger/tree/master/security-admin/db) | Apache 2.0 | Install scripts for Oracle (238 procedure, function, trigger and sequence statements), SQL Server and SQL Anywhere | Set up by install scripts and Docker |
| [Apache Roller](https://github.com/apache/roller) | Apache 2.0 | DDL from templates for Oracle and SQL Server; starts with `mvn jetty:run` | JPA only; no procedures; Java 21 |
| [MyBatis JPetStore 6](https://github.com/mybatis/jpetstore-6) | Apache 2.0 | A classic shop on Java 8 and Spring 5.3 | HSQLDB scripts only |
| [Apache Syncope](https://github.com/apache/syncope) | Apache 2.0 | Oracle views and search SQL under JPA | Modern Spring Boot; no SQL Server |
| [OpenClinica 3](https://github.com/OpenClinica/OpenClinica) | LGPL | Hand-written Oracle SQL in `oracle_*_dao.xml` | LGPL |

Rejected: Microsoft's Java samples are console tutorials; Broadleaf Commerce isn't open source; Fineract has no
Oracle, SQL Server or Sybase files; Liferay supported Sybase only up to DXP 7.1
([Liferay](https://learn.liferay.com/kb-article/preparing-a-sybase-database-for-liferay)).

No permissively licensed whole application calling Transact-SQL procedures was found. The one found,
[a tSQLt demo](https://github.com/lvivJavaClub/spring-boot-sqlserver-tsqlt-demo), needs Docker and has no licence
checked.

**What this means for airgap.** Every DDL corpus for all three databases is already reachable the way Spring Batch's
and Quartz's Postgres schemas are, from the build's own dependencies; the readers need the `GO` and `/` separators.
Procedure corpora are copied from MIT and Apache 2.0 repositories with their licences, as Fineract's changelogs are.
Openfire, HRWebApp and Guacamole are the end-to-end subjects.

## Ground truth without the database

**Findings**

* Oracle Database Free is under the Free Use Terms ([Oracle](https://docs.oracle.com/en/database/oracle/oracle-database/26/xeinw/licensing-restrictions.html)).
  The older Express and developer licences forbid disclosing "results of any program benchmark tests without our
  prior consent" ([Oracle XE licence](https://www.oracle.com/downloads/licenses/xe-license.html)).
* SQL Server's Developer and Evaluation editions are licensed for non-production use only; a container is started
  with `ACCEPT_EULA=Y` and `MSSQL_PID=Developer` ([Microsoft's licensing guidance](https://www.microsoft.com/licensing/guidance/sql);
  [installation](https://learn.microsoft.com/en-us/sql/linux/sql-server-linux-setup?view=sql-server-ver17)).
* SAP ASE 16 is reachable officially only inside SAP's ABAP developer trials, with licences that expire
  ([SAP](https://blogs.sap.com/2018/08/30/as-abap-7.5x-ase-license-available/);
  [the trial's image](https://hub.docker.com/r/sapse/abap-cloud-developer-trial)). Community images exist
  ([`datagrip/sybase`](https://hub.docker.com/r/datagrip/sybase), ASE 15.7 and 16.0, pushed by JetBrains for its own
  tests; [`nguoianphu/docker-sybase`](https://hub.docker.com/r/nguoianphu/docker-sybase)), unmaintained, with a
  doubtful right to redistribute SAP's binaries. Whether SAP still offers an ASE Developer Edition behind a login is
  *(to confirm)*.
* Oracle's XE images (`gvenzl/oracle-xe`, tags 21, 18 and 11) come under the older XE licence, with the benchmark
  clause below; Oracle Database Free (23ai and later) under the Free Use Terms.
* Nobody publishes a single percentage of compatibility from first principles: Babelfish reports feature tables and,
  through Compass, what a user's own code uses ([AWS](https://docs.aws.amazon.com/en_us/AmazonRDS/latest/AuroraUserGuide/babelfish-compatibility.supported-functionality-table.html);
  [Compass](https://aws.amazon.com/jp/blogs/database/deep-dive-into-babelfish-compass/)). SQLGlot separates parsing
  from faithful translation with `unsupported_level` ([SQLGlot](https://sqlglot.com/sqlglot.html)). SQLancer's
  oracles, such as ternary logic partitioning and NoREC, test an engine against itself
  ([SQLancer](https://www.GitHub.com/sqlancer/sqlancer); [NoREC](https://arxiv.org/pdf/2007.08292.pdf)).

* SQL Server 2025 runs natively on RHEL 9 and 10 and Ubuntu 22.04 and 24.04, x86-64 only, in 2 GB of memory and
  6 GB of disk, and installs offline from `.deb` or `.rpm` files
  ([Microsoft](https://learn.microsoft.com/en-us/sql/linux/sql-server-linux-setup?view=sql-server-ver17)). Its
  Developer edition is split into Standard Developer and Enterprise Developer; Express is free in production.
  Azure SQL Edge, the one ARM image, was retired on 30 September 2025
  ([Microsoft](https://learn.microsoft.com/azure/azure-sql-edge/overview)).

**Inferences, to confirm.** The Free Use Terms' own text (Oracle's page refused the fetch) was not read. Microsoft's
[SQL Server 2022 Developer, Express and Evaluation terms](https://www.microsoft.com/en-us/Useterms/Retail/SQLServer2022/SQLServer2022DeveloperExpressEvaluation/Useterms_Retail_SQLServer2022_SQLServer2022DeveloperExpressEvaluation_English.htm)
were read in part, not their clauses on publishing results. Whether a conformance outcome (this statement fails with this code) is a
"benchmark" is a legal question for the maintainers. The images `gvenzl/oracle-free` and
`mcr.microsoft.com/mssql/server` are widely used in CI through Testcontainers.

**What this means for airgap.** Recorded answers from Babelfish, IvorySQL, SQLGlot's fixtures and vendors' manuals
are second-hand truth, each usable with its source named. First-hand truth for Oracle and SQL Server comes from their
free editions in containers, in CI, compared live; while the terms are unclear, nothing recording an outcome
(agreements, differences, ledgers) is committed, only kept as CI's artifacts. Sybase has none: its fidelity is claimed
only at the levels a real database isn't needed for, labelled "stand-in only".

## Extending a dialect layer

**Findings**

* Comparable tools offer a ladder of extension points. Data at the bottom: SQLGlot's dialects are dictionaries over
  their parent's ([SQLGlot](https://sqlglot.com/sqlglot.html)); Babelfish's escape hatches are named `strict` or
  `ignore` switches per unsupported feature ([Babelfish](https://babelfishpg.org/docs/usage/escape_hatches/)).
  A callback that may decline in the middle: jOOQ's `ParseListener` returns `null` to let the parser carry on
  ([jOOQ](https://www.jooq.org/doc/latest/manual/sql-building/sql-parser/sql-parser-listener/)). Plugins found by name
  at the top: SQLGlot's entry points, WireMock's extensions by `ServiceLoader`
  ([WireMock](https://wiremock.org/docs/extending-wiremock/)).
* Tests: an input, an expected output and a runner that diffs them, with "generate, inspect, promote". OpenRewrite's
  test with no "after" asserts nothing changes ([OpenRewrite](https://docs.openrewrite.org/authoring-recipes/recipe-testing));
  Semgrep's `todoruleid` records a known miss that doesn't fail ([Semgrep](https://docs.semgrep.dev/writing-rules/testing-rules));
  Babelfish keeps expected output per mode in folders, and skips known failures with `ignore#!#`.
* SQLGlot now takes pull requests only from its maintainers, and sorts dialects into official, community and plugin
  ([SQLGlot](https://sqlglot.com/sqlglot.html)).
* Code in stand-ins is where the security problems are. H2's console could load classes over JNDI before 2.0.206
  ([advisory](https://github.com/h2database/h2database/security/advisories/GHSA-h376-j262-vhq6)); before 2.1.210 a
  `jdbc:h2:mem` URL with `INIT=RUNSCRIPT` ran a fetched script, and the script could define Java with
  `CREATE ALIAS` ([CVE-2022-23221](https://nvd.nist.gov/vuln/detail/CVE-2022-23221)). `CREATE ALIAS ... AS '<source>'`
  compiles Java at run time and needs administrator rights ([H2's commands](https://h2database.com/html/commands.html)).
  Hoverfly's middleware runs a supplied program by design ([GitHub Security Lab](https://securitylab.github.com/advisories/GHSL-2023-272_GHSL-2023-274_Hoverfly));
  Mountebank's injection is off unless started with `--allowInjection`
  ([mirror](https://mountebank.bfs-it.ru/docs/security)).

**What this means for airgap.** Its rules are already data with a case each, as the best of these tools are. What is
missing is a declining callback for what a regular expression can't express, cases that prove a rule leaves other
statements alone and record known misses, stable rule ids so layers can override by name, and a rule against Java
source in a pack. The last is not followed today: the shipped Postgres pack defines `SETVAL` from Java source
([`pack.sql`](../airgap-h2/rules/src/main/resources/io/github/fiftieshousewife/airgap/dialects/postgresql/pack.sql)), and the
add-a-dialect-rule skill tells users to do the same.
