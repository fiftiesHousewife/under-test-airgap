# Plan: stubbing stored procedures

A draft plan, not built. Under the local-start loop, a call to a stored procedure or function the real database has
fails on H2: H2 has none of the application's procedures, and couldn't run their code (PL/pgSQL, PL/SQL, Transact-SQL)
if it had. A person should be able to say, for each procedure, what a call returns, as data, and have every stand-in
answer the same way. This plan is written with the next dialects in mind, Oracle, Sybase and SQL Server, where
procedures are most of an old application's database work.

## How applications call procedures

| Form | Where | What comes back |
|---|---|---|
| `{call p(?, ?)}`, `{? = call f(?)}` (JDBC's escape) | Every database | Result sets, update counts, OUT parameters, a return value |
| `CALL p(?)` | Postgres (procedures), MySQL | OUT parameters; MySQL also result sets |
| `SELECT * FROM f(?)`, `SELECT f(?)` | Postgres (functions) | Rows, or one value |
| `BEGIN pkg.p(?, ?); END;` | Oracle | OUT parameters, often a `REF CURSOR` read as a result set |
| `EXEC p @a = ?`, `EXECUTE p ?` | Sybase, SQL Server | Several result sets and update counts in turn, OUT parameters, a return status |
| Spring's `SimpleJdbcCall` and `StoredProcedure`, MyBatis's `statementType="CALLABLE"`, JPA's `@NamedStoredProcedureQuery` and `createStoredProcedureQuery`, Hibernate's | Any | The same, but the framework first asks the driver's metadata (`getProcedures`, `getProcedureColumns`) for the parameters' names, order and directions |

## Why H2's own functions aren't enough

H2 can make a function from Java (`CREATE ALIAS`), which can return a result set, and the Postgres pack uses that for
`setval`. But:

* an alias is code, so a project's stubs would be Java run inside the stand-in;
* H2 has no OUT parameters beyond a function's result, no `REF CURSOR`, no several result sets from one call, no
  return status, and no `EXEC`;
* its metadata doesn't describe an alias's parameters as a framework expects a procedure's;
* the real-Postgres stand-in would need the same stubs written again, in SQL.

## The design

**Stubs are data.** One file for each procedure, `testing/airgap-procedures/<system>/<procedure>.json` (a schema in
`schema/`), the name as the application calls it, a package or schema included (`billing.post_invoice`):

```json
{
  "procedure": "billing.post_invoice",
  "parameters": [
    {"name": "customer_id", "type": "integer", "direction": "in"},
    {"name": "total", "type": "numeric", "direction": "in"},
    {"name": "invoice_id", "type": "integer", "direction": "out"},
    {"name": "lines", "type": "cursor", "direction": "out"}
  ],
  "cases": [
    {"when": {"customer_id": 1},
     "out": {"invoice_id": 1001},
     "results": [{"columns": [["line_no", "integer"], ["amount", "numeric"]], "rows": [[1, 12.50], [2, 7.25]]}],
     "status": 0},
    {"when": {},
     "out": {"invoice_id": 1000},
     "results": [],
     "status": 0}
  ]
}
```

* **Cases** are tried in order; the first whose `when` values all equal the call's arguments answers. An empty `when`
  answers any call. A call no case answers fails with an error naming the procedure and its arguments, so a missing
  case is never a silent empty result.
* **What a case gives:** OUT values; result sets in the order a caller reads them (an Oracle `REF CURSOR` parameter
  takes the first, or the one named for it); update counts between them where Sybase and SQL Server send them; a
  return value or status.
* **No code.** A stub can't run Java or SQL, so a stub file, like a kept schema, is safe to take from a project.
  Whether a case may also give rows a call leaves in a table (an audit row, a status changed) is an open question
  below.

**The stand-in answers calls itself.** The stand-in connection already sees every statement before H2 does. A call it
recognises (any form in the table above, by the dialect's lexer) to a procedure with a stub is answered by the
stand-in's own `CallableStatement`, never sent to H2: its result sets are made by H2 from `VALUES` lists, so each
column's type is H2's own and the application reads them with its usual getters. Its metadata answers
`getProcedures` and `getProcedureColumns` from the stubs, so frameworks find the parameters they ask for. A call to
a procedure with no stub goes to H2 as now, and fails as now.

**On a real database.** The Postgres stand-in makes a function for each stub, from the same file, returning the case's
rows (`RETURNS TABLE`, or OUT parameters), so the behaviour replay compares like with like. Oracle, Sybase and SQL
Server have no free embedded build, so for them the stubs answer only on H2, and the comparison with a real database
is the team's own, on Testcontainers or a server they run.

**Drafts from what a start sent.** The agent records each call's SQL, the parameters set and how (`setInt` and the
like), and the columns read; it would record `registerOutParameter` too, for the OUT parameters' positions and types. After a start, for each procedure called that has no stub, the
loop writes a draft to `stubs/<system>/<procedure>.json` in its folder: the parameters, their directions and types
from how they were set, and one case with an empty `when` and no rows, marked for a person to fill. A person copies
it to `testing/airgap-procedures/` and gives each case the rows the real procedure would return, from its source,
its documentation, or a production run they are allowed to see.

**The check.** A call answered by a stub counts as stubbed in `h2-compatibility.json`, not as compiled; a call to a
procedure with no stub is named as needing one.

## Steps

1. The stub file's schema, and its reader, with cases matched on argument values.
2. The stand-in's callable statement for the JDBC escape form and Postgres's `SELECT * FROM f(?)`, result sets made
   from `VALUES`, OUT parameters, and the metadata calls; proved with Spring's `SimpleJdbcCall` and MyBatis.
3. Drafts written from the record; the check's `stubbed` verdict.
4. The same stubs as functions on the real-Postgres stand-in; the Petclinic-style replay on both.
5. With each new dialect: its call forms (Oracle's anonymous block and `REF CURSOR`; Sybase's and SQL Server's `EXEC`,
   several results, return status), each proved on a sample application of that database.

## Open questions

* **Side effects.** Should a case be able to give rows a call leaves in a table, as plain `INSERT`s run after it, so
  the application reads them back? Data only, but it makes a stub more than a lookup.
* **Matching beyond equality.** Ranges, any value, or a date relative to today, for procedures called with the time.
* **Cases from production.** Whether the loop should help capture a procedure's real answers from a database a team
  may read, and where that data may then be kept.
* **Oracle packages' state.** A package's variables live for a session; a stub has none. Whether any application in a
  trial depends on that.
