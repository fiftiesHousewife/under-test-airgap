# Research: running PL/SQL with no Oracle database

For the maintainers. What is known about running a team's own Oracle PL/SQL (packages, procedures, functions and
triggers) and its utPLSQL unit tests on a developer's machine that has no Oracle database, no Docker and no right to
install software, with everything coming from Maven Central. The plan built on it is
[running PL/SQL with no Oracle database](plsql-without-oracle-plan.md). It follows
[the Oracle, SQL Server and Sybase research](oracle-sql-server-and-sybase-research.md#stored-procedures-without-the-database),
which found no engine and led to [stubbing stored procedures](stored-procedure-stubs-plan.md).

**How to read it.** A finding with a link was read at that source. A finding marked *(to confirm)* rests on a
researcher's background knowledge, a search engine's summary, or a page that couldn't be read in full. Nothing marked
so may become a rule or a claim until a primary source or a probe on a real Oracle confirms it. The researcher ran no
database, cloned no repository and built nothing.

## Two corrections to what the earlier research settled

| Earlier finding | What this research read |
|---|---|
| "No PL/SQL or Transact-SQL engine runs in a JVM or comes from Maven Central" | **HPL/SQL does.** It is an interpreter in Java for a procedural SQL that is "compatible to a large extent" with PL/SQL, published as `org.apache.hive:hive-hplsql` ([Maven Central](https://central.sonatype.com/artifact/org.apache.hive/hive-hplsql/), [Hive's documentation](https://hive.apache.org/docs/latest/user/hive-hpl-sql)). It runs its own mixed language, not Oracle's, and depends on `hive-exec`, so the finding still holds for Oracle's PL/SQL as written. See [interpreters](#interpreters-of-plsql-outside-oracle) |
| grammars-v4's PL/SQL grammar is MIT | **Apache 2.0.** The header of [`PlSqlParser.g4`](https://raw.githubusercontent.com/antlr/grammars-v4/master/sql/plsql/PlSqlParser.g4) names its authors (Alexandre Porcelli, Ivan Kochurkin, Mark Adams) and says "Licensed under the Apache License, Version 2.0". The repository's own licence doesn't override a grammar's header |

## Interpreters of PL/SQL outside Oracle

**Findings**

| What | Licence, language | What it runs | Evidence of fidelity |
|---|---|---|---|
| [HPL/SQL](https://hive.apache.org/docs/latest/language/hplsql/) | Apache 2.0; Java; an ANTLR parse tree walked by a visitor | Its own language, "largely compatible" with PL/SQL, SQL/PSM, PL/pgSQL and Transact-SQL: control flow, procedures, functions, **packages**, exception handling, cursors, `BULK COLLECT` ([features](https://hive.apache.org/docs/latest/language/hplsql/features/)). SQL goes to a database over JDBC, converted "on the fly" | None against Oracle. Cloudera lists its gaps: "No GOTO and Label", "EXECUTE does not have output parameters", "Some complex data types, such as Arrays and Records are not supported", "No object-oriented extension" ([Cloudera](https://docs.cloudera.com/cdp-private-cloud-base/7.3.1/using-hiveql/topics/hive-hpl-introduction.html)) |
| [sqlingpl](https://github.com/sqling-com/sqlingpl) | MIT; Python 3.9; its own lexer and a tree-walking evaluator | Oracle's PL/SQL over SQLite and DuckDB, and by translation on Postgres and MariaDB. Its README lists packages with state and an initialisation section, predefined and user-defined exceptions, `RAISE_APPLICATION_ERROR`, `SQLCODE`, explicit cursors, `REF CURSOR`, associative arrays, nested tables, `VARRAY`, `BULK COLLECT`, `FORALL` as a loop, and `DBMS_OUTPUT`, `DBMS_RANDOM` and `UTL_FILE`. SQL is passed as text, with `ROWNUM` and `(+)` rewritten and Oracle's functions installed into the engine | Its tests run on SQLite and DuckDB. Its README describes no comparison with a real Oracle, and names one known difference (`ROWNUM` with `ORDER BY`). A small, new project: 26 commits, 2 stars |
| [Apache Doris's PL/SQL](https://go.mail-archive.com/commits@doris.apache.org/msg233051.html) | Apache 2.0; Java | HPL/SQL, copied into Doris and pointed at Doris's own SQL | Shows HPL/SQL's interpreter can be lifted out of Hive and put over another engine |
| [CUBRID's PL/CSQL](https://www.cubrid.org/manual/en/11.4/pl/plcsql_overview.html) | Inside CUBRID, a native database | A language made "to ensure compatibility with ORACLE's PL/SQL": static SQL, `EXECUTE IMMEDIATE`, cursors, `SYS_REFCURSOR`, `%TYPE`, `%ROWTYPE`, records, ten system exceptions | A separate database, not a library. An earlier CUBRID article converts PL/SQL to Java stored procedures with ANTLR ([CUBRID](https://www.cubrid.org/3827819)). How PL/CSQL itself is executed wasn't read *(to confirm: compiled to Java in CUBRID's PL server)* |
| [HyperXtremeSQL's PL/HXSQL](https://hsqldb.org/doc/2.0/guide/compatibility-chapt.html) | Commercial, by HSQLDB's lead developer; Java | "PL/HXSQL language, similar to PL/SQL dialect, for procedures, functions and triggers inside or outside PACKAGE declarations" (the vendor's page, through a search summary) | A PL/SQL-like language inside a Java database exists, closed |

* HPL/SQL's source is about 37 classes in one package, plus folders for functions, packages and objects: `Exec`,
  `Stmt`, `Expression`, `Var`, `Scope`, `Cursor`, `Handler`, `Signal`, `Package`, `Conn`, `Converter`
  ([the module](https://github.com/apache/hive/tree/master/hplsql/src/main/java/org/apache/hive/hplsql)). Its
  [POM](https://raw.githubusercontent.com/apache/hive/master/hplsql/pom.xml) depends on `hive-exec`, Guava,
  commons-cli, commons-io and `antlr4-runtime`, with Hadoop optional.
* No other open-source PL/SQL interpreter in Java was found. An extended search returned documentation tools
  (PLDoc) and parsers, not runtimes.

**Doubts.** Whether HPL/SQL's grammar parses real Oracle packages at all (its language is a blend, with no `%ROWTYPE`
records or collections) wasn't tried. Which Java version current Hive needs wasn't read.

**What this means for airgap.** Two independent projects, one of them by a single author, built a tree-walking PL/SQL
interpreter over a SQL engine that isn't Oracle. That shows the approach is feasible for the constructs business code
uses. Neither compared its results with a real Oracle, which is the part airgap's conformance layer already knows how
to do. HPL/SQL can't be a dependency (Hive, its own dialect), but its class structure is Apache 2.0 code to read
before writing an interpreter.

## Translators: PL/SQL to Java, and to PL/pgSQL

**Findings**

| Tool | Licence | What it does | Fit |
|---|---|---|---|
| [Ispirer Toolkit (SQLWays)](https://www.ispirer.com/application-conversion/oracle-plsql-to-java-migration) | Commercial | Converts PL/SQL to Java classes over JDBC, Spring or Hibernate; packages become classes, cursors become result sets. The vendor's own material; a forum user reports only partial success with the trial | A one-way migration, reviewed by people. Not a way to run a team's PL/SQL as it is |
| [A PL/SQL-to-Java converter described by Strumenta](https://tomassetti.me/convert-pl-sql-code-to-java) | Commercial | The same idea; "some constructs of PL/SQL are not supported", triggers among them | As above |
| SwisSQL | Discontinued *(to confirm)* | The results found only its SQL Server to Oracle edition | None |
| [jOOQ's procedural statements](https://www.jooq.org/doc/latest/manual/sql-building/procedural-statements/) | Commercial editions only, apart from the block statement | Builds and translates procedural logic between dialects; anonymous blocks only in its API. H2 isn't a procedural dialect *(to confirm)* | No: licence, and [the earlier research](oracle-sql-server-and-sybase-research.md#translators-and-parsers) already ruled jOOQ out for Oracle |
| [ora2pg](https://ora2pg.darold.net/docs/configuration/plsql-conversion) | GPL *(to confirm the version)*; Perl | Rewrites PL/SQL to PL/pgSQL by pattern. Its own documentation says the conversion is a work in progress with manual work likely. Packages become schemas; autonomous transactions go through `dblink` or `pg_background`; collections usually need rewriting ([Dalibo's guide](https://dalibo.github.io/from-oracle-to-postgresql/pl-sql-to-pl-pgsql-porting)) | Perl isn't on a locked-down laptop, and GPL code can't be copied in |
| AWS Schema Conversion Tool | Closed, free to use *(to confirm)* | AWS says automated tools "typically can automatically convert more than 70 percent of the database code" ([AWS](https://aws.amazon.com/blogs/database/challenges-when-migrating-from-oracle-to-postgresql-and-how-to-overcome-them)) | A migration tool. Its assessment report, which lists each construct it can't convert, is a model for [the static check](plsql-without-oracle-plan.md#the-static-check) |
| [SQLines](https://www.sqlines.com/) | Open source *(to confirm the licence)*; C++ | Translates PL/SQL between dialects; by HPL/SQL's author | Not on the JVM |

* [PostgreSQL's porting guide](https://www.postgresql.org/docs/current/plpgsql-porting.html) lists what a translation
  to PL/pgSQL must change: a name that is both a variable and a column (PL/SQL takes the column, PL/pgSQL raises an
  error), packages (none; schemas instead), package variables (none; temporary tables suggested), `REVERSE` loops
  (the bounds swap), loop variables of query loops (declared by hand), user-defined exception names (none), and
  **rollback on a caught exception** (PL/pgSQL rolls back the block's changes; Oracle keeps them unless the code
  rolls back to a savepoint).

**What this means for airgap.** Every translator is a migration aid whose output a person finishes. None promises
that translated code behaves as the original, and the PL/pgSQL differences above (package state, what a caught
exception rolls back) are differences in what the code *does*, which a test would then measure on the wrong
semantics.

## PL/SQL in other databases

**Findings**

| Database | Licence, how it is installed | PL/SQL support |
|---|---|---|
| [IvorySQL](https://www.postgresql.org/about/news/announce-ivorysql-40-released-enhanced-oracle-compatibility-with-postgresql-170-foundation-2987) | Apache 2.0; a fork of PostgreSQL; packages, containers or a build from source | PL/iSQL, with packages, `%TYPE`, `%ROWTYPE` and nested subprograms in 5.0. One user's test of IvorySQL 5.0 passed 22 of 38 features and failed implicit cursor `FOR` loops, user-defined exceptions, `ROWNUM`, `DBMS_OUTPUT`, `PRAGMA AUTONOMOUS_TRANSACTION` and `CONNECT BY`; the author's later comment corrects some rows ([the issue](https://github.com/rophy/IvorySQL/issues/4)). Unofficial, and inconsistent with itself |
| [MariaDB with `sql_mode=ORACLE`](https://mariadb.com/kb/en/sql_modeoracle/) | GPL 2; native | "A subset of PL/SQL": packages, `%TYPE`, `%ROWTYPE`, explicit and implicit cursor loops, cursor attributes, `REF CURSOR`, predefined and user-defined exceptions, `SQLCODE`, `EXECUTE IMMEDIATE ... USING`, `:NEW` and `:OLD` in triggers, associative arrays (from 12.1). `NUMBER` with no precision becomes `DOUBLE`; an empty string is NULL only with a second mode, `EMPTY_STRING_IS_NULL` |
| [EDB Postgres Advanced Server](https://www.enterprisedb.com/docs/epas/latest/epas_compat_ora_dev_guide/) | Commercial *(to confirm the licence)* | SPL: procedures, functions, triggers, packages, and built-in packages named as Oracle's (`DBMS_ALERT`, `DBMS_AQ`, `DBMS_SCHEDULER`) |
| [openGauss](https://docs.opengauss.org/en/docs/5.0.0/docs/DeveloperGuide/database-and-schema-design.html) | Mulan PSL *(to confirm)*; native, Linux | An Oracle-compatible mode ("A"), the default, with packages *(to confirm)* |
| OceanBase, PolarDB for Oracle, Tibero, Dameng, KingbaseES | Commercial or cloud for the Oracle modes *(to confirm)* | Oracle modes with PL/SQL |
| Db2 | Commercial; a free community edition; native | Compiles PL/SQL natively when its Oracle compatibility is on *(to confirm: [IBM's page](https://www.ibm.com/docs/en/db2/11.5?topic=compatibility-plsql-support) was an index when fetched)* |
| TiDB | Apache 2.0 | No stored procedures at all *(to confirm)* |
| Oracle Database Free | Free Use Terms; a 1.4 GB native package or a container | The real thing. [Already the ground truth in CI](conformance-layer-plan.md#the-real-database-layer); never on a user's machine |

**What this means for airgap.** PL/SQL compatibility is a feature database vendors sell, so the work is known to be
large, and every implementation is a subset. Each of these is a native server. Only two could reach a laptop as jars:
MariaDB, which [MariaDB4j](#an-embedded-route-from-maven-central) already packages, and IvorySQL, if someone built it
the way Zonky builds PostgreSQL.

## JVM SQL engines with procedural languages

**Findings**

| Engine | Procedural support |
|---|---|
| H2 | Java only: `CREATE ALIAS` for functions, a Java class for a trigger. No procedural SQL, no OUT parameters, no packages ([the earlier research](oracle-sql-server-and-sybase-research.md#stored-procedures-without-the-database)). A function may take the caller's `Connection` as its first parameter, and a trigger class is given the old and new rows *(to confirm by probe; from [H2's documentation](https://h2database.com/html/features.html#user_defined_functions))* |
| [HSQLDB](https://hsqldb.org/doc/2.0/guide/sqlroutines-chapt.html) | **SQL/PSM routines**, in pure Java, BSD-style: procedures with IN, OUT and INOUT parameters, functions returning a value or a table, result sets through `DYNAMIC RESULT SETS`, cursors, variables, `CONTINUE`, `EXIT` and `UNDO` handlers, `SIGNAL` and `RESIGNAL`, loops with labels, recursion, overloading, row-level triggers in SQL. Stated limits: no `COMMIT` or `ROLLBACK` in a routine, functions can't change data, definer's rights only. The chapter mentions neither packages nor dynamic SQL. Its [compatibility chapter](https://hsqldb.org/doc/2.0/guide/compatibility-chapt.html) says only "SQL routines in PL/SQL are generally portable, but some changes are required" |
| Apache Derby | Java procedures only *(to confirm)* |
| Apache Calcite | No procedural language; it has Oracle conformance presets for SQL only *(to confirm)* |
| Trino | SQL routines: functions in SQL/PSM style, with no data access *(to confirm)* |
| DuckDB | Macros only *(to confirm)* |
| pglite4j | Real PostgreSQL compiled to WebAssembly, in the JVM, so PL/pgSQL runs; experimental ([the prior-art research](prior-art-research.md)) |

**What this means for airgap.** HSQLDB is the only JVM engine with a real procedural language. It is SQL/PSM, so
PL/SQL would have to be translated into it, and it lacks packages, session state and transaction control inside a
routine, which are everyday PL/SQL.

## An embedded route from Maven Central

Could a native engine arrive as jars, as Zonky's PostgreSQL already does for the
[database server](../GLOSSARY.md) stand-in?

| Route | What was read | Verdict |
|---|---|---|
| **Zonky's PostgreSQL, PL/SQL translated to PL/pgSQL, with orafce** | Zonky's binaries are "lightweight bundles of PostgreSQL binaries with reduced size" ([Maven Central](https://central.sonatype.com/artifact/io.zonky.test.postgres/embedded-postgres-binaries-linux-amd64/)); a sibling project says third-party extensions aren't in such bundles. [orafce](https://github.com/orafce/orafce) is a C extension (PostgreSQL licence on PGXN) with `DBMS_OUTPUT`, `DBMS_PIPE`, `DBMS_RANDOM`, `DBMS_UTILITY`, `UTL_FILE` and Oracle's functions | Needs three things built here: a translator (a parser plus a rewrite of every construct, as large as an interpreter's front half), a run-time for what PL/pgSQL lacks (package state, exception names, Oracle's rollback rules), and our own PostgreSQL binaries with orafce compiled for each platform. The application's Oracle SQL would also need translating to PostgreSQL's, where today's rules translate it to H2's |
| **IvorySQL packaged as Zonky packages PostgreSQL** | Apache 2.0, a PostgreSQL fork, so the same packaging could work *(to confirm: Windows and macOS builds)* | The only route to an engine maintained by others. Airgap would build, sign and publish native binaries for every platform, and IvorySQL still fails everyday constructs in the one test read |
| **MariaDB4j with `sql_mode=ORACLE`** | [MariaDB4j](https://github.com/MariaDB4j/MariaDB4j): Apache 2.0 wrapper, on Maven Central, binaries for Windows, Linux and macOS as jars, MariaDB 11.4.5 in its 3.2.0, Java 17 or later, started as a process from a temporary folder. The binaries are GPL; the project's position is that launching them as a process isn't linking | Works today from Maven Central, and that is its whole merit. A subset of PL/SQL on MariaDB's SQL, types and error codes; `NUMBER` as `DOUBLE`; Java 17 where airgap's stand-ins run on Java 8; whether its macOS binaries run on Apple silicon wasn't found; some Linux machines lack a library it needs (`libncurses.so.5`, `libcrypt.so.1`, per its FAQ) |
| **HSQLDB's SQL/PSM as a translation target** | Above | A translator again, onto an engine without packages; and the data would live in HSQLDB while the application's SQL goes to H2 |
| **pglite4j** | Above | Experimental; PL/pgSQL only, so a translator again |

**What this means for airgap.** Each embedded route keeps the hard part (understanding every PL/SQL construct) and
adds a second engine whose own behaviour then stands between the code and Oracle's. A native process is also what a
locked-down laptop is most likely to stop: an unsigned binary unpacked to a temporary folder. H2 is already on the
class path, already has the application's tables, and is what the conformance layer measures.

## How hard the interpreter is

**The parser exists.** grammars-v4's [PL/SQL grammar](https://github.com/antlr/grammars-v4/tree/master/sql/plsql)
(Apache 2.0) has rules for packages and their bodies, triggers (compound ones included), types, pipelined functions
and exception handlers, and for Oracle's SQL, with example files to test against. Its README says "the grammar is
ambiguous but generally performs well". ANTLR's tool needs Java 11 from 4.10; its Java run-time stayed on Java 8 in
4.10 ([ANTLR's release notes](https://github.com/antlr/antlr4/releases/tag/4.10)). Whether the newest run-time still
runs on Java 8 is *(to confirm)*; 4.9.3 does. Other parsers on Maven Central: PMD's
(`net.sourceforge.pmd:pmd-plsql`, 7.30.0 read from [Maven Central](https://repo1.maven.org/maven2/net/sourceforge/pmd/pmd-plsql/maven-metadata.xml);
BSD-style, JavaCC *(to confirm)*) and ZPA's and Druid's *(not read)*.

**Which constructs business code uses.** No published count of PL/SQL constructs across real code was found.
The nearest is [Procedural Extensions of SQL: Understanding their usage in the wild](https://www.vldb.org/pvldb/vol14/p1378-ramachandra.pdf)
(Gupta and Ramachandra, Proceedings of the VLDB Endowment), which analysed "thousands of stored procedures,
user-defined functions and triggers" from real workloads and made [SQL-ProcBench](https://github.com/microsoft/SQL-ProcBench)
(MIT) from them, in Transact-SQL, PL/pgSQL **and PL/SQL**. Its figures couldn't be extracted from the PDF
*(to confirm by reading it)*. So the count has to be made here, on a corpus:

| Corpus | Licence | What |
|---|---|---|
| [prison-api's Oracle migrations](https://github.com/ministryofjustice/prison-api/tree/main/src/main/resources/db/migration/nomis/ddl-oracle) | MIT *(to confirm)* | 32 migration files, most named for a package (`API_BOOKING_PROCS`, `API_FINANCE_PROCS`, `CORE_UTILS`, `JSON_BUILDER`); not opened |
| [Alexandria PL/SQL utilities](https://github.com/mortenbra/alexandria-plsql-utils) | *(to confirm)* | About 44 utility packages |
| CBIIT's cadsr-db | *(not read)* | Packages of a real application |
| [Oracle's sample schemas](https://github.com/oracle-samples/db-sample-schemas) | MIT | HR's two procedures and two triggers |
| [SQL-ProcBench](https://github.com/microsoft/SQL-ProcBench) | MIT | Procedures, scalar and table functions and triggers, written to match measured real use |
| [utPLSQL](https://github.com/utPLSQL/utPLSQL) and its own tests | Apache 2.0 | A large, modern, object-oriented PL/SQL code base |
| [PLSQLBench](https://arxiv.org/abs/2608.15931) | *(to confirm; in `oracle-samples`)* | 2,865 PL/SQL tasks with execution-based tests, made to judge language models |
| [IvorySQL's Oracle regression tests](https://github.com/IvorySQL/IvorySQL) | Apache 2.0 | 266 scripts with expected files, IvorySQL's own results |

**Oracle's behaviours that trip emulators.** From Oracle's
[PL/SQL Language Reference](https://docs.oracle.com/en/database/oracle/oracle-database/19/lnpls/) and the porting
guides above. None was re-read for this research, so each is a case to compare on a real Oracle before it is a rule.

| Area | Oracle's behaviour | Why it is hard on H2 |
|---|---|---|
| NULL and the empty string | `''` is NULL in `VARCHAR2`; `'a' \|\| NULL` is `'a'`; `LENGTH('')` is NULL | H2's Oracle mode treats `''` as NULL in SQL. The interpreter's own expressions must do the same |
| Three-valued logic | `IF` takes the `ELSE` branch on NULL; `NOT NULL` is NULL | Every comparison and `CASE` needs it |
| `NUMBER` | Decimal, 38 digits or more; `PLS_INTEGER` overflows with an error; `BINARY_INTEGER` arithmetic differs | `BigDecimal` with Oracle's rounding. [The value rules](conformance-layer-plan.md#comparing-values) already treat Oracle's `1/3` as a real difference from H2's |
| Implicit conversion | Text to number and date by the session's NLS formats; `DATE - DATE` is a number of days | The source of most silent differences |
| Names | In SQL inside PL/SQL, a column wins over a variable of the same name | The interpreter must resolve each name in a statement against H2's catalog before binding variables |
| Exceptions | A failed statement undoes only itself. A caught exception leaves earlier changes in place. An unhandled one undoes the whole call. `SQLCODE`, `SQLERRM`, the ORA-06512 lines of the error stack | A savepoint around each statement and each call |
| `NO_DATA_FOUND` | Raised by `SELECT INTO`; turned into NULL when the function was called from SQL | Depends on who called |
| Cursors | `%FOUND`, `%NOTFOUND`, `%ROWCOUNT`; a cursor `FOR` loop fetches in batches; `FOR UPDATE` and `WHERE CURRENT OF`; cursors closed by `COMMIT` or not | H2's result sets, held open across the loop's own statements |
| `%TYPE` and `%ROWTYPE` | Follow the table | Read from H2's catalog, after the dialect rules changed the types |
| Package state | Per session; the initialisation section runs once | Per connection; a connection pool's reuse keeps it, as on Oracle |
| Autonomous transactions | A separate transaction that commits on its own | A second H2 connection, which may wait on the first one's locks |
| Functions called from SQL | `SELECT pkg.f(x) FROM t` | H2 must call back into the interpreter, on the same connection, mid-query |
| Triggers | Row and statement level, `:NEW` and `:OLD`, compound triggers, the mutating-table error | H2's trigger is a Java class given the rows; it has no compound triggers |
| Supplied packages | `DBMS_OUTPUT`, `DBMS_LOB`, `DBMS_UTILITY`, `UTL_RAW`, `DBMS_SQL`, hundreds more | Each written by hand; orafce's and IvorySQL's show which matter first |
| The SQL itself | `CONNECT BY`, `(+)` joins, `MERGE`, analytic functions, `ROWNUM` | [H2's Oracle mode refuses `CONNECT BY` and `(+)` today](database-dialects.md#oracle-oracle). The interpreter can run only SQL the dialect rules can run |

**What this means for airgap.** The control flow, variables, cursors and exceptions are a few thousand lines and well
understood. The cost is in the long tail (collections, object types, supplied packages) and in SQL that H2 doesn't
run. Neither can be estimated without counting a corpus, which is the first step of the plan.

## utPLSQL

**Findings**

* **Licence:** Apache 2.0 ([utPLSQL](https://github.com/utPLSQL/utPLSQL)).
* **What it needs:** Oracle Database 19c at Release Update 19.20 or later; it "uses SQL macros", which is why
  ([installation](https://www.utplsql.org/utPLSQL/develop/userguide/install.html)). Its owner needs `CREATE TYPE`,
  `CREATE TABLE`, `CREATE VIEW`, `CREATE SYNONYM`, `CREATE SEQUENCE` and `CREATE PROCEDURE`, and `EXECUTE` on
  `DBMS_LOCK`, `DBMS_CRYPTO`, `DBMS_LOB`, `DBMS_XMLGEN`, `DBMS_SQL` and `DBMS_RANDOM`. It also uses an application
  context, `XMLTYPE`, `ANYDATA` for comparing objects and collections, and `DBMS_PROFILER` for coverage.
* **How it works:** it runs inside the database. A test is a procedure in a package whose specification holds
  annotations in comments (`--%suite`, `--%test`, `--%beforeall` and so on), which utPLSQL reads from the data
  dictionary. Tests call `ut.expect(actual).to_equal(expected)` and other matchers. It runs each test in a
  transaction it controls and rolls back. `ut.run()` runs them; the command-line tool and
  `org.utplsql:utplsql-java-api` connect to a database that has utPLSQL installed.
* **Its own source** is object types with inheritance, in `source/api`, `core`, `expectations` and `reporters`.

**What this means for airgap.** Running utPLSQL's own code on an interpreter needs object types, `ANYDATA`, XML, SQL
macros and the data dictionary: the far end of the long tail. Running a team's utPLSQL **tests** needs much less: the
annotations and the `ut` package's expectations, which a runner can implement in Java with the same names and
verdicts. The same suites on a real Oracle with the real utPLSQL then show whether each test ends the same way, which
is a fidelity test that teams have already written.

## How others test fidelity

**Findings**

* **Against itself.** SQLancer's oracles (pivoted query synthesis, NoREC, ternary logic partitioning) find logic bugs
  in one engine by asking it the same question two ways; it has H2 and HSQLDB providers and none for Oracle
  ([the earlier research](oracle-sql-server-and-sybase-research.md#ground-truth-without-the-database)). They cover
  queries, not procedural code.
* **Against recorded results.** [sqllogictest](https://www.sqlite.org/sqllogictest/doc/trunk/about.wiki) runs a
  script of statements and compares each result with a recorded one, engine after engine. Babelfish's and IvorySQL's
  expected files are this form, approved by people, not checked against the vendor's database.
* **Against another implementation, with generated programs.** A pull request to a PL/pgSQL compiler generates random
  functions over the supported subset (assignment, `IF`, loops, nested blocks, typed NULLs, values at the ends of
  ranges), runs each on the stock interpreter and the new one, and compares the value, SQL state, message and context
  ([plllvm](https://github.com/matejformanek/plllvm/pull/29)). This is Csmith's method applied to a procedural SQL,
  and fits an interpreter with a real Oracle as the other side.
* **No published work** on differential testing of stored-procedure languages across databases was found. Research on
  differential oracles warns that naive comparison of output and error text reports harmless differences
  ([SmartOracle](https://arxiv.org/pdf/2601.15074)).
* **Feature tables, not a percentage.** Babelfish Compass and the migration tools report which constructs a user's
  own code uses and which are unsupported ([the earlier research](oracle-sql-server-and-sybase-research.md#ground-truth-without-the-database)).

**What this means for airgap.** [The conformance layer](conformance-layer-plan.md) already has the pieces: a real
Oracle in a container in CI, value rules, a ledger of what agrees. PL/SQL adds three sources of cases: procedures with
recorded calls, generated blocks, and utPLSQL suites run on both sides.

## Not confirmed

Each of these should be read or probed before the plan relies on it: the VLDB paper's figures; the newest ANTLR
run-time on Java 8; the licences of prison-api, Alexandria, cadsr-db, PLSQLBench, SQLines and ora2pg; EDB's, Db2's,
openGauss's, OceanBase's and TiDB's entries; whether HPL/SQL's grammar parses Oracle packages; how CUBRID runs
PL/CSQL; H2's trigger and function interfaces as the plan uses them; whether MariaDB4j's macOS binaries run on Apple
silicon; every row of the table of Oracle's behaviours.
