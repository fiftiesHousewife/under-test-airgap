# What H2 does in each database's dialect

Under the local-start loop, a system whose approach is `h2-in-dialect` is stood in for by H2 in memory, in the dialect of the database its address names. This page says what those rules are, rule by rule, for each dialect
built in, and what it still can't do. Why H2 comes first is in
[A database gets the first stand-in on a ladder whose check passes, H2 flipped to its dialect first](decisions/0034-a-database-gets-the-first-stand-in-on-a-ladder-whose-check-passes-h2-flipped-to-its-dialect-first.md).

The rules are data, in the `dialects` module's resources, one folder for each dialect
(`airgap-h2/rules/src/main/resources/io/github/fiftieshousewife/airgap/dialects/<dialect>/`), each rule with a comment
saying why it's there. A project adds its own in `testing/airgap-dialects/<dialect>/`, in the same files, run after
the built-in ones; the add-a-dialect-rule skill says how, with a case that proves each.

## What no rule may hold

The statement check runs H2 without the agent, so no statement a project's rules, a schema file or the check itself
gives a stand-in may run code, read or write files, or reach a URL: RUNSCRIPT, linked tables, FILE_READ, FILE_WRITE,
CSVREAD, CSVWRITE, SCRIPT ... TO, BACKUP TO, a trigger or aggregate of Java, an engine, a JNDI name, an INIT= setting.
A function may be made of a class's method (CREATE ALIAS ... FOR 'class.method'), but not of the JDK's ways to start
programs, load code or reach files and the network (java.lang.Runtime, reflection, java.io, java.net and the like). A
function written as Java source (CREATE ALIAS ... AS) is refused in a schema file and in a statement checked, but
allowed in a project's own pack, which it writes with a case. A rule that holds any other is refused when it is read,
naming its file; a statement the check is given is written as refused, with why.

## How a connection becomes H2

1. **Which dialect.** The loop reads it from the system's addresses: a `jdbc:postgresql:` URL or port 5432 is
   `postgresql`; `jdbc:mysql:`, `jdbc:mariadb:` or port 3306 is `mysql`. Any other address stops the loop before the
   first start, saying H2 can't stand in for it yet.
