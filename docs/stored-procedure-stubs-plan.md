# Plan: stubbing stored procedures

A plan, its first four steps built (see [What is built](#what-is-built) and [Steps](#steps)). Under the local-start
loop, a call to a stored procedure or function the real database has fails on H2: H2 has none of the application's
procedures, and couldn't run their code (PL/pgSQL, PL/SQL, Transact-SQL) if it had. A person should be able to say,
for each procedure, what a call returns, as data, and have the stand-in answer that way. Oracle, SQL Server and
Sybase, where procedures are much of an old application's database work, shape it. The research is in [the Oracle, SQL
Server and Sybase research](oracle-sql-server-and-sybase-research.md#stored-procedures-without-the-database); the
layer it belongs to, and how its answers are compared with the real database, is in [the conformance layer
plan](conformance-layer-plan.md).

## What was considered

No engine that runs Oracle's PL/SQL or Transact-SQL comes from Maven Central. Apache Hive's HPL/SQL runs a PL/SQL-like
dialect of its own in a JVM, not Oracle's. So stubs answer for a procedure; running its own code is the separate plan in
[running PL/SQL with no Oracle database](plsql-without-oracle-plan.md).

| Option | Licence, fit | Choice |
|---|---|---|
| IvorySQL, Babelfish for PostgreSQL | Apache 2.0; native; Babelfish lacks `sp_sproc_columns` | **Not a stand-in.** At most a back end for a team that has one |
| Oracle Database XE and Free, SQL Server Developer | Free for development and testing; in containers | **For comparing stubs in CI only**, never on users' machines |
| A PL/SQL or Transact-SQL interpreter in Java | grammars-v4 gives a parse tree (its PL/SQL grammar's header says Apache 2.0); nothing runs it here, which [the PL/SQL plan](plsql-without-oracle-plan.md) changes | No |
| H2's `CREATE ALIAS` | One result set; no OUT parameters, `REF CURSOR`, several results or return status | No: code, and too narrow |
| Mockrunner-JDBC | The Mockrunner License, based on the Apache Software License 1.1, with an acknowledgment clause (its POM and `LICENSE.txt`, read); Java 8, `com.mockrunner:mockrunner-jdbc:2.0.7`. Its `MockCallableStatement` already implements JDBC's result-stream rules (`getMoreResults(KEEP_CURRENT_RESULT)`, `getUpdateCount` giving -1 at the end, OUT values by index and name), in classes of hundreds of lines implementing `java.sql` directly | **Borrow** (read, re-implement) its result-stream rules and keying: `dialects` can't name `java.sql` types and keeps to 150-line files, so nothing can be copied, and no acknowledgment travels into the agent's documentation |
| jOOQ's `MockDataProvider` and `MockFileDatabase` | Apache 2.0 for open-source databases; a `MockResult[]`; a text format of SQL, `>` result tables and `@ rows:` counts | **Borrow the shapes** of a call's answer and of the file |
| Acolyte | LGPL 2.1 | No |
| Parasoft Virtualize; DbdaTestDriver, JDBCUnit | Commercial; EUPL, licence unstated; none known to record OUT values | **Borrow the workflow**: record, edit, replay |
| WireMock's mapping files; tSQLt's `SpyProcedure` | Apache 2.0 | **Borrow** the file's shape; the call log |
| The JDK's `CachedRowSet` and `WebRowSet` | Java 8, no library; in the `java.sql.rowset` module, which bootstrap-loaded code can't link to on JDK 9 and later | **Reuse** in `dialect-contracts` to capture a recorded answer's rows and metadata; never in the agent |

## How applications call procedures

| Form | Where | What comes back |
|---|---|---|
| `{call p(?, ?)}`, `{? = call f(?)}` (JDBC's escape) | Every database | Result sets, update counts, OUT parameters, a return value |
| `CALL p(?)` | Postgres, MySQL | OUT parameters; MySQL also result sets |
| `SELECT * FROM f(?)`, `SELECT f(?)` | Postgres functions; Oracle functions in `SELECT` | Rows, or one value |
| `BEGIN pkg.p(?, ?); END;`, `begin ? := pkg.f(?); end;` | Oracle | OUT parameters, often a `REF CURSOR` read as a result set; since 12c also implicit results (`DBMS_SQL.RETURN_RESULT`) |
| `EXEC p @a = ?`, `EXECUTE p ?`, `exec p` in a batch | SQL Server, Sybase | A stream of result sets and update counts, OUT parameters, a return status, messages; rows may come *before* an error, which the driver throws only when the caller reaches it |

And the frameworks over them:

| Framework | What it needs from the stand-in |
|---|---|
| Spring's `SimpleJdbcCall` and `StoredProcedure` | `getProcedures` and `getProcedureColumns`, unless `withoutProcedureColumnMetaDataAccess()`. On Oracle: the package as the catalog, the user as the schema, a cursor as `Types.OTHER` named `REF CURSOR`; each overload its own row, since Spring then throws "Unable to determine the correct call signature", as on the real database. On SQL Server: mssql-jdbc answers from `sp_sproc_columns` and `sp_stored_procedures` (read in its source); Spring strips `@` and knows `@RETURN_VALUE` |
| MyBatis `statementType="CALLABLE"` with `jdbcType=CURSOR` | Type -10 in `registerOutParameter`; `getObject` giving a `ResultSet` |
| JPA's `StoredProcedureQuery` with `REF_CURSOR`; Hibernate's named procedures | The dialect's cursor registration; an Oracle query procedure's rows as its first OUT parameter; Hibernate refuses `REF_CURSOR` when it sees H2, so the stand-in must name its database |
| JDBC 4.2's `Types.REF_CURSOR` and `getObject(i, ResultSet.class)` | Both answered |
| Code casting to `oracle.jdbc.OracleCallableStatement` | ojdbc's interface on the stand-in's statement, only when ojdbc is on the class path; a later step |
| A Transact-SQL caller walking `execute()`, `getResultSet`, `getUpdateCount`, `getMoreResults` | The exact sequence, including the counts a procedure without `SET NOCOUNT ON` sends; and filtered per driver: jTDS's `lastUpdateCount`, on by default, makes `executeUpdate` return only the last count. This is [the conformance plan's result stream](conformance-layer-plan.md#each-dialect), built in its SQL Server step and reused here |

## The design

**Stubs are data.** A person writes one file for each procedure, `testing/airgap-procedures/<system>/<procedure>.json`
(a schema in `schema/`), named as the application calls it, package or schema included:

```json
{
  "procedure": "billing.post_invoice",
  "overload": 1,
  "mode": "unchained",
  "parameters": [
    {"name": "customer_id", "type": "integer", "direction": "in"},
    {"name": "invoice_id", "type": "integer", "direction": "out"},
    {"name": "lines", "type": "cursor", "direction": "out"}
  ],
  "cases": [
    {"when": {"customer_id": 1},
     "answers": [
       {"rows": {"columns": [["line_no", "integer"], ["amount", "numeric"]], "values": [[1, 12.50]]},
        "into": "lines"}
     ],
     "out": {"invoice_id": 1001},
     "status": 0},
    {"when": {"customer_id": 99},
     "answers": [
       {"error": {"code": 20001, "message": "ORA-20001: no such customer"}}
     ]}
  ]
}
```

* **The agent never reads JSON.** It has no JSON reader, and `dialects` takes no library. The loop, which has
  `shared`'s JSON, validates each stub against its schema and writes one flat text file per system beside
  `jdbc-redirects.txt`, read by `dialects` in `RuleFiles`' manner; [the redirect line](conformance-layer-plan.md#the-redirect-line)
  names it as `stubs=<file>`.
* **Cases** are tried in order; the first whose `when` values all equal the call's arguments answers, after
  Mockrunner's keying. An empty `when` answers any call. A call no case answers fails, naming the procedure and its
  arguments, as [refused calls fail as an unplugged machine would, never with made-up success](decisions/0003-refused-calls-fail-as-an-unplugged-machine-would-never-with-made-up-success.md)
  requires.
* **Answers are a stream,** in the order the caller reads them: rows (columns with types, and values), an update
  count, a warning, or an **error**, which may follow rows, as on the real database. An item with `into` is a cursor
  OUT parameter's rows. Then OUT values, and a return status, read as OUT parameter 1 of `{? = call p(?)}`.
* **Warnings and errors per database.** On SQL Server, `PRINT` and `RAISERROR` below severity 11 are warnings, 11 and
  above errors: severity decides only this split. On Sybase, `raiserror` always raises an error (numbers from 17000)
  and `print` is the informational output (to confirm in SAP's reference). A stub's error gives the vendor code and
  message only; it is thrown with the SQL state and classes
  [error translation](conformance-layer-plan.md#translating-errors) gives for the application's driver, since a stub naming a state would be wrong for every driver but one.
* **Overloads** are numbered as Oracle's metadata numbers them, and a call is matched by its arguments' count and types.
* **Transactions.** A case may say `"transaction": "commits"` or `"rolls back"`, so
  [the transaction model](transaction-behaviour-plan.md) is told. On Sybase, `mode` (`unchained`, the default,
  `chained` or `anymode`) is the transaction mode the procedure was created in; a call in the other mode fails with
  error 7713, as ASE fails it (the classic failure of Spring's `@Transactional` over Sybase procedures).
* **No code.** A stub can't run Java or SQL of its own; whether a case may leave rows in tables is an open question.

**The stand-in answers calls itself.** `prepareCall` already passes through `Calls.makesStatements`, so the hook
point exists. A call the dialect's lexer recognises, to a procedure with a stub, is answered by the stand-in's own
callable statement in `dialects.calls`, a reflective proxy since `dialects` can't name `java.sql` types, answering
through the result stream in `dialects.streams`. Rows are made
by H2 from `VALUES` lists, so each column's type is H2's own; a cursor OUT parameter's `getObject` gives that result
set, which can't scroll and closes with its statement, as ojdbc's does. Its metadata answers `getProcedures` and
`getProcedureColumns` from the stubs, shaped as the application's driver answers them. A procedure with no stub goes
to H2 and fails as now.

**Calls are logged,** as tSQLt's spy logs them: procedure, the arguments' shapes (never values) and which case
answered, in the SQL record.

## What is built

Steps 1 to 4, `EXEC` from step 5, step 6, and drafts from step 7. A person keeps one stub a procedure in `testing/airgap-procedures/<system>/<procedure>.json`
([its schema](../schema/airgap-procedure-stub.schema.json)), and the [local-start guide](guides/local-start.md) says
how to write one. How it differs from the design above, and where each part is:

* **The text form.** The loop (`localstart.databases.ProcedureStubs`, `StubLines`, `StubFields`) checks each stub as
  its schema does (a `when` names an in parameter, an `out` or rows `into` an out parameter, a row has a value for
  each column) and writes one file a system, `stubs-<system>.txt` in its folder: a line a fact, tab-separated,
  each field URL-encoded, a null written `\N`. The redirect line names it last, after `stubs=`, after the schema
  file if any; the agent's `RedirectLines` takes it only from the project's `testing/` or the loop's folder.
  `Dialect.withStubs` reads it (`dialects.calls.Stubs`), refusing a column whose name or type isn't plain.
* **Call forms.** `{call p(...)}`, `{? = call f(...)}`, and an Oracle anonymous block of one call, `BEGIN p(...);
  END;` or `BEGIN ? := f(...); END;`, and Transact-SQL's `EXEC` or `EXECUTE p ?, @b = N'x', @c = ? OUTPUT`, its
  arguments by position or by name in any order and its names' brackets dropped (`ExecText`), prepared with
  `prepareCall` or `prepareStatement` (`CallText`, `CallArguments`). An argument may be a `?` or a literal, which
  counts as set. A block of several calls, an `EXEC` keeping its status in a variable, and a call through
  `createStatement` go to H2.
* **Matching.** The first case whose `when` values all equal the call's in parameters' values, set by position or by
  name (SQL Server's `@` dropped, any case), numbers compared by value (`CallValues`). A call no case answers fails
  with an `SQLException` naming the procedure.
* **Answers.** `StubbedCall`, a reflective proxy built in `jdbc.StubbedCalls`, so nothing leads back to H2's own
  connection: rows, made by H2 from a cast `SELECT` (`RowsSql`), so each column has H2's type, read through
  `getResultSet` and `getMoreResults`, which closes the one before unless told to keep it; an error, thrown with the
  database's code and, for now, the SQL state `HY000`; out values read by index or name as the getter's type, a null
  as null or zero with `wasNull` (`OutParameters`, `OutValues`); an inout parameter with no out value reads back what
  was given; a function's `status` as parameter 1; rows `into` an out parameter as its cursor, through `getObject`,
  and rows `into` `return` as a function's returned cursor, also parameter 1. A parameter can't be named `return`.
  A method a stubbed call can't answer throws `SQLFeatureNotSupportedException`, naming it.
* **Metadata.** Where there are stubs, the stand-in's `getProcedures` and `getProcedureColumns` answer from them,
  rows made by H2 as a case's rows are (`ProcedureRows`, `ProcedureNames`, `ProcedureTypes`, answered in
  `jdbc.Metadata`): each parameter's `type` as its JDBC type; on Oracle a two-part name's package as the catalog and
  a cursor as `OTHER` named `REF CURSOR`; on SQL Server and Sybase each name with its `@`, after the
  `@RETURN_VALUE` every procedure has; a function's return value, where a case gives a status or rows into
  `return`, at position 0. A stub naming no schema matches any, since a framework fills in the user's.
* **Drafts.** The SQL record's line for a call names its procedure, whether it is a function's, and each
  argument's name where `EXEC` gives one (`jdbc.SqlLines`, through `CallText`). After each attempt the loop writes a
  draft for each procedure called in a stood-in system's dialect with no stub, `stubs/<system>/<procedure>.json` in
  its folder (`localstart.procedures.StubDrafts`, `DraftParameters`), and names it in the report: each placeholder
  set an in parameter typed by its setter, one never set an out parameter, a literal an in parameter; one case with
  no answers, which the loop takes as a stub as it is. A draft already written is left as it is. The stand-in
  answers a call to a procedure with no stub with an empty one, so the application's setters and its
  `registerOutParameter` calls are told to the listener and recorded (a `bound` line each, by position), and the
  call fails only when run, naming the stub it needs. A placeholder registered as an out parameter is drafted `out`,
  or `inout` if it was set too. Where nothing was recorded for a call, as through a real driver, each parameter is
  drafted as an untyped in parameter, and the report says to check each.
* **Not yet.** Update counts, warnings and messages; overloads; the `registerOutParameter` hook, which would type an
  out parameter; the call in the SQL record (the connection's
  listener records the prepared SQL only); drafts; the per-driver SQL state.

Tests: `StubbedCallTest`, `OutParametersTest`, `CursorsTest`, `ExecTest`, `ProcedureMetadataTest` (Spring's
`SimpleJdbcCall` with its metadata read) and `CallTextTest` in `dialects`; `StubDraftsTest` in `local-start`;
`SqlFileTest` in the agent, end to end on H2 in
Oracle's and SQL Server's dialects; `ProcedureStubsTest` in `local-start`; `RedirectLinesTest` in the agent.

## The HRWebApp trial, next

[Oracle's HRWebApp](https://github.com/oracle-samples/oracle-db-examples/tree/main/java/HRWebApp) (Apache 2.0;
servlets, Java 8, over HR's tables) is the first real application to call a stubbed procedure. Its one call is
`begin ? := refcur_pkg.incrementsalary(?); end;`, a package function whose return value is a `REF CURSOR`. The
trial, kept in a scratch folder outside this repo as the Openfire trial was:

1. **Built:** a cursor as a function's return value. Rows `into` `return` are read through `getObject(1)`, proved
   in `CursorsTest`.
2. **Build it from Maven Central only**, with ojdbc from Central, and record its commit and the JDK.
3. **Start it under the loop** with its database named at a `.invalid` host as `h2-in-dialect` on Oracle's address,
   HR's schema kept in `testing/airgap-schemas/`, and a stub for `refcur_pkg.incrementsalary` with a case for a
   percentage the trial sends, its rows the employees' new salaries.
4. **Explore it**, or drive its pages with a script, so the call is made, and check its page shows the stubbed rows.
5. **Record** what broke and what was fixed in the backlog item's notes and each fix's commit; anything the
   stand-in's answer lacked (a type, a metadata call, a method on the statement) becomes a step below.

## Checking the stub engine

Two separate claims, compared in [the conformance layer's real-database layer](conformance-layer-plan.md#the-real-database-layer):

1. **The stub engine is faithful.** For each procedure whose source we hold, the layer creates it in the Oracle or
   SQL Server container (through Quidem's `!block`, since a procedure's body holds `;`) over tables seeded from a
   fixture shared by both sides, **records** each call in `dialect-contracts` itself, which owns the real connection
   and drains each result into a `CachedRowSet`, **turns the recording into a stub mechanically**, with no
   hand-writing, **replays** it on the stand-in through each driver, and compares the whole answer stream: rows by
   [the value rules](conformance-layer-plan.md#comparing-values), update counts, OUT values, return status, warnings,
   errors and `getProcedureColumns`. Session-dependent outputs (`SYSDATE`, `USER`, `@@SPID`) are left out, as values
   that change each run are. This tests the stub format, the conversion and the replay together, the path every
   user's stub goes through. The recorded answers are vendor output, kept in CI's artifacts as
   [the conformance plan's licence rule](conformance-layer-plan.md#what-is-committed-while-the-licence-question-is-open) says.
2. **Hand-written example stubs are correct,** labelled as such: a person's transcription of HR's and
   WideWorldImporters' answers checked against the procedures.

The corpora don't cover every call form, so a few procedures of our own (MIT, in the repo) cover one form each: an OUT
parameter of each type, a `REF CURSOR`, `SYS_REFCURSOR` as the first OUT, several results with and without `NOCOUNT`,
a return status, `PRINT` and `RAISERROR` at each severity, an error after rows, and an implicit result. A project's
own stubs stay unproven; a company may run the same comparison against its own licensed database by URL. Sybase has
no container, so its stub behaviour is [stand-in only](conformance-layer-plan.md#sybase-stand-in-only), each rule
citing SAP's manual.

## Drafts, and recording real answers

**Drafts from what a start sent.** The agent records each call's SQL, how each parameter was set and the columns
read. `registerOutParameter` isn't hooked today (`SqlHooks` hooks only `set*` and `get*` on driver classes), so a hook
on it is added first. After a start, for each procedure called with no stub, the loop writes a draft to
`stubs/<system>/<procedure>.json` in its folder: parameters, directions, types, and one empty case for a person to
fill. Where the project keeps the procedure's source, its signature is read from there by the dialect's lexer.

**Recording real answers, for users, later.** A team may want drafts with real answers from a database it may read
(never production by default). This can't be after-advice on the driver's statements: reading a result into a
`CachedRowSet` drains it, so the application would then read nothing, and replacing the result breaks casts to the
vendor's classes and streamed large objects. So it is a **recording proxy**, the stand-in's own wrapper put around the
real driver's connection in the agent's log mode, recording each call's arguments and answer stream as it passes to
the application, `CachedRowSet` reached through `RowSetProvider` on the application's loader. It holds data, unlike
every other record the agent writes, so it is off unless named for one system, writes only to the build folder, says
so at the top of each draft, and is never committed by the loop. It shares the stub engine's conversion, not its
claim.

## The check

**Built.** A call answered by a stub counts as stubbed in `h2-compatibility.json`, not as compiled; a call to a
procedure with no stub is rejected, H2's message naming the procedure as needing one. The check
(`dialects.cases.StatementCheck`) takes the system's stubs file as a sixth argument, which the loop's
`StatementChecks` finds beside the schemas' folder.

## Safety

A stub is data: a matcher and answers. It can't name a class, a script, a URL or a statement to run. The real
procedures in the comparison run only in containers in CI.

## Steps

The callable statement and its answer stream are the largest single piece of new code, so they come in slices, each
two or three classes in `dialects.calls` and a few days' work:

1. **Built:** the stub file's schema; the loop's conversion to the text form; the reader in `dialects`.
2. **(a) Built:** the escape form with IN parameters and its results, read through `getResultSet` and
   `getMoreResults`, and errors. Tried with Spring's `SimpleJdbcCall` (`ProcedureMetadataTest`) and with MyBatis's
   `CALLABLE` statements, a procedure's rows and a `jdbcType=CURSOR` out parameter (`MyBatisCallsTest`).
3. **(b) Built:** OUT values, by index or name, and a function's return value as its first parameter.
4. **(c) Built:** a cursor OUT, read through `getObject` with or without the type, and Oracle's anonymous blocks of
   one call, packages named in full, and a cursor as a function's return value. Next:
   [the HRWebApp trial](#the-hrwebapp-trial-next).
5. **(d)** Warnings and errors after rows in the result stream built in the SQL Server step, which already gives
   update counts, `SET NOCOUNT` and per-driver filtering. **Built:** `EXEC`, through `prepareCall` and
   `prepareStatement`.
6. **(e) Built:** metadata for `SimpleJdbcCall`, Oracle-shaped and `@`-named. Overloads, as separate rows, wait
   for a stub format that can give several.
7. **Built:** drafts from the record; the check's `stubbed` verdict; each placeholder's setter and
   `registerOutParameter`, told by the stand-in. Next: the call log, each
   stubbed call in the SQL record with the case that answered it.
8. The stub engine's claim on the containers, recorded in `dialect-contracts`, with our own procedures and
   WideWorldImporters'.
9. The recording proxy for users.
10. Sybase's procedure transaction mode and error 7713, stand-in only.
11. The SQL state of a stub's error, as [error translation](conformance-layer-plan.md#translating-errors) gives it
    for the application's driver, in place of `HY000`.

Waiting for a trial: the same stubs as functions on the real-Postgres stand-in (Postgres isn't this plan's goal, and
it doubles the code paths); ojdbc's own interfaces on the stand-in's statement.

## Open questions

* **Side effects.** Should a case be able to leave rows in tables, as plain statements run after it, through the
  dialect's rules and the same guards (a `#temp` table one procedure fills and the next reads)?
* **Matching beyond equality.** Ranges, any value, or a date relative to today.
* **Recorded answers' data.** Where a team may keep a recorded case holding real values, and who trims it.
* **Oracle packages' state,** which lives for a session; a stub has none.
* **BOOLEAN, associative arrays, `STRUCT` and `ARRAY` parameters:** how far the format goes before a trial needs them.
