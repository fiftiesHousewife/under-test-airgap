# Plan: transaction behaviour on the stand-in

A draft plan, not built. The same sequence of calls means different things on different databases, and H2 hides a
different set of bugs for each. A `CREATE TABLE` after an `INSERT` commits the insert on Oracle and on H2, leaves it in
the transaction on SQL Server, and fails on Sybase unless the database allows DDL in transactions. An inner
`ROLLBACK` in Transact-SQL undoes the outer work too, and the outer `COMMIT` then fails. Code that catches a
conversion error and carries on passes on H2 and silently loses work on SQL Server. This plan models each database's
transaction rules, feeds the model what the stand-in connection already sees, reports where H2 did otherwise, and,
where it is cheap and safe, makes H2 follow the target's rule. The findings it rests on are in
[the research](oracle-sql-server-and-sybase-research.md#transactions); the layer it belongs to is
[the conformance layer plan](conformance-layer-plan.md).

## What was considered

| Prior art | What it does | For this plan |
|---|---|---|
| Hermitage | Hand-run two- and three-session tests of isolation anomalies, per database and level: Postgres, MySQL, Oracle, SQL Server; not Sybase or H2 | **Borrow** its scripts' shape and its per-database expectations, as two-session cases |
| Elle, IsoVista, PolySI, TxCheck | Find isolation anomalies in histories of concurrent transactions | Not this question: they judge an engine, not one application's control flow |
| Babelfish | Re-implements SQL Server's transaction and error rules on Postgres; documents which unmapped errors roll back what | **Borrow** its error classes as data, and its transaction tests (Apache 2.0) as cases |
| pgjdbc's `autosave` | A savepoint before each statement, rolled back to on failure: Oracle's statement-level rollback, on the client | **Borrow** the technique, for following a rule on H2 |
| p6spy, datasource-proxy, log4jdbc | Wrap connections and log commits and rollbacks | Not needed: the stand-in connection is already the wrapper |

No tool was found that checks one application's transaction control flow against a database's rules; this is built,
and kept small.

## What the stand-in sees

Every connection the application gets from the stand-in is
[`StandInConnection`](../dialects/src/main/java/io/github/fiftieshousewife/airgap/dialects/StandInConnection.java)'s
proxy, so these events cross it, in order, per connection:

* **JDBC calls:** `setAutoCommit`, `commit`, `rollback`, `setSavepoint`, `rollback(Savepoint)`, `releaseSavepoint`,
  `setTransactionIsolation`, `setReadOnly`, `close`; and, for XA, the `XAResource`'s `start`, `end`, `prepare`,
  `commit`, `rollback`.
* **Each statement's kind,** from its first words by the dialect's lexer: a data change, a query of a table, DDL,
  `BEGIN TRAN`, `COMMIT`, `ROLLBACK`, `SAVE TRAN`, a session setting (`SET IMPLICIT_TRANSACTIONS`, `SET XACT_ABORT`,
  `set chained`), a procedure call (with its stub's declared effect).
* **Each statement's outcome:** success, or an error with its vendor code after
  [translation](conformance-layer-plan.md#translating-errors-a-new-rule-kind), and the error's class on the target.

Spring's `@Transactional` needs no special handling: it appears as `setAutoCommit(false)`, then `commit` or
`rollback`; `REQUIRES_NEW` as a second connection; `NESTED` as savepoints *(to confirm against Spring's source)*.

## The model

One small state machine per connection, its rules data per dialect where they can be, code where they can't. State:
whether autocommit is on; the mode (Oracle always implicit; SQL Server autocommit, implicit or explicit; Sybase
chained or unchained); the transaction count; the state (none, active, statement aborted, doomed, aborted); the
savepoints; `XACT_ABORT`; whether DDL is allowed in a transaction; the isolation level.

| Rule | Oracle | SQL Server | Sybase | H2 (what the stand-in does) |
|---|---|---|---|---|
| A transaction starts | At the first executable statement | At `BEGIN TRAN`; or at a listed statement with implicit transactions on | At `begin tran` (unchained); before `select`, `insert`, `update`, `delete`, `open`, `fetch` (chained) | When autocommit is off |
| DDL inside one | Commits before and after | Part of the transaction | Error 226 unless `ddl in tran` | Commits, except `ALTER SEQUENCE` and transactional temporary tables |
| A run-time error | Rolls back the statement only | The statement, or the batch and the transaction, by the error's class and `XACT_ABORT` | `@@transtate` 2 (statement) or 3 (transaction) | The statement only *(to confirm)* |
| A parse error | Nothing rolled back | Not affected by `XACT_ABORT` | No change | Nothing *(to confirm)* |
| Nesting | None | `BEGIN TRAN` counts up, `COMMIT` down, `ROLLBACK` to 0 | The same | None: `BEGIN TRAN` refused *(to confirm)* |
| Savepoints | Rolling back to one keeps it, drops later ones | `ROLLBACK` to one doesn't change the count | `save tran` | JDBC savepoints |
| Isolation levels | Read committed, serializable, read-only | All four, snapshot | Levels 0 to 3 | Five |
| A sequence value used in a rolled-back transaction | Not reused | Identity gaps *(to confirm)* | *(to confirm)* | Not reused |
| Closing with work open | *(to confirm what ojdbc does)* | Rolled back | Rolled back *(to confirm)* | Rolled back *(to confirm)* |

Each rule's source is cited in the research; the cells marked are settled by
[the probe suite](conformance-layer-plan.md#facts-the-probe-suite-must-settle) and by the real-database layer before
the rule is written.

## Reporting, and following

For each divergence the model has two answers: **report** it ("H2 committed the insert at this `CREATE TABLE`; SQL
Server would have kept it in the transaction, and your rollback at line 88 would have undone it"), or **follow** the
target, by making H2 behave as the target does. Following is chosen only where it is cheap, can't corrupt the data
H2 holds, and is proven equal to the target in the real-database layer.

| Divergence | Report | Follow |
|---|---|---|
| Transact-SQL's `BEGIN TRAN`, `COMMIT TRAN`, `ROLLBACK TRAN`, `SAVE TRAN`, `@@TRANCOUNT` sent as SQL | Yes | **Always, since H2 can't run them:** the stand-in keeps the count and drives H2 through JDBC (autocommit off at the first, commit at the last, rollback of everything at any `ROLLBACK`); a `COMMIT` with nothing open fails with the target's error |
| An error that rolls back the whole transaction on SQL Server (conversion errors, deadlock victim, any run-time error with `XACT_ABORT ON`) | Yes | **Yes:** the stand-in rolls back H2's transaction and sets the count to 0, so a later `COMMIT` commits only what came after, as on SQL Server |
| Oracle's statement-level rollback | Yes | Only if the probes show H2 differs: a savepoint before each statement, as pgjdbc's `autosave` |
| Sybase's DDL in a transaction without `ddl in tran` | Yes | **Yes:** refused with error 226 before H2 sees it |
| Sybase's chained mode, SQL Server's implicit transactions | Yes | **Yes:** a statement that would start a transaction turns autocommit off on H2 |
| DDL inside a transaction on SQL Server | Yes | **No:** H2 can't make DDL transactional. Reported, with what the application later did (a rollback that would have undone it) |
| An isolation level the target lacks | Yes | Only by refusing as the target's driver does, once confirmed |
| Work open when a connection closes or returns to a pool | Yes | Commit or roll back as the target does, once confirmed |
| Postgres's aborted state after an error (already a dialect) | Yes | Optional: refuse later statements with 25P02 until a rollback |

Divergences go in the start's report beside the SQL record, each with the connection, the steps, the application's
code that made the last call, and the rule. A start never fails on them by default; a test run may say
`transactions: fail` in `testing/airgap.yaml` to make each one a failure.

## What it catches, and what it can't

Caught, deterministically and with no database: DDL inside a transaction; nested `BEGIN TRAN` with an inner
`ROLLBACK`; a procedure that leaves the count changed; implicit and chained starts left open; carrying on after an
error that would have ended the transaction; savepoint misuse; isolation levels the target lacks; work left open at
close.

Not caught, and said so: which error a real server raises for given data, beyond what the error translation maps;
deadlocks, lock timeouts and serialization failures under real concurrency; what happens inside a procedure's real
code (only a stub's declared effect is known); what each vendor's driver sends on the wire; distributed recovery.
These are among [what "every aspect" leaves out](conformance-layer-plan.md#what-every-aspect-leaves-out).

## Distributed transactions in old J2EE applications

Old applications on application servers use XA (two-phase commit across databases and queues) through JTA. The model
records each XA branch's `start`, `end`, `prepare`, `commit` and `rollback` from the `XAResource` the stand-in hands
out, and flags DDL inside a branch for Sybase, which refuses it even with `ddl in tran`. H2's data source is believed
to provide XA *(to confirm)*, so a transaction manager such as Narayana or Atomikos can coordinate stand-ins. The
connections come from vendors' XA data source classes, which may never call `Driver.connect`
*(to confirm, in the probe suite)*; if so, the redirect hooks those classes too, as
[the conformance layer plan](conformance-layer-plan.md#recognising-a-connection) says. Recovery after a crash is out of
scope.

## Testing it

* **Unit tests** for each rule of each dialect's machine, beside it in `dialects`, under mutation testing, since it
  decides what H2 does.
* **Scripts,** in the conformance layer's `.steps` form, with `session 1` and `session 2`, each ending by reading
  what each session sees: one per rule above, for each dialect; Hermitage's scripts for Oracle and SQL Server at their
  default levels, as visible outcomes after deterministic steps (never who waits for whom); chosen transaction cases
  from Babelfish's tests (Apache 2.0) for SQL Server, with their source named.
* **Error classes** as data, beside `errors.txt`: which target errors end the statement, the batch, the transaction
  or the connection, from Sommarskog's classification and Babelfish's mapping, each line proven in the real-database
  layer.

## Proving the model

In [the real-database layer](conformance-layer-plan.md#the-real-database-layer), for maintainers and CI, every script
runs three ways: on the Oracle or SQL Server container, on H2 with the model only reporting, and on H2 with the model
following. At each step the container's own state is read (`@@TRANCOUNT` and `XACT_STATE()` on SQL Server; whether a
transaction is open on Oracle, through `DBMS_TRANSACTION.LOCAL_TRANSACTION_ID` *(to confirm)*), and at the end what
each session sees. Two checks: the model's prediction at each step equals the container's state (a difference is a
bug in the model, or a rule to correct); and the following stand-in ends with the same rows visible as the container,
the "same transaction outcome" level, so each follow rule's aspect is `proven` in the claims ledger. Sybase's rules,
with no container, stay `unproven` and are checked only against SAP's documented examples.

## Steps

1. The probe cases for H2's own behaviour: statement-level rollback, DDL commits, `BEGIN TRAN`, close with work open.
2. Capture: a per-connection listener in `StandInConnection` for the JDBC calls and statements' kinds and outcomes;
   events in the start's record.
3. The model for SQL Server, report only; its scripts on the container; then following Transact-SQL's transaction
   statements, which an application sending them needs to run at all.
4. Oracle's model; following statement-level rollback only if step 1 showed H2 differs.
5. Sybase's model on top of SQL Server's: chained mode, `ddl in tran`, error 226; claims at "compiles" only.
6. Following whole-transaction rollbacks on SQL Server's errors, with the error classes proven on the container.
7. XA, when a trial's application uses it.
8. `transactions: fail` for test runs.