2. **Where connections go.** The loop writes each of the system's host-and-port addresses to `jdbc-redirects.txt`
   with the dialect and the schema file, if any, and `stubs=<file>` where it has procedure stubs. The agent's JDBC
   hook sends any connection to one of them to H2 in memory, at the dialect's URL, however the application built its
   URL. A component written for testing writes `database=<system>`, so every connection goes to the one database its
   changelog made, and `stubs=classpath:airgap/<system>/stubs.txt`, read through the application's class loader
   ([Under the local-start loop, a JDBC connection to a system's host goes to its stand-in, however the URL was built](decisions/0032-under-the-local-start-loop-a-jdbc-connection-to-a-systems-host-goes-to-its-stand-in-however-the-url-was-built.md)).
3. **What H2 is told it is** (`dialect.properties`): H2's own mode and settings in its URL, the product name the
   connection gives (so Liquibase and the like write that database's SQL), whether it names constraints as the
   database does, and whether results can always be scrolled back.
4. **What's made first.** On each new database: the dialect's pack (`pack.sql`), then the project's, then the
   system's schema, kept or inferred.
5. **Every statement on the way in** passes through, in order:
   - **skips** (`skips.txt`): a statement matching one does nothing;
   - **no-ops**, in every dialect: an `UPDATE` or `DELETE` of a table with no rows is skipped, and an
     `INSERT ... SELECT` whose result is surely empty is skipped once H2 has rejected it, as a migration's backfill of
     a new database changes nothing;
   - **rewrites** (`rewrites.txt`): a regular expression and its replacement; one marked `[on <H2 error code>]` is
     tried only after H2 rejects the statement with that error, and the statement is run again as rewritten; one
     marked `[repeat]` is applied until the statement stops changing, at most ten times, for a form that can nest
     or repeat in one statement;
   - H2 itself.
6. **Afterwards,** for a dialect that names constraints, each constraint H2 named itself is renamed as the database
   would have named it.

Every statement, and what was done to it, is in the agent's SQL record, and every statement the loop recorded is
checked against the schema in a new H2 made the same way, with the verdict in `h2-compatibility.json`
([H2 stands in for a database only if every SQL statement the application is known to send compiles in H2](decisions/0033-h2-stands-in-for-a-database-only-if-every-sql-statement-the-application-is-known-to-send-compiles-in-h2.md)).

## Postgres (`postgresql`)

**H2's settings:**

| Setting | Why |
|---|---|
| `MODE=PostgreSQL` | Postgres's syntax and behaviour where H2 has them |
| `DATABASE_TO_LOWER=TRUE` | Unquoted names fold to lower case, as Postgres folds them |
| `DEFAULT_NULL_ORDERING=HIGH` | Nulls sort last ascending, as in Postgres |
| `NON_KEYWORDS=VALUE,KEY,YEAR,MONTH,DAY,HOUR,MINUTE,SECOND` | Postgres lets columns have these names; H2 would read them as keywords |
| `SCHEMA_SEARCH_PATH=public,pg_catalog` | Queries of `pg_class`, `pg_attribute`, `pg_index` and the rest, such as Liquibase's, find H2's own |
| product `PostgreSQL`, version 16.0 | Tools write Postgres's SQL, and those that check a version find one recent enough |
| names constraints | A constraint given no name is renamed `<table>_pkey`, `<table>_<columns>_key` or `<table>_<columns>_fkey`, cut to 63 characters as Postgres cuts them, so a migration that later drops it by that name finds it |

**The pack:** `setval` (on a sequence, or on an identity column through its `<table>_<column>_seq` name);
`uuid_generate_v4`; the views `pg_indexes` and `pg_settings`, empty of what H2 can't say; `initcap`, `strpos`,
`reverse`, `split_part`, `md5`, `div`, `clock_timestamp`, `date_part` and `make_date`; the advisory locks
`pg_advisory_lock`, `pg_try_advisory_lock` and `pg_advisory_unlock`, which always succeed, as one application holds
the database; and `AIRGAP_DATE`, `AIRGAP_JSON_ELEMENTS` and `AIRGAP_JSON_TEXT`, which the rewrites below send
`date(x)`, a `LATERAL` join over a JSON array and `->>` to.

**Rewrites:**

| Postgres writes | H2 is sent | When |
|---|---|---|
| `ALTER TABLE t RENAME a TO b` | `... RENAME COLUMN a TO b` | Always |
| `CREATE INDEX CONCURRENTLY` | `CREATE INDEX` | Always: a new local database has no load to avoid |
| `cast(a as date) - cast(b as date)`, a number of days | `DATEDIFF(DAY, CAST(b AS DATE), CAST(a AS DATE))` | Always: H2 makes an interval, mostly with no error; only casts with no brackets inside them |
| `= 'true'` beside a boolean | `= true` | After error 90110 |
| `nextval('SEQ')` | `nextval('seq')` | After error 90036 |
| `INTERVAL '1 day'` | `INTERVAL '1' day` | After error 22007 |
| An index on `LOWER(col)` or `UPPER(col)` | An invisible generated column holding it, and the index on that | Always |
| `SET [LOCAL] search_path TO s` | `SET SCHEMA s` | A single unquoted schema only |
| `date(x)` | `AIRGAP_DATE(x)` | After error 90022 |
| `CROSS JOIN LATERAL json_array_elements(t.c) e` | A join to `AIRGAP_JSON_ELEMENTS`, each element beside the array it came from | After error 42102, repeated for each such join |
| `c ->> 'key'` | `AIRGAP_JSON_TEXT(c, 'key')` | Always; a name or column before it, a string or parameter after |
| `statement_timestamp()`, `transaction_timestamp()` | `CURRENT_TIMESTAMP` | After error 90022 |

**Skips:** `CREATE EXTENSION IF NOT EXISTS "uuid-ossp"`, whose function is in the pack.

## MySQL and MariaDB (`mysql`)

| Setting | Why |
|---|---|
| `MODE=MySQL` | MySQL's syntax and behaviour where H2 has them |
| `DATABASE_TO_LOWER=TRUE` | Names fold to lower case, as MySQL's do on most systems |
| product `MySQL` | Tools write MySQL's SQL |
| results always scrollable | MySQL's driver reads each result whole, so applications move back through results they made forward-only; H2 would reject that |

**The pack:** functions H2 lacks that the function census found in old applications' SQL: `UTC_TIMESTAMP`,
`DATE_FORMAT`, `WEEKDAY`, `TO_DAYS`, `SEC_TO_TIME`, `TIME_TO_SEC`, `SUBSTRING_INDEX`, `REVERSE`, `FIND_IN_SET`,
`FIELD`, `ELT`, `ORD`, `MD5`, `SHA1`, `SHA2` and `ISNULL`, and `AIRGAP_DATE_ADD`, which the date rewrites below send
their date, amount and unit to.

**Rewrites:**

| MySQL writes | H2 is sent | When |
|---|---|---|
| `IF(condition, then, else)` | `CASEWHEN(...)`, which reads a null condition as false, as MySQL does | after H2 rejects `IF` (42001) |
| `SYSDATE()` | `LOCALTIMESTAMP(0)` | always |
| `DATE_ADD`, `DATE_SUB`, `ADDDATE`, `SUBDATE`, with an `INTERVAL` or, for `ADDDATE` and `SUBDATE`, a number of days | the pack's `AIRGAP_DATE_ADD` | always; only a date with no commas in it, or one call such as `NOW()` |
| `INTERVAL 7 DAY` | the number as a string, as H2 wants it | always |
| `DATEDIFF(later, earlier)` | H2's `DATEDIFF` with the unit first and the dates the other way round | always; only dates with no commas in them, or one call each |
| `MID`, `POW` | `SUBSTRING`, `POWER` | after H2 says the function is unknown (90022) |
| `RLIKE` | `REGEXP` | always |
| `CONNECTION_ID()` | `SESSION_ID()` | always |
| `CAST(x AS UNSIGNED)`, `CONVERT(x, UNSIGNED)`, `UNSIGNED INT` | `BIGINT` in its place | always |
| `CONVERT(x USING utf8mb4)` | `(x)`: H2 holds all text alike | always |
| `a <=> b` | `a IS NOT DISTINCT FROM b`; only a name, number, string, `NULL` or parameter on each side | always |
| `SELECT STRAIGHT_JOIN`, `STRAIGHT_JOIN` | `SELECT`, `JOIN`: H2 finds the same rows whatever the order | always |

No skips.

## Oracle (`oracle`)

The first of the dialects [the conformance plan](conformance-layer-plan.md) adds; what it can claim is measured against
a real Oracle there.

| Setting | Why |
|---|---|
| `MODE=Oracle` | Oracle's syntax and behaviour where H2 has them: `DUAL`, `ROWNUM`, a sequence's `NEXTVAL`, `NVL`, `DECODE`, `MINUS`, `''` as NULL, `DATE` with its time |
| `DEFAULT_NULL_ORDERING=HIGH` | Nulls sort last ascending, as in Oracle |
| `SCHEMA_SEARCH_PATH=PUBLIC` | The pack's functions and views, made in `PUBLIC`, are still found once `ALTER SESSION SET CURRENT_SCHEMA` has changed the connection's schema |
| product `Oracle`, version 19.0 | Tools write Oracle's SQL, and those that write it by version (Hibernate, `OFFSET ... FETCH` from 12 on) write 19c's |

Unquoted names are upper-cased, as Oracle folds them, which is H2's own default. Oracle names a constraint it is given
no name for `SYS_C<number>`, which no migration can know, so constraints aren't renamed.

**The pack:** `TO_NUMBER` of text written as a plain number, or with a format's group separators, currency sign and
`MI` or `PR` sign, `TO_NCHAR` as the text it is given, and `MONTHS_BETWEEN` as Oracle counts it (whole months on
the same day or both last days, otherwise the rest as a fraction of 31 days), each a number with no trailing zeros, as
Oracle's NUMBER holds it, and each a method of a class naming only
`java.base` types, since H2 makes functions of the bootstrap class path's classes only so.

**Rewrites:** `SEGMENT CREATION IMMEDIATE` or `DEFERRED` is left out: it only says when Oracle allocates a table's
storage. A constraint's `DEFERRABLE`, `NOT DEFERRABLE` and `INITIALLY DEFERRED` or `IMMEDIATE` are left out too: H2
can't defer a check to commit, so it checks each statement, and an application that inserts a row before the row it
refers to, in one transaction, is refused where Oracle would accept it. `INTEGER`, `INT` and `SMALLINT` become
`NUMBER(38)`, as Oracle reads them: H2 makes them 32 bits, which refuses a time in milliseconds that Oracle keeps.
`LONG` and `LONG RAW`, as a column's type, become `CLOB` and `BLOB`: they are Oracle's old long text and binary, and
H2 reads `LONG` as a 64-bit number. `CREATE USER` becomes `CREATE SCHEMA`, as Oracle's users are its schemas; H2
would make a login with no schema. A string in Oracle's alternative quoting, `q'[it's]'` with any delimiter, becomes an
ordinary one, `'it''s'`, before any rule runs, since H2 reads only the ordinary form. After H2 rejects a statement: `ROUND` of a
date, to a day or the unit its format names, goes to the pack's `AIRGAP_ROUND_DATE`, as H2's `ROUND` takes no date;
`UID` becomes a fixed number, the stand-in's one user's; `SYS_CONTEXT('USERENV', 'CURRENT_SCHEMA')` becomes H2's
`CURRENT_SCHEMA`, which follows `ALTER SESSION SET CURRENT_SCHEMA`, and any other `SYS_CONTEXT` goes to the pack's
`AIRGAP_SYS_CONTEXT`; and `ROWID` becomes H2's own row address, `_ROWID_`.
`CONNECT BY LEVEL <= n`, or `ROWNUM < n`, from `DUAL` takes its rows from H2's `SYSTEM_RANGE`. A hierarchical
query over one table, `START WITH` its roots and `CONNECT BY PRIOR` the parent's key equal to the child's reference,
becomes a recursive `WITH` that numbers each row's `LEVEL`: only the whole statement, with no `WHERE`, and the rows
come in no hierarchical order, so `ORDER SIBLINGS BY` and `SYS_CONNECT_BY_PATH` still fail.
An outer join written Oracle's old way, `(+)` after a column, becomes a `LEFT JOIN`, or a `RIGHT JOIN` when the first
table is marked: two tables in `FROM`, each with an alias, and one condition marked. `MAX` or `MIN` `KEEP (DENSE_RANK
FIRST` or `LAST ORDER BY` one key`)` becomes the first of H2's `ARRAY_AGG` of the values in that order.

**Measured on H2's Oracle mode, before any rule** (the probes): `LIMIT`, `(+)` joins and `CONNECT BY` are refused,
and `LONG` is read as `BIGINT`, not as text. `LONG`, `(+)` joins and the common forms of `CONNECT BY` have their
rules; `LIMIT` still needs one.

## SQL Server (`sqlserver`)

| Setting | Why |
|---|---|
| `MODE=MSSQLServer` | SQL Server's syntax where H2 has it: `TOP`, brackets, `IDENTITY` and `SCOPE_IDENTITY()`, `+` on text, `ISNULL`, `LEN`, `CHARINDEX`, `WITH (NOLOCK)`, `OFFSET ... FETCH` |
| `CASE_INSENSITIVE_IDENTIFIERS=TRUE`, `IGNORECASE=TRUE` | Names and text compared without regard to case, as SQL Server's usual collation compares them: without it, H2 reads `[books]` as a quoted name `books` can't find |
| product `Microsoft SQL Server`, version 15.0 | Tools write SQL Server's SQL, 2019's |

**Rewrites:** `dbo.` and `[dbo].` are written out, so `dbo.t` and `t` are one table, as they are on SQL Server; the
storage a table or index is put in (`ON [PRIMARY]`, `TEXTIMAGE_ON`), `WITH (NO)CHECK` on a constraint added, and
`CLUSTERED` or `NONCLUSTERED` are left out; so are an index's options, but never when they hold
`IGNORE_DUP_KEY = ON`, which changes what an insert does; a type's name in brackets after a column's is unbracketed;
and a comma after a table's last column is left out. `DATEPART(year, d)` and the other parts named in full become
H2's `EXTRACT(year FROM d)`; `STUFF` becomes H2's `INSERT`, which differs only for a start past the text's end (SQL
Server answers NULL, H2 the text unchanged).

**Measured on H2's SQL Server mode, before any rule** (the probes): `LIMIT` and `CONVERT` with a style are refused,
each needing a rule still; so are `DATEPART`'s abbreviated parts.

## Sybase ASE (`sybase`)

H2 has no Sybase mode, so this dialect starts from its MSSQLServer mode, SQL Server's T-SQL having begun as Sybase's.
Nothing about it can be compared with a real Sybase yet (see [the conformance plan](conformance-layer-plan.md)), so
each rule cites where it was found.

| Setting | Why |
|---|---|
| `MODE=MSSQLServer` | The nearest of H2's modes |
| No case-insensitive settings | ASE's default sort order (binary) compares names and text by their case |
| product `Adaptive Server Enterprise`, version 16.0 | The name Hibernate matches, and the release its Sybase dialect needs |

Double quotes make a string in its lexer, `quoted_identifier` being off by default. The loop knows Sybase only by its
URLs (`jdbc:sybase:Tds:`, `jdbc:jtds:sybase:`), port 5000 being too common to tell it by.

**Rewrites:** `CLUSTERED` and `NONCLUSTERED` are left out, and a comma after a table's last column. Spring Batch's
Sybase schema runs with none; Quartz's with both.

## What no dialect does yet

* **Stored procedures and functions** written in the database's own language (PL/pgSQL, MySQL's procedures) aren't
  run, and a call to one fails. Stubbing them, with the rows each call returns given by a person, is planned in
  [stubbing stored procedures](stored-procedure-stubs-plan.md).
* **Triggers, rules and row-level policies** aren't made, so what they would do on the real database doesn't happen.
* **Syntax H2 lacks** fails until a rule is added for it, and the check names each such statement. Postgres's
  `LATERAL` join has a rule only for `CROSS JOIN LATERAL json_array_elements(...)`.
* **Differences that raise no error:** collation and case-sensitivity of comparisons, timestamp precision and time
  zones, integer division, the order of rows a query doesn't sort, and text compared with trailing spaces. These are
  what the behaviour replay on a real database is for (see the local-start guide).
* **Comparison with the real databases:** how each claim this page makes for Oracle, SQL Server and Sybase is to be
  compared with the real database is in [the conformance layer plan](conformance-layer-plan.md).
* **jOOQ's translation.** A dialect can name a `translating` dialect, and then each statement is read by jOOQ's parser
  from the application's class path and written as H2's. No built-in dialect uses it yet.
