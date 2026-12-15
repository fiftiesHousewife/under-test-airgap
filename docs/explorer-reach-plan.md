# The explorer in the order of the tables: the plan

[Making the explorer's creates stable](explorer-stabilisation-plan.md) changes how values are made and kept, and runs
each POST endpoint alone from its stage's starting rows.

The plan for the local-start explorer, which sends requests to an application and keeps each request with a 2xx as a
behaviour for the generated tests. The explorer works through the application's tables in the order their foreign
keys set. Each create runs a fixed sequence of tries, each try changing what the last failure showed. Rows the
application can't make through a request are made with SQL. A read, an update or a delete touches only a row a create
made. This plan replaces the explorer's priorities, caps and retries. It is written so a fresh session can start
from it, and holds:

- the numbers each trial application reaches now;
- the approach, phase by phase;
- the rules for a create's tries, each with the evidence from Fineract kept running;
- what the console shows and what each run keeps;
- the steps of the build, each proved on the small lending API first;
- the way of working, where each run's results are kept, speed and the housekeeping waiting.

The explorer's data, each parameter mapped to a column by the SQL, is designed in
[the plan for the explorer's data from SQL](explorer-data-from-sql-plan.md). The API work is in
[the API end-to-end plan](api-end-to-end-plan.md).

## Where it stands

| Application | Routes | With a 2xx | How the run ended |
|---|---|---|---|
| Fineract | 941 | 478 (51%) | 836 generated tests ran: 1 failed, 72 skipped |
| prison-api | 301 | 203 (67%) | Explored. No tests were written: its two Oracle databases and its login keys need stand-in beans the generated component doesn't make yet |
| JHipster sample | 116 | 49 (42%) | Stopped for a person: creating a user sends mail to a server the settings don't list |

The person's target is 90% of routes with a 2xx on the test databases. On Fineract that is 847 routes.

The creates' drive on Fineract makes 65 of its 89 top-level creates (drive 22). What it and the second review
found, and the order of the next work, are in
[What the creates' drives and the second review found](#what-the-creates-drives-and-the-second-review-found).

The first full drive with a mailed login made 48 creates and reached 535 of 965 endpoints with a 2xx. What it
showed, and the order of the work that follows, are in
[What the first full drive with a mailed login showed](#what-the-first-full-drive-with-a-mailed-login-showed).

## The approach, in short

1. **Order the tables.** The stand-in's schema holds every foreign key. Tables with no foreign key come first. Each
   other table comes after every table its keys refer to.
2. **Make rows through the creates.** Each create gets the same sequence of tries. The SQL each try caused shows the
   table and column each value reached, so the explorer learns each table's create, and the INSERTs that make its row.
   A row a create needs comes from its own table's create, and is put in the state the create needs through the
   routes under it (see [Rows in the state a create needs](#rows-in-the-state-a-create-needs)).
3. **Make with SQL only the rows of tables no create makes,** such as codes and currencies, built to meet the
   conditions the failed lookup's SQL shows. A table with a create that failed is reported as blocking the creates
   that need it, not filled with SQL.
4. **Read, update and delete only rows the creates made.** A GET reads a row a create made. A PUT and a DELETE each get
   a row of their own: the table's create is sent again just before the request.
5. **Keep the rows each test needs.** The rows made with SQL, and the rows made by creates that later requests relied
   on, become the generated tests' seed rows. The explorer writes out the state of each table it writes with SQL, as
   the stand-in writes out one the application wrote, so a request that reads the row lists a state that holds it.

The run uses only its own data. Each create's tries end at a 2xx, or at a failure that mentions only a rule, and a
create asks only for a row it needs. The explorer caps the tries of a create only by its fields.

## The phases

### 1. The schema

The explorer connects to each stand-in database through an H2 TCP server, which the stand-in starts only in a
local-start run, on the loopback address, with a password made for the run (see [Security](#security)). From H2's
catalog it reads:

- each table's columns, their types, whether each may be NULL, its default and whether it is an identity;
- every foreign key, nullable keys included, so the order links every table a row can refer to;
- each unique constraint, so a value sent to a unique column is unique in the run.

The tables go into [levels](../GLOSSARY.md#table-level). Level 0 holds tables with no foreign key, and level n tables whose keys refer only to
lower levels. A cycle of keys is broken at a nullable key. Fineract's default tenant has 284 tables and 583 foreign
keys in 9 levels. 42 tables hold rows at the start.

### 2. The creates

A create is a POST that inserts a row. The explorer sends every POST once with a
[unique value marker](../GLOSSARY.md#unique-value-marker) in each field: the
[marker request](../GLOSSARY.md#marker-request). The response and the SQL that try caused
show, for each POST:

- with a 2xx, the table its INSERT made a row in, and the column each marker went to;
- with a 404, the table and column a marker was looked up by, where the lookup came back empty.

Creates then run in turn, each once, and ask for the rows they need as they go:

1. Each create runs [its tries](#the-rules-for-a-creates-tries) until a 2xx or a failure that ends them.
2. When a lookup finds no row that a required field, or a value several fields share, needs, the create asks for a
   row there and then, and goes on once it has one. Nothing is set aside to run later.
3. To give the row, the creates not yet run are run, in order, until one makes a row in the lookup's table. They may
   ask for rows in turn. A create runs only once, so a table whose create is already running gets a row made with SQL
   instead, and a cycle can't loop.
4. If no create makes a row in the table, or the rows creates made don't meet the lookup, a row is made with SQL. A
   create that asks again for a lookup that a row was made with SQL for, by the same conditions and value, ends.

A lookup by a value several fields share, such as an example of 1 that a bucket and a multiple both hold, counts only
if no row of the table holds that key. If one does, the lookup found no row only because of its other conditions,
such as a check for an office's holidays that finds none.

A POST under a row, such as a loan's charges at `POST /loans/{loanId}/charges`, is a create too. Its path value is a
row a create made, looked up by the column its marker try showed.

### 3. Rows made with SQL

A [row made with SQL](../GLOSSARY.md#row-made-with-sql) is a dependency only: the explorer reads, updates and
deletes only rows that creates made. The explorer makes a row with SQL when a required field's lookup came back
empty, and no create not yet run made a row in that table that meets it. The row takes the value the lookup was by
as its key, and the table's identity moves on past it, so a row the application makes later doesn't take the same
one. The row is built from three sources:

1. **The lookup's conditions.** The SQL of the failed lookup shows every condition the row must meet, and the joins
   it must pass. For a client's gender, Fineract looks the value up with
   `... from m_code_value t1 left join m_code t0 on t0.id = t1.code_id where t0.code_name = ? and t1.id = ?`, bound to
   `Gender`. The row made points `code_id` at the `Gender` code.
2. **A row of the same table, if there is one.** The new row copies it, and changes only its identity, its unique
   columns and the lookup's conditions. Its other values are ones the application already accepts.
3. **Fillers, for an empty table.** A column that may not be NULL gets a filler for its type, a foreign key the
   lowest id of the table it refers to, and a unique column a marker.

**The logged-in user.** An application may look up the user a request is logged in as in its own tables, by the
name the login gave, which the request didn't send. The explorer traces that name as a value it sent. When a lookup
of it finds nothing, the explorer makes a row in which the looked-up column holds the name, and fills the row's joins
from the rows the lookup's conditions allow. The user's rights then follow from those rows: a user given the first
group of sites can act only on that group's sites. Choosing the group that holds the site a create sends is a check
in the application's code, comparing two queries' results, so it waits for [rows in the state a create
needs](#rows-in-the-state-a-create-needs).

### 4. Reads, updates and deletes

| Request | Row it is sent | How its path value is found |
|---|---|---|
| GET | A row a create made | Its marker try shows the table and column the path value is looked up by, such as `m_loan.external_id`. The request is sent the value the create's INSERT wrote there |
| PUT | A row made just before it, by sending the table's create again with new markers | The same |
| DELETE | A row made just before it, in the same way | The same |

GETs go first, then PUTs, then DELETEs. A route whose path needs a row of a table without a create is left
unsent, and the results list the route with that table. A PUT runs the same tries as a create.

### 5. The seed rows

Each generated test starts from the [reference data](../GLOSSARY.md#reference-data). At the end of the run the
explorer reads back, over the H2 server, the rows each kept behaviour relied on and didn't make itself: the rows made
with SQL, and the rows creates made for later requests. These go into the seed rows of the component written for
testing. A test of a GET still makes its own row, through the create, so the test checks the create too.

## The rules for a create's tries

The first try sends each field the best value it has:

| The field | Its first value |
|---|---|
| One whose lookup is known to refer to a row | The id of a row a create made that meets the lookup's conditions |
| One with an example in the API document, true-or-false fields included | The example |
| One with no example, or whose example another field also sends | A [unique value marker](../GLOSSARY.md#unique-value-marker) |

Driving Fineract's client create showed why: of its 16 tries, most undid markers sent to fields with good examples,
the locale, the date format, the legal form and the names. A 2xx's INSERT still maps each field to its column, where
the values sent all differ. Each later try changes what the failure before showed:

| The failure | What it shows | The next try |
|---|---|---|
| A 404, where the SQL shows a marker looked up by a column a foreign key refers to, such as `m_product_loan.id` | A row of another table | Sends the id of a row of that table. An optional field whose table is empty is left out; a required field asks for a row of that table |
| A marker looked up by another column of the table the create inserts into, such as `m_loan.external_id` | A check that the value is unique | Keeps the marker. Its INSERT maps the field to that column |
| A 400 or 500 whose response, or the exception the request met, quotes a marker | That marker's field | Sends the field the API document's example. If that fails too, leaves the field out |
| A 400 that mentions a field not sent, such as "The parameter `transactionProcessingStrategyCode` is mandatory" | A required field | Adds the field with the document's example. One 400 may list several |
| A failure that mentions only a rule, such as Fineract's 403 "The Loan can not override the downpayment properties" | A rule across fields | Sends only the fields shown to work, then adds what "mandatory" failures list |
| An INSERT that broke a unique key, as a second client with the documented mobile number does | The column, so the field that sent its value | Sends the field a fresh marker |
| A rule about a row the try read and a create made, such as "The Client with id `4` is not active" | The row's state | Changes the row through the routes under it, then sends the try again (see below) |

A failure is read from the firmest source first: the SQL (a lookup that found no row, an INSERT a constraint
refused), then the exceptions the agent records for the request, then the field names in the response's JSON, such
as `parameterName`, and last the words of its sentences. Each sentence changes only the field it names first; a
field any sentence names that isn't sent is added.

The run fixes two more choices before any try:

- **Dates.** Every date field gets the run's date, in the example's format. Each row's date is then the same as, or
  later than, the date of a row made before it, which avoids failures such as a loan submitted before its client
  was activated.
- **Markers.** A field is tracked by its marker only while the field holds one. An id sent from a made row, such as
  `1`, isn't a marker, and the same value turns up in unrelated statements.

Each create's tries are bounded by its fields: each field goes through each of its states (its marker, its example,
the id of a row, left out) once at most. Fineract's loan create reached a 200 in about 20 tries from 49 fields,
with each value traced to its column.

**What a blind fill of every table misses.** Rows made with SQL ahead of need were tried on Fineract, and fail far from
where they are made:

- a group made with SQL works for a loan only once a second row puts the client in the group;
- a savings account made with SQL serves a loan's lookup, but every read of the account gets a 404, as the reads
  filter on columns the fill left NULL;
- a code value made at the first code fails the lookup, which needs the `Gender` code;
- a savings account made through the API, on a product made with SQL, can't be read, because the product's made-up
  currency fails an inner join on a column with no foreign key.

So the explorer makes rows with SQL only where a lookup needs one, and builds each from that lookup's SQL.

### Reading the application's code

A message can mention no field, or the wrong one. Then the explorer reads the application's class files, from
outside its JVM, starting at the frame of the exception the agent recorded for the try:

| Reading | What it gives the next try | Where it stands |
|---|---|---|
| The names the code read a null by at the frame's line | Each field the try left out, with the type the code expected, sent | Built: `NullKeys` |
| A value read by a name and turned into an enum, in the classes nearest the frame | The enum's constants, as the values the field takes | Being built: `a-value-the-code-turns-into-an-enum-is-sent-one-of-its-constants` in [the backlog](../plan/airgap-backlog.yaml) |
| Constants a value read by a name is compared with | Candidate values for integer and text codes | Next, in the same item |
| A value followed back through the frame's callers to the request's field | The validator's checks, tied to their fields | Next: `a-creates-first-try-takes-the-rules-its-validators-bytecode-holds` |

The research behind each, and the tools each borrows from (EvoSuite's seeding, MioHint's def-use chains, Respector's
constraints), is in [the explorer's sources of evidence](explorer-evidence-sources-research.md).

## Rows in the state a create needs

A row can meet every condition of a lookup's SQL and still break a rule in the application's code. Fineract's loan
create found a client and failed with "The Client with id `4` is not active"; its loan product create found an
account and failed as the account wasn't of type INCOME. No SQL shows either rule. Three rules put a row in the state
needed, with no name of any route or field:

1. **A row comes from its own table's create, if the table has one.** Its first try sends true-or-false fields their
   examples too, so a create that can make the row active, as Fineract's client create can with `active`, does.
2. **The routes under a row change its state.** Once a create makes a row, the POSTs and PUTs on paths under it, such
   as Fineract's `POST /clients/{clientId}?command=activate`, are the ways to change it. When a try fails with a rule
   that names no field, and its SQL read a row a create made, each of that row's state changes is sent once, with
   the same tries as a create, and the failed try is sent again after each that succeeds.
3. **A failure that quotes an allowed value names the state needed.** "The expected account type was one among
   INCOME" quotes `INCOME`. A fresh row is made through its table's create with the field whose example values
   include it set to it.

Each state change is sent once a row, so the tries still end.

These go through the application's API wherever it has a request for them; a row is set with SQL, from the check's
comparison (`GuardStates`), only where it has none, and is then kept in the reference data ([the
decision](decisions/0117-a-creates-prerequisites-are-made-through-the-applications-api-where-it-has-a-request-for-them-and-with-sql-kept-in-the-reference-data-only-where-it-has-none.md);
[prerequisites through the API](explorer-allowed-values-plan.md#7-prerequisites-through-the-api)).

## How each create ends

Each create ends with one reason, shown in the console and kept in the results, so the work goes where the most
creates are blocked:

| Reason | Example |
|---|---|
| Made | Fineract's client create, a 200 |
| A row asked for that no create makes, and no row could be made | A row with SQL refused by a constraint |
| Blocked by another create | Loans, while the loan product create fails |
| A rule in the application's code | A client not active, after every state change was tried |
| A unique key broken | An example sent to a unique column twice |
| A server error | A 500 |
| A rule that names no field | Fineract's fixed-length loan product rule |

## Measuring

The number that matters first is how many creates reach a 2xx, since every read, update and delete needs a row a
create made. Each change is judged by it, on Fineract kept running, before any full run:

| Explorer | Top-level POST routes with a 2xx |
|---|---|
| The explorer before this plan, run 25 | 46 of 91 |

## The console and the results

The console shows a header for each phase and level, and a line for each endpoint as it ends:

```
schema: 284 tables, 583 foreign keys, 9 levels; 42 tables hold rows at the start
creates, level 4: m_loan, m_loan_charge, ...
  200 POST /loans                          20 tries  made m_loan  (with SQL: m_code_value)
  404 POST /provisioningentries             1 try    no SQL ran
reads
  200 GET  /loans/external-id/{loanExternalId}       2 tries
  --- GET  /accountingrules/{accountingRuleId}       waits: m_acc_accounting_rule, without a create
```

The run keeps `explore-results.jsonl` in the loop's folder, a line for each endpoint: its status, its tries, the table
it made a row in, the rows made with SQL for it, and the table it asked for a row of. A summary for each table follows the
endpoints.

## Security

The H2 TCP server lets the explorer read and write the stand-in's data from outside the application's JVM. It runs only
in a local-start run, where every database is a stand-in holding test data. It listens on the loopback address alone,
on a port chosen at start, with a user and password made for the run and written only to the loop's folder.

## What the plan replaces

| Replaced | By |
|---|---|
| The budget's priorities and the route table's scores | The order of the tables, then reads, updates and deletes |
| The caps on tries (`MOST_TRIES`, patience) and routes set aside to wake on writes | A create's tries, bounded by its fields; a row asked for only by a named lookup |
| The binary chop | The marker try, and the rules above |
| The prerequisite map read from an earlier run | The schema's foreign keys and the run's own SQL |
| Deletes of rows other routes read | A fresh row for each update and delete |

The repeat cache, the corrections a 400 lists, the endpoint-to-SQL mapping and the generated tests stay.

The plan doesn't yet cover: arrays as long as the application asks, path parts from a fixed set (`{entityType}`),
`command` values, server errors (in [the server errors plan](server-errors-plan.md)) and modules the settings switch
off.

## The steps

Each step is proved on the small lending API first, with a case that recreates the Fineract failure, before any run.

| Step | What | Proved by |
|---|---|---|
| 1 | The stand-in starts an H2 TCP server in a local-start run; the explorer connects with the run's password | A test that the server is up only in a local-start run, and only on the loopback address |
| 2 | The schema reader: columns, foreign keys, unique constraints, levels; the console's first line | The lending API's tables in their levels, a cycle broken at a nullable key |
| 3 | The marker try and the rules for a create's tries, one rule at a time | A lending case for each row of the rules' table |
| 4 | The work list of creates, and rows made with SQL from a failed lookup's conditions | A lending create that needs a row of a table without a create |
| 5 | Reads of made rows, by the column the marker try showed | A GET by external id |
| 6 | Updates and deletes on fresh rows | A delete that leaves other routes' rows in place |
| 7 | The console lines and `explore-results.jsonl` | The lending run's console and results |
| 8 | The seed rows | A generated test passing from the seed rows alone |
| 9 | The replaced code removed | `./gradlew check -Pquick` |
| 10 | Fineract kept running by hand, then one full run of each trial application | The counts in [Where it stands](#where-it-stands) |

### How far the steps are

Steps 1 to 6 are built, and step 9 in part. The code is in the packages `explore.tables`, `explore.creates` and
`explore.sqlrows`, with `CreatesFirst` and `Tries` in `explore` and `Budget` in `explore.routes`. Each part has its
offline tests, and the explorer runs them. The tests tagged `no-sandbox` start the small lending API, so they run
outside an AI assistant's sandbox only.

| Step | What | Where | Proved by |
|---|---|---|---|
| 3, 4 | The creates first, top-level ones then those under an id, each try kept as a behaviour | `CreatesFirst`, `CreatesByDepth`, `ParentRows` | `SmallLendingExploredTest` (`no-sandbox`): the nested charge create succeeds before any read |
| 5 | A read whose lookup found no row sent again, once its value is written in the newest row of the table the lookup used | `Tries`, `NewestRows.putInNewestRow` | `NewestRowsTest`; `SmallLendingTargetedTest` (`no-sandbox`): a GET by external id |
| 6 | An update or delete sent a row its collection's create made afresh, by its 2xx request sent again, else by the create run again | `CreatesFirst#rowFor`, `LastMade` | `LastMadeTest`; `SmallLendingExploredTest` (`no-sandbox`): a delete leaves the other routes' loan in place |
| 7, in part | A console line and a line of `explore-results.jsonl` for each create: how it ended, its tries, its table, the create it waited on or its failure, and the fields it was told the application doesn't take | `CreateResults` | `CreateResultsTest` |
| 9, in part | A route the creates ran isn't sent again by the old loop, unless its optional-field check is due or a chop is on for it | `Budget#created` | `BudgetTest.spendsARouteTheCreatesRanUnlessAChopIsOnForIt` |
| 9, in part | The explorer reads no earlier run's map of which routes make rows | `Budget` | None yet: `Prerequisites` still writes the map after each run, for the generated tests |

Step 4's lending case became `ConditionRowsTest` and the recorded lines in `TryReadingTest`, as the small lending
API records made-up SQL with no database behind it. Steps 7, 8 and the rest of 9 are next.

The fields the document lists that the application rejects come from two places:

- A create that made a row reports each field a failure said isn't taken and its 2xx was sent without
  (`CreatedRoutes`, `NotTakenTest`).
- The [coverage chop](../GLOSSARY.md#coverage-chop) finds the rest. A create leaves an optional field out until a
  failure asks for it, so its tries never send a field such as the small lending API's group id, and only the chop
  does. Sending every left-out field in one try after the 2xx is the chop's first step: when that try fails, finding
  the field takes the chop's halving and its check without the field. So the chop stays, with its rules and tests,
  and moves into the create's own run, straight after its 2xx, when step 9 removes the old loop.

The creates were also driven against Fineract kept running, through the new code and nothing else:

| Create | Tries | How it ended |
|---|---|---|
| `POST /clients` | 16 | 200: the office found by its id, the client type a code value found through its join to `m_code`, the group and savings product left out as optional |
| `POST /loanproducts` | 24 | 403: one account row made with SQL served all eight account lookups, but the application wants an account of type INCOME for interest |
| `POST /loans` | 10 | 403: it waited on the loan product, which the work list made with SQL, then found it and a client; the application wants the client active |

What the drives showed next:

| Finding | What it needs |
|---|---|
| A row that meets a lookup's SQL can still break a rule in the application's code: a client must be active, an account must be of the right type | The failure names the row (`The Client with id 4 is not active`), but no SQL shows the rule. The row is better made through its own create with the fields that set its state, such as `active`, which the first try leaves out today as it sends no true-or-false field |
| An example sent to a unique column fails a later run's create, as the first client holds the documented mobile number | A failed INSERT that broke a unique key shows the column, and the field that sent it should get a fresh marker |
| A rule that names no field, such as `Fixed Length configuration is only allowed with advanced-payment-allocation-strategy`, falls back to sending only the fields shown to work | Built: the words of a joined name are matched (`NamedFields`), and an optional field the rule names is left out first. The code's values for other fields, here the strategy it compares with the advanced one, wait for the next try (`TakenValues`, `OptionalFieldFirstTest`): moving the strategy as well made every allocation rule required, and the create stopped. More generally, a failure that names fields the try sent gets the code's values only for them: `The parameter daysInYearType must be one of [...]` no longer moves `loanScheduleType` to the value a validator compares it with. Left: loan products then stop on server errors after 35 tries; and `/interoperation/transfers`, made in two drives, met `The parameter currency exceeds max length of 3` by moving `amount.currency` to the run's date, not to three characters, and stopped |

### The twenty top-level creates

Later drives ran the twenty creates whose rows the others need, from offices to working-capital loans, against
Fineract restarted before each set, in about 80 seconds a set. The application has 106 creates at the top level and
148 under an id; these twenty come first in the order of the tables.

| Set | Made | What changed before it |
|---|---|---|
| 12 | 16 | The constants of an enum the code reads a value into offered to a text field; the provisioning category's open body |
| 13 | 17 | A list a failure says must hold a count of items grown to that count. The working-capital loan counted as made was a wrong table read from the record, not a real 2xx |
| 14 | 16 | A message code of dotted words read as words; a missing field named by its last part matched to the nested field |
| 15 | 15 | A field an error code names before "not allowed" left out; a field sent the run's date as its plain value sent a week later; a check that records a failure's code read where the code is loaded |
| 16 | 15 | A field named after words ending in a condition ("supported only for") not taken as the one not taken |
| 17 | 17 | A field once said not taken kept out when a later failure says it is mandatory: the loan product and the loans are made again |
| 18 | 17 | The agent records each exception's frames outside the JDK, which found the working-capital product's real cause |

What each change did on the real run:

| Change | Result |
|---|---|
| Lists grown to the count a failure says | Worked: the working-capital product sends six allocation rules, each a constant of the enum, ordered 1 to 6 |
| Message codes read as words | Worked: `cannot.enable.delinquency.start.type.without.delinquency.bucket` now has the bucket sent |
| A field's date sent a week later | Worked: the floating rate is made, its period starting a week ahead |
| Fields an error code says are not allowed left out | Worked for the working-capital product's strategy, whose four fields are left out. It also exposed a pair rule on the loan product (below) |
| The check that records a code, read where the code is loaded | Built and tested offline. On the tax component it finds the header-account check; the account type, compared with a value the request sent, isn't read yet |

What stopped working, and why:

* **The loan product, and the loans after it, made in set 14 but not after.** Its first and second repayment days
  are taken only for a semi-monthly frequency and are checked as a pair. Set 14 got through by a wrong reading: it
  took "supported only for semi monthly repayment frequency" to be about the frequency, left that out, and its later
  fallback then left out both days together. The correct reading left out the first day only; the second, still
  sent, made the first mandatory, and the explorer went back and forth. Reverting the reading would have brought back
  the working-capital product's failure, so it was kept, and a field once said not taken now stays out when a later
  failure says it is mandatory. The fallback then leaves out the other day.
* **The working-capital product** gets past its strategy now, then meets a 500 and falls back to leaving out every
  optional field. That leaves out the first allocation item's rule but keeps the five items grown after it. The
  frames the agent now records show the 500 is "delinquency bucket with id 1 is not found", thrown as the product is
  saved, after its validation: the bucket it names doesn't exist yet, and a 500 isn't read as a missing row. The
  `Not a JSON Object: null` seen beside it comes from groups and working-capital loans sending a `datatables` item
  without its `data`. Open.
* **The working-capital loan** checks that its delinquency bucket is of the working-capital type, as
  `WORKING_CAPITAL.equals(bucket.getBucketType())`. A check that compares a row's column with a constant, with
  `equals` or `==`, is read now, and the row set to the constant as the entity keeps it: an enum's name, or its
  position. On the application it first did nothing: its JPA provider rewrites each getter at build time to read the
  field through a method it adds, so the reader found no field in the getter. It now follows the entity's own
  methods the getter calls. Driving the working-capital loans alone, the bucket's type is set after the first
  failure, and the loan gets on to its loan originator and its product, which doesn't exist yet.

What the drives need next:

* **The creates in the order of the tables now run on the small lending API** (`SmallLendingCreatesTest`). Its tests
  ran only the whole explorer before, whose first try differs, so the repayment days passed there without their fix;
  the new test fails without it. Set 17 confirmed the fix on the real application: 17 of 20 made, loan products and
  loans among them again.
* **The small API is checked against the application it stands for**, by `LendingAgreementTest`. Its first run found
  one gap, fixed: a missing repayment frequency fails both "mandatory" and "one of", as the application's validator
  carries on after the first. Its cases cover only the repayment days so far; each rule added to the small API adds
  its cases.
* **The tax component's account type** must equal a value the request sent. Finding which field means tracing the
  value back through two or three methods, with the frames the agent now records.

## The work left, in order

This list joins the steps still open above with what the drives on the three trial applications showed. Each item
starts with a case on the small lending API, and goes into the agreement check against the real application where
there is one.

| Order | Work | Where it is described | What it moves |
|---|---|---|---|
| 1 | Done. A field an exception names, read from bytecode: when the null value at the throwing line is a parameter, the reading follows it up the frames the fault keeps, past the JDK's frames, into a lambda's captured values, to a binding annotation, through a getter of a field and into a helper's returned value. On Fineract's recorded faults it names 15 of 17; the other two read a row, which is item 2. The small lending API's templates are the case, in the agreement check; a template is made once item 3 sends a type its code compares with. Left: a field the code reads as a JSON array is typed a string, as a body leaves out an empty array | [Reading the application's code](#reading-the-applications-code); `a-creates-first-try-takes-the-rules-its-validators-bytecode-holds` | 12 of Fineract's server errors, where the code reads a field without checking it |
| 2 | Done. Rows in the state a create needs: when a null value the code read was an object an entity embeds, its columns, read from the class files' JPA annotations, are filled on the row the try's SQL found, as a row made with SQL holds NULL in them. On Fineract's recorded faults it finds the deposit product's three pre-closure columns. Of the other two the plan counted, a group in a center with an account number is Fineract's own bug, for item 5, and no third was found. A row chosen to meet a second query too waits until a replay shows prison-api needs it | [Rows in the state a create needs](#rows-in-the-state-a-create-needs) | Fineract's deposit applications; the small lending API's deposit accounts, made in its full explore |
| 3 | Values from the application's code: an enum's constants, and the constants a code is compared with | [Reading the application's code](#reading-the-applications-code); `a-value-the-code-turns-into-an-enum-is-sent-one-of-its-constants` | prison-api's categories; Fineract's allocation types |
| 4 | A value the code parses without checking gets a value of the type the parse failure shows, not a marker | New | 6 of Fineract's server errors |
| 5 | Server errors: send the request again to confirm the error, cut the body down to the fields that cause it, list the faults in the console | [Server errors the application should have rejected](#8-server-errors-the-application-should-have-rejected) | The generated tests expected to fail |
| 6 | Smaller fixes: a cut marker that clashes with an earlier run's row; a password change sending the login's own password; a stand-in for mail | New | One create in each application |
| 7 | Step 7: the console lines and `explore-results.jsonl` for reads, updates and deletes as well as creates | [The steps](#the-steps) | What a person reads during a run |
| 8 | Step 8: the seed rows | [The seed rows](#5-the-seed-rows) | Generated tests that pass from the seed rows alone |
| 9 | Step 9: the old loop's code removed, the coverage chop moved into a create's own run | [What the plan replaces](#what-the-plan-replaces) | `./gradlew check -Pquick` |
| 10 | Two creates that send one field name for different tables, as Fineract's loans and deposits both send `productId`: the explorer mixes up what it learnt, and the loans' coverage chop no longer finds the fields the application rejects. The small lending API's deposits name theirs `depositProductId` until this is fixed | New | Fineract's loans and deposits |
| 11 | Schema inference leaves out the columns of an object an entity embeds | New | A schema inferred for an application with embedded objects |
| 12 | Step 10: one full run of each trial application | [Where it stands](#where-it-stands) | The counts, against the target of 90% |

The dialect work the trials showed is in its own backlog items, after these: Oracle's gaps in prison-api's run, and
Fineract on MariaDB as a second database for the same application. Fineract can't run on Oracle; it supports only
MySQL, MariaDB and PostgreSQL.

## What the creates' drives and the second review found

The creates' drive sends each of Fineract's 89 top-level creates once, from a fresh start, kept running for replays.
A fix counts once a drive makes more.

| Drive | Made | Requests | What changed before it |
|---|---|---|---|
| 20 | 63 of 89 | 822 | A field's other documented values, tried at every level of the body |
| 21 | 64 | 631 | The other values tried only at the body's top level, eight at most |
| 22 | 65 | 596 | Each failure not met before gets its own try of the other values |
| 23 | 65 | 517 POSTs, from 616 | A try's own row matched by a time written with a Z; a record of the request counted as no create's table |
| 24 | 63 | 536 POSTs | A failure compared without its times; an unchanged fallback skipped; rows' ids kept in the cut-down body; a stop reporting the whole body's failure. The rows' ids lost the tax component and the savings accounts for a group's members, and were taken out again |

Drive 23 made the same 65 creates as drive 22. It sent no command to a try's own record of the request (102 in drive
22), and counted `accounttransfers` and `interoperation/transfers` as made in no table rather than in the record's.

### Fixed after drive 22

Each fix started with a case on the small lending API that failed as the real run did.

| Fix | The case | What it moves |
|---|---|---|
| A try's own row is matched by a date and time written with a Z. The pattern had no end, so the Z stayed and a time bound as an instant didn't match the same time read back as a timestamp | The mock's record of requests binds the time it received each one as an instant; the receipts' test failed before the fix | 102 of drive 22's 616 POSTs were commands sent to a try's own record of the request |
| An INSERT that binds the request's body, a JSON object holding a value the try sent, is the application's record of the request: it counts for neither the table made nor the one reached, and stays the try's own row | `RecordOnlyTest`, a 2xx whose only INSERT is the record | Creates counted as made in the record's table, and the record's table taken for a create's own |
| The rule for a server error after a lookup that found no row has unit tests: with the marker whole, cut to a short column, and after a row was made for another field | `ServerErrorLookupTest`; the mock's requests for a payment now read their currency unchecked, as its transfers do | Nothing yet on its own; see the next section |

### The interoperation creates

Quotes, requests and transfers each fail the same way once the account they name exists: the currency is looked up
by its code and used unchecked, so a code no row holds is a bare 500 (a `NullPointerException` at
`InteropServiceImpl.validateAndGetSavingAccount:561`).

- **The rule for that 500 didn't act once in drive 22.** The application looked the marker codes up 11 times and found no
  row each time. After each 500 the explorer sent commands to the try's own record of the request, or the same body
  again. The own-row fix above should end that; drive 23 shows it.
- **Behind it is a second blocker.** The savings account these creates find holds the currency `air`, a filler value.
  A request in any real currency is a 403, "Trying to transfer from air to USD", and `air` itself is the 500 again.
  Drive 25's record shows the cause: the account was made through the API, in `USD`, and read once so. The 500 on a
  request's unknown currency is a `NullPointerException` on the line that also reads the account's embedded currency,
  so the rule for a null embedded object set the account's currency columns to their fillers. The record holds no
  join or lookup that ties the column to the currencies, so a rule for codes would have had no evidence to act on.
  The fix: that rule fills only columns that are NULL.
- **Transfers passed in drive 22 only by its other values:** `transactionRole` PAYEE takes a path with no currency
  check.
- **The mock doesn't fail this way yet.** Its savings accounts made with SQL hold a real currency, and its transfers
  run before its requests. The first case to write is a savings account made with SQL that holds a filler currency.

### The 24 creates drive 22 didn't make, by their first blocker

| Cause | Creates | The general rule that would get past it | Evidence it reads | Size |
|---|---|---|---|---|
| Out of the explorer's reach | 8: the three two-factor routes (served only with a property set), `lastCobRun` (a test profile only), `officetransactions` (an entity's column missing from every changelog), `creditReport` (calls an outside bureau), and the interoperation quotes and requests above | Tell a route not served from one that fails, and leave it out of the count; the agent reads no JAX-RS routes yet. Two-factor is below | Routes, response | S |
| Date pattern | `search/advance` ("validate date format as yyyy-MM-dd" names no field; done: a date the body's class reads only as ISO is sent as ISO, `ResourceBodiesTest`); `reportmailingjobs` (a `DateTimeParseException` quotes the ISO value, and the body's own `dateFormat` is the pattern) | Send every date field in the pattern the code passes to its date parser, read from bytecode; the body's `dateFormat` where the code reads it | Bytecode, body | S |
| A list sent as text | `loanreassignment` ("Not a JSON Array" from `extractArrayNamed`). Done: up the fault's frames, the first call to the method below that is passed a text gives the field's name, and what it returns its type; a field sent as text that the code reads as a list is sent as its first item, `loans[0]`. `loans/at-date/search/external-id` was sent its list as a list all along: its blocker is the `loanIds` its code reads, which the document leaves out | Frames, bytecode | S |
| One value in several fields | `refundByTransfer`: the loan lookup by `1` fails, eight id fields sent `1` after their markers failed `Long.valueOf`, and the shared examples are narrowed only for fields in the EXAMPLE state | Done: a plain number several fields send is narrowed with a whole-number marker, so the next try's SQL shows the field the lookup follows (`SharedNumberLookupTest`, the mock's refund) | SQL | S |
| A lookup dropped | `entityDatatableChecks`: a column with no table named, in a lookup over several tables, gives no table | Done: `Lookups` gives such a column the one table the statement names that holds a column of that name in the schema (`LookupsTest`, the mock's datatable checks) | Schema | S |
| A row's state behind a 400 | `rescheduleloans` ("loan is not active") | Walk the row's commands on a 400 that names no field sent; every 400 is taken as about the body now | Text, SQL | S–M |
| H2 differs from the real database | `saveCreditReport` (an `OID` column became an integer: 22018); `provisioningentries` (90110 on date arithmetic) | Dialect rules; the explorer stops at once on an error H2 gives that the real database wouldn't, instead of falling back | SQL record | S, and the dialect work |
| The explorer's own rows | `journalentries`: the accounting closure the run made is dated today, and an entry must be after it and not in the future | First bodies' dates some days in the past | SQL, bytecode | M |
| A setting | `businessdate`: the flag is in `c_configuration`, read with no value bound, so there is no row for the guard rule to set | Find the guard's row by the constant its code passes | Bytecode, SQL | M |
| Rules across fields, rows and code | Fixed and recurring deposits (a period between the product's terms; products made from markers have terms far apart), `standinginstructions` (the transfer type against the accounts' types), `templates` (enum ids compared in a stream), `external-asset-owners/search` (a sort must be an entity's attribute) | Rules across fields, and an enum's getters, read from bytecode | Bytecode, rows | L |

Some have a second blocker behind the first: `refundByTransfer` needs an overpaid loan. `search/advance` divides by
zero when sent without dates, on Postgres too: a made create is now sent once more with only its required fields, and
that fault gets a test expecting a 2xx. Its description gives `entities` as mandatory, which the schema doesn't list
and nothing reads: that gets a test expected to fail. `centers` sent a list's item a text marker, which Jackson
rejected as a `Long`; Jackson's exception now sends the item `1`. `gsim` needs its client among its group's members,
a join table's row the explorer doesn't make yet.

### The second review's findings in the code

An independent review read drive 22's record and the explorer's code. Beside the two bugs fixed above:

| Finding | Effect | The case to write first |
|---|---|---|
| Every 500 looks new: its text holds the response's time | The other values' sweeps are spent on one fault, and the fields shown to work don't match after a 500 | The mock's 500 with a time in its body |
| The same body is sent twice: the first fallback sends the body unchanged, and a create sends its body again after a walk of a row's commands | 31 of drive 22's 478 tries sent the body of the try before | A create whose failure changes nothing, counted by its tries |
| The second fallback leaves out every optional field, `dateFormat`, `locale`, ids of a list's items and query parameters among them | Each create's last line then shows a failure the explorer caused, not the blocker | A create whose optional date needs its `dateFormat` |
| A fallback sent the run's date to a text field, `amount.currency` | A value of the wrong kind; seen in a unit test, cause not yet traced | `ServerErrorLookupTest`'s sequence, with a 400 that names a field by its last part |
| A field is found by a value only when it holds a marker or an example; a value a failure gave it isn't tied back to it | A lookup of that value that finds no row changes nothing | A lookup of an offered value before a server error |
| The record reader doesn't use the record's flag for SQL a request ran, so a background thread's SQL is read as the try's | Not yet seen to change an outcome | A record with a background thread's INSERT |
| The agent keeps only 8 frames, all inside Spring Data for `findById(null)` | The application's frame that passed the null is lost | A fault with more frames than the agent keeps |
| A create that stops in the survey isn't run again once the rows it missed exist | Creates later in the order stay stopped | A create whose parent's create comes after it |

### Codes sent by mail: two-factor login, activation and password resets

Fineract serves its three two-factor routes, and checks a token on every request, only with
`fineract.security.2fa.enabled` set. Its code shows what the stand-ins must do:

- every request needs a token in the `Fineract-Platform-TFA-Token` header, checked against tokens kept in the
  database;
- `POST /twofactor` makes a one-time code and sends it by mail, through an SMTP server, or by SMS, written as a row
  of `m_sms_message` that a scheduled job sends to an outside gateway over HTTP;
- `POST /twofactor/validate` takes the code and returns the token;
- the code is held only in the application's memory, not in the database, so the run can't read it from the stand-in
  database: it is caught on its way out.

To reach these routes, and any application whose login sends a code through another system:

1. **A setting that turns a feature on.** A route whose class carries a condition on a property, as
   `@ConditionalOnProperty` in its class file, that the running application doesn't set gets that property in the
   start's settings.
2. **A stand-in for mail.** An SMTP server, started as the HTTP stand-ins are, that takes every message and keeps it
   in its log of what it was sent. Nothing leaves the machine. A blocked call is mail when its frames, which the agent
   records, pass through JavaMail's or Jakarta Mail's classes; an address with no `smtp:` scheme, a host and a port,
   is one too. The start's settings point the application's mail at the stand-in. It also gets the
   JHipster sample past the mail its user create sends. Built: the `mail-server` approach (`MailServers`), whose
   server takes any login, logs each message to `stand-in-mail.jsonl`, and writes the host
   setting the report names and the port setting beside it; a shipped choosing rule picks it for a call through
   JavaMail with its address in a setting (`MailServersTest`). Built for a mail server whose address an application
   keeps in its database, as Fineract keeps its SMTP settings in `c_external_service_properties`: a call through
   JavaMail to `localhost` or `127.0.0.1` is chosen as a mail server too, and its stand-in listens at the address the
   application dials, as no setting points the application elsewhere (`MailAddresses`). Built for TLS, as many
   company applications set `mail.smtp.starttls.required`: the
   loop makes a key and a certificate of its own for the run (`LocalCertificate`, written in DER by `Der`, as the
   JDK has no public API for one); the stand-in offers STARTTLS and, on the same port, takes TLS from the start, told
   by the client's first byte, 0x16 (`TlsOpening`); and the setting trusting the certificate is written beside the
   host setting (`SettingNames#trustBeside`, `MailTlsTest`). STARTTLS is offered only where that setting, or an
   `ssl.trust` setting in the system's `also`, is written:
   a client that enables it without requiring it, as Fineract's does, upgrades when offered and then fails on a
   certificate it doesn't trust.
3. **Values another system was sent, offered to a field.** The stand-ins' logs show what the application sent out
   during each request: a mail, an SMS, an HTTP call. A field the code compares with a value it made and sent out, as
   the bytecode of `/twofactor/validate` compares its `token` parameter with the code it mailed, is offered the value
   from those logs. It is the rule for a row's value after a lookup that found
   none, with the stand-ins' logs as the source in place of the database. Built for a link in a mail: each parameter
   of a link in the mail stand-in's log, read decoded where the message is quoted-printable, gives its value to the
   field of that name, newest first, before the values the code takes (`MailedValues`). The small lending API's
   password reset mails a key held only in memory, and the reset is made with it (`SmallLendingPasswordResetsTest`);
   with the mailed values off, it is sent a marker and then the run's date, and stops. Built for a code in a mail's
   text with no link naming it, as Fineract's two-factor mail is: a field the code thrown in compares with a value
   that isn't a constant, a parameter named by the value its caller passed (`CodeValues#comparedWithValues`), is
   offered first the code-like words of the newest message's text, of letters and digits with a digit or in capitals,
   when that text holds a word of the field's name, as "token" in `otpToken`, so a `locale` compared with a list isn't
   sent the code (`MailedWords`). Built for SMS: a message goes to a gateway over HTTP, as Fineract's scheduled job
   posts each row
   of `m_sms_message`, so the `recorded-responses` stand-in takes it, and the text of each request in its log, the
   body's and query's values that hold a space, is read beside the mail, newest first (`SentMessages`). SMPP, the
   telecoms protocol, waits for an application that uses it.
4. **A login step that carries a token.** When every request fails the same way once the feature is on, the explorer
   runs the token's create (asks for a code, validates it) and sends the token it returns as a header on every later
   request. The header's name is the constant the application's filter passes to `getHeader`, read from its bytecode.
   Built (`HeaderLogin`, `FilterHeaders`): once a create is denied with a 401 or a 403, each create denied, and each
   blocked behind one that made no row, runs again once, after all the creates. The explorer forgets how each of
   those ended the first time. Each request carries a header the application's filters read by a constant name and
   the explorer doesn't send, set to the newest token a 2xx returned (16 characters or more, no spaces, not a value
   the try sent) to a request that sent a code the application sent out by mail or SMS, so the key Fineract's
   `/authentication` returns for basic login isn't taken for one. A create that got a 2xx isn't rerun, though a later
   try of it was denied, as the try of [A made create is sent once more with only its required
   fields](decisions/0118-a-made-create-is-sent-once-more-with-only-its-required-fields-and-a-server-error-from-a-calculation-on-its-rows-gets-a-test-expecting-a-2xx.md)
   with only the required fields of `/twofactor/validate` is, with its code spent. The login's own routes, under the
   path the token came from, rerun last, as `/twofactor/invalidate` revokes the token it is sent. A filter is a class
   that is or extends a servlet filter, Spring's filters or the JDK HTTP server's, under the main class's first three
   package parts. The value a comparison names is also followed to the frames outside it, to the first frame that
   calls its method, past a framework's proxies; the agent keeps 32 frames of an exception a request met, as Spring's
   caching and proxies add a dozen frames before the resource method, and the readers of the checks and null keys
   near a fault still read the first eight. So `/twofactor`'s `deliveryMethod`, compared with `"email"` in a service
   the resource calls through an interface, is offered `email`. A sentence about a field the code offers values for
   is about its value: Fineract's "The requested OTP delivery method is not supported" no longer leaves
   `deliveryMethod` out as a field the application doesn't take, as the bytecode outranks the message. A field
   holding one of the code's values that a failure names is offered the values after it, in the code's order: `sms`,
   compared first, fails with no SMS provider set up, and `email` is next. No value moves on when the failure quotes,
   in quote marks, a value another field was sent: "Invalid paymentAllocation.transactionType 'agaxo4'" is about that
   field, and moving a payment allocation rule on to the next made two rules the same. The console shows the login,
   and the bar keeps the first ends counted while the creates run again. The header is set the moment the token
   comes, so the creates after the login carry it on their first try. A denial shaped as the login's, the most common
   shape of a denied response before the token came (a JSON object's keys, or else its text without digits), logs in
   again; a 403 of another shape, as a business rule's is, doesn't (`LoginDenials`). Logging in again waits for a
   message newer than its own ask, as Fineract mails the code after it responds, so a code already spent isn't sent
   (`LoginSteps`, `HeaderLoginTest`).
5. **Two runs.** One with the feature off, as now, its routes counted as not served; one with it on, to reach them and
   check every other route behind the token. Measured: with two-factor on, the creates made went from 4 to 75,
   against 71 with it off: every create made with it off, the three two-factor routes, and one the quote rule
   recovered. The behaviours hold no token, and a token recorded in the run would expire (Fineract's lasts a day), so
   the generated tests log in as the explorer did.

   Built: the explorer writes the login it made to
   `explore-login.json` ([schema](../schema/airgap-explore-login.schema.json)), the request asking for the code and the
   one sending it back with the code as `{code}`, the code's length, the headers and the response's field that holds
   the token (`RecordedLogin`). The component written for testing starts a mail stand-in that keeps each message in
   memory (`KeptMail`, in `airgap-stand-ins`) on the port the mail system's address holds, before the application
   starts. A generated filter, `MailedLogin`, logs in before a test's first request, reads the newest code of that
   length once a message newer than its ask has come, and sends the token in each header; each test's reset forgets
   the token, as it removes the token's row (`MailedLoginTypeTest`). The tests of the login's own routes send what
   their own login got: where the request sending the code back held the explorer's code, its test asks for a new
   one once logged in, and where a request held a token the application returned to the explorer, listed in
   `tokens_given`, its test sends the current one (`LoginValues`, `{login.code}` and `{login.token}`). A token
   column in the rows a test expects is compared by its form, as a key of hexadecimal digits, a UUID written without
   its dashes, is one a run makes afresh (`ColumnsLeftOut`). A mail stand-in a setting points at, with a port
   chosen per run, isn't written into the component yet: the tests then say so and are not written. The tests that
   log in by a mailed code depend on `airgap-stand-ins` for `KeptMail`, whatever the settings hold
   (`TestDependencies`).

   Once `/twofactor/invalidate` has revoked the token, the requests after it get a 401 shaped as the denials before the login, and log in again. The application denies any
   request sending a token that has ended, its ask for a code too, so the login again drops the token's headers
   before it asks (`KeptHeaders`, `LoginToken#dropped`); the small lending API and `TwoFactorApplication` deny a stale
   token as the trial application does.
6. **The small lending API first:** a two-factor mode whose code is held only in memory and sent through the mail
   stand-in, and whose every request needs the token. Built: `SmallLending#withTwoFactor`, a resource calling a
   service through an interface, a `TokenFilter` reading `Lending-TFA-Token`, and a token table; with it on, the
   creates request the code, validate it and make the creates behind the login (`SmallLendingTwoFactorTest`).

Two shortcuts are left out. A token written into the token table with SQL would pass the filter, but the two-factor
routes would still fail, and a prerequisite goes through the API where there is one. Reading the SMS row from the
stand-in database works only for an application that keeps outgoing messages in a table.

The JHipster sample needs the same parts. Registering mails an activation key, which `GET /api/activate?key=` takes;
a user an administrator creates is mailed a reset key; and a password reset mails a key, which
`POST /api/account/reset-password/finish` takes with the new password. The mail stand-in gets its user creates past
the mail server, and the values offered from the stand-in's log reach the activation and the reset. Its run stopped
for a person on that mail server, so these parts come before its next run.

The property is small; the stand-in, the offered values, the login step and the mock are each medium.

### The order of the next work

| Order | Work | Proved by |
|---|---|---|
| 1 | Done. Drive 23, to measure the two fixes above on their own | 65 of 89, in 517 POSTs rather than 616 |
| 2 | Done. A failure is compared without its dates and times; a fallback that leaves the body as it was is skipped; a stop on the body cut down to its required fields reports the failure the whole body met. Keeping rows' ids in the cut-down body lost two creates in drive 24 and was taken out | `ServerErrorTimeTest`, `SameBodyTest`, `SecondFallBackTest`; drive 25, run by the loop with `-Pairgap.createsOnly`: 65 of 89 again, and 77 of all 146 creates |
| 3 | Done, with another cause than first thought: the account's currency was the API's `USD` until the rule for a null embedded object overwrote it with its filler. That rule now fills only columns that are NULL | `EmbeddedStatesTest`; the interoperation creates in the next drive |
| 4 | The small rules: date pattern, a list sent as text (done: `ListReadTest`, `ListSentAsTextTest`, the mock's loan reassignment), one value in several fields, a lookup dropped (done: `LookupsTest`, the mock's datatable checks). Drive 26 made 73 of 146: the list was sent beside a flat `loans[0]`, which an open body now leaves out (`OpenBodyTest`), and a savings account made from a body of rows' ids had no table, which its INSERT's bound ids now give (`MadeByIdsTest`). Drive 27 made 75: the reassignment and the datatable checks moved on to their next fields, and the creates under a savings account ran again. Then the date pattern, a shared plain number, Jackson's number failures, and the required-fields send were done on the mock. Drive 28 made 75 again: `search/advance` was made, the refund reached real loans and stopped on its overpaid-loan rule, and the center got past Jackson to a group it lacked; the loans' guarantor stopped, as its loan now belonged to the client it sent, a rule across rows. The center's list was then sent beside an empty copy of itself, fixed on the mock (`RequestedCreateTest`, the mock's center); drive 29 made 76, the center among them | A mock case each, then a drive; up to 6 creates' first blockers |
| 5 | Codes sent by mail: the mail stand-in and values another system was sent first, then the two-factor login step | The mock's two-factor mode and a mailed reset key, then drives with two-factor on and off, and a JHipster run |
| 6 | A row's state behind a 400; the explorer's own dates; a setting found by its constant | A mock case each |
| 7 | Rules across fields, rows and code | The deposits, standing instructions and templates in the mock first |

### What the first full drive with a mailed login showed

Drive 52 ran Fineract from a fresh start to the end, with two-factor login by a mailed code, in 41 minutes. An
analysis then read each failed create's requests in order, the SQL each caused, the schema and the application's
source, to find the explorer's first wrong choice rather than the last message.

| Part | Result |
|---|---|
| The creates, second pass | 69 of 146 POST endpoints succeeded, 48 of them creates; 37 failed; 40 not sent, mostly endpoints under a loan or a savings account |
| The walk | 965 endpoints, 535 with a 2xx, from 9,650 requests, 1,002 of them 5xx |
| The generated tests | None written: the loop stopped while writing them |

Server errors rose from about 6% of the walk's requests to 22% once it reached the loan and savings endpoints, which
acted on rows made with SQL that have no client, group or product.

#### Fixed already

| Fix | Proved by | What it moves |
|---|---|---|
| A behaviour whose body isn't JSON no longer stops the tests being written | `TemplateBodyTest` | The generated tests |
| An exception the application's own code throws, for a rule of its own, is no sign that a name was read as a list | `ListReadTest`, the mock's product charges | Loan products and savings products, which sent the currency as a list from then on. Savings products succeeded later in the run once the currency went back to its example |
| An example the application looks up by a unique column, to check the value is free, is kept, not swapped for an existing row's value | `ExampleLookupTest` | Loan originators, which clashed with the row made for the lookup |
| A rule that names one item of an optional list, as "Charge" names an item of `charges`, leaves the list out | `OptionalFieldFirstTest` | Loan products and fixed deposits, which kept sending a charge in another currency |

#### Bugs: the explorer did something plainly wrong

| Order | What happened | The rule | Where | What it moves |
|---|---|---|---|---|
| 1 | A 2xx with no table found. Savings accounts succeeded twice and were counted as made in no table, as only one sent value showed up in the INSERT | The table whose INSERT's generated key is the id the response holds, with dates compared as dates | `MadeIn`, `TryReading` | Three endpoints under a savings account; two more after order 7 |
| 2 | A later 2xx doesn't replace an earlier failure. Mail and savings products got a 200 on a later run of their create and still show as failed | A create that succeeds replaces its failed end | `CreateResults` | Two creates counted rightly |
| 3 | The explorer ended its own session: it sent its withheld login token to the endpoint that invalidates tokens, and about 100 requests got 401 until the next login. The first pass also sent about 215 requests before logging in | The login's own secrets aren't sent as values; the first 401 after a 2xx logs in again and sends the request again; the login, second factor included, ends before the creates | The login and the sender | About 300 requests, among them tries of loans and savings |
| 4 | Actions on a row (the trial calls them commands) are sent with no fields, as `{"command":"activate"}`, and fail on the dates they need. A failure about a row's state that comes as a 400 is ignored | Each action's body goes through the create's tries, filled from the document's schema for that action; a failure that names the row's state, not a field, is a state failure whatever its status | `ActionStates`, `RowWalk` | About 9 creates and the endpoints under them: client charges, fixed deposits, active savings accounts, working-capital loans' children |
| 5 | Names read in the wrong place: a key the code reads from a nested object was sent at the body's top level, and a JDK method's parameter name, `text`, was sent as a field | A key read from a nested object goes to the documented field whose path ends with it; the JDK's and libraries' frames are passed over for the first frame of the application | `nullkeys`, `CreateTries` | Three interoperation creates, journal entries, report mailing jobs |
| 6 | A value was taken from another endpoint's response by its name, a timestamp sent as a date | A value from another response only for a field of the same documented type | The values offered | Standing instructions |

#### Abilities still missing

| Order | Ability | Evidence it reads | What it moves |
|---|---|---|---|
| 7 | A path parameter's parent row found by the column the parameter maps to, as the walk's endpoint-to-SQL mapping holds, not only by the create at the path's prefix | The SQL of the sibling GET | About 17 endpoints not sent |
| 8 | Two fields one is shown to need kept together, as a date format and its locale, not cut one at a time | The frame that threw, once for the application | Two tries on nearly every create |
| 9 | A date later than one the try read from a row, as an entry after the last closing date | The rows the try read | Journal entries |
| 10 | Dates written in the date format the same body sends | The body | Report mailing jobs |
| 11 | A text code no row was found for, as a currency cut to fit its column, gets a value a row holds | The lookup in the SQL | The interoperation currency, the entity datatable checks |
| 12 | Closed sets and ranges from the bytecode and the rows read: the integers a type's constructor takes, the attribute names a sort takes, a term between a product's minimum and maximum | Bytecode, the rows read | Templates, sorted searches, recurring deposits |

#### The database

Four of the run's statements failed on H2 for reasons other than the values the explorer sent. One is a dialect
gap, now fixed. The other three are mistakes in the application, which fail the same way on Postgres; each is a server
error the application should have rejected (see
[Server errors the application should have rejected](#8-server-errors-the-application-should-have-rejected)).

| Statement | On H2 | On Postgres | What follows |
|---|---|---|---|
| A query that takes one date from another and compares the days with a number in `GREATEST` | 90110: H2 makes an interval of days, which it can't compare with a parameter | A whole number of days | A rule asks H2's `DATEDIFF` for the days. It applies to every statement, as H2 takes most of them and gives the interval with no error; the case is `date-minus-date-in-days` |
| An INSERT naming a column of an embedded object that the table doesn't have | 42122, column not found | The same | The application's |
| An INSERT naming a column by the entity's field, spelt otherwise than the schema and the application's own query spell it | 42122, column not found | The same | The application's |
| An INSERT binding bytes to a column Liquibase made `OID` for Postgres | 22018, the bytes can't be an integer | The column won't take `bytea` | The application's |

#### The walk and its speed

- The walk found no new endpoint with a 2xx in its last 30%, about 2,900 requests: an endpoint stops being varied
  once it has a 2xx and its parameters are mapped.
- The second pass starts each create's body again: it starts from the body the first pass learnt.
- The walk set the login code's length to 8,042,633, which could block a later login: the endpoints that change the
  login's own settings are left out (done: each route under the login's own path that isn't a GET).
- The walk acts on rows made with SQL: it acts only on rows made through the API (in the backlog already).

#### The order of the work

| Order | Work | Proved by |
|---|---|---|
| 1 | Done. The fixes above, and the dialect rule | Their tests; the full check |
| 2 | Done. Bug 1: the table whose INSERT generated the key the response returns, passing over the request's record (`ReturnedKey`). Bug 2: a success replaces a failed end. Bug 3, in part: a 401 is the login's whatever its body, so the request after one that ends the login logs in again; the mock's 401 is now shaped otherwise than its 403s, as the real one is. Still open in bug 3: the login's own token taken from a row and sent as a value, and the login found before the first pass | `MadeByIdsTest`, `CreateResultsAfterLoginTest`, `LoginDenialsTest`, `HeaderLoginTest` on the mock |
| 3 | Done. Bug 5: a key read from a nested object goes to the one documented field whose path ends with it (`DocumentedPaths`), and a name the application's line doesn't hold, as a JDK method's parameter, isn't sent as a field. Bug 6: a value a response gave as a JSON number isn't offered to a field documented as text. The walk leaves out each route under the login's own path that isn't a GET, as one that ends the login or sets its codes' length | `NestedNameTest`, `FaultNullKeysTest`, `AnsweredValuesTest`, `TokensTest`, `HeaderLoginTest` |
| 4 | A drive of the creates only | Loan products, savings products, loan originators and the endpoints under a savings account succeed |
| 5 | Bug 4, in part: commands are now actions (see [the word list](../GLOSSARY.md#action)), found in three forms (a field's value, a path of their own, a verb after a colon), and each action's body is made by the creates' tries, with the row's key and the action's value fixed. Still open: a failure about a row's state that comes as a 400 | `RowActionsTest`; `SmallLendingInteropRequestsTest`, where activating a savings account needs its date; then a drive of the creates |
| 6 | Ability 7, parents by their SQL | The mock's nested endpoints, then a drive of the creates |
| 7 | Abilities 8 to 12, then the walk's other changes | A mock case each |
| 8 | A full drive, and the generated tests read | The counts against drive 52's, and the tests compiling and running |

## What the design review found, and the order of the fixes

An independent review of the creates, after the callback replaced the waiting work list, checked the code against
this plan and the research. Its findings, with the change each needs and the test that proves it, are below, in the
order they are being fixed. Each fix starts with a failing unit test, on the small lending API where it needs a whole
application, and only then a run on Fineract.

### 1. Distinctive values, not shared examples

**The problem.** A field the fallback leaves out, and a failure later says is mandatory, comes back with its
document example. Fineract's id examples are mostly 1, so several fields end up sending 1. Its lookups can't be tied
to one field, and the explorer then needs rules to cope: a lookup by a value several fields share, a check that no row
holds the key, rows made with SQL keyed by 1. A shared key also can't meet two rules at once: one GL account row with
id 1 can't be both the asset account and the income account a working-capital product needs.

**What was tried.** Bringing such a field back with its marker, when another field gives the same example, was tried
twice.

- The first time, set 20 made 15 creates, not 17. The rule sent "a marker" to every field whose example was shared,
  true-or-false fields too, and a true-or-false field has no marker, so `isInterestRecalculationEnabled` was never
  added.
- With the rule kept to text and number fields, set 23 made 17, not 18. A loan's term and number of repayments came
  back as markers, Fineract computed a date millions of periods ahead, and the loan create failed on a
  `DateTimeException`, a 500.

A marker suits a value the application looks up, such as an id: it ties the lookup to one field. It doesn't suit a
value the application computes with, such as a count, a rate or an order, where the example is the value it accepts.
When a field comes back, nothing yet shows which of the two it is.

**The change.** A field said mandatory comes back with the value it held when it was left out, else a row for the
lookup it was left out after, else its example, the value most likely accepted, else its marker. Then the SQL
decides:

1. A lookup by a column a foreign key refers to that found no row, by an example, gives the one field sending it the
   id of a row that meets the lookup, if one does.
2. Otherwise the example is narrowed down: the first field sending it that hasn't had its marker again gets it, and
   the others keep the example. The next try's SQL shows whether the lookup followed that field. If it did, the
   field's marker is looked up as any marker is, and a row is made for it. If not, the lookup misses by the example
   again, and the next field gets its marker.
3. A lookup whose key a row already holds missed only by its other conditions, as a check for an office's holidays
   finds none, and changes nothing.
4. A field brought back with its marker whose marker brings back the failure that went away while it was left out
   gets its example: the marker caused the failure, as an order that must be between 1 and 6 shows
   (`FallBacks`).

The rules that coped with a shared value go: the lookup by a value several fields share and `SharedValueLookupTest`.
The lookup handling moves out of `CreateTries` into `LookupChanges`.

**Proved by.**

- `DroppedFieldTest`: a count with a shared example comes back with its example; a true-or-false field comes back
  with its example; a field whose returned marker brings back the earlier failure gets its example.
- `SharedExampleLookupTest`: a miss by a shared example gives one field its marker, then the next; a miss by a key a
  row holds changes nothing.
- On the small lending API, `SmallLendingCreatesTest`: the working-capital product's bucket is looked up by 1, then
  by its own marker, and the product is made.

### 2. Each table's own create, in the order of the tables

**The problem.** When a lookup needs a row of a table that no create has made yet, the callback runs the creates not
yet run, one after another, until one makes a row in that table. If no create makes that table, every remaining create
runs inside the first create's lookup. Those creates in turn find the first create's table neither made nor waiting to
run, so they get rows made with SQL that a create should have made. The order the plan is named for is not in the
code either: the creates run in the order the API document lists them, and `TableLevels` is used only for the
console's first line.

**The question it raises.** A create's table shows only once its INSERT runs, and on Fineract most first tries are
rejected by validation before any INSERT. So which create makes which table isn't known before the creates run. The
person chose to learn it first, with a pass of its own, over making rows with SQL for tables whose create hasn't run
yet, and over running the creates not yet run until one makes the table.

**The change.** The creates run in two passes.

1. **The survey.** Each create runs its tries in the API document's order, with no row made for it: a lookup that
   needs a row ends the create, which records the table it needed. Each create's table is the table its INSERT
   reached, whether the INSERT succeeded or failed. A create that reaches a 2xx is done and doesn't run again.

   Which INSERT is the create's own: the one that binds the most of the values the try sent, the first of those that
   bind as many. An application that also records each command it serves, as Fineract does in
   `m_portfolio_command_source`, inserts that record first, but binds the body as one text and only a few plain
   values on their own, such as an office's id and `false`; the create's own row binds the names, the email and the
   rest. The earlier rule, the first INSERT that bound any value sent, took the command's record for clients,
   holidays, both kinds of products and both kinds of loans in set 24.
2. **The order.** The tables learned give a map from each table to the create that inserts into it. The creates not
   yet done are run in the order of their tables' levels, lowest first; a create whose table wasn't learned runs
   last.
3. **The run.** A lookup that needs a row of a table:
   - whose create hasn't run yet: that create runs, and only that one;
   - whose create was made: a row is made with SQL, as the rows it made don't meet the lookup;
   - whose create ended without a 2xx: the asking create ends as blocked by it. `Next` gains that end, and the
     console lists it;
   - with no create: a row is made with SQL at once.

A create run again after the survey sends its last body again, so its lookup asks for the row again, now with the
rows made for it.

**What Fineract showed.** Set 24, with the first fix, made 18 of the 20 creates; set 25, with this one, made 19. The
tax component, which set 24 lost, was made. Two tables are still taken wrongly, and matter for the order: a floating
rate's create is taken as made in its periods' table, whose rows bind more of the body's values than the rate's own
row, and a savings account's in a notification table.

**Proved by.** `TryReadingTest`: the table of the INSERT binding the most values sent, not the command's record.
`CreatesInOrderTest`, with scripted creates:

- the survey ends a create at its first lookup that needs a row, and keeps a create that reaches a 2xx;
- the creates run in the order of their tables' levels after the survey;
- a lookup runs only its table's create, and a create of another table doesn't run inside it;
- a table with no create gets a row made with SQL, and no other create runs;
- a create whose table's create failed ends as blocked by it.

### 3. Keys for rows made with SQL

**The problem.** A row made with SQL takes the value its lookup used as its key, and the table's identity moves past
it. With a marker as the key, the identity then counts up inside the markers' range, so a row the application makes
later can take an id equal to a later marker, and the SQL can no longer tell the two apart. Sequences, and the id
generators of JPA providers, aren't moved at all.

**The change.** A row made with SQL gets the key the database generates, or a fresh one, the column's highest value
plus one, where it generates none; both stay far below the markers, which start above a million. The row maker gives
the row's id back (`GivenRow`), and the field that asked holds it on the next try, as `referenced` already does for a
row a create made. No key is given from a marker any more, so no sequence needs moving: an identity a key was given
in is still moved past it, for conditions that set the key themselves.

A row made with SQL for one field is never handed to another. In set 25 the working-capital product, the one create
not made, stopped this way: its `incomeFromDiscountFeeAccountId` was given the account row made for another field,
an asset account, where the application wants an income account. In set 24, a tax component's debit account was
given a row made with SQL, and its credit account, whose lookup by its own marker found nothing, then got the same
row, as it met the credit account's lookup too. The application checks each account's type against the type the body
sends for it, in Java rather than in the lookup's SQL, so one row can't pass both checks, and the create stopped on
"not a valid account". Each field gets a row of its own.

A lookup that misses by the id of a row made with SQL ends the asking create: the row didn't meet it.

Set 26, the first Fineract run with this fix, showed each account given a row of its own (8 and 9), and then the tax
component stopped where set 25 made it. Both rows were copied from an account of another type, and the application
checks each account's type in Java. After the first "not a valid account", the create sent the same body again once
one row's type was changed, then, still failing on the other row, changed `debitAccountType` instead of the second
row's type. Before this fix both fields shared one row, so one change passed both checks. Fixed: the same check
failing again sets the row before the one set, until each row the try found has been set, before the body changes
(`GuardStatesTest`: two members each checked are each put in the passing state, one try after the other).

**Proved by.** `KeyedRowTest`: a generated key below the markers; a find leaves out the rows made with SQL.
`RowForFieldTest`: the field that asked is sent the row's id, and another field whose lookup has the same conditions
asks for a row of its own. `CreatesInOrderTest`: a lookup by a made row's id ends the create.

### 4. A run that survives one bad create

**The problem.** A lookup of a table outside the catalog, such as one in another schema, threw an
`IllegalArgumentException` that only `GuardStates` caught, and as creates run inside each other's lookups, it ended the
whole run and lost every result. A query that failed was read as "no row", which then made a row with SQL. Nothing
capped a create that kept asking for rows whose conditions changed each time.

**The change.** A lookup whose query fails, a table outside the stand-in's schema included, ends the create that asked,
stopped with the cause ("The stand-in database couldn't be read"), and the next create runs. It is never read as "no
row". After the survey, a create may ask for rows 20 times (`CreatesInOrder.MOST_ROWS_ASKED`); the next ask ends it,
stopped. The survey isn't capped, as each create in it ends at its first ask.

Still to check: whether a row an INSERT made in a try that then failed stays in the stand-in. In set 24, a
working-capital product's INSERT ran in a try that failed later, on an account that didn't exist, and a later try then
failed on "external id 'a1' already exists". If the row stayed, the stand-in kept a write that the application's
transaction should have undone, and the fix is in the stand-in, shown first on the small lending API with a create
that inserts and then fails.

**Proved by.** `CreatesInOrderLimitsTest`: a create whose rows couldn't be read ends as stopped and the next create
still runs; a create that keeps asking ends at the cap. `CreatesRunTest`: a lookup of a table the stand-in lacks ends
the create, rather than being read as no row. `ConditionRowsTest`: such a lookup throws `SQLException`.

### 5. Tests that prove the rules, and names that say what the code does

**The problem.** `RequestedCreate`'s callback had no unit test of its own. `SharedValueLookupTest`'s test of a join's
miss would have passed had the create stopped for any reason. Names still said "wait" (`SentBody`, `CreateTriesTest`),
`CreateWorkList` was no longer a work list, and `RowMaker.make` returned a failure, so an empty answer meant success.

**The change.** `RowMaker.make` returns a `GivenRow`: the row's id, a look again, or the end (done with the third
fix). `CreateWorkList` is `CreatesInOrder`, and the creates' names say "asks for a row", not "waits".

**Proved by.** `RowAskedTest`: a loan whose required group id finds no group hands the lookup to the rows, and the try
after it sends the id of the row made for it. `SharedExampleLookupTest`'s join case:
a lookup that missed only by its join stops on the application's own failure, with no field given a marker.

### 6. Rows that meet every condition of their lookup

**The problem.** `LookupConditions` kept only `=` comparisons with a bound value. Conditions on fixed values
(`deleted = false`, `status = 'ACTIVE'`) and `IS NULL` were dropped, so a row made with SQL could be there and still
not be found. A unique key of several columns, and a foreign key of several columns, weren't handled.

**The change.**

| Condition or key | What is done now |
|---|---|
| `= true`, `= false` | Kept as a condition. A made row sets it; a find compares a `BOOLEAN` column as one, as H2 compares no text with it |
| `IS NULL` | Kept as a condition with no value. A made row writes NULL; a find asks for `IS NULL` |
| `IS NOT NULL`, or a comparison after `NOT` | Left out: no one value meets it |
| `= 'ACTIVE'`, `= 300` | Kept as a condition with its value. In a local start, the agent writes each literal's value on the run's `values` line, by its place in the shape, and the record reader reads it as a value bound there |
| A unique key of several columns | A made row gets a fresh value in each of its columns that isn't a foreign key, so its key differs from the row it was copied from |
| A foreign key of several columns | Not yet: the catalog keeps each foreign key's columns one by one, without the key's name, so it can't tell one key of two columns from two keys |

`StatementReader.fixedConditions` finds the fixed values, beside `read`, so the comparisons the other readers use
still each have a placeholder.

**Proved by.** `ShapesTest`, `SqlValuesTest`, `RecordReaderTest` and `LiteralConditionTest`: a literal's value kept by the shape, written by the agent, withheld for a statement naming a secret, and read as a lookup's condition. `FixedConditionsTest`: true, false and NULL read, NOT and IS NOT NULL left out. `FixedConditionRowsTest`:
the only code value inactive and the only office closed, a row made for each lookup is found by it.
`KeyedRowTest`: a code value copied from the only one, under a unique key of the code and the value, is made.

### 7. A second application, and a mock checked on its SQL

**The problem.** Most rules of the last forty commits came from one application's failures, and the new creates have
run on no other. The mock is checked against Fineract on two creates, by status and by each error's field and code,
not by the SQL it records, which is what the explorer reads.

**The change.** Drive the new creates on prison-api and the JHipster sample before adding more rules from Fineract.
Extend the agreement check to each create's statements and which values each compares, recorded from the application,
with a distinctive value in each case so the values compared can be told apart. The maintainers agreed both.

The agreement check now also compares the SQL each case causes. Each side's record is read as the explorer reads a
try's, for the lookups of the case's distinctive values and the table an INSERT made a row in or reached; a value of
fewer than four characters, such as a frequency code of 2, is left out, as unrelated statements bind it too. The
first run found the mock wrong on a delinquency bucket that doesn't exist. The mock skipped the lookup on loan
products, and on working-capital products it responded with a bare 500, copied from a Fineract started without
`java.lang` open, which can't write that error; the loop now gives an application the openings its build declares.
Fineract
responds 404 after the lookup. The mock now does the same, and a new case checks the short name's length rule. Every
case agrees on Fineract, SQL included. The JHipster and prison-api cases of the mock, the client notes and visits,
can't be checked this way until those applications are kept running beside it.

The JHipster sample's first two drives made 6 of its 10 creates. Three of the four stops aren't the explorer's: two
account actions need a key sent by mail or the current password, and the password reset takes an email as plain text.
The fourth, the operation, showed two gaps:

| Gap | What the record showed | State |
|---|---|---|
| A row named by a foreign key and saved with no read first, as a JPA provider saves it | The INSERT failed with H2's 23506, its foreign key's column bound to a marker the try sent; no query looked the row up | Done: the failure is read as a lookup of the table the key refers to that found nothing (`MissingParentsTest`) |
| A create whose body holds the id of the row it makes | `error.idexists` while the body held an id; without it the try went on to the INSERT. The rules put the id back after the next failure | Done: the INSERT in the failed save's exception named `id`, read as a field to send; the database's own text is now left out of an exception's message (`FailureTextTest`, `SmallLendingNotesTest`), and the operation is made |

### 8. Server errors the application should have rejected

A 500 the creates meet on the way to a 2xx can be a fault of the application's: on Fineract, a product naming a
bucket that doesn't exist gets a bare 500, and a loan with a term of millions of periods fails computing a date. Each
server error a create meets is kept with the create's results, with its request, its exception and frames, and its
cause. One whose cause is the application, a value it doesn't validate or a missing row it doesn't check for, is
confirmed, cut down to the fields that cause it, and gets a generated test expected to fail, which expects a 4xx.
The explorer still doesn't look for server errors. The maintainers accepted the decision,
[A server error the explorer meets whose cause is the application gets a generated test expected to fail](decisions/0115-a-server-error-the-explorer-meets-whose-cause-is-the-application-gets-a-generated-test-expected-to-fail.md);
keeping the evidence comes now, the tests with the generated tests' steps.

### Later: borrowed from the research

| Idea | Where from | For |
|---|---|---|
| Delta debugging, which narrows a failing body to the fields that cause it | Zeller's ddmin | The fallback, which can't isolate a rule between two fields |
| A catalogue of dependencies between parameters, and a solver for them | Martín-López's IDL and IDLReasoner | Rules such as "a start type needs a bucket" |
| A map of which request makes which resource | RESTler's producer-consumer inference | The map from tables to creates in step 2 |
| A log of each field's change, with the rule and the evidence, per try | The review | Answering "why did try 7 send this" from a run's results |


## The way of working

A real run of Fineract takes about 21 minutes, and a fix that only a real run shows costs a run each try. Work in
three steps, each only after the one before passes.

### 1. Fast tests, offline

Every route that fails in a run becomes an offline test first:

| Tool | Where | What it does |
|---|---|---|
| The small lending API | `local-start/src/test/java/.../explore/lending/` | `SmallLending` serves the routes, `Lending` and `LoanRules` hold the tables and rules, `LoanCharges` the charges, `LendingRecord` writes the agent's SQL record, `SmallLendingExploredTest` runs the real explorer on it, and `SmallLendingTargetedTest` runs it on chosen routes |
| The small lending API's creates in the order of the tables | `SmallLendingCreatesTest`, `CreatesOnLending` | The API's tables are an H2 database with foreign keys, made from `lending.sql` and served as the agent serves a stand-in, so `CreatesRun` runs on it as on a real application. Each create at the top level must be made |
| The small lending API checked against the application | `LendingAgreementTest`, `Agreement`, `agreement-cases.json` | Each case changes a valid body of a create; both must say the same about the case's fields, as each error's field and code. Run with the application kept running, given by `AIRGAP_AGREEMENT_URL`, `AIRGAP_AGREEMENT_HEADERS` and `AIRGAP_AGREEMENT_BODIES`, a folder of its valid bodies kept outside the repo; skipped without them. A gap is fixed in the small API, so a rule added to it behaves as the application's does |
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
| Start | Once, a task in the init script writes the `characterizationTest` task's JVM arguments, class path and working folder to a JSON file. Then the application starts with plain `java` from that file, with JDK 25, `FINERACT_HIKARI_JDBC_URL=jdbc:postgresql://db.prd.example.invalid:5432/fineract_tenants` and `FINERACT_DEFAULT_TENANTDB_HOSTNAME=db.prd.example.invalid`. It serves after about 42 seconds, on port 8080; through Gradle it takes 90 |
| Its SQL | Only the tests' airgap agent is kept, with `run=test` changed to `run=local-start`, so the SQL record keeps bound values: `fineract-provider/build/airgap/characterizationTest/calls-sql.jsonl`. A statement's text is written once for each shape, so read it from the whole file. A second Java agent starts H2's TCP server on port 9092, until the stand-in starts the server itself; connect with `jdbc:h2:tcp://localhost:9092/mem:fineract_default`, user `sa` |
| Ready | `curl http://localhost:8080/fineract-provider/actuator/health` responds 200 |
| Requests | Base `http://localhost:8080/fineract-provider/api/v1`, basic login `mifos` with the demo password, header `Fineract-Platform-TenantId: default`, JSON bodies |
| Its data | Starts without the explorer's rows: make what a replay needs first. A loan needs an active client (`active: true`, `activationDate`), a loan product (the body in `testing/airgap-local-start.json`) and `principal` |
| Stop it | Before a local-start run, which needs the same port |

A replay that gets the same response as the run shows the cause is in what the explorer sent. The agent writes bound
values to the SQL record only in a local-start run, so the agent kept running needs `run=local-start`.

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
| Findings the review of the creates' batch left open | Fixed: a repeat of a route given a fresh row is answered from its response (`RepeatsTest`); a nested update or delete is sent the parents its fresh row was made under (`LastMadeTest`); a written row's value prints with its quotes escaped (`ExpectedRowTypeTest`). Kept: loading one table's state restarts every sequence behind its highest id, as a sequence several tables share, such as Hibernate's, is named in no column's default; the tables a test compares stay in a static list, as the rows it keeps before its request are a copy in the shared stand-in database, so generated tests can't run in parallel whatever the list does; an id a test's path or row check holds stays a value, as the state it loads holds the row and the table's next identity value | Open: the collateral update whose expected change depends on a row of a table its state doesn't load. Load the rows a written row's foreign keys refer to |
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
| 5 | The explorer in the order of the tables, step by step, each step through the three steps of the way of working | [The steps](#the-steps) |
| 6 | The design review's fixes, in their order, before steps 5 to 9 | [What the design review found](#what-the-design-review-found-and-the-order-of-the-fixes) |
| 7 | What the creates' drives and the second review found, in its order | [What the creates' drives and the second review found](#what-the-creates-drives-and-the-second-review-found) |

Check CI's Build run after each push, and fix a failure first.

How the repo's builds run in an AI assistant's sandbox, and the rules for code and docs, are in
[the agent guide](../AGENTS.md).
