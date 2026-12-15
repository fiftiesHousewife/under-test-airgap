# Plan: inferring a database's schema from the SQL an application sends, and making migrations from a dump

Draft, for the maintainers. Two of the three database scenarios of [the database stand-in plan](database-stand-in-plan.md):
**Part A**, an application with no schema in source control, whose schema is inferred from the SQL it sends, SQL built
at run time included (backlog item `the-local-start-loop-builds-a-schema-from-the-sql-when-none-is-checked-in`); and
**Part B**, a project with a dump of its database but no migrations (`the-local-start-loop-makes-migrations-from-a-database-dump`).
Part C says what the two share. Why, and the two approaches compared, are in
[the design](discovering-an-applications-database.md). The first scenario, migrations in source control, is the stand-in plan's. Line numbers
cited are as the plan was written; the code has the final word.

---

## 0. Where the code stands (what this builds on)

| Fact | Where |
|---|---|
| **The SQL record is not built yet.** No code writes `sql.jsonl` and no settings key `sql` exists. It is still a `done_when` of the blocking item `h2-is-chosen-only-when-the-applications-sql-compiles-in-it`. | plan/airgap-backlog.yaml:1491-1506; grep finds `sql.jsonl` only in docs |
| The redirect hook works but has **no agent test**. JdbcDriversTest only proves refusal. | airgap-agent/.../advice/application/DriverConnectAdvice.java, airgap-agent/.../jdbc/JdbcRedirects.java, airgap-agent/src/agentTest/java/example/airgap/JdbcDriversTest.java |
| Application hooks are wired by type in `ApplicationHooks.withJdbc`, using `hasSuperType(named("java.sql.Driver"))` with H2 excluded. Advice takes only `Object`/`String`/`Properties`, so no java.sql type is needed on the bootstrap path. | airgap-agent/.../ApplicationHooks.java |
| Side files written beside the report follow one pattern: `ParsedAnswers.open(report, run)` notes each item once, as one JSON line, only for `local-start`. It is opened in `AgentStart`. | airgap-agent/.../spring/ParsedAnswers.java, AgentStart.java:36-37 |
| Every statement on a redirected connection passes `StandInConnection.answer/run/retried`. That code sees the original SQL before the rules rewrite it, and sees H2's rejection (`Errors.codeOf`). | airgap-h2/rules/.../StandInConnection.java |
| `Outcomes` is a callback hook from dialects to its caller. It is the model for a new hearing hook. | airgap-h2/rules/.../Outcomes.java |
| `H2StandIns.packOnce` runs the dialect's pack once per H2 URL. A schema file would run in the same place. | airgap-h2/rules/.../H2StandIns.java |
| The project's rule files live in `testing/airgap-dialects/<dialect>/` (`pack.sql` split on `/` lines, `rewrites.txt`, `skips.txt`). | airgap-h2/rules/.../RuleFiles.java |
| H2 in Postgres mode uses `DATABASE_TO_LOWER=TRUE` and `SCHEMA_SEARCH_PATH=public,pg_catalog`. | airgap-h2/rules/.../postgresql/dialect.properties |
| The loop has a "round" pattern: when a start fails with nothing refused, `AnswerRound.build()` is tried, and the start runs again if it built anything. Its results go to the build folder "for a person to review and copy, never into the project by itself". | airgap-test-bench/loop/.../LocalStart.java `ended()`, servers/AnswerRound.java |
| The loop runs separate JVMs on the application's class path under the agent. Example: `GeneratorCommand`. | airgap-test-bench/stand-in-servers/.../servers/GeneratorCommand.java |
| The loop fetches jars through the build's repositories and checks their checksums. Examples: `ServerLibraries`, and `PostgresLibraries.check`. local-start is Java 8 bytecode with "no library of its own". | airgap-test-bench/loop/build.gradle.kts |
| A snapshot format already exists: sorted lines such as `table t`, `column t.c <type> [not null]`, `primary key`, `foreign ...`, `index`, `unique`, `sequence`, `row`, `change`. Type names are normalised across Postgres and H2. | airgap-h2/contracts/.../Snapshot.java, Catalog.java, Types.java |
| Approved snapshots recorded from a real Postgres already exist. Fineract's has 282 tables and 3,045 columns; Quartz's and Spring Batch's are small. | airgap-h2/contracts/approved/*/postgres-schema.txt |
| Replays already exist: `ScriptCorpus`, `LiquibaseCorpus`, `Replay`. | airgap-h2/contracts/.../ |
| Pinned versions: H2 2.5.252, jOOQ 3.21.10, Byte Buddy 1.18.17. **JSqlParser and ASM are not in the catalog.** | gradle/libs.versions.toml |

**Dependency:** this item stays blocked until the blocking item's recording step (Part A §1) and its 0033 check (§6) exist. The plan builds both as its first steps, under the blocking item's key, so neither is done twice.

---

# Part A: inferring a schema from SQL discovered at run time and in the code

## A1. Capturing SQL at run time

### Where to hook

There are two paths, and both feed one recorder.

