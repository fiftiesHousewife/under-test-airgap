# The explorer's reach: where it stands and the next fixes

The plan for raising how many routes the local-start explorer brings to a 2xx on the three trial applications:
Apache Fineract, prison-api and the JHipster Gradle sample. It is written so a fresh session can start from it. It
holds:

- the numbers each application reaches now;
- how the explore flow is meant to work, end to end;
- the fixes, ranked by the routes each is expected to bring to a 2xx;
- the way of working: fast tests first, then the application kept running, then a real run;
- where each run's results are kept, so they can become test fixtures;
- what the recordings show about speed, and the plan to make runs and the build faster;
- the housekeeping waiting: PMD's advice, package privacy and stale dependencies.

The design behind the explorer's data is in [the plan for the explorer's data from SQL](explorer-data-from-sql-plan.md),
and the API work in [the API end-to-end plan](api-end-to-end-plan.md).

## Where it stands

| Application | Routes | With a 2xx | Run | How the run ended |
|---|---|---|---|---|
| Fineract | 941 | 478 (51%) | 24 | 836 generated tests ran: 1 failed, 72 skipped |
| prison-api | 301 | 203 (67%) | 23 | Explored; no tests written: its two Oracle databases and its login keys need stand-in beans the generated component doesn't make yet |
| JHipster sample | 116 | 49 (42%) | 22 | Stopped for a person: creating a user sends mail to a server the settings don't list |

Fineract's count by run: 438, 452, 455, 479, 478 (runs 20 to 24). The last round of fixes made runs and the generated
tests correct (failing tests went from 8 to 1), and none of it changed which values a request sends. So the count
stayed flat. The target set by the person is 90% on the test databases; on Fineract that is 847 routes.

## How the explore flow is meant to work

The local-start loop starts the application on stand-ins, with the agent attached, and the explorer drives it from
outside. In order:

1. **Start.** The loop reads `testing/airgap-local-start.json`, starts a stand-in for each system, and launches the
   application under the agent. Every JDBC connection to a stand-in's address goes to H2 in that database's dialect,
   through airgap's driver, and every statement is written to the SQL record (`calls-sql.jsonl`) with its bound
   values. Bound values are recorded only in a local-start run.
2. **Routes.** The agent reads the routes the application registers from each framework's registry
   (`calls-routes.jsonl`). The explorer adds the API document's operations (`api-document.json`) and every page,
   form and link it reads.
3. **Values.** For each field, the explorer's candidates are, best first: the settings' value; an id the explorer
   made in that path's collection; values rows hold in the column the field is looked up by; a token's; values a 400
   offered or the document allows; the page's own; unique value markers; then fillers for the type
   (`explore/routes/Candidates`). A marker is a value no row holds, such as `2028667`. It is sent on purpose: the
   SQL record shows which column it reached, and that maps the field to a column
   (`endpointsql/UniqueValueMarkers`, `EndpointSqlMapping`).
4. **Order.** The budget spends requests (`explore/routes/Budget`):
   1. routes whose optional-field check is due;
   2. the creates an earlier run's prerequisite map names as makers;
   3. routes with no 2xx whose last try made progress;
   4. routes not yet tried;
   5. other routes with no 2xx;
   6. routes with a 2xx that don't destroy, for more SQL.

   A route is spent after a round of its fields with no progress, or 20 tries. Deletes and locks name only ids the
   explorer made, and come after the reads.
5. **Corrections.** A 400 that names a missing field adds it; one that names a rejected field removes it
   (`Corrections`). A POST's 2xx keeps the ids it made, under the collection and the field's name (`Made`).
6. **Repeats.** A request sent again with nothing written since gets the earlier response from a cache, except for
   5xx, 401, 403, 408 and 429 responses (`explore/repeats`).
7. **Maps written when the run ends.**
   - `endpoint-sql-mapping.json`: for each endpoint, the tables it read and wrote, and each field's column.
   - `prerequisite-map.json`: for each endpoint with no 2xx, the rows it waited on and the create that makes them.
     The next run sends those makers first (`prerequisites/MakersFirst`). The map orders requests. It makes no rows
     itself.
8. **Behaviours and tests.** Each request with a 2xx is kept in `behaviours.json`. Local start writes a suite of
   RestAssured characterization tests from them, one class per route. A generated component (`<Main>ForTesting`)
   starts the application on its stand-ins for the tests. Each test checks it starts from the data the explorer
   started from, then checks the response and the rows it wrote.

