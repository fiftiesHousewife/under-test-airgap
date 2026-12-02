# Discovering the database an application needs

A design document, for the people who maintain the airgap agent and for teams deciding whether to use it. It states
the problem, the two ways of discovering what an application needs from its database, what each can and can't find,
and how they are combined. How each step is built is in [the schema discovery plan](schema-discovery-plan.md).

## Problem statement

Many old Java applications can't be started on a developer's machine. They reach databases and services that exist
only in shared or production environments, and they fail when those can't be reached. The airgap agent refuses
every such call, so nothing the application does can reach a real system. The
[local-start loop](guides/local-start.md) then starts the application with a stand-in for each system it tried to
reach, until it starts and stays ready.

A database stand-in is only useful if it has the tables the application uses. Where that schema comes from depends on
what the project keeps:

| The project keeps | Where the stand-in's schema comes from | State |
|---|---|---|
| Migrations (Liquibase, Flyway, `schema.sql`) | Running the migrations on the stand-in | Built: H2 in the database's dialect, checked against a real Postgres |
| A dump of the database's structure | Restoring the dump on the stand-in, then making migrations from it | Planned |
| Neither | Working out from the application itself which tables, columns and types it needs | Planned; the subject of this document |

The third case is common in old applications. The schema was created by hand, or by tools no longer in the project,
and lives only in the databases the application reaches. Nobody on the team may know all of it. The question is how
to find out, from the application alone, enough of the schema for it to start and run locally.

## Conformance levels

A stand-in is an approximation of the database it stands in for, so how close it comes is measured, not assumed. Like
ODBC's conformance levels and a JDBC driver's compatibility kit, each dialect's stand-in is held to levels, each
checked by the build:

| Level | The stand-in | Checked by |
|---|---|---|
| 1. Migrations run | Runs every migration of a known corpus, through the dialect's rules, and records what each rule did to each statement | Replaying the corpus into the stand-in, against an approved ledger of each change and each rule that fired |
| 2. Statements compile | Accepts every statement the application is known to send | Preparing each recorded statement on the stand-in (decision 0033's check) |
| 3. Schemas match | Is left with the schema and seeded rows the real database is left with | Comparing the stand-in's catalog and rows with a recording made once from the real database, against an approved list of differences |
| 4. Behaviours match | Answers the application's behaviours as the real database does | Running the behaviour suite on both (to be built) |

Each level's approved file is the stand-in's conformance report for that corpus: what differs, stated, and held. A
rule that fixes a difference shows as lines gone from it; a rule that breaks something shows as lines added. Only
recording a schema needs the real database; every other check runs on Java alone.

## Where Postgres stands

Postgres is the first dialect. H2 stands in for it, flipped to its dialect: the connection names itself Postgres, so
tools write Postgres's SQL; a pack adds the functions and views H2 lacks; rewrites cover what H2 writes differently;
statements that can change nothing in a new database are skipped; and each constraint H2 names itself gets the name
Postgres would give it.

| Corpus | Level 1 | Level 3 |
|---|---|---|
| Apache Fineract's tenant changelogs, about 2,400 Liquibase changesets | All run: 2,135 executed, 36 marked ran by their own preconditions; about 165 statements changed or skipped by rules | 70 lines of difference from a real Postgres 17, each approved and explained |
| Quartz's Postgres schema | Runs with no rule | No difference |
| Spring Batch's Postgres schema | Runs with no rule | No difference |

Fineract's remaining differences, in kind: indexes H2 makes for every foreign key, so changesets that create an index
"if none exists on these columns" are marked ran (harmless); four preconditions that look for sequences behind
identity columns; Postgres's large-object `oid` columns made integers, and `TIME` keeping whole seconds (both change
what can be stored); one name over 63 characters, which Postgres cuts; and H2's catalog showing an old column name
after a rename. Three applications start and stay ready on the stand-in with nothing refused: Fineract, Spring
Petclinic and JHipster's sample, moved to Postgres.

Level 2 waits on recording SQL, now built: the agent records each distinct statement an application sends, its values
removed, under the local-start loop and in test runs that ask for it, each column it reads by name from the results
with the getter it reads it by, and the setter each value bound to a placeholder is bound by, never the value.

## First trial of discovery

Books-Management-System (Spring MVC, JdbcTemplate, MySQL) keeps no schema; its author's dump was removed and kept as
the answer. Started under the agent on an empty H2 standing in for MySQL, every route called from outside, then in
rounds, a script standing in for the inference then not yet built (tables from what was recorded, a seed row each,
start again), it settled after seven rounds:

