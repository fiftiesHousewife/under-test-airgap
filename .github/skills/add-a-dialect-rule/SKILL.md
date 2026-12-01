---
name: add-a-dialect-rule
description: When the airgap agent's local-start loop stands in for a database with H2 and a start fails because H2 rejected a statement the application or its migrations sent, turn that statement into a dialect rule (a pack function, view or type, a rewrite, or a skip a person accepts) in testing/airgap-dialects/<dialect>/, with a contract case that proves it. Use when start.log shows an H2 error (JdbcSQLSyntaxErrorException, "Function ... not found", "Syntax error in SQL statement") under the loop, or when asked to make an application's SQL run on H2.
---

# Adding a dialect rule

Under the [airgap agent](https://github.com/fiftiesHousewife/under-test-airgap)'s local-start loop, H2 stands in for
a database in that database's dialect: the agent's built-in rules for the dialect, then the project's own, in
`testing/airgap-dialects/<dialect>/` (see
[the decision](https://github.com/fiftiesHousewife/under-test-airgap/blob/main/docs/decisions/0034-a-database-gets-the-first-stand-in-on-a-ladder-whose-check-passes-h2-flipped-to-its-dialect-first.md)).
This skill turns one statement H2 rejected into one rule, with a case that proves it, and changes only files in that
folder.

**Never** write a rule that changes what a statement means: a rewrite must leave the statement doing what it did on
the real database, and its case must show that. **Never** skip a statement that could change data or schema in a new
database, unless the person accepts it, by name. **Never** copy data from the application's logs into a case beyond
the names of its tables and columns.

## 1. Find the statement and H2's error

In the loop's `build/airgap/local-start/start.log` (`target/` with Maven), find the first H2 exception:
`org.h2.jdbc.JdbcSQL...Exception: <message>; SQL statement: <statement> [<code>-<version>]`, and, where Liquibase ran
it, the changeset (`Migration failed for changeset <file>::<id>`). Note the statement, the message and the code (the
number before the `-`).

## 2. Choose the rule, the first that fits

| The statement | Rule | Where |
|---|---|---|
| An `UPDATE` or `DELETE` of a table with no rows, or an `INSERT` from a query of tables with no rows | None: already skipped | |
| Calls a function H2 lacks (`Function "x" not found`) | A function: `CREATE ALIAS IF NOT EXISTS X AS $$ <Java method> $$`, or `FOR '<class>.<method>'` | `pack.sql` |
| Reads a catalog table or view H2 lacks (`pg_indexes`) | A view over `INFORMATION_SCHEMA` | `pack.sql` |
| Names a type H2 lacks | `CREATE DOMAIN IF NOT EXISTS <type> AS <H2 type>` | `pack.sql` |
| Is written in a form H2 doesn't accept, with one meaning (`RENAME x TO y` for `RENAME COLUMN x TO y`) | A rewrite: `<regular expression> => <replacement>` | `rewrites.txt` |
| Has a form that is only sometimes wrong for H2 (`= 'true'` beside a boolean column) | A rewrite applied only after H2's error: `[on <code>] <regular expression> => <replacement>` | `rewrites.txt` |
| Needs a feature H2 can't have (PL/pgSQL `DO` blocks, stored procedures) and changes nothing in a new database | Ask the person; if they accept, a skip: `^<the statement's start>` | `skips.txt` |
| Anything else | Stop: say the statement needs the next stand-in (a translation, or the real database) | |

Each statement in `pack.sql` ends with a line holding only `/`. A replacement may use `$1` and `{lower $1}` (the group
lower-cased). Write a comment line, begun `#`, above each rule: what the real database does, and where the statement
came from.

## 3. Write its case first

A `.case` file in `testing/airgap-dialects/<dialect>/cases/`, named for what it proves:

```
# What the rule does, and where the statement came from.
-- given
<the tables the statement needs, each statement ended by a line holding only />
-- run
<the statement, as the application sent it>
-- becomes
<what the rule makes of it, or SKIPPED>
-- then
<a query showing it did what it did on the real database>
-- gives
<the query's first column, one value a line>
```

For a rule applied after an error, write `-- after error <code> becomes`. Add a second case where the rule must not
apply (a text column, for a boolean rule), if there could be one.

## 4. Check, then report

Run the cases, then the loop again. Keep the rule only if every case passes, built-in and the project's, and the loop
gets past the statement. Tell the person, briefly: the statement, the rule, its case, and anything they must decide (a
skip). End with: "Each rule has a case that proves it."