What the design adds and the code doesn't do yet: filling the outermost tables in the baseline, with a registry of
keys by table; and making a row directly in H2 when its create can't reach a 2xx. See
[The outermost tables are filled in the baseline, and their keys kept in a registry by table](decisions/0100-the-outermost-tables-are-filled-in-the-baseline-and-their-keys-kept-in-a-registry-by-table.md).

## Why routes get no 2xx on Fineract

Run 24's 462 routes with no 2xx, each counted once under the cause it most needs fixed:

| Routes | Cause | Example |
|---|---|---|
| 86 | A lookup by external id: the creates send no `externalId`, so the made rows have none, and the lookup sends a made-up one | `GET /clients/external-id/{clientExternalId}/transactions/{transactionId}` |
| 66 | The working-capital loan product's create gets a 400, "each payment allocation must contain exactly 6 allocation rules, but 1 were…". The explorer sends the document's array of one item, so no product, loan or loan action exists | `POST /working-capital-loan-products` and every working-capital route |
| 58 | A 404 with no SQL: a module switched off, or no such route | `POST /provisioningentries` |
| 45 | A path name from a fixed set | `{type}`, `{entityType}`, `{datatable}`, `{configName}` |
| 39 | Server errors, not analysed | `POST /templates`, `POST /taxes/group` |
| 39 | A row looked up isn't found though its create got a 2xx: see below | `GET /charges/{chargeId}` |
| 39 | Its parent's create failed | `GET /accountingrules/{accountingRuleId}` |
| 34 | A `command` value the explorer doesn't know | `POST /loans/{loanId}/transactions?command=…` |
| 26 | A 400 on the body that names a rule rather than a field, retried with the same error | `POST /fixeddepositproducts`: "chart.slabs.range.start.incorrect", 16 times |
| 19 | A business rule (403) | `POST /journalentries` |
| 7 | Not an API route | `GET /login` |
| 4 | A code value, or a row in the wrong state | `POST /loans/{loanId}/guarantors` |

**Rows looked up but not found.** `POST /charges` made charge 1, and `PUT /charges/1` and `DELETE /charges/1` both
got a 200. `GET /charges/1` got "Charge with identifier 1 does not exist". Its SELECT is
`from m_charge c join m_organisation_currency oc on c.currency_code = oc.code … where c.id = ?`. The create sent the
document's `currencyCode: "XOF"`, which isn't an organisation currency, so the inner join drops the row. The schema
holds no foreign key for this link; only the application's SELECT shows it. Code values work the same way:
`clientTypeId` must be the id of an `m_code_value` row in the `ClientType` list.

**Values that look wrong are mostly markers.** Ids such as `2028667` in the log are the explorer's markers, sent on
purpose. A route's last try is often a marker, so read every try before calling an id wrong.

**The three steps work in the order expected.** Creates go first: 49 of the 91 top-level creates reach a 2xx. The
other 144 POSTs act on a row that exists, and 19 of them reach a 2xx. Under a create that worked, GETs reach a 2xx
on 87 of 118 routes, PUTs on 39 of 60 and DELETEs on 26 of 43. Under a create that failed: 14 of 62, 0 of 31 and
0 of 12. The first DELETE went at request 2,101, after every route's first GET or PUT.

## The fixes, by routes expected

The gain is an estimate of routes that would then reach a 2xx. It is lower than the routes blocked, because some
then meet the next check, such as a loan's state.

| # | Fix | Routes blocked | Expected gain | Backlog item |
|---|---|---|---|---|
| 1 | Send a unique value for each field a create's SQL writes to a unique column, such as an external id, keep it with the made row, and use it in lookups by that column | 86 | 45–65 | `a-create-sets-each-unique-column-and-lookups-use-the-value` |
| 2 | Send an array as long as the application asks | 66 | 30–50 | `the-explorer-sends-an-array-of-as-many-items-as-the-application-asks` |
| 3 | When a read of a made row finds none, take the read's inner joins on columns the create set, and send a value the joined table holds; with none, make one | 41, plus some of the 39 under failed creates | 25–45 | `a-create-sends-values-the-tables-its-reads-join-hold` |
| 4 | Path names from a fixed set | 45 | 25–35 | `the-explorer-fills-a-path-part-that-names-one-of-a-fixed-set` |
| 5 | `command` values, read from the document's description text | 34 | 15–25 | `the-explorer-sends-the-command-values-an-api-accepts` |
| 6 | An error that names a rule rather than a field changes a value it names, and a route stops retrying an error that repeats | 45, plus failed creates | 15–30 | `an-error-naming-a-rule-changes-a-value-and-a-repeated-error-stops-the-route` |
| 7 | An action that failed on a row's state is tried again after another action updates a column the failed action's SQL read on that row | few directly, more after 1–3 | 5–20 | `an-action-failing-on-a-rows-state-waits-for-an-update-of-that-row` |
| 8 | Server errors: sort each by its cause | 39 | 0–15 | [The server errors plan](server-errors-plan.md) |
| — | Modules switched off, no such route, not an API route | 65 | 0 | |

