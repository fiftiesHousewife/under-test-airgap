# Plan: stubbing stored procedures

A draft plan, not built. Under the local-start loop, a call to a stored procedure or function the real database has
fails on H2: H2 has none of the application's procedures, and couldn't run their code (PL/pgSQL, PL/SQL,
Transact-SQL) if it had. A person should be able to say, for each procedure, what a call returns, as data, and have
every stand-in answer the same way. Oracle, SQL Server and Sybase, where procedures are much of an old application's
database work, shape it. The research is in [the Oracle, SQL Server and Sybase research](oracle-sql-server-and-sybase-research.md#stored-procedures-without-the-database);
the layer it belongs to, and how its answers are proven, is in [the conformance layer plan](conformance-layer-plan.md).

## What was considered

No engine that runs PL/SQL or Transact-SQL comes from Maven Central or runs in a JVM. So the choice is between
running the procedure somewhere else and answering for it.

| Option | Licence, fit | Choice |
|---|---|---|
| IvorySQL (PostgreSQL with Oracle packages and a PL/SQL-like language) | Apache 2.0; native, installed by package, container or build | **Not a stand-in.** At most an optional real back end for a team that has it |
| Babelfish for PostgreSQL (Transact-SQL) | Apache 2.0 or PostgreSQL; a patched native PostgreSQL; lacks `sp_sproc_columns` and other metadata procedures | The same |
| Oracle Database Free, SQL Server Developer | Free for development and testing; native or in containers | **For proving stubs in CI only** (below), never on users' machines |
| A PL/SQL or Transact-SQL interpreter in Java | grammars-v4 gives a parse tree (MIT), nothing runs it | No: a grammar, an engine and the vendor's semantics |
| Ora2Pg | GPL 3, Perl, "a work in progress" for PL/SQL | No |
| H2's `CREATE ALIAS` | Java run inside H2; one result set; no OUT parameters beyond the result, no `REF CURSOR`, no several results, no return status | No: code, and too narrow |
| Mockrunner-JDBC | Believed Apache 2.0 *(to confirm)*, Java 8, `com.mockrunner:mockrunner-jdbc:2.0.7`; maps a call's SQL and arguments to OUT values and result sets | **Borrow its keying**; no dependency, since the stand-in connection already sees every call |
| jOOQ's `MockDataProvider` | Apache 2.0 for open-source databases, Java 21; a `MockResult[]`, one entry a result, rows or an update count | **Borrow the shape** of a call's answer |
| Acolyte | LGPL 2.1; routes statements by pattern | Ruled out for bundling by its licence; its idea is the same as Mockrunner's |
| Parasoft Virtualize's JDBC driver | Commercial; records queries, results and OUT values, replays them | **Borrow the workflow**: record once where allowed, edit, replay |
| WireMock's mapping files | Apache 2.0; a matcher and a response, record then edit | **Borrow the file's shape** |
| tSQLt's `SpyProcedure` | Apache 2.0; logs each call's parameters, returns 0 and no results | **Borrow** the call log, and the optional statement run after a call |
| utPLSQL suites a team has | Apache 2.0; they hold a procedure's expected outputs | A source of stub cases, read by a person |

## How applications call procedures

| Form | Where | What comes back |
|---|---|---|
| `{call p(?, ?)}`, `{? = call f(?)}` (JDBC's escape) | Every database | Result sets, update counts, OUT parameters, a return value |
| `CALL p(?)` | Postgres, MySQL | OUT parameters; MySQL also result sets |
| `SELECT * FROM f(?)`, `SELECT f(?)` | Postgres functions; Oracle functions in `SELECT` | Rows, or one value |
| `BEGIN pkg.p(?, ?); END;`, `begin ? := pkg.f(?); end;` | Oracle | OUT parameters, often a `REF CURSOR` read as a result set |
| `EXEC p @a = ?`, `EXECUTE p ?`, `exec p` in a batch | SQL Server, Sybase | A stream of result sets and update counts, OUT parameters, a return status, messages |

And the frameworks over them, all of which reach the driver as SQL text plus `registerOutParameter`, setters and
getters:

| Framework | What it needs from the stand-in |
|---|---|
| Spring's `SimpleJdbcCall` and `StoredProcedure` | `getProcedures` and `getProcedureColumns` answered, unless the application calls `withoutProcedureColumnMetaDataAccess()`. On Oracle, Spring reads the catalog as the package, defaults the schema to the user, and takes a parameter reported as `Types.OTHER` named `REF CURSOR` as type -10, Oracle's cursor ([source](https://github.com/spring-projects/spring-framework/blob/main/spring-jdbc/src/main/java/org/springframework/jdbc/core/metadata/OracleCallMetaDataProvider.java)); on SQL Server, mssql-jdbc answers from `sp_sproc_columns` *(to confirm)* |
| MyBatis `statementType="CALLABLE"` with `jdbcType=CURSOR` | Type -10 accepted in `registerOutParameter`; `getObject` giving a `ResultSet` |
| JPA's `StoredProcedureQuery` with `ParameterMode.REF_CURSOR`; Hibernate's named procedures | The dialect's cursor registration; Hibernate's old rule that an Oracle query procedure returns its rows as the first OUT parameter, a `SYS_REFCURSOR` ([Hibernate](https://docs.redhat.com/en/documentation/Red_Hat_JBoss_Web_Server/2.1/html/hibernate_core_reference_guide/ruleslimitations_for_using_stored_procedures)); Hibernate refuses `REF_CURSOR` when it sees H2, so the stand-in must name its database |
| JDBC 4.2's `Types.REF_CURSOR` and `getObject(i, ResultSet.class)` | Both answered |
| Code casting to `oracle.jdbc.OracleCallableStatement` (`getCursor`, `getSTRUCT`, `setPlsqlIndexTable`) | The stand-in's statement implementing ojdbc's interface, possible only when ojdbc is on the application's class path; a later step |
| A Transact-SQL caller walking results with `execute()`, `getResultSet`, `getUpdateCount`, `getMoreResults` | The exact sequence a case declares, including the update counts a procedure without `SET NOCOUNT ON` sends before its first result |

## The design

**Stubs are data.** One file for each procedure, `testing/airgap-procedures/<system>/<procedure>.json` (a schema in
`schema/`), named as the application calls it, package or schema included (`billing.post_invoice`):

```json
{
  "procedure": "billing.post_invoice",
  "overload": 1,
  "parameters": [
    {"name": "customer_id", "type": "integer", "direction": "in"},
    {"name": "total", "type": "numeric", "direction": "in"},
    {"name": "invoice_id", "type": "integer", "direction": "out"},
    {"name": "lines", "type": "cursor", "direction": "out"}
  ],
  "cases": [
    {"when": {"customer_id": 1},
     "answers": [
       {"rows": {"columns": [["line_no", "integer"], ["amount", "numeric"]], "values": [[1, 12.50], [2, 7.25]]},
        "into": "lines"}
     ],
     "out": {"invoice_id": 1001},
     "status": 0},
    {"when": {"customer_id": 99},
     "error": {"code": 20001, "state": "72000", "message": "ORA-20001: no such customer"}},
    {"when": {},
     "answers": [],
     "out": {"invoice_id": 1000},
     "status": 0}
  ]
}
```

* **Cases** are tried in order; the first whose `when` values all equal the call's arguments answers, after Mockrunner's
  keying. An empty `when` answers any call. A call no case answers fails with an error naming the procedure and its
  arguments, so a missing case is never a silent empty answer, as
  [Refused calls fail as an unplugged machine would, never with made-up success](decisions/0003-refused-calls-fail-as-an-unplugged-machine-would-never-with-made-up-success.md)
  requires.
* **Answers are a stream,** in the order the caller reads them, after jOOQ's `MockResult[]`: each item rows (columns
  with types, and values), an update count, or a warning (`PRINT`, `RAISERROR` below severity 11, delivered as an
  `SQLWarning` on the statement *(how each driver delivers them to confirm)*). An item with `into` is the rows of a
  cursor OUT parameter instead (Oracle's `REF CURSOR`). Then OUT values, and a return status, read as the OUT
  parameter at position 1 of `{? = call p(?)}` ([Microsoft](https://learn.microsoft.com/en-us/sql/connect/jdbc/using-a-stored-procedure-with-a-return-status?view=sql-server-2017)).
* **An error case** gives a vendor code, SQL state and message (`RAISERROR` of severity 11 or more; Oracle's
  `RAISE_APPLICATION_ERROR`), thrown as the JDBC subclass the error translation would choose.
* **Overloads.** Oracle packages overload procedures; `overload` numbers them as Oracle's metadata does *(how ojdbc
  reports it to confirm)*, and a call is matched to one by its arguments' count and types.
* **Transactions.** A case may say `"transaction": "commits"` or `"rolls back"` (a procedure that commits inside,
  Oracle's autonomous transactions aside), so [the transaction model](transaction-behaviour-plan.md) is told.
* **No code.** A stub can't run Java or SQL of its own. Whether a case may also leave rows in tables (an audit row, a
  `#temp` table one call fills and the next reads) is the open question below; tSQLt's spy shows the shape, plain
  statements run after the call, through the dialect's rules and the same guards.

**The stand-in answers calls itself.** The stand-in connection already sees every statement before H2 does. A call it
recognises (any form above, by the dialect's lexer) to a procedure with a stub is answered by the stand-in's own
`CallableStatement`, never sent to H2: rows are made by H2 from `VALUES` lists, so each column's type is H2's own and
the application reads them with its usual getters; a cursor OUT parameter's `getObject` gives that result set, which
can't scroll and closes with its statement, as ojdbc's does. Its metadata answers `getProcedures` and
`getProcedureColumns` from the stubs, shaped as the named database's driver answers them: for Oracle, the package as
the catalog and a cursor as `Types.OTHER` named `REF CURSOR`; for SQL Server and Sybase, `@`-prefixed names and the
return value first *(the exact shapes to confirm against ojdbc and mssql-jdbc in the real-database layer)*. A call to
a procedure with no stub goes to H2 as now, and fails as now.

**Calls are logged,** as tSQLt's spy logs them: each call's procedure, its arguments' shapes (never values, as for
recorded SQL) and which case answered, in the SQL record, so a person sees which cases a start used and which
procedures had none.

**On a real database.** The Postgres stand-in makes a function for each stub, from the same file, returning the case's
rows (`RETURNS TABLE`, or OUT parameters), so the behaviour replay compares like with like. Oracle, SQL Server and
Sybase have no stand-in but H2; their stubs answer only there, and are proven as follows.

## Proving a stub against its procedure

In [the conformance layer's real-database layer](conformance-layer-plan.md#the-real-database-layer), for maintainers
and CI: where a procedure's source is known (Oracle's HR schema, WideWorldImporters' procedures, the end-to-end
examples), the layer creates it in the Oracle or SQL Server container, makes each case's call with its `when` values,
and compares everything the call gave, in order, with the stub's answers: rows by
[the value rules](conformance-layer-plan.md#comparing-values), update counts, OUT values, return status, warnings,
the error's code, and the procedure metadata Spring reads. A stub that differs fails, so the shipped examples' stubs
are known to answer as their procedures do for every case they hold. A project's own stubs, whose procedures exist
only in its company's database, are reported as unproven; a company may run the same comparison against its own
licensed database by URL. Sybase has no container, so its stubs are never proven this way.

## Drafts, and recording real answers

**Drafts from what a start sent.** The agent records each call's SQL, how each parameter was set (`setInt` and the
like), each `registerOutParameter`'s position and type, and the columns read. After a start, for each procedure
called that has no stub, the loop writes a draft to `stubs/<system>/<procedure>.json` in its folder: the parameters,
their directions and types, and one case with an empty `when` and no answers, marked for a person to fill. Where the
project keeps the procedure's source (`.sql` files, an SSDT project), its signature is read from there instead, by the
dialect's lexer for the parameter list; a grammar is not needed for that much.

**Recording real answers, where allowed.** Commercial tools record a procedure's answers at the JDBC layer and replay
them; no open-source one was found, and a TDS proxy would differ between Sybase's protocol and SQL Server's. The
agent's hook on statements is the place: in a run a team chooses, against a database it may read (never production
by default), with the agent in its log mode, each call's arguments and full answer stream are written as a draft
case. This holds data, unlike every other record the agent writes, so it is off unless named for one system, writes
only to the build folder, says so at the top of each draft, and is never committed by the loop: a person reads,
trims and copies.

## The check

A call answered by a stub counts as stubbed in `h2-compatibility.json`, not as compiled; a call to a procedure with
no stub is named as needing one.

## Safety

A stub is data: a matcher and answers. It can't name a class, a script, a URL or a statement to run (beyond the open
question's plain statements, which pass the same guards as rewrites). The real procedures in the real-database layer
run only in containers in CI.

## Steps

1. The stub file's schema and reader, cases matched on argument values; the answer stream.
2. The stand-in's callable statement for the escape form and Postgres's `SELECT * FROM f(?)`, rows made from `VALUES`,
   OUT parameters and the metadata calls; proved with Spring's `SimpleJdbcCall` and MyBatis.
3. Drafts from the record; the check's `stubbed` verdict; the call log.
4. The same stubs as functions on the real-Postgres stand-in; the Petclinic-style replay on both.
5. Oracle: anonymous blocks, packages, overloads, `REF CURSOR` and JDBC 4.2's `REF_CURSOR`, Oracle-shaped metadata;
   proved with HRWebApp, and HR's procedures in the Oracle container.
6. SQL Server and Sybase: `EXEC`, the answer stream with update counts and warnings, return status, `@`-named
   metadata; proved with a small `SimpleJdbcCall` application over WideWorldImporters' procedures in the SQL Server
   container.
7. Recording real answers, opt-in, once a trial's team asks for it.
8. ojdbc's own interfaces on the stand-in's statement, if a trial's code casts to them.

## Open questions

* **Side effects.** Should a case be able to leave rows in tables, as plain statements run after it, so the
  application reads them back (a `#temp` table filled by one procedure and read by the next)? Data, but it makes a
  stub more than a lookup.
* **Matching beyond equality.** Ranges, any value, or a date relative to today, for procedures called with the time.
* **Recorded answers' data.** Where a team may keep a recorded case that holds real values, and who trims it.
* **Oracle packages' state.** A package's variables live for a session; a stub has none. Whether any trial's
  application depends on that.
* **BOOLEAN, associative arrays, `STRUCT` and `ARRAY` parameters:** how far the stub format goes before a trial needs
  them.