| | Found |
|---|---|
| Tables | 5 of 6; the sixth is named by no code |
| Columns | 29 of 31; both missed are the unused table's |
| Types, by family | 28 of 29; the one wrong was only ever compared to a bound value |
| Columns invented | none |

Its statements alone named 7 of the columns: it reads with `SELECT *` and inserts by position. The columns it reads
by name from its results named nearly all the rest. The rounds also found a behaviour to stand in for (MySQL lets an
application scroll back through results; H2 didn't) and a fault in the agent (its credential filter dropped a
statement comparing a `password` column to a bound value, hiding a table).

The agent's own inference was then built from what those rounds taught (see the schema discovery plan), and the
rounds run again with it in the script's place, the agent now also recording the setter each bound value is set by:

| | Script | The agent's inference |
|---|---|---|
| Tables | 5 of 6 | 5 of 6 |
| Columns | 29 of 31 | 29 of 31 |
| Types, by family | 28 of 29 | 29 of 29 |
| Columns invented | none | none |
| Keys | | 2 of 5 on the tables found, none wrong |

The setters settled the column the script got wrong: it is bound with an `Integer` by `setObject`, as Spring binds
numbers. The rounds changed two rules: text bound to a column is weak evidence, since databases convert it (the
application writes dates as text), and the key is written first, since it inserts by position. They also showed that
an empty table hides the columns read only from its rows: the trial seeds one row a table, and the loop will need to
as well.

The loop now does this itself. A system with `"schema": "infer"` has its schema inferred after each start, written
with a made-up row a table to the loop's folder, and made by the stand-in from the next start; an `exercise` the
project names (here, a script calling every page) runs once each start is ready, since this application sends its SQL
only when used. On the same application, with no rows of the trial's, it finished after seven starts with 5 of 6
tables, 28 of 31 columns and every type found right; the one more column missed is read only after a login, which the
made-up rows can't match.

Each inferred schema is now checked as well: every statement recorded is prepared on a new H2 in the database's dialect
against it, a column H2 says is missing is added, and the verdict, statement by statement, is written for a reviewer.
On this application all 14 statements compiled at every start: the inference had placed every column they name.

## What has to be found

For each database the application reaches:

* the tables it reads and writes, and the schemas they are in;
* each table's columns, with a type close enough for the application's statements to be accepted;
* primary keys and sequences, which the application relies on to insert rows;
* the unique constraints and foreign keys some statements depend on (an `ON CONFLICT` clause, for example);
* which statements it sends, so the guess can be checked against them.

Indexes, check constraints, triggers, grants and storage settings are not needed to start an application, and are
not looked for.

Rows are not looked for either. Some applications need reference data before they work (Fineract needs a row for each
tenant), which a person supplies. That is outside this document.

## Constraints

* **No data is collected.** What is discovered is structure: names and types. Values in statements are removed before
  anything is written, and values bound to statements are never read.
* **Nothing is sent anywhere.** Discovery runs on the developer's machine, under the agent, with every call to another
  machine refused.
* **It runs where the application does,** including locked-down Windows machines with no Docker and no database
  server: Java only.
* **Every guess can be reviewed.** The result is a file a person reads, with the evidence for each table and column,
  and the columns whose type couldn't be told marked for a person to choose.

## Approach 1: static analysis

Reading the application's code and resources without running it.

### What it reads

| Source | What it gives |
|---|---|
| JPA entities (annotations, `orm.xml`, `hbm.xml`) | Tables, columns, Java types, keys, sequences, relationships |
| MyBatis and iBATIS mapper files | Statements, and column types where the mapper names them |
| Spring Data native queries, named native queries | Statements |
| jOOQ's generated classes | Close to the whole schema, where the project generated them |
| SQL scripts in test resources | Often a test database's schema, in another dialect |
| String constants in compiled classes | Statements written in the code |

### Strengths

* The application doesn't have to start. Discovery works on applications that can't run at all yet, which are the ones
  that need it most.
* It sees every code path, including those no start or test reaches.
* It needs no running environment, no test data, and no time beyond reading the files.
* It handles no values at all, so there is nothing to remove.
* ORM mappings carry the information statements don't: declared types, lengths, nullability and keys.

### Weaknesses

* **It misses SQL built while the application runs.** A statement put together from pieces, or with a table name
  chosen at run time, can't be read from the code as a whole. Only its fixed parts can.
* **It misses SQL the frameworks generate.** Hibernate writes its SQL from the mappings, the naming strategy and the
  database dialect in use. Reading the annotations gives the mapping, but not the exact table and column names
  Hibernate will use unless the naming strategy is worked out too.
* **It misses SQL kept outside the code:** in configuration, in files loaded at run time, or in the database itself.
  Fineract keeps the SQL of its reports in a table.
