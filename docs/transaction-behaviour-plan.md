# Plan: transaction behaviour on the stand-in

A draft plan, not built. The same sequence of calls means different things on different databases, and H2 hides a
different set of bugs for each. A `CREATE TABLE` after an `INSERT` commits the insert on Oracle and on H2, leaves it in
the transaction on SQL Server, and fails on Sybase unless the database allows DDL in transactions. An inner
`ROLLBACK` in Transact-SQL undoes the outer work too, and the outer `COMMIT` then fails. On SQL Server, an application
that turns autocommit off, sends `BEGIN TRAN`, then calls `commit()` once commits nothing. This plan models each
database's transaction rules, feeds the model what the stand-in connection sees, reports where H2 did otherwise, and,
where it is cheap and safe, makes H2 follow the target's rule. The findings are in
[the research](oracle-sql-server-and-sybase-research.md#transactions); the layer it belongs to is
[the conformance layer plan](conformance-layer-plan.md).

## What was considered

| Prior art | For this plan |
|---|---|
| Hermitage (CC BY 4.0): hand-run multi-session isolation tests for Postgres, MySQL, Oracle and SQL Server | **Copy** its cases with attribution, re-typed as two-session scripts, with its "blocks" as an expected outcome |
| Elle, IsoVista, PolySI, TxCheck | Not this question: they judge an engine, not one application's control flow |
| Babelfish (Apache 2.0) | **Copy** its explicit error-class lists from `err_handler.c` as data, and chosen transaction tests as cases |
| pgjdbc's `autosave` | **Borrow** the technique (a savepoint before each statement), should a rule need it |
| p6spy, datasource-proxy | Not needed: the stand-in connection is the wrapper |

No tool checks one application's transaction control flow against a database's rules; this is built, and kept small.

## What the stand-in sees

* **JDBC calls:** `setAutoCommit`, `getAutoCommit`, `commit`, `rollback`, `setSavepoint`, `rollback(Savepoint)`,
  `releaseSavepoint`, `setTransactionIsolation`, `setReadOnly`, `close`.
* **Each statement's kind,** from its first words by the dialect's lexer, per statement of a split batch.
* **Each statement's outcome,** with H2's code and the vendor code after translation.

Two things stand between the application and the proxy today, and are fixed first:

* **The raw H2 connection leaks** through `Statement.getConnection()`, `ResultSet.getStatement()`,
  `DatabaseMetaData.getConnection()` and `unwrap`, so statements made from those pass no listener. The conformance
  plan's [first fixes](conformance-layer-plan.md#three-existing-bugs-fixed-first) wrap them.
* **A pool sits in between.** The hook is on `Driver.connect`, so with HikariCP, DBCP or c3p0 the stand-in connection
  is the pool's physical one: the application's `close()` never reaches it, and the pool calls `rollback()`,
  `setAutoCommit(true)` and `setTransactionIsolation(...)` on return. "No application frame" can't tell them apart:
  under Spring, HikariCP's rollback on return runs inside the application's own `close()`, through
  `DataSourceUtils.releaseConnection`. So a call is classed by its **innermost** frame above the stand-in: a pool's
  (`SqlFrames`' prefixes `com.zaxxer.`, `org.apache.commons.dbcp`, `com.mchange.`, `org.apache.tomcat.jdbc.`) makes
  it the pool's. A pool's rollback on return of a connection with work open is reported as "work left open at close",
  with the application's frame further out as the place, since pooled applications are most of them.

Spring's `@Transactional` appears as `setAutoCommit(false)`, then `commit` or `rollback`; `REQUIRES_NEW` as a second
connection; `PROPAGATION_NESTED` as JDBC savepoints (Spring's reference documentation).

## The model

One small state machine per connection, its rules data per dialect where they can be. **On SQL Server there is one
state, the transaction count,** because mssql-jdbc's autocommit *is* `IMPLICIT_TRANSACTIONS`; each JDBC call is
modelled as the SQL its driver sends (read in mssql-jdbc's and jTDS's source):

| JDBC call | mssql-jdbc sends | The model |
|---|---|---|
| `setAutoCommit(false)` | `set implicit_transactions on` | Implicit mode |
| `setAutoCommit(true)` | `set implicit_transactions off IF @@TRANCOUNT > 0 COMMIT TRAN` | Commits **one** level |
| `commit()` | `IF @@TRANCOUNT > 0 COMMIT TRAN`; nothing at all with autocommit on | Count > 0: take one off; at 0, commit H2 |
| `rollback()` | `IF @@TRANCOUNT > 0 ROLLBACK TRAN`; throws with autocommit on | Count to 0, H2 rolled back |
| `setSavepoint` | Opens a transaction if none is open, then `SAVE TRAN` | As sent |
| `releaseSavepoint` | Throws `SQLFeatureNotSupportedException` | Throws (H2 makes it a no-op) |

jTDS sends `SET IMPLICIT_TRANSACTIONS ON` for `setAutoCommit(false)` (to Sybase `SET CHAINED ON`) and
`IF @@TRANCOUNT > 0 COMMIT TRAN` before turning autocommit back on; the rest of its column is read from
`JtdsConnection` when a trial uses jTDS.

In implicit mode the first of `ALTER TABLE`, `CREATE`, `DELETE`, `DROP`, `FETCH`, `GRANT`, `INSERT`, `MERGE`, `OPEN`,
`REVOKE`, `SELECT` from a table, `TRUNCATE TABLE`, `UPDATE` or `BEGIN TRAN` at count 0 adds 1; `BEGIN TRAN` adds 1
more, so it takes the count to 2 (Microsoft's `SET IMPLICIT_TRANSACTIONS` page). A `SELECT` reading no table starts
nothing.

| Rule | Oracle | SQL Server | Sybase | H2 |
|---|---|---|---|---|
| A transaction starts | At the first executable statement | At `BEGIN TRAN`, or a listed statement in implicit mode | At `begin tran` (unchained); before `select`, `insert`, `update`, `delete`, `open`, `fetch` (chained) | When autocommit is off |
| DDL inside one | Commits before and after, even when the DDL then fails | Part of the transaction (implicit mode only decides whether it *starts* one); `CREATE`, `ALTER`, `DROP DATABASE`, `BACKUP`, `RESTORE` refused with 226 | Error 226 unless `ddl in tran`; in chained mode any DDL after a `select` | Commits before and after, even when the DDL fails; not `ALTER SEQUENCE` or `TRANSACTIONAL` temporary tables |
| `TRUNCATE TABLE` | DDL: commits | Transactional; starts one in implicit mode | DDL | Commits; can't be rolled back |
| Temporary tables | Global temporary: rows private to each session | `#t` made inside the transaction | `#t` is DDL inside one | Shared by default; rewritten to `LOCAL TEMPORARY ... TRANSACTIONAL` |
| A run-time error | Rolls back the statement only | The statement, or the batch and the transaction, by the error's class and `XACT_ABORT` | `@@transtate` 2 (statement) or 3 (transaction); `arithabort arith_overflow`, on by default, aborts the whole transaction on overflow or division by zero | The statement only, by a savepoint before each (H2's `Command.executeUpdate`), except a deadlock |
| A compile error (syntax; on SQL Server a missing table or column, 208 and 207) | Nothing | Nothing, even with `XACT_ABORT ON` | Nothing | Nothing: it fails before running |
| A deadlock | The statement | The victim's whole transaction (1205) | The victim's whole transaction | The whole transaction |
| Nesting | None | `BEGIN TRAN` counts up, `COMMIT` down, `ROLLBACK` to 0 | The same | H2 parses `BEGIN`, `BEGIN WORK` and `BEGIN TRANSACTION` in every mode and turns autocommit off until the next commit; `COMMIT TRANSACTION x` and `ROLLBACK TRANSACTION x` are its two-phase commit commands, needing administrator rights |
| Savepoints | Rolling back to one keeps it, drops later ones | `ROLLBACK` to one doesn't change the count | `save tran` | JDBC savepoints |
| Isolation levels | Read committed and serializable; ojdbc throws for others (to confirm the code) | All four, and snapshot | Levels 0 to 3; jTDS sets 1 at connect | All five accepted |
| Closing with work open | An old Oracle guide says ojdbc **commits**; to probe on the container first | Rolled back | Rolled back (to confirm) | Rolled back (`JdbcConnection.close`) |
| `commit()` with autocommit on | ojdbc 12c and later throw (ORA-17273, to confirm) | Nothing | | Commits |

The state is the count, the mode, `XACT_ABORT` (on by default inside triggers), `ddl in tran`, chained mode, the
savepoints and the isolation level. There is no "doomed" state: `XACT_STATE() = -1` arises only inside a `TRY...CATCH`
in Transact-SQL code, which here means a procedure's body, which is stubbed; through JDBC an error that would doom the
transaction rolls it back. A stub may declare that effect. If a trial sends `TRY...CATCH` as ad hoc SQL, this is
revisited.

### Error classes

Which target errors end the statement, the batch, the transaction or the connection, as data beside `errors.txt`,
copied with attribution from Babelfish's explicit per-number lists in `contrib/babelfishpg_tsql/src/err_handler.c`
(Apache 2.0), not from severities, which can't explain why conversion error 245, severity 16, rolls back the whole
transaction: `is_ignorable_error` (statement-terminating: 8115, 2627, 8134, 515, 8152, ...),
`is_current_batch_aborting_error`, `is_batch_txn_aborting_error` (547, 2714, 1205, 628, 3723, ..., with its note that
547 depends on whether DML was running), `is_txn_aborting_compilation_error` and `ignore_xact_abort_error`. With
Sommarskog's classification: H2's 42102 and 42122, translated to 208 and 207, and every syntax error are compile errors
that never roll back. Severity is kept only for `RAISERROR`'s warning-or-error split in stubs. Each line agrees on the
container before it is used, or for Sybase is stand-in only with a cited source.

## Reporting, and following

For each divergence the model **reports** it ("H2 committed the insert at this `CREATE TABLE`; SQL Server would have
kept it in the transaction, and your rollback at line 88 would have undone it"), or **follows** the target, where
cheap, safe for the data H2 holds, and agreeing on the container (for Sybase, stand-in only with a cited source).

| Divergence | Report | Follow |
|---|---|---|
| Transact-SQL's `BEGIN TRAN`, `COMMIT TRAN`, `ROLLBACK TRAN`, `SAVE TRAN`, `@@TRANCOUNT` | Yes | **Always, from the start:** below |
| An error that ends the whole transaction on SQL Server | Yes | **Yes:** H2 rolled back, the count to 0 |
| Sybase's DDL in a transaction without `ddl in tran`; `set chained` inside a transaction | Yes | **Yes:** refused with 226 before H2 sees it |
| Sybase's chained mode, SQL Server's implicit transactions | Yes | **Yes:** a statement that starts a transaction turns H2's autocommit off |
| A Sybase procedure called in the other transaction mode | Yes | **Yes:** 7713, from the stub's `mode` |
| DDL or `TRUNCATE` inside a transaction on SQL Server | Yes | **No:** H2 can't make DDL transactional; reported with what the application later did |
| Oracle's `close()` with work open | Yes | If the probe confirms ojdbc commits: H2 committed before closing |
| An isolation level the target lacks | Yes | By refusing as the target's driver does, once confirmed |
| Postgres's aborted state after an error | Yes | Optional: 25P02 until a rollback |

### Following Transact-SQL from the start

An application sending `BEGIN TRAN` can't run at all without this, so it belongs to the SQL Server step of
[the conformance layer plan](conformance-layer-plan.md#steps), not a later one. H2 would otherwise take `BEGIN` as its
own and `COMMIT TRANSACTION x` as a two-phase commit. The stand-in takes every transaction statement before H2, keeps
the count, and **keeps the application's view of autocommit apart from H2's**: `getAutoCommit()` answers from the
model, `commit()` and `rollback()` follow the driver's table above, and H2 is driven through JDBC (autocommit off when
the count leaves 0, commit when it returns to 0, rollback of everything at any `ROLLBACK`). A `COMMIT` with nothing
open fails with the target's error.

Divergences go in the start's report beside the SQL record, with the connection, the steps, the application's code
that made the last call, and the rule. A start never fails on them by default; a loop setting,
`"transactions": "fail"`, makes the behaviour replay fail on one. Test runs have no stand-ins
([a JDBC connection goes to its stand-in only under the loop](decisions/0032-under-the-local-start-loop-a-jdbc-connection-to-a-systems-host-goes-to-its-stand-in-however-the-url-was-built.md)),
so this is not a `testing/airgap.yaml` setting.

## What it catches, and what it can't

Caught, with no database: DDL and `TRUNCATE` inside a transaction; nested `BEGIN TRAN` with an inner `ROLLBACK`;
`BEGIN TRAN` mixed with JDBC's `commit()`; a procedure that leaves the count changed; implicit and chained starts left
open; carrying on after an error that would have ended the transaction; savepoint misuse; isolation levels the target
lacks; work left open at an application's close; Sybase's procedure mode.

Not caught: which error a real server raises for given data, beyond the error translation; deadlocks, lock timeouts
and serialization failures under real concurrency; what a procedure's real code does; what a driver sends on the wire;
distributed transactions. These are among
[what agreement leaves out](conformance-layer-plan.md#what-agreement-leaves-out).

**XA** (two-phase commit across databases and queues, through JTA) and application servers are out of scope until a
trial needs them: H2 isn't on a server's loader, the loop doesn't launch the server, and `getXAConnection` returns a
type the proxy doesn't wrap.

## Testing it

* **Unit tests** for each rule of each dialect's machine, beside it in `dialects.transactions`, under the mutation
  testing `dialects` gains in [the conformance plan's first step](conformance-layer-plan.md#steps).
* **Scripts** in [Quidem](conformance-layer-plan.md#the-cases): one per rule for each dialect; Hermitage's cases at
  each database's default level; chosen Babelfish transaction tests for SQL Server; each naming its source. Quidem's
  `!use` closes one connection before opening the next, so two sessions use the custom `!session <name>` command,
  which keeps a stand-in and a real connection per name, and `!block` carries multi-statement batches.

## Checking the model

In [the real-database layer](conformance-layer-plan.md#the-real-database-layer), each script runs on the container,
on H2 with the model reporting, and on H2 with the model following.

* **State at each step** is read by probes that can't change it: `@@TRANCOUNT` and `XACT_STATE()` on SQL Server, and
  `DBMS_TRANSACTION.LOCAL_TRANSACTION_ID` on Oracle, null until a data change or `SELECT ... FOR UPDATE` opens one. A
  probe that touches a table could itself start a transaction in implicit or chained mode, so none does, and each
  script is also run without probes to check the final state is the same.
* **What each session sees** is read only at quiescent points, after every session has committed or rolled back.
  Where a script must read mid-transaction, the reading session sets `SET LOCK_TIMEOUT 0` on SQL Server (whose
  readers block under `READ COMMITTED` without `READ_COMMITTED_SNAPSHOT`) and "would block" is recorded as the
  outcome, Hermitage's way, never compared with H2, whose readers don't block. `READ_COMMITTED_SNAPSHOT` is in the
  ledger's settings header.
* **Not compared:** outcomes that depend on a victim's choice or on caching (identity gaps across restarts).

Two checks: the model's state at each step equals the container's (a difference is a bug in the model); and the
following stand-in ends with the same rows visible, the "same transaction outcome" level. Sybase's rules, with no
container, are checked only against SAP's documented examples, and are
[stand-in only](conformance-layer-plan.md#sybase-stand-in-only), labelled so in every verdict.

## Steps

1. Probes of H2's behaviour (statement-level rollback with the deadlock exception, DDL commits even when the DDL
   fails, `BEGIN` and `COMMIT TRANSACTION x`, `TRUNCATE`, close with work open), in the conformance plan's first step
   with its other probes. On the container, first: ojdbc's `close()` with uncommitted work.
2. Capture, through an extended `StatementListener`, attributed by the innermost frame; events in the start's
   record.
3. Following Transact-SQL's transaction statements and autocommit, with the SQL Server step.
4. The SQL Server model, report only; its scripts on the container.
5. Oracle's model; following `close()` if the probe confirms ojdbc commits.
6. Following whole-transaction rollbacks on SQL Server's errors, with the error classes agreeing on the container.
7. Sybase's model on SQL Server's: chained mode, `ddl in tran`, 226, 7713, `arithabort`, stand-in only.
8. The loop setting `"transactions": "fail"`.

Waiting for a trial: XA and application servers; jTDS's own rows of the driver table.
