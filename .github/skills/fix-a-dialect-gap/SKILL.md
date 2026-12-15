---
name: fix-a-dialect-gap
description: Make H2 take a SQL statement the real database takes, by a rule or a function in a dialect's rules, with a case and the census kept in step. Use when the local loop names code under "airgap's to fix, a dialect rule may be missing", when a statement in what-went-wrong.txt or h2-compatibility.json fails only on H2, or when the function census finds a gap.
---

# Fixing a dialect gap

A dialect gap is SQL the real database takes and H2 rejects through the dialect's rules. The application's own
mistakes (a column that isn't there, a value it was sent built into its SQL) are not gaps: they fail on the real
database too.

## 1. Make sure it is a gap
- Take the statement and H2's message from `build/airgap/local-start/what-went-wrong.txt`, or the statement from
  `h2-compatibility.json` by the caller the console named.
- H2's code says what kind it is: `90022` a function H2 lacks, `42000` or `42001` a syntax error, `42102` or `42122`
  a table or column not found, `23xxx` a constraint, `22xxx` a value.
- A missing table or column, a constraint or a value is almost always the application's. Read the application's
  source at the caller before going on: a `where and`, an alias in a `WHERE`, a table never joined are its bugs.
- If the real database is at hand (the dialect contracts' `RealPostgres`), prepare the statement there: one it takes
  and H2 doesn't is a gap.

## 2. Write the case first
Add `airgap-h2/rules/src/test/resources/cases/<dialect>/<what-it-does>.case`, failing: the smallest `-- given` tables,
the statement in `-- run`, what the rule makes of it in `-- becomes` (or `-- after error <code> becomes` for a rule
that applies only after H2 rejects), and the value the real database gives in `-- gives`. The first lines say what
the database does, what H2 does with its code, and where it was found, without naming the application ("Found in a
real application's queries."). Name it only in the commit message and the backlog's notes.
A case whose answer only the stand-in can give, such as a count of what a real database's installation made, says
`-- stand-in only`, with why on the line below, and the comparison with a real database leaves it out.
See [the Postgres cases](../../../airgap-h2/rules/src/test/resources/cases/postgresql/).

## 3. Fix it in the dialect's rules
In `airgap-h2/rules/src/main/resources/io/github/fiftieshousewife/airgap/dialects/<dialect>/`:

| Gap | Fix |
|---|---|
| A function H2 lacks | A `CREATE ALIAS IF NOT EXISTS` in `pack.sql`, Java 8 source, null in, null out, the real database's answer |
| A function H2 has under another name or form | A rewrite in `rewrites.txt`, `[on <code>]` so it applies only after H2 rejects the statement |
| Syntax H2 reads differently | A rewrite, as narrow as the statements found |
| A statement with no effect on a local database | A line in `skips.txt`, with why |

Each entry gets a comment above it in the same form as the case's first lines. Prefer `[on <code>]`: a rule that
waits for H2's rejection can't change a statement H2 already takes. A rule with no gate fails `RuleReviewTest` until its line is
added to `airgap-h2/rules/src/test/resources/reviewed-ungated-rules/<dialect>.txt`; say in its comment in `rewrites.txt`
why it can't wait for H2's error. Every rule must also change a statement in one of the dialect's cases, or the same test
fails.

## 4. Keep the census in step
Run `./gradlew :airgap-h2:rules:test`. If the gap was on the census's approved list,
`airgap-h2/rules/src/test/resources/census/<dialect>-missing.txt`, the census test now fails: take the line off. If the
function isn't in `<dialect>-functions.txt`, add a line for it, so a later H2 can't lose it unseen.

## 5. Check and record
- `./gradlew :airgap-h2:rules:check :airgap-h2:contracts:test`: a rule must not change an approved ledger unless that change
  is the point. Read `airgap-h2/contracts/build/dialect-contracts/` before `-PapproveDialectContracts`.
- Say in the commit message which application and statement found it, and the version of the database.
- Run the local loop again on the application to see the statement compile.