* **It finds dead code.** Statements in code that never runs are evidence for tables that may no longer exist.
* **Each framework needs its own reader.** Hibernate annotations, XML mappings, MyBatis, Spring Data and jOOQ each
  store their information differently, and each has versions.
* **Types are often missing.** A statement in a string says which columns exist, but rarely what type they are.

## Approach 2: JVM instrumentation

Recording the statements the application sends, as it runs, with the agent's hooks on the JDBC classes every Java
database library sends its SQL through.

### What it records

| Recorded | What it gives |
|---|---|
| Each statement's text, with values replaced by `?` | The tables and columns it uses, exactly as sent |
| The code that sent it, and the library it went through (Hibernate, JdbcTemplate, MyBatis, Liquibase) | Where the evidence comes from; which statements are the application's own |
| The type of each value bound (`setLong`, `setTimestamp`), never the value | Column types |
| The database's rejections of statements on the stand-in | Which table or column is missing |

### Strengths

* **It sees SQL built at run time,** whatever built it: string concatenation, ORM-generated SQL, SQL read from
  configuration or from the database.
* **It needs no reader per framework.** Every library ends in JDBC, so one hook covers them all, including ones not
  yet seen.
* **It records what actually runs,** with the names Hibernate's naming strategy actually produced.
* **It names the code behind each statement,** as the agent's report names the code behind each refused call.
* **It uses what the agent already does:** hooks added to classes as they load, on every supported JDK.

### Weaknesses

* **It sees only what runs.** Statements on code paths the start or the tests never reach are not recorded. How much
  of the schema is found depends on how much of the application is exercised.
* **The application has to run, and it stops at the first missing table.** An application that can't start without
  its tables never reaches the statements it would send after. This is handled in rounds: record until the first
  failure, add what is missing, start again. Each round costs a start.
