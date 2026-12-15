# Research: what data a generated test needs, and telling reference data from other tables

For the maintainers. The question behind [Each generated test class loads the data its tests read as the explorer met it, and reverts to the reference data after](decisions/0092-each-generated-test-class-loads-the-data-its-tests-read-as-the-explorer-met-it-and-reverts-to-the-reference-data-after.md):
the explorer sends thousands of requests to one running application on a stand-in database, and the test bench writes a
test for each behaviour it keeps. Each test has to meet the data its request met. Gathered by an agent from public
sources. Each entry keeps **what the source says** apart from **what it means here**; where only an abstract or a
vendor's page could be read, the entry says so.

## In short

| Question | What the research found |
|---|---|
| Has anyone given each test the data its request met in one long run? | Only Haftmann, Kossmann and Kreutz, for recorded browser sessions. Nothing else found |
| Where does a test's starting data come from? | Everyone saves it and restores it. Nobody trusts a fresh start of the application to make it again |
| Load data before every test, or only when needed? | Haftmann et al. run tests in their recorded order on one database, and restore a test's data only when it fails |
| Can tables be sorted into reference, transactional and log automatically? | No published method. Tools have a person list them; patents use foreign keys, size and how often rows change |
| How to keep many versions of a table small? | Each row version once, each state a list of row ids (OrpheusDB), or each version with the first and last request it was there for (SQL:2011 temporal tables) |
| How to know a failure comes from the data and not the application? | Hash the state the test starts from and compare it with the state the request met (PolDet) |

## Where a test's data comes from

### Recorded requests, replayed against a database application

*Efficient Regression Tests for Database Applications*, F. Haftmann, D. Kossmann, A. Kreutz, CIDR 2005,
<https://www.cidrdb.org/cidr2005/papers/P08.pdf> (read in full). The journal version is in VLDB Journal 16, 2007,
<https://doi.org/10.1007/s00778-006-0028-8>.

**What the source says**
- Tests are recorded browser sessions, replayed against the application, with each response compared with the
  recorded one. This is the closest setting to ours.
- A **test database** is the state at the start of each test; a **reset** restores it from a saved copy. A reset
  took two minutes, so they avoided them.
- They compare responses only, not the database after a run, because checking it costs too much.
- Strategies: reset before every test; *Optimistic*, which runs in any order and, when a test fails, resets and runs
  it again, reporting it only if it fails a second time; *Optimistic++*, which also remembers which tests needed a
  reset. *Slice* and *Graph* learn which runs spoil which (one writes what another reads) from past failures, and
  reorder the tests so fewer resets are needed.

**What it means here**
- Save the explorer's starting data and restore it; don't assume a test run's start makes the same rows.
- Run the tests in the explorer's order on one database, and restore a test's data only when it fails, remembering
  that for next time. Most tests then load nothing.
- We needn't learn conflicts from failures: the stand-in sees each statement, so it knows what each request read and
  wrote.

### EvoMaster

*Handling SQL Databases in Automated System Test Generation*, A. Arcuri, J. P. Galeotti, ACM TOSEM 29(4), 2020,
<https://doi.org/10.1145/3391533> (abstract only). Its driver guide,
<https://github.com/WebFuzzing/EvoMaster/blob/master/docs/write_driver.md> (read).

**What the source says**
- It watches the SQL the application runs and uses it to steer the search.
- Each test starts clean: the driver deletes the rows of every table, except tables named to skip such as a migration
  tool's history, then runs an init script. Since 1.5.0 it cleans only the tables a test touched.
- A test can insert the rows it needs straight into the database.
- Rows the application **inserts at start** should be moved into the init script; caches should be turned off.

**What it means here**
- Its tests are short and build their own data, so it never needs the data of thousands of earlier requests.
- Its advice on start-up rows is the case for the reference data being a saved script, such as changesets in the
  changelog the test bench writes.

### Keploy

