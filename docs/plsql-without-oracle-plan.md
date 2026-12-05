# Plan: running PL/SQL with no Oracle database

**Agreed, not built.** The route and its rules are in [A project's own PL/SQL runs locally on an interpreter of our own over H2, proved against Oracle Free in CI](decisions/0066-a-projects-own-plsql-runs-locally-on-an-interpreter-of-our-own-over-h2-proved-against-oracle-free-in-ci.md); step 0 starts after ForTesting's build-file step and the video. Today a call to a stored procedure is
answered from [a stub kept as data](stored-procedure-stubs-plan.md), and the procedure's code never runs. This plan
is for running a team's own PL/SQL (packages, procedures, functions, triggers) and its utPLSQL unit tests on a
developer's machine with no Oracle database, no Docker and nothing installed, from Maven Central only. The research
is in [running PL/SQL with no Oracle database: research](plsql-without-oracle-research.md). The layer that compares
results with a real Oracle is [the conformance layer](conformance-layer-plan.md).

## The goal

| A team can | With |
|---|---|
| Call its real procedures from Java, through `CallableStatement`, and get the values, rows and errors its PL/SQL produces, with the rows it writes left in H2's tables | `airgap-stand-ins`, as a test dependency, and the folder that holds its PL/SQL |
| Run its utPLSQL test packages as part of `gradle test` or `mvn test` | The same, and a JUnit Platform engine |
| See, before running anything, which of its procedures can run and which construct stops each of the others | A static check, as a report |
| Read how far to trust a result | A ledger of which constructs agree with a real Oracle, measured in CI |

**What it is not.** It is not a replacement for Oracle. A test that passes here shows the code's logic on H2's SQL
and airgap's reading of PL/SQL. A team still runs the same tests on a real Oracle before release. The ledger says
which constructs were compared and agreed.

## The options considered

| Option | Runs Oracle's PL/SQL as written | From Maven Central, no install | On Java 8 | Fidelity | Licence | Choice |
|---|---|---|---|---|---|---|
| **An interpreter of our own, in Java, over H2 in Oracle's dialect** | Yes, for the constructs built | Yes, pure Java | Yes | Ours to measure, construct by construct, against a real Oracle | Grammar Apache 2.0; ANTLR's run-time BSD | **Recommended** |
| HPL/SQL as a dependency | No: its own blend of dialects, without records or collections | Yes, but it brings `hive-exec` | *(to confirm)* | Never compared with Oracle | Apache 2.0 | No. **Read its structure** before writing ours |
| Translate PL/SQL to PL/pgSQL, on Zonky's PostgreSQL with orafce | After translation | No: orafce is a C extension, so our own binaries for each platform | Yes | Two layers of difference: the translation, then PL/pgSQL's own rules (a caught exception rolls back the block; no package state) | PostgreSQL licence | No |
| IvorySQL, packaged as Zonky packages PostgreSQL | Mostly, in its own PL/iSQL | Only if airgap builds and publishes native binaries | Yes | Another vendor's subset; one user's test passed 22 of 38 everyday features | Apache 2.0 | No for now. A candidate to measure under [the engine is chosen by measuring](decisions/0036-the-engine-that-stands-in-for-a-database-is-chosen-by-measuring-each-on-the-same-corpora-h2-until-another-measures-better.md) |
| MariaDB4j with `sql_mode=ORACLE` | A subset | Yes, today | No: Java 17 | MariaDB's SQL, types and error codes; `NUMBER` is `DOUBLE` | Wrapper Apache 2.0; binaries GPL, run as a process | No |
| Translate PL/SQL to HSQLDB's SQL/PSM | After translation | Yes, pure Java | Yes | No packages, no session state, no `COMMIT` in a routine; a second engine beside H2 | BSD-style | No |
| Translate PL/SQL to Java source or bytecode | Yes | Yes | Yes | The same as an interpreter | Ours | Not first. An interpreter reports the failing line and needs no compiler on the machine. Possible later for speed |
| A commercial translator or database (Ispirer, EDB, Db2) | Varies | No | | | Commercial | No |
| Oracle Database Free in a container | Yes | No | | The real thing | Free Use Terms | **In CI only**, as the other side of every comparison |

**Why the interpreter.** Every other route still needs something that understands each PL/SQL construct, and then
adds a second engine with behaviour of its own. Two projects (HPL/SQL in Java, sqlingpl in Python) show a
tree-walking interpreter over another SQL engine is feasible. Neither compared its results with a real Oracle, and
airgap already has the means: Oracle in a container in CI, [value rules](conformance-layer-plan.md#comparing-values)
and a ledger. H2 already holds the application's tables in Oracle's dialect, so the procedure and the application
see the same rows.

**What the research changed in the proposed direction.**

| Proposed | Changed to | Why |
|---|---|---|
| "No engine runs PL/SQL in a JVM" | HPL/SQL does, for its own dialect | Its classes (`Exec`, `Stmt`, `Expression`, `Scope`, `Handler`, `Signal`, `Package`, `Cursor`) are a worked design to read first |
| grammars-v4's grammar is MIT | It is Apache 2.0 | The jar that holds the generated parser carries the grammar's notice |
| utPLSQL's own suite run on the interpreter | A runner of our own for utPLSQL's annotations and expectations | utPLSQL's source needs object types, `ANYDATA`, XML, SQL macros and Oracle 19c's dictionary. A team's tests need only the annotations and the `ut` package |
| Coverage grown by a corpus count | The same, and done **before** the first increment | No published count of PL/SQL constructs in real code was found, so the order of work has no other source |

## The design

**A new module, `plsql`,** published inside `airgap-stand-ins`. It holds the parser generated from grammars-v4's
grammar, ANTLR's run-time relocated inside it, and the interpreter. It compiles to Java 8. The generated parser is
left out of Checkstyle, PMD, coverage and mutation testing by name; the interpreter is held to all of them.

```
jdbc:airgap:oracle:hr;schema=testing/airgap-schemas/hr.sql;plsql=src/main/plsql
```

| Part | What it does |
|---|---|
| **The catalog** | Reads every `.sql`, `.pks`, `.pkb`, `.prc`, `.fnc` and `.trg` file under the folder the URL names, and migrations that hold `CREATE OR REPLACE PACKAGE`, `PROCEDURE`, `FUNCTION` or `TRIGGER`. Parses each unit once and keeps its tree, by name and overload |
| **The static check** | Walks each tree and lists every construct the interpreter can't run. A unit runs only when it and everything it calls pass ([below](#the-static-check)) |
| **The interpreter** | Walks a unit's tree: one small class for each kind of statement and expression, a scope for variables, a call stack with line numbers |
| **Values** | Oracle's types as classes of our own: `NUMBER` over `BigDecimal` with Oracle's precision, `PLS_INTEGER` with its overflow, `VARCHAR2` where an empty string is NULL, `DATE` with its time, `BOOLEAN` with three values. Implicit conversions in one place, each with a comparison case |
| **SQL inside PL/SQL** | The interpreter finds each PL/SQL variable in a statement, checks the name isn't a column (a column wins, as on Oracle), replaces it with `?`, and sends the statement through the same [stand-in connection](database-dialects.md#how-a-connection-becomes-h2) the application uses. So the dialect rules, the guards and the SQL record all apply |
| **Exceptions** | Oracle's predefined exceptions mapped from H2's error codes through [error translation](conformance-layer-plan.md#translating-errors); user-defined ones; `RAISE_APPLICATION_ERROR`; `SQLCODE` and `SQLERRM`. A savepoint around each statement and each call, so a failed statement undoes only itself and an unhandled exception undoes the call |
| **Packages** | A specification, a body, private members, and state kept for each connection. The initialisation section runs on first use |
| **Calls from JDBC** | `prepareCall` already passes through `Calls.makesStatements`. A call to a procedure the catalog holds goes to the interpreter, and its OUT values, return value, cursors and errors come back as the same result stream a stub's do (`dialects.calls`, `dialects.streams`). `getProcedures` and `getProcedureColumns` are answered from the catalog |
| **Calls from SQL** | For each PL/SQL function, an H2 function (`CREATE ALIAS`) whose Java method calls the interpreter on the caller's connection. A package's function is reached by rewriting `pkg.f(` to its alias |
| **Triggers** | One Java trigger class, registered through H2's trigger hook for each PL/SQL trigger, which finds the trigger's tree by name and runs it with `:OLD` and `:NEW` as the rows H2 passes. The dialect's skip of PL/SQL triggers then applies only to triggers that fail the static check |
| **Supplied packages** | `DBMS_OUTPUT` first (its lines readable from a test), then by the corpus count. Each is Java behind a PL/SQL specification |

**Stubs stay.** For each procedure, in order:

1. A stub, when a person wrote one, answers the call. This is how a procedure that reaches another system
   (`UTL_HTTP`, a database link) is stood in for.
2. Otherwise the interpreter runs the procedure, when it passes the static check.
3. Otherwise the call fails, naming the procedure and the first construct that can't run, as
   [refused calls fail as an unplugged machine would, never with made-up success](decisions/0003-refused-calls-fail-as-an-unplugged-machine-would-never-with-made-up-success.md)
   requires. A procedure is never run part of the way.

**Where it runs.** First in a test's JVM through `airgap-stand-ins`, with no agent, which is where a team's unit
tests run. Under local start the agent's stand-in connection is loaded by the bootstrap class loader and takes no
library, so the interpreter goes in a jar and class loader of its own, text in and results out, as
[the conformance plan decided for JSqlParser](oracle-sql-server-and-sybase-research.md#translators-and-parsers).

**The utPLSQL runner.** A JUnit Platform test engine in `junit`, so suites appear in Gradle, Maven and an IDE beside
Java tests:

* It reads utPLSQL's annotations from each package specification in the catalog (`--%suite`, `--%test`,
  `--%beforeall`, `--%beforeeach`, `--%aftereach`, `--%afterall`, `--%throws`, `--%disabled`, `--%rollback`).
* It runs each test procedure in the interpreter, in a transaction it rolls back, as utPLSQL does by default.
* `ut.expect(...)` and its matchers (`to_equal`, `to_be_null`, `to_be_true`, `to_be_like`, cursor comparison) are a
  supplied package written in Java, with utPLSQL's names and its failure messages.
* Reporters and coverage are JUnit's and the build's own.

**Safety.** Running a project's PL/SQL is running its code, which
[the stand-in rejects rules, schema files and checked statements that would run code](decisions/0051-the-stand-in-rejects-rules-schema-files-and-checked-statements-that-would-run-code-read-files-or-reach-a-url-and-hands-out-only-its-own-objects.md)
and [the stub decision](decisions/0057-the-stand-in-returns-a-stored-procedure-calls-results-from-a-stub-kept-as-data-matched-on-the-calls-arguments-and-runs-no-stub-code.md)
don't cover. It needs a decision record of its own. The proposed rule:

* The interpreter can do only what its own classes do: compute values and send SQL through the stand-in connection,
  where the existing guards refuse statements that run code, read files or reach a URL.
* It has no `UTL_FILE`, `UTL_HTTP`, `UTL_TCP`, `UTL_SMTP`, `DBMS_SCHEDULER`, Java stored procedures or external
  procedures. A unit that uses one fails the static check.
* `EXECUTE IMMEDIATE` text goes through the same connection and guards as any statement.
* PL/SQL is read only from the project's own folders, as the redirect line's files are.

## The static check

A report, `plsql-coverage.json` with a schema in `schema/`, written by the check and read by the loop, the driver
and people:

```json
{
  "unit": "api_booking_procs.get_booking",
  "runs": false,
  "stopped by": [
    {"construct": "bulk collect", "line": 212},
    {"construct": "call", "to": "core_utils.to_json", "why": "core_utils.to_json doesn't run"}
  ]
}
```

| Measure | How |
|---|---|
| **A construct** | A named node of the parse tree, or a supplied package's member: `cursor for loop`, `forall`, `pragma autonomous_transaction`, `dbms_lob.substr` |
| **A unit runs** | Every construct in it is built, and every unit it calls runs |
| **Coverage of a code base** | The share of its units that run, and the share of the calls an application makes that reach one (from the SQL record of a start). Never a share of constructs, which flatters |
| **What to build next** | Each construct not yet built, ranked by how many units across the corpus it alone stops |

The corpus is [the research's list](plsql-without-oracle-research.md#how-hard-the-interpreter-is): prison-api's
packages, Alexandria, cadsr-db, Oracle's sample schemas, SQL-ProcBench's PL/SQL, and utPLSQL's own test packages,
each read under its licence and counted in `dialect-contracts`, never shipped. The approved count is a ledger, as the
dialect contracts' ledgers are, so a grammar or interpreter change that stops a unit running fails `check`.

## How fidelity is measured

Only in CI, on Oracle Database Free in a container, through [the real-database layer](conformance-layer-plan.md#the-real-database-layer).
Users' machines never need it.

| Source of cases | What is compared | Catches |
|---|---|---|
| **Procedures with recorded calls.** Each corpus procedure is created on Oracle and loaded into the interpreter, over tables seeded from one fixture, and called with the same arguments | The whole result stream, as [checking the stub engine](stored-procedure-stubs-plan.md#checking-the-stub-engine) already compares it (OUT values, return value, cursor rows, error code), and now **the rows of every table afterwards** and `DBMS_OUTPUT`'s lines | Wrong logic, wrong side effects, wrong errors |
| **Small cases, one construct each,** written by us from Oracle's Language Reference, in Quidem scripts beside [the aspects](conformance-layer-plan.md#the-aspects) | The same | The behaviours in [the research's table](plsql-without-oracle-research.md#how-hard-the-interpreter-is): NULL and `''`, three-valued logic, `NUMBER`, implicit conversion, what an exception rolls back |
| **Generated blocks.** A seeded generator writes anonymous blocks over the constructs built (assignments, `IF`, loops, nested blocks with handlers, typed NULLs, values at the ends of each type's range) | The final value of each variable, the error code, the output | What nobody thought to write a case for, as the PL/pgSQL compiler's fuzzer does |
| **utPLSQL suites,** ours and open-source projects', run by the real utPLSQL on Oracle and by our runner | Each test's result: passed, failed with which expectation, or errored with which code | The runner, and the interpreter on code written by others |

* **The ledger.** One line for each construct: `agrees`, `differs` (approved by a person, with the reason), or
  `unproven`, in [the claims ledger's](conformance-layer-plan.md#the-claims-ledger) form, with the Oracle version,
  session settings and H2 version it was measured on. The static check's report shows each unit's weakest construct,
  so a team sees "runs, 3 constructs unproven".
* **Values** are compared by the existing value rules: exact decimals by value, text exactly, errors by vendor code.
  Error text is compared only up to Oracle's prefix. The ORA-06512 lines are compared by unit and line.
* **What is committed** follows [the conformance plan's licence rule](conformance-layer-plan.md#what-is-committed-while-the-licence-question-is-open)
  while Oracle's terms on publishing results are unread.
* **A company's own Oracle.** `-PrealDatabaseUrl` already lets a company run the comparison on its licensed server.
  The same switch runs its own packages on both sides, and the results stay in its build.

## Steps

Each step ends with its constructs in the ledger and its units counted on the corpus.

| Step | What | Shows |
|---|---|---|
| **0. Measure, before building** (about a week) | Generate the parser on Java 8. Parse the corpus, and record the time for each file and every file that fails. Write the construct counter and rank the constructs. Try HPL/SQL's grammar on the same files. Write the decision record | Whether the grammar is fast and complete enough; the real order of work; a first honest size |
| **1. The first increment** | Anonymous blocks and standalone procedures and functions. Scalars (`NUMBER`, `PLS_INTEGER`, `VARCHAR2`, `DATE`, `BOOLEAN`), `%TYPE`. `IF`, `CASE`, the loops, `EXIT`, `CONTINUE`. `SELECT INTO`, `INSERT`, `UPDATE`, `DELETE` with variables bound, `SQL%ROWCOUNT`, `RETURNING INTO`. Predefined and user-defined exceptions, `RAISE_APPLICATION_ERROR`, `SQLCODE`, `SQLERRM`, the savepoints. IN, OUT and IN OUT parameters through `CallableStatement`. `DBMS_OUTPUT.PUT_LINE`. The `plsql=` part of the URL. The static check's report | HR's procedures and a set of our own run from a Java test and agree with Oracle Free |
| **2. Packages and cursors** | Package specifications, bodies, state and initialisation. `%ROWTYPE` and records. Explicit cursors with parameters, cursor `FOR` loops, cursor attributes. `REF CURSOR` and `SYS_REFCURSOR` as OUT parameters and return values. Overloads. Metadata from the catalog | [The HRWebApp trial](stored-procedure-stubs-plan.md#the-hrwebapp-trial-next) with its real `refcur_pkg` in place of the stub |
| **3. PL/SQL called from SQL** | Functions as H2 functions, package functions by rewrite, `NO_DATA_FOUND` as NULL there. Triggers through H2's hook: row-level `BEFORE` and `AFTER`, `:OLD` and `:NEW`, the id-from-a-sequence trigger first | Spring Security ACL's four triggers and HR's two run in place of being skipped |
| **4. The utPLSQL runner** | The JUnit Platform engine, the annotations, the `ut` package's common matchers | A sample project's suite gives the same result for each test here and on Oracle with utPLSQL |
| **5. The long tail, in corpus order** | Associative arrays, nested tables, `VARRAY`. `BULK COLLECT`, `FORALL`. `EXECUTE IMMEDIATE` and `OPEN ... FOR` a string. `PRAGMA AUTONOMOUS_TRANSACTION` on a second connection. `DBMS_LOB`, `DBMS_UTILITY`, `UTL_RAW` and what the count ranks next. Generated blocks in CI | The share of prison-api's units that run, against the count from step 0 |
| **6. A whole application** | prison-api's packages loaded under local start, with the interpreter in its own class loader in the agent. The loop's check reports each procedure as run, stubbed or needing a stub | The first real code base, end to end |
| **Later, if a trial needs them** | Object types and methods, pipelined functions, compound triggers, `DBMS_SQL`, JSON and XML types, running utPLSQL's own source | |

Steps 1 and 2 are the smallest thing worth releasing: a team can test procedures that use scalars, cursors and
packages. Step 0 can end the plan: if the corpus shows most units stopped by constructs from the last two rows, the
interpreter isn't worth building and stubs stay as they are.

## Risks

| Risk | What limits it |
|---|---|
| **The SQL, more than the PL/SQL.** H2's Oracle mode refuses `CONNECT BY` and `(+)` joins today. A procedure is only as runnable as its statements | The static check sends each static statement to [the loop's compile check](stored-procedure-stubs-plan.md#the-check) and counts a statement H2 refuses as a construct. The conformance layer's Oracle steps come first where they overlap |
| **The long tail has no end.** PL/SQL is a large language with hundreds of supplied packages, and vendors sell partial compatibility as a product | The corpus order; a unit runs wholly or not at all; stubs for the rest; step 0 as a stopping point |
| **Tests pass here and fail on Oracle.** A silent difference (a rounding, a NULL, an implicit conversion) is worse than a refusal | The ledger, shown on every result; generated blocks; utPLSQL suites on both sides; the docs say a real Oracle run is still needed before release |
| **Values.** `NUMBER`, dates and conversions by NLS settings are where emulators differ most | Value classes of our own, never Java's arithmetic directly; the NLS settings part of every claim, as the conformance plan requires |
| **The grammar.** It is ambiguous by its own README, covers Oracle's newest syntax, and may be slow on large packages | Step 0 measures it. Each unit is parsed once. PMD's PL/SQL parser is the fallback to measure |
| **Java 8.** ANTLR's newest run-time may need Java 11 | Step 0 settles it; 4.9.3 runs on Java 8 |
| **Running code on the developer's machine** | The safety rule above, and its decision record, before step 1 ships |
| **The repo's code rules** (files of 150 lines, three parameters, complexity 5) on an interpreter | One class for each construct fits them. The generated parser is excluded by name |
| **Maintenance.** A second large body of code beside the dialect rules, kept by a small team | Each step is released only with its comparison in CI; a construct with no case isn't built |
| **Oracle's terms** on publishing comparison results | The conformance plan's rule: outcomes stay in CI's artifacts until the terms are read |
| **Reentrancy in H2.** A function called from a query, or a trigger, runs SQL on the connection that is mid-statement | A probe in step 0, before step 3 is planned in detail |

## Open questions

* **Is the goal unit tests, local start, or both first?** The plan puts tests through `airgap-stand-ins` first, since
  it needs no agent and no class-loader work.
* **Where does a project keep its PL/SQL?** Migrations, a folder of `.pks` and `.pkb` files, or only the database.
  A project with none in source control needs an export step, which this plan doesn't cover.
* **Oracle version.** The grammar reads the newest syntax. Should the static check warn about syntax the team's own
  Oracle version rejects, as the conformance plan's old-application profile does for SQL?
* **A setting that fails a test run that used an unproved construct,** beside the marking the decision requires?
* **IvorySQL as a measured candidate.** Is it worth one trial of building it Zonky's way, to compare its results
  with the interpreter's on the same cases?
* **Transact-SQL.** The same design would apply with grammars-v4's Transact-SQL grammar, which its authors call
  incomplete. Out of scope here; should the module's interfaces allow for it?
* **The count's licences.** prison-api's, Alexandria's and cadsr-db's licences weren't read; each must be before its
  files are fetched into `dialect-contracts`.