* **Statements carry values,** which must be removed before anything is written. This needs a lexer per dialect, and a
  statement it can't read is dropped rather than kept with its values. Statements that carry credentials (`CREATE USER
  ... IDENTIFIED BY`) are dropped whole.
* **It adds work to every statement the application sends.** Repeated statements are recognised and skipped quickly,
  but the cost needs measuring.
* **The agent has to be attached,** on a JDK it supports (Java 8 and later).
* **Under the agent, statements to the real database are never sent,** so a test run in `refuse` mode records only
  what reaches databases that are allowed or stood in for.

## Comparison

| | Static analysis | JVM instrumentation |
|---|---|---|
| Application must start | No | Yes, in rounds |
| SQL built at run time | Missed | Recorded |
| ORM-generated SQL | Inferred from mappings | Recorded as sent |
| Code paths never run | Found, dead code included | Missed |
| Column types | From mappings; rarely from SQL | From the types of values bound |
| Keys and nullability | From mappings | Inferred from how statements use columns |
| Values handled | None | Removed before writing |
| Work per framework | A reader each | None |
| Cost | Reading files | A small cost per statement, and several starts |

Neither approach is enough alone. Static analysis can't see what is decided at run time; instrumentation can't see
what doesn't run.

## How they are combined

The two are combined as evidence, each piece ranked by how much it can be trusted:

1. A real database's catalog, where someone has one (a dump, or a catalog-only export a DBA produces).
2. What the application's own tools say of its schema: the DDL Hibernate writes when asked, and DDL the application
   itself sends.
3. Mappings read statically: JPA annotations, mapper files, test scripts.
4. Statements recorded at run time.
5. The types of values bound to recorded statements.
6. Statements found statically but never seen at run time.
7. Names alone (`*_id` is probably a number), always marked for a person.

Where evidence disagrees, the higher rank wins. Within a rank, a type is widened (an integer seen as a bigint
elsewhere becomes a bigint); where the kinds disagree, the column is made text and marked for a person.

One technique sits between the two approaches. JPA can be asked to write the DDL for its own mappings when the
application starts. This uses the application's own mapping and naming, as instrumentation does, but needs only the
start to reach the point where the ORM is set up, not the statements that come after.

The discovery then runs in rounds:

1. Before the first start, static analysis and the mappings give a first schema.
2. The application starts on a stand-in with that schema, under the agent, which records each statement.
3. If a statement is rejected for a missing table or column, the statement itself says what is missing. Every
   recorded statement is checked against the schema on a fresh stand-in, and what they need is added, until nothing
   new is missing.
4. The application starts again, until it starts and stays ready, or a round adds nothing.

The application's own tests, run under the agent with recording turned on, are a second source of statements, often
covering much more of the application than a start does.

## Checking the result

* **Every recorded statement must be accepted** by the stand-in with the inferred schema. One that isn't is named,
  with the database's reason.
* **Where the real schema is known,** the guess is scored against it: tables and columns found, found wrongly, and
  missed, and types that agree. This is how the approach is tested: on applications whose migrations are known, with
  the migrations removed, the guess is scored against what the migrations build.

## The end state: migrations, and the real database

Stand-ins are a bridge, not the destination. The best way for a team to run its application locally is to own its
schema properly: migrations in source control (Liquibase or Flyway), and tests and local starts against the real
database, through Testcontainers where Docker is allowed or a locally installed server where it isn't. A stand-in in
H2 is always an approximation; the approved differences from a real Postgres show where.

The work this document describes is the first step of a cycle:

1. **Stand in for the database.** The application starts on a developer's machine, on H2 in its database's dialect,
   with its schema from migrations, a dump, or the discovery described here.
2. **Draw out its behaviour.** With the application running, what it does is recorded and described: the statements
   it sends, the answers it gives, the features a person can exercise.
3. **Hold that behaviour in tests.** A large suite of tests, written against the running application, fixes what it
   does today, so a change that alters it is seen. Its other purpose is to flush out edge cases: run on the stand-in
   and on the real database, every difference is one (an H2 quirk a rule fixes, a behaviour the stand-in can't have,
   a schema guess to correct). Its behaviours come from the application's interface description where it has one
   (requests generated for every endpoint, with boundary values, nulls and each enum's values), from recorded
   sessions, from its existing tests, and from behaviours written from its code; each is checked by approving what
   the first run answered, so the suite is large without each answer written by hand. Every run also records the
   SQL the application sends, so a wider suite finds more of the schema.
4. **Move to the real database.** The schema becomes Liquibase or Flyway migrations in the database's own dialect,
   and the application and its tests run against the real database locally. The suite from step 3 is what makes
   the move safe: the behaviour that passed on the stand-in must pass on the real database.

Every path here is meant to lead to step 4. An inferred schema, or a dump restored on a stand-in, is written as
reviewable DDL in the database's own dialect, which is the first migration. The migration path offered at the end
takes a team from that to a Liquibase or Flyway project with its tests run on the real database, so it can cut over
and stop relying on stand-ins for its database.

## Open questions

* Whether H2 is the best engine to stand in with. DuckDB parses with Postgres's own grammar but carries native code;
  HSQLDB has modes for several databases; Derby has none; pglite4j runs real Postgres, compiled to WebAssembly, in a
  pure-Java runtime, which would close the gaps at their root, though it is experimental and single-user. The
  conformance checks run on any engine, so each can be measured on the same corpora (decision 0036).

* How much of a real application's schema a start and its tests reach, which only trials will show.
* Whether the loop's stand-ins may serve the application's test runs, which would let tests record statements they
  can't send today.
* Whether names alone should be used as evidence at all.
* How confidential a team considers its schema's structure, since the result is committed to source control.

## Related work

Recovering a database's structure from the SQL an application sends goes back to Petit and others (ER 1994), and to
Cleve, Hainaut, Noughi and colleagues at Namur, who captured SQL as programs ran to recover implicit foreign keys and
how data is handled (WCRE 2008; J. Data Semantics 2011). Their aim was understanding a database that exists; this
project builds one that doesn't, with no access to the original and no data. Monitoring agents (OpenTelemetry,
Datadog) and database tools (pg_stat_statements, pt-query-digest) record SQL with its values removed, as this project
does, but to monitor, not to infer. Commercial service virtualisation (Broadcom DevTest, Parasoft, IBM) stands in for
a database by replaying recorded answers, supports few writes or none, and needs the real database to record; this
project runs a real engine on an inferred schema. Making one engine accept another's SQL has precedents in H2's and
HSQLDB's modes, jOOQ's parsing connection, Babelfish, Datometry Hyper-Q, Spanner's PGAdapter and Postgres compiled to
WebAssembly (PGlite, pglite4j). The conformance levels draw on ODBC's, on sqllogictest, and on work showing integrity
constraints behave differently across databases (McMinn and others, TOSEM 2015). Sources, and what the research
found new, are in [the prior-art research](prior-art-research.md).

## Related

* [The schema discovery plan](schema-discovery-plan.md): the steps, classes and trials.
* [The database stand-in plan](database-stand-in-plan.md): stand-ins for databases whose schema is known.
* [H2 stands in for a database only if every SQL statement the application is known to send compiles in H2](decisions/0033-h2-stands-in-for-a-database-only-if-every-sql-statement-the-application-is-known-to-send-compiles-in-h2.md)
* [Refused calls fail as an unplugged machine would, never with made-up success](decisions/0003-refused-calls-fail-as-an-unplugged-machine-would-never-with-made-up-success.md):
  why a missing table is never answered with an empty result.