Vendor pages: <https://keploy.io/testing/postgresql>, <https://keploy.io/docs/keploy-cloud/time-freezing>,
<https://keploy.io/noise-secret-management>. No independent evaluation found.

**What the source says**
- It records each query and the rows it returned, and on replay serves them back, with no database.
- On replay it sets the clock to the time of the recording, and leaves out of comparisons the fields that vary, such
  as times, UUIDs and tokens.

**What it means here**
- Serving recorded rows removes the problem, but the test no longer runs the application's SQL, which is what we
  want to check.
- The fixed clock and the fields left out apply directly to comparing the explorer's start with a test run's.

### Carved tests

- *Carving differential unit test cases from system test cases*, S. Elbaum, H. N. Chin, M. Dwyer, J. Dokulil,
  FSE 2006, <https://doi.org/10.1145/1181775.1181806>.
- *ReCrash*, S. Artzi, S. Kim, M. D. Ernst, ECOOP 2008,
  <https://homes.cs.washington.edu/~mernst/pubs/reproduce-failures-ecoop2008.pdf>.
- *Production Monitoring to Improve Test Suites* (PANKTI), D. Tiwari, L. Zhang, M. Monperrus, B. Baudry, IEEE Trans.
  Reliability 2021, <https://arxiv.org/abs/2012.01198>.

**What the sources say**
- A carved test keeps only the state the unit read during a larger run, sets it up again, runs the unit and compares.
- ReCrash keeps shallow copies only, and still reproduced the real crashes.
- Of 14,222 tests PANKTI generated from production, 13,878 passed: 97.6%.

**What it means here**
- A generated test is a carved request, and the data it needs is what that request read, not the whole database.
- None of them carve database state. About 2% failing is a fair expectation for tests made this way.

### Resetting databases in practice

- *xUnit Test Patterns*, G. Meszaros, 2007, chapter 25, *Database Patterns*: a sandbox per test, deleting rows after
  a test, rolling back a test's transaction. Data left between tests is a leading cause of tests that pass and fail
  by turns. Only the contents and extracts were read.
- Respawn, <https://github.com/jbogard/respawn>: works out a delete order from the foreign keys once, and deletes
  from every table except those named to keep, usually lookup tables and migration history.
- Spring's rollback after a test doesn't reach requests served on another thread: "any transaction initiated on the
  server won't rollback",
  <https://docs.spring.io/spring-framework/reference/testing/testcontext-framework/tx.html>.
- IntegreSQL, <https://github.com/allaboutapps/integresql>: builds a template database once for each hash of the
  migrations and fixtures, and hands each test a copy.

**What it means here**
- Practice is one saved starting state and a reset, keyed on what made it. Key the saved reference data on the
  application's version and its migrations.
- Rolling back can't work here: the application commits on its own threads. H2 has no template databases, so a
  restore is rows copied inside H2.

### Which tests spoil which

- *A family of test adequacy criteria for database-driven applications*, G. M. Kapfhammer, M. L. Soffa, FSE 2003,
  <https://doi.org/10.1145/940071.940086>: which statement writes what another reads, at the level of the database,
  table, row, column or value.
- PolDet, A. Gyori, A. Shi, F. Hariri, D. Marinov, ISSTA 2015,
  <https://mir.cs.illinois.edu/gyori/pubs/issta15pollution.pdf>: saves the shared state before and after each test,
  and reports the tests that change it.
- iDFlakies and iFixFlakies, W. Lam, A. Shi and others, ICST 2019 and FSE 2019,
  <https://par.nsf.gov/servlets/purl/10111143>: a test that needs an earlier test to have run depends on that test's
  *state-setter* statements. Cut down by search, 69.5% of the fixes are a single statement.
- *An empirical analysis of flaky tests*, Q. Luo and others, FSE 2014: order, time and randomness are among the
  common causes.