**Together:** about 175–300 more routes, from 478 to about 650–780 of 941 (69–83%). The 65 routes that can't be
reached leave a ceiling of about 93%, so 90% needs nearly every fix at the top of its range and the server errors
fixed too. Do the fixes in the order of the table: 1 and 2 are small and bring the most routes.

Fix 7 is a general rule, not Fineract's order of create, approve and disburse. The SQL shows the link: the failed
action read `m_loan.loan_status_id`, and another action's UPDATE set it on the same row.

**prison-api.** Fix 3 covers its caseload failures ("Unauthorised access to booking", 81 responses), unrecognised
code values and prisoner numbers: about 40–60 of its 98 routes with no 2xx. Two Oracle dialect gaps cause 6 server
errors: a `WITH` inside a subquery ("Table LOCATION_SUBQUERY not found") and an untyped parameter ("Unknown data
type ?4"); fix them with the fix-a-dialect-gap skill. Transfers fail because the document's example movement date is
older than the offender's last movement. Its generated tests need stand-in beans for `nomis-db`, `nomis-replica` and
the login keys.

**JHipster.** No gain is possible until local start stands in for a mail server (backlog item
`local-start-stands-in-for-a-mail-server`). The run also listed 10 mismatches between the API document and the
application, such as `id` listed on creates and rejected by the application.

## The way of working

A real run of Fineract takes about 21 minutes, and a fix that only a real run shows costs a run each try. Work in
three steps, each only after the one before passes.

### 1. Fast tests, offline

Every route that fails in a run becomes an offline test first:

| Tool | Where | What it does |
|---|---|---|
| The small lending API | `local-start/src/test/java/.../explore/lending/` | `SmallLending` serves the routes, `Lending` and `LoanRules` hold the tables and rules, `LoanCharges` the charges, `LendingRecord` writes the agent's SQL record, `SmallLendingExploredTest` runs the real explorer on it, and `SmallLendingTargetedTest` runs it on chosen routes |
| Recorded cases on a scripted server | `local-start/src/test/resources/.../explore/routes/api-cases/` | An operation's schema from the API document and the recorded requests and response bodies, replayed by `ScriptedApi` and tested in `CreatesReachA2xxTest` |

For each fix:

1. Find the failing tries in the run's `explore.jsonl`, with their response bodies.
2. Add the application's rule to the small lending API, or the recorded bodies as a case. Write a test that fails
   the way the run did.
3. Fix the explorer in its general code until the test passes. Check the test fails without the fix.
4. Run `./gradlew check -Pquick -Psandbox` with the JDK paths.

`LendingRecord` must write each line the agent writes: `statement` with `placeholders`, `ran` with `request: true`,
`values` with `thread` and `updated`, and `rows` with columns named `table.column`. A line left out maps nothing.

### 2. Interactive tests, against Fineract kept running

Use the repo skill [test-the-explorer-interactively](../.github/skills/test-the-explorer-interactively/SKILL.md).
It starts the generated `ServerApplicationForTesting` through an init script that borrows the
`characterizationTest` task's class path and JVM arguments.

| What | Value |
|---|---|
| Start | `runForTesting` in `~/evaluation/airgap-trials/fineract`, as the skill shows, with JDK 25, `FINERACT_HIKARI_JDBC_URL=jdbc:postgresql://db.prd.example.invalid:5432/fineract_tenants`, `FINERACT_DEFAULT_TENANTDB_HOSTNAME=db.prd.example.invalid` and `-x :fineract-querydsl:querydslCodegen`. It serves after about 2 minutes, on port 8080 |
| Ready | `curl http://localhost:8080/fineract-provider/actuator/health` responds 200 |
| Requests | Base `http://localhost:8080/fineract-provider/api/v1`, basic login `mifos` with the demo password, header `Fineract-Platform-TenantId: default`, JSON bodies |
| Its data | Starts without the explorer's rows: make what a replay needs first. A loan needs an active client (`active: true`, `activationDate`), a loan product (the body in `testing/airgap-local-start.json`) and `principal` |
| Stop it | Before a local-start run, which needs the same port |

A replay that gets the same response as the run shows the cause is in what the explorer sent. A run kept running in
test mode withholds bound values from its SQL record: only a local-start run maps a field to a column.

### 3. A real run, recorded

Only once the small lending API shows each fix working end to end:

1. Publish the trial version: `./gradlew publishToMavenLocal -Pversion=0.5.0-trial -x test -x javadoc -Psandbox`
   with the JDK paths, from a `git archive HEAD` copy if the tree holds unfinished edits. Check the plugin jar's date.
2. Run `bash ~/evaluation/airgap-trials/run-fineract-local-start.sh` with
   `JAVA_TOOL_OPTIONS=-XX:StartFlightRecording=filename=<folder>/run-%p.jfr,settings=profile,dumponexit=true`.
   The prison-api and JHipster scripts sit beside it.
3. Keep the results, as below, before reading them.

## Keeping every run's results

Each run's results are kept under `~/evaluation/airgap-trials/results/<application>/runs/run-<n>/`, so later fixes
can be tested on them and they can become fixtures:

| File | What it holds |
|---|---|
| `explore.jsonl` | Every request: method, path, values by field, status, response body on a 4xx or 5xx, and the statements it caused |
| `console.out` | The run's console, with the totals |
| `loop-folder/` | The loop's folder: the SQL record, the endpoint-to-SQL mapping, the prerequisite map, the behaviours, the API document, the foreign keys and the failure, if any |
| `jfr/` | A recording of each JVM: the Gradle daemon running the loop and the explorer, the application, and the test worker |

Kept now: Fineract runs 20–24 (run 24 with its loop folder and recordings), prison-api run 23 and JHipster run 22.
The trial script `maintainer-tools/trials/local-start-trial.sh` keeps only the console and the build log, numbered,
in `results/<application>/`. Copying the loop folder and the recordings into `runs/run-<n>/` is done by hand now; the
script should do it.

To make a fixture, take a failing route's tries from `explore.jsonl` and the statements from `loop-folder/calls-sql.jsonl`,
and write them as a case for the scripted server or as a rule in the small lending API.

## Speed

### What the recordings show

Fineract run 24 took 21 minutes 29 seconds:

- The application's JVM ran for 17 minutes. A third of its CPU samples are in `BigInteger` arithmetic, from one route,
  the fixed deposit interest calculator, which raises a number to a seven-digit power and took about 11 s for each
  2xx in run 20. About 10% of samples are H2 evaluating conditions row by row (`ExpressionColumn.getValue`,
  `Comparison.getValue`), which points at scans of tables without an index on the column looked up.
- The Gradle daemon that runs the loop and the explorer waited on 5,977 socket reads of over 20 ms, 208 s in all;
  9 waits over a second took 82 s of them.
- The 836 generated tests ran in 2 minutes 10 seconds.

Run 20's recording showed the same shape: neither JVM above 10% CPU on average, and 27% of requests repeating an
earlier one exactly, which the repeat cache now serves.

### The plan

| Step | Expected saving | Backlog item |
|---|---|---|
| Spend at most one 2xx try on a route whose response takes over a few seconds, and keep its time in the log | Most of the calculator's time, a few minutes a run | `a-local-start-run-is-measured-and-its-slow-parts-made-faster` |
| Report each part's time in the run's console: Gradle, each start, migrations, the explorer, the tests | Shows where the rest goes | the same |
| Keep the stand-in database after the first start, keyed by a hash of the migrations and the dialect rules, and restore it at each later start | About 30 s of Liquibase per start, two starts a run | the same |
| Find the H2 scans in the recording and check which lookups lack an index the real schema has | Some of the 10% | the same |
| A targeted run of only the routes a fix touches, from the last run's state | Minutes instead of a full run, for checking a fix | `the-local-start-loop-is-tuned-with-flight-recorder` |

The repo's own build: CI's check took 47 minutes and the examples' tests 23 minutes locally. The plan is in the
backlog item `the-build-and-ci-take-a-quarter-of-an-hour`: one cached TestKit folder, each example's loop run once
per test run, no clean builds between the for-testing test's steps, shared setup in the agent's slowest tests on
JDK 8 and 11, and CI jobs side by side. Measure each slow test task with Flight Recorder first.

## Housekeeping waiting

| Work | Now | What to do |
|---|---|---|
| PMD's advice | 202 findings: 129 for-each loops that read better as streams, 47 repeated lookups, 26 regular expressions compiled on each split. 109 in local-start, 53 in the agent, 16 in the dialects | Fix those in code the next change touches, and those near it. In the agent's hooks and the dialects' work on each statement, a loop can stay where a stream costs time on each call |
| Copy-paste advice | 500 near-duplicates under the 50-token rule, 253 in local-start and 150 in the agent | Read the largest first; most are short |
| Package privacy | java-conventions is at 0.8.1, and `packagePrivacyAdvice` lists 312 items. It reads one module at a time, so it lists `LocalStart`, which both plugins use | Make package-private what nothing outside its package uses, module by module, checking each against the modules that use it |
| Stale dependencies | Raised: java-conventions 0.8.1 (with Checkstyle 14.5 and PMD 7.30), Netty, HttpClient 5, Tomcat 9, Spring Boot 4, MyBatis, and embedded Postgres 19, which records the same schemas as 17 for every corpus. The versions report still lists the versions kept old on purpose, each with its reason in `gradle/libs.versions.toml`: Spring 5.3, Boot 2.7, Mockito 4, H2 2.1 and `mssql-jdbc` `jre8` for JDK 8, Maven 3.6 and the Gradle 5.6 API as the oldest supported, Struts 2.3, Liquibase 4.33, Spring Batch 5 and Jackson 2.18 | java-conventions 0.9.0, which adds failing rules; and a way to mark a version held on purpose so the report stops listing it, which belongs in java-conventions, as it sets the report's filter |
| The Postgres tests | Done. Every test that starts a Postgres is tagged `no-sandbox`, and the dialect contracts start one only with `-PrecordRealSchemas`. Settings can't avoid it: Postgres always makes a small System V segment as an interlock (the failing call was `shmget` of 56 bytes), even with `shared_memory_type=mmap`. The bare check's integration tests that seemed to fail so had not run: a test task an `onlyIf` skips, as `-Pquick` skips the examples, is still followed by java-conventions' summary, which reports the results an earlier run left | In java-conventions, skip a test task's summary when the task was skipped by its `onlyIf`, but not when it was up to date |
| The Real databases workflow | The first round of 12 differences is approved; the fixes it agreed are open | Work the item `the-stand-in-matches-oracle-free-on-the-reviewed-differences`, as [below](#reviewing-the-real-databases-differences) |

## Reviewing the real databases' differences

The Real databases workflow holds each run's differences from the stand-in to
`dialect-contracts/approved/real-databases/oracle-free-23/differences.txt`, and fails on any other. A run's differences are in its
artifact, `real-databases-oracle-free-23`; a person downloads it with
`gh run download <run id> -n real-databases-oracle-free-23 -D dialect-contracts/build/dialect-contracts/real-databases`.

The review is done with the person, grilling style: one question per difference, each with a recommended answer,
asked in rounds. Write the answers into the approved file, the cases and the backlog only once the person confirms the
whole round. The first round, from the run on `d8e04c8`:

| # | Case | Oracle Database Free | The stand-in | Question | Recommended |
|---|---|---|---|---|---|
| 1 | `to-number` | 13.5 | 13.50 | Should the stand-in drop trailing zeros from a number, as Oracle's NUMBER does, since an application that compares `BigDecimal`s with `equals` or prints them sees the difference? | Yes: a dialect gap, through the fix-a-dialect-gap skill |
| 2 | `to-number-with-a-format` | 1219.5 | 1219.50 | The same as 1? | Yes, fixed with 1 |
| 3 | `months-between-last-days` | 1 | 1.0 | The same as 1? | Yes, fixed with 1 |
| 4 | `sys-context-current-schema` | `TEST`, the connected user's schema | `PUBLIC` | Should `SYS_CONTEXT('USERENV', 'CURRENT_SCHEMA')` return the connected user's schema, since an application may build SQL from it? | Yes: a dialect gap |
| 5 | `privileges` | 3699, 29, 3 | 0, 0, 0 | The counts depend on the installation. Mark the case as checking the stand-in only? | Yes; approve it |
| 6 | `objects-a-stand-in-lacks` | 0, 0, 3, 0, 0, 0 | all 0 | The same as 5? | Yes; approve it |
| 7 | `alter-session-current-schema` | ORA-01435: user does not exist | runs | The container lacks the user the case switches to. Create the user in the case's setup? | Yes |
| 8 | `long-is-text` | ORA-01754: one LONG column a table | runs | The case makes two LONG columns. Rewrite it with one? | Yes |
| 9 | `lock-table` | ORA-14700: objects owned by SYS can't be locked | runs | Rewrite it to lock a table the case creates? | Yes |
| 10 | `uid` | ORA-03050: `UID` is a reserved word | runs | Oracle 23 reserves `UID`. Change the case to the form Oracle 23 accepts, and note that the stand-in accepts what Oracle 23 rejects? | Yes |
| 11 | `deferrable` | ORA-00942: `INFORMATION_SCHEMA.TABLE_CONSTRAINTS` doesn't exist | runs | The case reads H2's catalog. Read Oracle's `USER_CONSTRAINTS` instead, which the stand-in should also answer? | Yes |
| 12 | `all-users-and-objects` | ORA-01489: the concatenated string is too long | runs | Shorten the concatenation, or aggregate fewer rows? | Shorten it |

The person accepted every recommended answer in this round, and chose to approve only the differences that are accepted, not those waiting for a fix. What follows from it:

| Done | What |
|---|---|
| Yes | The dialect gaps, 1 to 3: `TO_NUMBER` and `MONTHS_BETWEEN` return numbers with no trailing zeros, as Oracle's NUMBER holds them |
| Yes | 4: `SYS_CONTEXT('USERENV', 'CURRENT_SCHEMA')` becomes H2's `CURRENT_SCHEMA`, the schema the connection's tables are made in, which follows `ALTER SESSION SET CURRENT_SCHEMA`. The schema's name differs on a real database (`TEST` there, `PUBLIC` on the stand-in), so the case now checks that the schema owns the table the case made |
| Yes | 5 and 6 are marked `-- stand-in only`, which the comparison leaves out, and their rows are off the approved file, which is now empty |
| Yes | 7 to 12 rewritten: 7 makes its user first (the comparison grants the case's user `CREATE USER` and drops each user a case made), one LONG column (LONG RAW in a case of its own), a table the case owns to lock, `"UID"` quoted as Oracle 23 needs, `USER_CONSTRAINTS` (now in the pack) in place of H2's catalog, and the concatenation of the connection's own schema only |
| Yes | The Real databases workflow passed on the push that made these changes, with no differences |

Two stand-in fixes came out of 7: `CREATE USER` now makes a schema, as Oracle's users are its schemas, and PUBLIC is on
the stand-in's schema search path, so the pack's functions and views are still found after `ALTER SESSION SET
CURRENT_SCHEMA`. Without the second, Flyway's own switch of schema would lose every function the pack makes.

The backlog item `the-stand-in-matches-oracle-free-on-the-reviewed-differences` holds this work. Review each later
run's new differences the same way, one round at a time.

## Starting a fresh session

1. Read this plan, then `git log --oneline -20` and the backlog items it names.
2. Pull first: Actions commits `docs/BACKLOG.md` after a push that changes the backlog.
3. Check the last Build runs on main, and fix a failure first.

Then the work, in this order, as the person set it:

| Order | Work | Where it is described |
|---|---|---|
| 1 | Done: Oracle Free's 10 unapproved differences. The Real databases workflow passes | [Reviewing the real databases' differences](#reviewing-the-real-databases-differences); `the-stand-in-matches-oracle-free-on-the-reviewed-differences` |
| 2 | The build's speed: `./gradlew check` and CI's Build run, each slow test task measured with Flight Recorder first | [Speed](#speed); `the-build-and-ci-take-a-quarter-of-an-hour` |
| 3 | PMD's advice, package privacy (java-conventions 0.8.0) and the stale dependencies | [Housekeeping waiting](#housekeeping-waiting) |
| 4 | The Postgres tests: done, each is tagged `no-sandbox`. What is left is java-conventions' test summary reporting an earlier run's results after an `onlyIf` skipped its test task | [Housekeeping waiting](#housekeeping-waiting) |
| 5 | Back to the explorer's fixes, 1 then 2 and on down, each through the three steps of the way of working | [The fixes, by routes expected](#the-fixes-by-routes-expected) |

Check CI's Build run after each push, and fix a failure first.

How the repo's builds run in an AI assistant's sandbox, and the rules for code and docs, are in
[the agent guide](../AGENTS.md).