| Path | When | Hook |
|---|---|---|
| **Bytecode advice on JDBC implementations** | Test runs with `sql: record`, and loop starts on connections that are not redirected (the application's own embedded H2/HSQLDB/Derby, `in-process-server`) | New `StatementSqlAdvice` on classes where `hasSuperType(named("java.sql.Connection"))` is true, not an interface, not a `java.lang.reflect.Proxy` subclass, and not under `io.github.fiftieshousewife.airgap.` Methods: `prepareStatement`, `prepareCall`, `nativeSQL` with `String` as the first argument. The same advice goes on `hasSuperType(named("java.sql.Statement"))` for `execute`, `executeQuery`, `executeUpdate`, `executeLargeUpdate`, `addBatch` with `String` as the first argument. |
| **The stand-in proxy** | Loop starts on redirected connections (`h2-in-dialect`) | A new `dialects` interface, `Hearing`, given to `H2StandIns.hearingTo(...)` as `Outcomes` is today. `StandInConnection.answer/run` calls `hearing.sent(originalSql, how)` before `rewritten(...)`. `retried` calls `hearing.rejected(sql, code, message)` before rethrowing. |

**Recording once, not twice.** Pool wrappers (HikariCP's `ProxyConnection`, DBCP, C3P0) call the driver's own connection, and under the loop H2's `JdbcConnection` would see SQL the rules have already rewritten. The fix is a per-thread depth guard in the recorder:

- The advice's `@OnMethodEnter` returns `SqlRecord.entering(sql, how, this)`. The guard is true only for the outermost call on the thread.
- The advice's `@OnMethodExit(onThrowable = Throwable.class)` calls `SqlRecord.left(outermost, thrown)`.
- `StandInConnection` enters and leaves the same guard through `Hearing`. The rewritten SQL then reaches H2's advised `JdbcConnection` while the guard is already held, so it is not recorded.

**Without java.sql on the bootstrap path:**

- The advice signatures use only `Object` and `String`.
- Error codes are read by reflection, reusing the `Errors.codeOf` approach. Make it public, or copy it into the agent's `jdbc` package.
- SQLState is read by reflection on `getSQLState`.
- Generated-key requests are read from the overload: `prepareStatement(String, int)`, `(String, String[])`, `(String, int[])`. The advice records "asks for generated keys" and the column names.

**Which dialect to lex with:**

- Under the loop: the dialect named in the redirect line.
- Otherwise, from the connection's class name: `org.postgresql.` → postgresql, `org.h2.` → h2, `oracle.jdbc.` → oracle, `com.mysql.`/`org.mariadb.` → mysql, `com.microsoft.sqlserver.` → sqlserver.
- A dialect with no lexer yet means the statement is **dropped and counted**, never written raw (per 0033).

### Who sent it

- Add `SqlCallers` in agent `jdbc`. It reuses `Callers` (airgap-agent/.../Callers.java), with the project's `packages` setting where given. Otherwise it skips a longer list of framework prefixes: `org.hibernate.`, `org.springframework.`, `org.apache.ibatis.`, `org.mybatis.`, `org.jooq.`, `com.zaxxer.`, `org.apache.commons.dbcp`, `com.mchange.`, `org.apache.tomcat.jdbc.`, `org.eclipse.persistence.`, `liquibase.`, `org.flywaydb.`, `org.quartz.`, plus the driver packages.
- It also records **`via`**: the first known framework frame, classified as `hibernate`, `eclipselink`, `spring-jdbc` (JdbcTemplate), `mybatis`, `jooq`, `liquibase`, `flyway`, `quartz`, `spring-batch` or `jdbc`.
- `via` matters later. Liquibase or Flyway DDL shows the application makes its own schema. Hibernate's INSERTs list every mapped column.
- The stack is taken **only when a statement shape is new**, or has fewer than 3 callers so far (fast path below).

### Keeping data out of the record

New `dialects` classes, Java 8 with no libraries, so the agent can carry them:

- **`Literals`**: one lexer engine. `strip(sql, LexerRules)` returns a `Shape`, or null if the statement can't be lexed.
- **`LexerRules`**: read from a new `lexer.properties` per dialect. It lists the string forms (`'..'` with doubled quotes, Postgres `E'..'` with backslashes, `$tag$..$tag$`, `B'..'`, `X'..'`, `U&'..'`, Oracle `q'[..]'`, `N'..'`, MySQL `"..."` strings and backslash escapes), the identifier quotes (`"`, backticks, `[ ]`), the comments (`--`, nested `/* */`, `#`), and numbers.
- **`Shape`**: the normalised text, a list of placeholder kinds, and its id (the first 16 hex characters of the SHA-256 of the text).

Lexing rules:

1. String, number, bit and hex literals become `?`. Each placeholder's kind is kept: `string`, `number`, `typed:interval`, `typed:date`, `typed:timestamp`, `param`. Kinds are evidence for column types with no values in them (A4).
2. **Numbers are kept** where they are a type's size, inside the parentheses after a type name in the dialect's list (`varchar`, `char`, `numeric`, `decimal`, `number`, `varchar2`, `nvarchar`, `timestamp`, `time`, `float`, `bit`, `binary`, `varbinary`, `raw`, `interval`). Without this, DDL the application sends, and casts such as `::numeric(10,2)`, would not compile and would lose their types.
3. Typed literals (`INTERVAL '1 day'`, `DATE '..'`) become `?` with the kind `typed:<type>`. The 0033 checker puts a fixed literal of that type back in before compiling, since `INTERVAL ?` doesn't compile.
4. **All comments are dropped**, Oracle hints included.
5. `IN (?, ?, ?)` and multi-row `VALUES (..),(..)` are collapsed to one, so dynamically sized lists dedupe.
6. **Dropped outright:** any statement that can't be lexed (an unterminated string or comment), and any statement matching credential patterns, recorded as a count only. The patterns: `CREATE|ALTER USER|ROLE|LOGIN`, `IDENTIFIED BY`, `SET PASSWORD`, `GRANT .. TO .. IDENTIFIED`, `ALTER SESSION SET .. PASSWORD`, `CONNECT`. Oracle's `IDENTIFIED BY pw` takes a bare identifier, so stripping literals alone would not remove the password.
7. **Bound values are never read.** Parameter evidence is the setter's *name* (`setLong` → `bigint`), `setNull`'s `java.sql.Types` int, and for `setObject` the value's **class name** only. Built: a `bound` line for each statement, position and setter (`setLong`, `setNull(12)`, `setObject(java.lang.Long)`); no K-execution cut-off yet, since each line is written once.

Every lexer has `.lex` contract cases (input, then expected shape, or "dropped") in `airgap-h2/rules/src/test/resources/lex/<dialect>/`, run like `ContractCasesTest`. PIT covers it, since it decides what is written.

### Parameter types (cheap, and opt-out)

- New `ParameterTypeAdvice` on `hasSuperType(named("java.sql.PreparedStatement"))` for `set*` methods taking `(int, ...)`.
- The advice calls `SqlRecord.parameter(this, index, setterName, sqlTypeOrClass)`.
- The fast path is one volatile read: is any statement waiting for types? A statement waits only until its parameters have been typed for K = 3 executions.
- `SqlRecord` keeps a synchronised `WeakHashMap<Object, String>` from statement object to shape id, filled at `prepareStatement` exit (`@Advice.Return`) only for shapes still waiting.

**ResultSet getters were cut from v1, and are put back** (the Books-Management-System trial: 7 of 33 columns named in its statements, 22 read by name from results; backlog item `the-agent-records-the-columns-an-application-reads-by-name`). They were first cut (§A10) as the hottest path, and on the view that they only repeat what the inferred schema says; but where an application reads with `SELECT *`, the statements say nothing of the columns, and the getters say nearly everything.

### Dedup, size limits and performance

`SeenStatements` (agent `jdbc`) works in two levels:

1. A `ConcurrentHashMap<String, String>` from **raw** SQL to shape id, capped at 50,000 entries (cleared when full). A raw string already seen returns at once: no lexing, no stack. Hibernate and JdbcTemplate reuse identical strings.
2. A set of shape ids already written.

Limits:

- A statement over 64 KiB is dropped and counted.
- After 20,000 distinct shapes per JVM, recording stops and writes a `limit` line.
- Writing reuses `JsonLinesReport`'s locked append, so several JVMs can write one file.

Measuring cost:

- An agentTest times 100k `prepareStatement` calls on H2 with recording on and off. It reports the difference and asserts nothing about timing, to avoid a flaky test.
- The petclinic trial records test-suite wall time with `sql: record` on and off. That figure goes in the backlog notes.

### Frameworks

None needs its own hook, since all of them end in JDBC:

| Framework | What reaches the hook |
|---|---|
| Hibernate/JPA, EclipseLink | Generated SQL |
| MyBatis | Mapper XML after dynamic tags are resolved |
| jOOQ | Rendered SQL, with inline values stripped |
| Spring JdbcTemplate | Its SQL |
| SQL built by string concatenation | Collapses to one shape once literals are stripped |

What still varies: dynamic *identifiers*, such as per-tenant or per-month tables. They produce many shapes, held back by the cap. A later refinement collapses names that differ only by trailing digits into a family (§A10).

### `sql.jsonl` format

It sits beside `calls.jsonl` in the report folder (`build/airgap/...`), never committed. (Built as
`<report>-sql.jsonl`, so `calls-sql.jsonl`, as the summary is named after its report.) Its schema is **`schema/airgap-sql.schema.json`**, and every line carries `"line"` as the discriminator:

```json
{"line":"statement","id":"3f9a…","sql":"SELECT o.id, o.status FROM orders o WHERE o.id = ? AND o.status = ?","dialect":"postgresql","how":"prepare","placeholders":["param","string"],"via":"spring-jdbc","caller":"com.acme.OrderDao.find(OrderDao.java:42)","generated_keys":["id"],"run":"local-start","system":"orders-db"}
{"line":"parameters","id":"3f9a…","types":{"1":"setLong"}}
{"line":"rejected","id":"3f9a…","code":42102,"sql_state":"42S02","object":"orders","stand_in":true}
{"line":"dropped","why":"unlexable|credentials|too-long|no-lexer","count":3}
{"line":"limit","shapes":20000}
```

- `how` is one of `prepare|call|native|execute|batch`.
- `object` is parsed from H2's message only for codes known to name a missing object (A3).
- The `run` field reuses the report's `run` kinds (schema/airgap-report.schema.json:50).
- Also update GLOSSARY, docs/design.md, and schema/airgap-settings.schema.json.

### Settings and opt-in

| Setting | Where | Effect |
|---|---|---|
| `sql: record` (default `off`) | `testing/airgap.yaml` | Records in test runs, in any mode. In `log` mode that means SQL sent to real databases is recorded too. The guide says so. Read in `settings/SettingsEntries` → `Settings.getSql()`. |
| (none) | Loop starts (`run=local-start`) | Always records, per 0033 |
| `sql: off` | `testing/airgap.yaml` | Turns parameter typing off along with recording. No separate key is planned. |

### Files and classes for A1

- `dialects`: `Literals`, `LexerRules`, `Shape`, `Hearing`, `postgresql/lexer.properties`, `h2/lexer.properties`. An `h2` folder holding only lexer rules is allowed, because `RuleFiles.settings` requires `dialect.properties`, so `h2` is not a stand-in dialect.
- `agent.jdbc`: `SqlRecord` (open/entering/left/parameter/rejected), `SeenStatements`, `SqlLines` (JSON via agent `Json`), `SqlCallers`, `StatementTypes` (the weak map). Keep each file at or under 150 lines.
- `agent.advice.application`: `StatementSqlAdvice`, `ParameterTypeAdvice`.
- `ApplicationHooks.withSql(...)`, plus `AgentStart` calling `SqlRecord.open(report, run, settings.getSql())`.
- `JdbcRedirects.connect` passes `SqlRecord.HEARING` to `H2StandIns.hearingTo`.
- `airgap-agent/build.gradle.kts`: add the advice classes to `attachedOnly`/`excludedClasses`.

### Tests for A1 (every hook on JDK 8/11/17/21/25)

`airgap-agent/src/agentTest/java/example/airgap/SqlRecordTest.java`, one behaviour per test, using H2 (add `libs.h2` to `agentTestRuntimeOnly`) and **HikariCP 4.0.3** (Java 8; new catalog entry) to prove a statement through a wrapper is recorded once. Behaviours: prepare/call/execute/batch recorded; literals gone; a statement that can't be lexed is absent; the caller is the test class; parameter types recorded without values; `sql: off` writes no file. A `SqlRedirectTest` covers the stand-in path, and also gives the 0032 hook its missing agent test. Unit tests sit beside each class, with PIT at ≥90% on `Literals`, `SeenStatements` and `SqlLines`.

## A2. Finding SQL and mappings without running the code (static discovery)

This runs in the inference process (A4), on the application's class path and source folders, without starting the application.

| Source | How it is read | What it gives |
|---|---|---|
| **Hibernate's own DDL** (the best static source for JPA) | **Not read statically.** On the next loop start, the loop writes the JPA standard script-generation settings into the profile: `spring.jpa.properties.{javax,jakarta}.persistence.schema-generation.scripts.action=create`, `...scripts.create-target=<build>/airgap/local-start/hibernate-schema.sql`, `...database.action=none`. For non-Spring applications the same keys go in as system properties. The file is deleted before each start. | The application's own entities, naming strategy and Hibernate dialect, as Postgres DDL. Unsure: whether every old Hibernate reads these keys from system properties, and that Hibernate 5 **appends** to the target rather than overwriting it (I believe it does, hence the deletion). Both need checking in the petclinic trial. It also needs a decision: the loop writing a setting other than an address (A9). |
| JPA annotations (fallback when no start reaches the EntityManagerFactory) | ASM over class files: `@Entity`, `@Table`, `@Column(name, nullable, length, precision, scale, columnDefinition)`, `@Id`, `@GeneratedValue`, `@SequenceGenerator(sequenceName, allocationSize)`, `@JoinColumn`, `@JoinTable`, `@ManyToOne`, `@Embedded`/`@AttributeOverride`, `@Inheritance`, `@DiscriminatorColumn`, `@Enumerated`, `@Lob`, `@Version`, `@ElementCollection`. Field descriptors give Java types. | Tables, columns, Java types, keys, sequences. The **naming strategy is a guess** (Spring's snake_case versus Hibernate's names as written): recorded Hibernate SQL settles it. |
| `orm.xml`, `hbm.xml` | XML (DOM, no external entities; the parser is set up against XXE). **Built for `hbm.xml`**, in local-start's `schemas.sources`: read from the class path, a war given to the start and the jars inside it, before the first start; rank 3 | The same as the annotations |
| MyBatis mapper XML, iBATIS sqlmaps | XML. `<if>`/`<choose>` bodies all kept; `<foreach>` → one `?`; `#{}` → `?`; `${}` → unknown and flagged. `resultMap` gives `column`→`jdbcType`/`javaType`. | Statements, plus types from `jdbcType` |
| Spring Data `@Query(nativeQuery=true)`, `@NamedNativeQuery`, `@SqlResultSetMapping` | ASM annotation values. JPQL is ignored here: Hibernate's generated SQL covers it. | Statements |
| jOOQ generated code | Classes extending `org.jooq.impl.TableImpl` in the project: read field names and `SQLDataType`s by loading them in the inference JVM (a static read, not starting the application) | Close to the whole schema |
| SQL files under `src/test/resources` (test `schema.sql`, H2 test scripts) | Text | DDL for the test database: strong evidence, but in H2's dialect |
| String constants in bytecode | ASM: `ldc` strings matching `^\s*(SELECT|INSERT|UPDATE|DELETE|WITH|MERGE|CALL|\{\s*call)`; `invokedynamic makeConcatWithConstants` recipes (holes become unknown fragments); `StringBuilder.append` chains of constants | Statements, possibly from dead code. **Cut from v1.** |
| Stored procedure calls (`{call p(?,?)}`, `prepareCall`) | Any source | A procedure name and how many arguments it takes. Never inferable beyond that. Listed for a person, who can stub it with `CREATE ALIAS` in `pack.sql` (add-a-dialect-rule). |

### How strong each kind of evidence is

Rank 1 is the strongest. When evidence disagrees, the higher rank wins (A4).

| Rank | Evidence |
|---|---|
| 1 | A recorded real catalog (Part B's dump or catalog export) |
| 2 | Hibernate's generated DDL; jOOQ generated metadata; DDL the application itself sent (`via` Liquibase/Flyway/`spring.sql.init`, recorded) |
| 3 | Test-resource DDL; MyBatis `jdbcType`; JPA annotations read statically |
| 4 | Recorded run-time statements: structure; `setNull` SQL types; generated-key requests |
| 5 | Parameter setter names; comparisons with literals (by kind) |
| 6 | Static string constants; native queries never seen at run time |
| 7 | Name heuristics (`*_id` → bigint, `*_at`/`*_date` → timestamp, `is_*` → boolean). Always marked for a person. |

## A3. The chicken-and-egg problem: the loop iterates

An application whose start fails on a missing table never sends its later SQL. The loop gets round this in rounds, with no lenient mode.

1. **Before the first start**, `SchemaSources` (local-start `schemas.sources`; built) says whether the application makes its own schema, from the files on its class path, in a war it is given and the jars inside, and in `src/main/resources`. It checks for:
   - Liquibase (`liquibase-core` on the class path plus a changelog setting or `db/changelog`);
   - Flyway (`flyway-core` plus `db/migration`);
   - `spring.sql.init.mode=always` with schema locations;
   - `ddl-auto` or `hibernate.hbm2ddl.auto` of `create`/`update`.

   The loop prints the verdict. This is the backlog's first `done_when`.
2. When a system's schema is `infer` (A9 settings), **start 1** runs on the empty stand-in, with the dialect pack and the Hibernate script-generation settings written into the profile.
3. The start fails with nothing refused. `LocalStart.ended()` then tries `SchemaRound.build()` (new, modelled on `AnswerRound`) before giving up. The round:
   - reads `sql.jsonl` and `hibernate-schema.sql`;
   - runs the inference process (`InferenceCommand`, modelled on `GeneratorCommand`, under the agent);
   - gets back the inferred DDL;
   - starts again, if the DDL changed.
4. **Inside one round, the inference repeats until nothing more is found, with no restart** (this is the main way to save starts):
   1. Build the schema in a fresh H2 stand-in, through `H2StandIns` and the dialect's rules.
   2. `prepareStatement` every recorded statement.
   3. Collect the missing-object errors.
   4. Read the failing statement for the missing table's columns, add them, and repeat. Stop when no new object appears or after 20 passes.
5. Starts continue until a start is ready, or a round adds nothing (stop: "the schema guessed from N statements still fails: <statement, H2 message>"), or `max_schema_rounds` is reached (default 8, separate from `maxStarts`).

**H2 error codes treated as "missing" (H2 2.x).** I believe these are right for H2 2.x, but have not confirmed them against `org.h2.api.ErrorCode` in 2.5.252. Pin them with **a contract test that makes the pinned H2 raise each one**, and parse the object's name from the message (`Table "orders" not found`) with the same test guarding the message format.

| Code | Meaning |
|---|---|
| 42102 | Table or view not found |
| 42103 | Table not found, database empty |
| 42104 | Table not found, with candidates |
| 42122 | Column not found |
| 90079 | Schema not found |
| 90036 | Sequence not found |

90022 (function not found) is **not** a schema gap: it routes to the add-a-dialect-rule skill as now. Test runs on real drivers give Postgres SQLState `42P01`/`42703`, standard `42S02`/`42S22`, and Oracle error codes 942/904. They are recorded the same way, as `rejected` lines.

**Using the application's own test suite as a richer source.** With `sql: record`, tests record everything sent to connections that succeed: embedded test databases (often built by Hibernate `create-drop` or a test `schema.sql`, which is rank 2/3 evidence) and allowed local databases. **Limit:** in `refuse` mode, connections to the real database are refused, so tests that needed it record nothing. Running the tests *on the loop's stand-ins* would gather that SQL, but 0032 says redirects never happen in test runs. That needs its own decision (A9, open question); it is not in v1.

A **"lenient discovery start"** was considered and is **not proposed for v1**. In it, the stand-in would answer a missing table with an empty result, so one start reaches more SQL. It is made-up success, against the spirit of [Refused calls fail as an unplugged machine would never with made up success](decisions/0003-refused-calls-fail-as-an-unplugged-machine-would-never-with-made-up-success.md), and it needs a parser inside the agent.

## A4. Inferring the schema

**Built, in a first form** (from the Books-Management-System trial's lessons), differently from what follows in two
ways. It lives in the local-start module, package `io.github.fiftieshousewife.airgap.localstart.schemas`, which both
plugins already carry, run as `InferSchema <dialect> <out.sql> <record files>`. And it reads statements with a small
reader of its own (`schemas.reading`) over the recorded shapes, not JSqlParser: a shape has no strings or comments
left, so tables, aliases, column references, comparisons with placeholders, INSERT values, a column compared alone in
a WHERE clause and joins can be read from its words, with nothing to fetch and no second JVM. JSqlParser stays the
choice if the reader proves too weak on real applications' SQL. Built: the rules table below for tables, columns,
types (ranks 4 to 7: `setNull`'s SQL type; setters, getters and literals; LIKE comparisons, made weaker by the trial,
where text was bound to a number column; names), keys (a column compared alone in two statements' WHERE clauses, or
given NULL first by position, as MySQL's auto-increment keys are), identities, foreign keys from joins (noted, never
made), unnamed columns for INSERTs by position, and the DDL with its `airgap:` comments (A5's format, without `sha=`
merging yet). The key is written first, since an INSERT by position depends on the columns' order, which is otherwise
the order the application read them in, and is marked a guess. Not yet built: the
static sources, `schema-evidence.json` and the merge with a person's edits. The loop runs it (A3, A5), more simply
than planned: a system's `"schema": "infer"` has a `SchemaRound` infer after every start, ready or not, into
`schemas/<id>.sql` in the loop's folder, with a made-up row a table (an empty table hides columns read only from rows);
the redirect line's fourth column names the file, which the agent takes only from under `testing/` or the loop's
folder, and H2 makes after the dialect's pack. A file in `testing/airgap-schemas/<id>.sql` is always used instead, and
the loop never writes there. A changed schema starts the loop again, so its own limit, `max_starts`, bounds the rounds.
An `exercise` setting runs a program once each start is ready, for SQL sent only when the application is used.
The H2 check (A3 step 4, A6 step 1) is built too, for inferred schemas: after each inference, the dialects module's
`StatementCheck` puts every recorded statement, its literals given back by kind, on a new H2 stand-in with the dialect's
rules and the schema, in a JVM of its own on the agent's jar and H2 (H2 from the start's class path, or fetched and
checked as for the start). Not under the agent, unlike the plan: its classes sit on the bootstrap class path, where
JDBC's can't be seen; instead it runs only statements that make, change or drop tables, indexes, sequences, schemas and
views (never H2's linked tables or Java aliases), and prepares every other, each of which ran under the agent in the
start that sent it. A column H2 names as missing is added, marked, and kept for later inferences; up to five passes. The
verdict is `h2-compatibility.json` (its schema `airgap-h2-compatibility.schema.json`), and the loop's message counts the
statements that compile and names the first few that don't. Not yet: checking a kept schema, or one the application's
own migrations make; ruling H2 out on a failure, as 0033's strict rule says, and a person's accepted failures.

### Where it runs

A new module, **`airgap-test-bench/schema-inference/`**: Java 8 bytecode, bundled in both plugins' jars as `local-start` is, and run as **its own JVM** under the agent on the application's class path (which has H2, since `DialectStandIns.withH2`). Its libraries are fetched through `ServerLibraries` and checked against checksums built in, as Zonky's jars are:

- **JSqlParser 4.9.** I believe 4.9 is the last line on Java 8 and that 5.x needs Java 11; check this. Use it under the Apache 2.0 side of its Apache-2.0/LGPL-2.1 dual licence.
- **ASM** (BSD-3).

### Which parser

| Option | For | Against | Verdict |
|---|---|---|---|
| **JSqlParser** | Stable visitor API; `TablesNamesFinder`; many dialects (Oracle `(+)`, `CONNECT BY`, Postgres `::`, `DISTINCT ON`, `ON CONFLICT`). **Believed** supported, unverified. | Gaps in vendor syntax; an extra jar | **Chosen** for structure: tables, aliases, column references by clause, insert column lists, comparisons, `nextval` |
| jOOQ's parser (OSS) | Already used for translation (`airgap-h2/rules/.../Translating.java`) | The model API (`QOM`, `$traverse`) is marked experimental; the OSS edition lacks commercial dialects as parse targets | Not for structure. Kept for rung 2. |
| H2's own parser | Exact for the stand-in | Internal API (`org.h2.command.Parser`), barred by forbidden-apis' spirit | **Used only as the oracle**, through `prepareStatement` and its error codes (A3) |

A statement JSqlParser can't parse falls back to H2-oracle-only discovery: the missing table's name and the column named in the error, with type unknown. The record says so.

### Model and rules (`io.github.fiftieshousewife.airgap.schemas`)

Packages:

| Package | Classes |
|---|---|
| `evidence` | `Evidence` (kind, rank, source id), `EvidenceKind`, `Source` |
| `sources` | `SqlRecordSource`, `HibernateScriptSource`, `EntitySource`, `MyBatisSource`, `TestScriptSource`, `CatalogSource` |
| `parsing` | `StatementReader` (JSqlParser), `Aliases`, `Comparisons` |
| `model` | `InferredSchema`, `InferredTable`, `InferredColumn`, `TypeGuess`, `KeyGuess` |
| `ddl` | `DdlWriter`, `DdlReader`, `Merge` |
| `check` | `CompileCheck` |
| `score` | `SchemaScore` |
| `snapshot` | Moved from dialect-contracts (C) |

Each class stays at or under 150 lines, under the package limit of 20 classes.

| What | Rule |
|---|---|
| Tables | Every table referenced. Schema-qualified names produce `CREATE SCHEMA`. A table only ever read (never written) is marked "may be a view; made as a table". |
| Columns | Every column referenced, after resolving aliases. An unqualified column goes to the statement's only table. With several tables, it goes to the table already known to have it; if none is known, it is **ambiguous**: put on the first `FROM` table and marked with the candidates. `INSERT` column lists and `UPDATE SET` targets are never ambiguous. `SELECT *` adds nothing. |
| Types | From the evidence ranks. Within a type family, **widen**: integer then bigint then numeric; varchar length is the most seen; a timestamp beats a date. A cross-family conflict at the same rank: **varchar**, marked "choose: seen as number (X), string (Y)". Example sources: `setLong` → bigint; `setNull(.., Types.TIMESTAMP)` → timestamp; `status = ?` with the string kind → varchar; `typed:date` → date; `SUM(col)` → numeric; `col + 1` → numeric. **No evidence**: `varchar(255)` with `-- airgap: choose a type`. That backstop is permissive for preparing; the guide says why. |
| Nullability | Nullable unless rank 1-3 evidence says not null, or the column is a primary key. Wrongly allowing nulls doesn't stop a start; wrongly requiring a value does. |
| Primary keys | From `@Id`, generated-key requests (also identity: `GENERATED BY DEFAULT AS IDENTITY` when inserts leave the column out), or the same single column in `UPDATE/DELETE ... WHERE <col> = ?` in at least 2 statements → a candidate, written as the key and marked as such. |
| Foreign keys | From joins `a.x = b.id`, where `b.id` is a key. **Written commented out**: an enforced key fails inserts into an empty stand-in. |
| Sequences | From `nextval('s')`, `s.nextval`, `NEXT VALUE FOR s`, and `@SequenceGenerator`. `INCREMENT BY` comes from `allocationSize` where known, since Hibernate's pooled optimiser depends on it. |
| Indexes, check constraints, triggers | Not inferred: not needed to start |
| Unique constraints | Only where `ON CONFLICT (cols)` or `MERGE ... KEY` needs one to compile |

Each column keeps every piece of evidence. That goes to `schema-evidence.json` in the build folder, with its schema **`schema/airgap-schema-evidence.schema.json`**: per table and column, `[{kind, rank, value, statement_id|file:line}]`, the winning guess, and `needs_person: true|false`.

## A5. Output, review and merge

**Where.** The backlog says `testing/airgap-dialects/<dialect>/`. I propose instead **`testing/airgap-schemas/<system-id>.sql`**, written **in the database's own dialect** (Postgres DDL), for three reasons:

- Two systems on one dialect have different schemas.
- The same file can seed rung 4 (`local-postgres-server`).
- A DBA can read it.

The first line names the dialect (`-- airgap-schema: dialect=postgresql`). The decision record settles this change from the backlog wording.

**Who writes it.**

- With `"schema": "infer"` in the system's entry (a person's opt-in), the loop writes and updates the file.
- Otherwise the guess stays in the build folder (`build/airgap/local-start/schemas/<system>.sql`) for a person to copy, as `AnswerRound` does for answers.

**Running it.**

- `jdbc-redirects.txt` gets an optional 4th column, the schema file: `<host> <port> <dialect> <file>`. `JdbcRedirects.read` takes 3 or 4 parts. The agent checks the file lies under the build's root's `testing/` or the build folder (the security plan's "checks every target itself" rule, applied to files).
- `H2StandIns` gets `schemaOnce(url, connection)` after `packOnce`, running each statement through `Statements`, so the dialect's rules apply to the DDL too.
- It is split with `RuleFiles.statements` conventions: statements end with `;` at line end, via a new `SchemaFile` class, since pack's `/` convention is unusual for DDL.

**What the file looks like** (each table and column carries its evidence):

```sql
-- airgap-schema: dialect=postgresql
-- airgap: inferred table orders sha=9c1e… from 7 statements; first: com.acme.OrderDao.find(OrderDao.java:42)
--   SELECT o.id, o.status FROM orders o WHERE o.id = ? AND o.status = ?
CREATE TABLE orders (
    id bigint NOT NULL,              -- key: @Id Order.id; setLong ×3
    status varchar(255),             -- compared with a string (OrderDao.java:42)
    total varchar(255),              -- airgap: choose a type (only ever selected)
    PRIMARY KEY (id)
);
-- airgap: foreign key not created: orders.customer_id -> customers.id (join in OrderDao.java:57)
-- airgap: leave out audit_2019   (a person's line: never re-add)
```

**Merge with a person's edits (`ddl/Merge`).** Each inferred table block carries `sha=` of the text it was written with. On re-inference:

1. A block whose current text still hashes to its `sha` is replaced by the new guess.
2. A block whose text no longer matches has been **edited by a person and is kept as it is**. New evidence for it goes to `<system>.proposed.sql` beside it, and the loop's message lists the proposals.
3. A table with no block is appended.
4. A table named in a `-- airgap: leave out <table>` line is never written.
5. Lines without `airgap:` markers are never touched.

`DdlReader` uses JSqlParser's `CREATE TABLE` parsing only to find block boundaries and table names. A person's own SQL that doesn't parse is kept as text.

**How a person reviews it:**

1. Read the summary at the loop's end ("N tables, M columns, K need a type chosen: …").
2. Search for `airgap: choose`.
3. Edit, then re-run the loop.
4. Commit `testing/airgap-schemas/`.

The make-the-application-start-locally skill walks through this (A9).

## A6. Checking the guess

1. **0033's check, against the inferred schema.** The `CompileCheck` (shared with the blocking item) builds a fresh stand-in from pack plus schema file, then `prepareStatement`s every `statement` line in `sql.jsonl`, never executing. It puts a typed literal back for each `typed:*` placeholder, and every statement goes through `Statements` (the rules), so the verdict names the rules each needed. It writes `h2-compatibility.json` (from 0033) with `"schema": {"source": "inferred", "file": …, "statements_judged": n}`. Strict, as 0033: a failure means not ready, unless a person lists it.
2. **Comparison with a real schema, where someone has one.**
   - `SchemaScore` takes the **structure-only** Snapshot lines of the stand-in after the schema runs: `table`, `column`, `primary key`, `foreign`, `unique`, `sequence`, leaving out `row`, `change` and `index`.
   - It compares them with a truth file in the same format: a dialect-contracts approved `postgres-schema.txt`, or a DBA's export (Part B).
   - It reports:
     - table recall and precision;
     - column recall and precision;
     - type agreement on matched columns (same `Types` base);
     - primary-key agreement;
     - the lines missing from each side.
   - The score goes in `schema-score.txt` in the build folder.

## A7. Trials and proof

| # | Trial | Truth | Proves |
|---|---|---|---|
| 1 | **In repo, no network:** a small `examples/` (or dialect-contracts `inference/`) program driving **Quartz's JDBC JobStore** and **Spring Batch's** JdbcTemplate DAOs on an empty stand-in, with no schema script | `airgap-h2/contracts/approved/quartz/postgres-schema.txt` and `spring_batch/postgres-schema.txt` (already recorded from real Postgres) | SQL-only inference from library SQL. Scored by `./gradlew check` against an approved score that may only improve. |
| 2 | **spring-petclinic** (~/evaluation/airgap-trials/spring-petclinic, 6b2ad3e), postgres profile, `spring.sql.init.mode=never` (its `ddl-auto=none` already) | Its `db/postgres/schema.sql`, added as a `ScriptCorpus` (`petclinic`) and recorded with `-PrecordRealSchemas` | (a) SQL-only, entities ignored; (b) with Hibernate scripts. Score both. Expect (b) close to 100%. |
| 3 | **Fineract**, `FINERACT_LIQUIBASE_ENABLED=false` (fineract-provider application.properties:550) | `approved/fineract/postgres-schema.txt` | Scale (282 tables), JdbcTemplate-heavy SQL, many rounds. **Expect it to need reference data**: the tenants table must hold a row before anything works, so schema alone may not reach ready. Record how far it gets. |
| 4 | JHipster sample, Liquibase disabled | Its Liquibase replayed into Postgres | Liquibase-shaped JPA |
| 5 | A real application with no schema in source control | None, or a DBA export | The point of the feature |

Candidates for trial 5 (to check, not vouched for):

- **mybatis/jpetstore-6**: MyBatis XML; remove its HSQLDB schema scripts first.
- **spring-petclinic-microservices** (on disk): per-service `schema.sql` to remove.
- A GitHub search for Java repositories with `ddl-auto=validate|none`, JDBC or MyBatis, and no `*.sql`, `changelog` or `db/migration`. Old Struts, Spring MVC and EJB applications are the likely hits.

Each trial is recorded in the item's `notes:` with commit, JDK and score, as AGENTS.md asks.

## A8. Security and privacy

| Concern | Safeguard |
|---|---|
| Data in recorded SQL | The lexer strips literals; statements it can't lex are dropped; comments dropped; bound values never read; credential statements dropped. Contract cases include known password and personal-data shapes. |
| Identifiers holding data (per-customer tables) | The shape cap; a family-collapsing rule later; the guide warns |
| Where files go | `sql.jsonl`, `schema-evidence.json`, `hibernate-schema.sql` and scores go in `build/`, never committed (security-plan.md:78). `testing/airgap-schemas/*.sql` **is** committed: identifiers, types and literal-free statement shapes only. The guide warns that some companies treat schema structure as confidential, and an `evidence_comments: false` option leaves out the statement shapes. |
| Sent anywhere | Never. The inference JVM runs under the agent in `refuse` mode, so any network call is refused and reported. Fetched jars are checked against checksums. |
| Modes | Under the loop: always `refuse` (0032). In test runs `sql: record` works in every mode. In `log` mode real connections succeed and their SQL is recorded; the guide says that run happens against production. |
| The schema file as input to the agent | Its path is checked to be under `testing/` or the build folder. It runs only on H2 stand-ins, under the agent: `CREATE ALIAS` / `RUNSCRIPT FROM` reach nothing. |
| Security-plan rows to add | Credential statements dropped; schema files' path checked; the inference JVM under the agent; the confidentiality warning for committed schemas |

## A9. Decision records, docs, schemas, skills and backlog

**Decision records** (MADR, `status: proposed`, via write-a-decision-record):

1. **The agent records the SQL an application sends, with literals stripped by a lexer per dialect, and never the values bound.** It builds on 0033 and sets the hook, guard, `via`, parameter *types*, limits and format.
2. **Where no schema is checked in, the loop infers one from evidence ranked by strength, and writes it per system as reviewable DDL in the database's dialect, merged by hash with a person's edits.** It covers the per-system path, which differs from the backlog's wording.
3. **The loop writes JPA schema-generation settings into the profile to learn the application's own mapping.** This is the first loop-written setting that is not an address.
4. **The loop finds a schema in rounds, never by answering a missing table with made-up results.** It records the lenient option as rejected, citing [Refused calls fail as an unplugged machine would never with made up success](decisions/0003-refused-calls-fail-as-an-unplugged-machine-would-never-with-made-up-success.md).
5. **JSqlParser, fetched at run time under Apache 2.0, reads statements' structure; H2 is the oracle.** This settles the stand-in plan's licence question for this use.
6. Deferred, an open question: running the application's tests on the loop's stand-ins (amends 0032).

**Docs:**

- docs/guides/local-start.md: a section "When the database's schema isn't checked in".
- docs/guides/allowing-calls.md, or a new `recording-sql.md`: `sql: record`.
- docs/design.md.
- docs/database-stand-in-plan.md: the steps.
- docs/security-plan.md.
- GLOSSARY: shape, evidence, inferred schema.
- README: one line.

**Schemas:**

- New: `schema/airgap-sql.schema.json`, `schema/airgap-schema-evidence.schema.json`.
- `airgap-settings.schema.json`: `sql`.
- `airgap-local-start.schema.json`: per system `"schema": "infer" | "<path>"` and `max_schema_rounds`.

**Skills:**

- **make-the-application-start-locally**: step 1 reads `SchemaSources`' verdict. A new step reviews `testing/airgap-schemas/<system>.sql`: search `airgap: choose`, read `schema-score.txt` where one exists, and never pick types silently. Add an eval case.
- **add-a-dialect-rule**: tell a missing object (codes in A3), which is a schema gap and not a rule, from a missing function or syntax.
- **triage-airgap-refusals**: mention `sql.jsonl`.

**Backlog**, split under the item. Each step ends with `./gradlew check` and a trial:

| Step | Key | Trial |
|---|---|---|
| 1 | `the-agent-records-the-sql-an-application-sends` (under `h2-is-chosen…`) | Petclinic tests with `sql: record`; a Fineract loop start |
| 2 | `the-loop-checks-recorded-sql-compiles-on-the-stand-in` (0033's check) | Fineract, petclinic |
| 3 | `the-loop-infers-a-schema-from-recorded-sql` | Quartz and Spring Batch in repo; petclinic SQL-only |
| 4 | `the-loop-learns-the-schema-from-the-applications-mapping` (Hibernate scripts, entities, MyBatis, test scripts) | Petclinic with entities; JHipster |
| 5 | `inferred-schemas-merge-with-a-persons-edits` | Petclinic, edited and re-run |
| 6 | `inferred-schemas-are-scored-against-a-recorded-catalog` | Fineract |
| 7 | `the-loop-infers-a-schema-for-an-application-with-none-in-source-control` | A real application |

## A10. Risks, open questions, and what to cut for v1

**Risks:**

- **Rounds may take many starts.** Fineract can take minutes per start. The repeated inference inside each round reduces how many starts are needed.
- **Schema is not enough when an application needs reference data** (Fineract's tenants, lookup tables). The guide points to `pack.sql` INSERTs a person writes, and to Part B.
- Advice on every `Connection`/`Statement` implementation may clash with Mockito's inline mocks or other agents. [Test jvms let agents attach to themselves so mockito starts no java program](decisions/0018-test-jvms-let-agents-attach-to-themselves-so-mockito-starts-no-java-program.md) covers attaching, and agentTests should include a mocked `Connection`.
- Statements the lexer drops leave gaps, which the verdict counts.
- H2's message format and error codes may change. Both are pinned by a contract test.
- A statement that prepares can still fail when run (types): the guide says this is for starting locally.

**Open questions:**

- Is the per-system file path accepted (versus the backlog's dialect folder)?
- May the loop's stand-ins serve test runs?
- Should name heuristics be used at all?
- Does JSqlParser 4.9 parse Fineract's and petclinic's SQL? A corpus test will tell.
- Are Hibernate's script-generation settings honoured from system properties on old Hibernate (4.3/5.0)?

**Cut for v1:**

- ResultSet getter hooks
- Constants in bytecode
- The lenient discovery start
- Created foreign keys (they stay comments)
- Using the schema on `local-postgres-server`
- Lexers beyond postgresql and h2. Only postgresql is a stand-in dialect today. Oracle, MySQL and SQL Server lexers come with their dialects.
- MyBatis (unless trial 5 needs it)
- Collapsing identifier families
- Separate schemas per database within a system (all of a system's databases get one file)
- Running tests on the stand-ins

---

# Part B: creating migrations from a database dump

**Scenario.** A team has a dump but no migrations. The dump may be:

- `pg_dump --schema-only`;
- generated DDL from Oracle (`DBMS_METADATA.GET_DDL`, SQL Developer) or SQL Server (Generate Scripts);
- a catalog-only export a DBA produces.

The goal: restore it into the stand-in, check it, write a reviewable changelog, and commit it, so the project moves to the "migrations in source control" scenario, which the ladder (0034) already handles.

## B1. Replaying the dump through the dialect rules

- A new `DumpCorpus` in schema-inference reads the dump file as a script corpus.
- It generalises dialect-contracts' `ScriptCorpus` (which reads only from a jar) to read a file. It splits on `;` outside strings, dollar quotes and `$$` bodies, using A1's lexer for the splitting.
- It replays through `H2StandIns`/`Statements` with a ledger, exactly as `Replay` does: each statement ran, was rewritten (by which rule), skipped (by which skip) or failed (H2's code).

pg_dump writes things that need **built-in rules**. These go in a new `postgresql/dump-skips.txt` and `dump-rewrites.txt`, used only for dump replay so ordinary applications aren't affected. Each gets a `.case` file as 0034 requires.

| Dump statement | Treatment |
|---|---|
| `SET statement_timeout…`, `SET client_encoding`, `SELECT pg_catalog.set_config('search_path', '', false)` | Skip. The `set_config` with an empty path matters, since it would break later lookups. |
| `ALTER … OWNER TO …`, `GRANT`/`REVOKE`, `ALTER DEFAULT PRIVILEGES`, `CREATE ROLE` | Skip. These would also be dropped by the credential filter. |
| `COMMENT ON …` | H2 supports `COMMENT ON TABLE/COLUMN`. Keep where it compiles; skip others (`ON EXTENSION`). |
| `CREATE EXTENSION` | Skip if the pack covers it (as `uuid-ossp` today, postgresql/skips.txt); otherwise the person decides. |
| `CREATE SEQUENCE … AS bigint …; ALTER SEQUENCE … OWNED BY t.c` | Keep the sequence. `OWNED BY` is skipped, or rewritten to an identity where `DEFAULT nextval` is set. Check against the existing `setval-on-an-identity-column` case. |
| `ALTER TABLE ONLY t ADD CONSTRAINT …` | Rewrite: drop `ONLY` |
| `CREATE TABLE … PARTITION BY` / `ATTACH PARTITION` | Make the parent a plain table and skip the partitions. The ledger names them. |
| `CREATE FUNCTION … LANGUAGE plpgsql`, triggers, rules, policies, `CREATE TYPE … AS ENUM` | Functions and triggers: skipped, listed for a person, to stub in `pack.sql` with `CREATE ALIAS`. Enums: H2 has `ENUM`, so a rewrite with a case. |
| `CREATE INDEX … USING gin/gist`, `CREATE INDEX … WHERE` | Skip the method, or the whole index: not needed to start |
| `COPY … FROM stdin` blocks (when a dump holds data) | Refused unless the table is named for reference data (B3) |

For Oracle and SQL Server dumps, the same shape follows once those dialects exist. Examples to expect: `STORAGE`, `TABLESPACE`, `SEGMENT CREATION`, `GO` separators, `SET ANSI_NULLS`.

## B2. Generating the changelog

| Option | For | Against |
|---|---|---|
| **Liquibase `generate-changelog` run against the restored stand-in, which names itself Postgres** (`Metadata.naming`) | Real changesets, which teams know. Liquibase snapshots through JDBC metadata. | Liquibase then reads **H2's** catalog: types (`CHARACTER VARYING`), identity columns and constraint names may come out H2-shaped, or as Postgres types it maps oddly. It brings a Liquibase dependency into the loop. Unsure how faithful the output is; it needs a trial. |
| **Write ourselves:** a Flyway `V1__baseline.sql`, or `schema.sql`, being the **dump's own DDL after replay**, keeping only statements that ran or were rewritten, in the dump's own dialect (the original text, not H2's) | Faithful to production. It is Postgres SQL, so it runs on the real database and through the dialect rules. The ledger says what was dropped. No new library. | A single baseline file, not fine-grained changesets |

**Recommendation:** write the baseline ourselves.

- **Flyway layout:** `src/main/resources/db/migration/V1__baseline_from_dump.sql`, or a Liquibase `changelog` with one `sqlFile` changeset if the project already uses Liquibase.
- Each statement keeps a header comment naming its place in the dump.
- Statements dropped by dump rules are listed at the top as comments, for review.
- The tool **writes to the build folder**; a person moves it into the source tree and commits it.
- Liquibase `generate-changelog` stays an option for teams that want it, tried in a trial, not built in.

## B3. Reference data

- **Schema only by default.**
- Rows come only for tables a person names, in `testing/airgap-schemas/<system>.data.json` (`{"tables": ["country", "currency"]}`), taken from `COPY`/`INSERT` blocks in a dump that has data.
- Before writing any rows, a **personal-data check** refuses any table with:
  - column names matching a built-in list (`email`, `name`, `first_name`, `phone`, `address`, `dob`, `birth`, `ssn`, `national_id`, `iban`, `card`, `password`, `token`, `secret`, `salt`, `ip`); or
  - values that look like emails, card numbers (Luhn check), or IBANs.

  The table is refused, with the reason named. A person can override one column only by listing it.
- Rows go into `V2__reference_data.sql`.

## B4. Checking the result

1. The restore ledger: every statement of the dump accounted for (ran, rewritten, skipped by which rule, or failed). Strict, as 0033: a failure stops the run unless a person lists it.
2. **Snapshot of the restored stand-in versus the dump's own catalog.** For a pg_dump, restore it into a real Postgres where one can run (`local-postgres-server`, Zonky) and snapshot it, as `-PrecordRealSchemas` does. Otherwise read the DBA's catalog-only export. Differences go to an approved `differences.txt`, as layer 3 does.
3. **Round trip:** replay the generated migrations into a fresh stand-in. Its snapshot must equal the restored stand-in's. This proves the changelog loses nothing the stand-in held.
4. **Dump plus the application's recorded SQL is the strongest check.** Every statement in `sql.jsonl` must compile (A6) against the restored schema. A statement that fails means the dump is stale or incomplete, or a rule is missing, and it is named.

**DBA catalog export.** Ship `tools/catalog-export/postgresql.sql` (and others later): read-only `information_schema`/`pg_catalog` queries that print lines in Snapshot's format. Structure only, with defaults optional and **no rows**. A DBA can run it with psql, read it before running it, and hand over a text file. This also serves A6's score.

## B5. Where the dump may and may not live

| File | Where | Committed? |
|---|---|---|
| A dump with data | Outside the repo, or under `build/`; given by path to the task (`-PairgapDump=/path`) | **Never**. The tool refuses a dump inside the source tree that contains `COPY`/`INSERT` blocks, and says so. |
| A schema-only dump or catalog export | `testing/airgap-schemas/<system>.dump.sql` or `<system>.catalog.txt` | Yes, if the team accepts that schema structure goes into source control (the same warning as A8) |
| Generated migrations | Build folder, then moved by a person | Yes, as the project's migrations |
| Reference rows | `V2__reference_data.sql` | Yes, after the personal-data check |

The replay runs in the inference JVM under the agent in `refuse` mode, so a dump's `CREATE ALIAS`/`COPY … FROM PROGRAM`/`RUNSCRIPT FROM` reaches nothing.

## B6. Steps, decisions and trials for Part B

- **Decision:** "A dump becomes reviewed migrations through the dialect rules, schema-only unless a person names reference tables, and a dump holding data is never committed."
- **Backlog item:** `the-loop-turns-a-database-dump-into-migrations`.

Its steps:

1. `DumpCorpus` and the dump rules, each with a case.
2. The baseline writer and round-trip check.
3. The catalog-export SQL and score.
4. Reference data with the personal-data check.
5. Guide and skill (a new shipped skill, `turn-a-dump-into-migrations`, or a section in make-the-application-start-locally).

**Trials:**

- `pg_dump --schema-only` of a real Postgres after Fineract's changelogs (the dialect-contracts recording machine already does this). Round trip, then compare with `approved/fineract/postgres-schema.txt`.
- The same for petclinic.
- Then combined with petclinic's recorded SQL.

---

# Part C: what the two scenarios share

| Shared piece | Used by A | Used by B |
|---|---|---|
| `Literals` lexer (dialects) | Stripping recorded SQL | Splitting dump files into statements; personal-data and credential filtering |
| Dialect rules, `Statements`, `H2StandIns` (+ `schemaOnce`) | Running the inferred DDL | Replaying the dump |
| Snapshot/Catalog/Keys/Types, **moved from dialect-contracts into `airgap-test-bench/schema-inference/.../snapshot`**, with dialect-contracts depending on it | Scoring the guess | Comparing the restore with the dump's catalog; round trip |
| `CompileCheck` (0033's check) and `h2-compatibility.json` | Guess against recorded SQL | Dump against recorded SQL |
| `testing/airgap-schemas/<system>.*` and the per-system schema-file column in `jdbc-redirects.txt` | The inferred schema | A schema-only dump used directly as the stand-in's schema, before migrations exist |
| Catalog-export SQL (`tools/catalog-export/`) | Truth for scoring | Truth for checking |
| The inference JVM (`InferenceCommand`, fetched and checksummed jars, under the agent) | Inference | Replay and writing |

The two also meet: a **catalog export is rank-1 evidence in Part A**, so a team with a partial export gets an inferred schema that fills the gaps from SQL.

**Overall order:**

1. A1 (recording SQL)
2. A6/0033 check
3. Move Snapshot into `schema-inference`
4. B1–B4 (they need no parser, so they deliver value early)
5. A3–A4 (inference)
6. A2 static sources
7. A5 merge
8. Trials