**What it means here**
- Every generated test depends on earlier requests, but only on the few that wrote what it reads. The tables and
  versions each request read are those state-setters, found without a search.
- PolDet's check is the one we lack: compare the data a test starts from with the data its request met.

## Keeping many versions small

- *OrpheusDB*, S. Huang and others, PVLDB 10(10), 2017, <https://www.vldb.org/pvldb/vol10/p1130-huang.pdf>: each
  row once, each version a list of row ids.
- *Decibel*, M. Maddox and others, PVLDB 9(9), 2016, <https://doi.org/10.14778/2947618.2947619>: versions of a table
  as branches, with bitmaps of which rows each holds.
- *Temporal features in SQL:2011*, K. Kulkarni, J.-E. Michels, SIGMOD Record 41(3), 2012: each row version holds the
  period it was valid for, so a table can be read as it was at a time.
- Jailer, <https://github.com/Wisser/Jailer>, and *Coverage-Aware Test Database Reduction*, J. Tuya and others, IEEE
  TSE 2016: keep only the rows that some rows need through their foreign keys, or that the queries' coverage needs.

**What it means here**
- The form 0092 chose, each version once and each state as ranges of ids, is OrpheusDB's.
- A simpler form gives each version the first and last request it was there for. A state is then one query, nothing
  is kept per request, and a table only ever added to costs nothing more.

## Telling reference data from other tables

**What the sources say**
- Reference data is "any data used solely to categorize other data found in a database, or solely for relating data
  … to information beyond the boundaries of the enterprise": M. Chisholm, *Managing Reference Data in Enterprise
  Databases*, 2000. Collibra notes it's a small share of the rows but a large share of the tables.
- Fowler's *Analysis Patterns* splits a model into a **knowledge level**, which changes rarely and limits the rest,
  and an **operational level**, which changes daily: <https://www.martinfowler.com/apsupp/apchap2.pdf>. Settings and
  permissions are knowledge.
- An IBM patent sorts tables by their keys and number of columns: reference tables are small, about 6 columns.
  US 9996558, <https://uspto.report/patent/app/20150066987>.
- Another sorts by how often rows are created, read, updated and deleted. US 11720533 B2,
  <https://patents.google.com/patent/US11720533B2/en>.
- Informatica Test Data Management resets by class: master tables are upserted, transactional tables inserted, and a
  table not classed is treated as transactional.
- Respawn and EvoMaster leave lookup and migration-history tables alone, named by a person.

**No peer-reviewed method sorts tables automatically.** The rules come from patents, vendors and practice.

**What it means here.** The explorer's run shows what each table did, which is better evidence than any rule about
its shape:

| Class | What the explorer's run shows | What a test needs |
|---|---|---|
| Reference | Rows at the start; no request writes it | Its rows at the start, in the changelog, checked at the test run's start |
| Configuration | Rows at the start; a few requests change it | The version its request read; there are few |
| Transactional | Rows added, changed and removed | The version its request read |
| Log | Only ever added to, by many requests; rarely read | Nothing, unless a request reads it; then the number of rows |

## What follows for the design

1. **Save the start; don't assume it.** Keep every table's rows, and each sequence's next value, once the
   application has started, and check them at the test run's start. Changed tables are loaded; a difference is
   reported as such.
2. **Make both starts the same.** A fixed clock, seeded random values, background jobs and caches off. Starting twice
   and comparing shows which columns still vary; those are left out of the check.
3. **Keep what each request read.** The tables, and the version of each, are the data its test needs.
4. **Keep versions by the requests they were there for,** so a table only added to costs nothing.
5. **Run in the explorer's order, and restore on failure.** Restore a failing test's tables to the versions its
   request read, run it again, and restore them first the next time.
6. **Report a difference in data apart from a difference in a response.**
7. **Leave logs out** unless a request reads them.
8. **Cut rows down only if still needed,** by foreign keys or coverage.

Everything here runs inside the application's JVM, on Java 8, with H2 alone.
