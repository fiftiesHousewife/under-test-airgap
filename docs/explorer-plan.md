# The explorer: the plan

The plan for the [test bench's](../GLOSSARY.md#test-bench) explorer, for the maintainers who change it. Its centre
is making the explorer's [creates](../GLOSSARY.md#create) give the same result from one run to the next, so a fix to
one create can't quietly break another: how values are made, how the explorer keeps what it tried, how it measures a
fix, and the state of the [stand-in](../GLOSSARY.md#stand-in) database each create starts from. It also holds how a
field's value is chosen, server errors, the way of working, and the open work carried over from the explorer's
earlier plans, which it replaces. The research behind it is in the research documents linked from
[the agent guide](../AGENTS.md).

How its code is to be restructured, around one model for each create, is in
[the explorer simplification plan](explorer-simplification-plan.md).

The application the explorer is tried on most is a large banking API, called **the trial application** here. A
**drive** is a test bench run with `-Pairgap.createsOnly`: the application starts, the explorer sends every POST endpoint
in the order of the tables, and the loop keeps the application running. A POST endpoint is a
[create](../GLOSSARY.md#create) once it has succeeded. The words for the state each POST endpoint starts from,
[stage](../GLOSSARY.md#stage), [starting rows](../GLOSSARY.md#starting-rows),
[write sequence](../GLOSSARY.md#write-sequence), [prerequisite](../GLOSSARY.md#prerequisite) and
[dependent row](../GLOSSARY.md#dependent-row), are in the glossary.

## What the explorer does

The explorer sends requests to an application on [the test bench](../GLOSSARY.md#test-bench) and keeps each request
with a 2xx as a [behaviour](../GLOSSARY.md#behaviour) for the generated tests. It works from the SQL each request
causes, which airgap's own JDBC driver records with the values bound to each statement. Today it works in this order:

1. **Find the endpoints.** The explorer reads the application's API document, if it has one. It also takes the routes
   the agent reads from the web framework's registry once the application has started, and follows the forms and
   links on each page.
2. **Read the schema.** The explorer connects to each stand-in database through an H2 TCP server, which the stand-in
   starts only in a test bench run, on the loopback address, with a password made for the run. It reads each table's
   columns, foreign keys and unique constraints, and puts the tables in [levels](../GLOSSARY.md#table-level). The
   schema's foreign keys set only the first order to try.
3. **Map each parameter to a column.** Each field is sent its best value first. In a
   [marker request](../GLOSSARY.md#marker-request) each field holds a
   [unique value marker](../GLOSSARY.md#unique-value-marker). A marker in the SQL record can only have come from one
   field, so the explorer maps the field to the column it reached, and writes the
   [endpoint-to-SQL mapping](../GLOSSARY.md#endpoint-to-sql-mapping).
4. **Run the creates.** Stage 0's [starting rows](../GLOSSARY.md#starting-rows) are the
   [reference data](../GLOSSARY.md#reference-data) and the explorer's login. Each POST endpoint runs in isolation, from its
   [stage](../GLOSSARY.md#stage)'s starting rows, through the tries in
   [How a field's value is chosen](#how-a-fields-value-is-chosen). The next stage's starting rows are the stage's,
   with the rows each create that succeeded added or changed, kept when it succeeded. No request is sent again.
5. **Make rows with SQL only where a lookup needs one.** A [row made with SQL](../GLOSSARY.md#row-made-with-sql) is
   built from the failed lookup's conditions, from a row of the same table if there is one, and from fillers for an
   empty table. It takes a key the database generates, far below the markers, and serves only the field that asked.
   The SQL is part of the asking create's write sequence.
6. **Read, update and delete only rows the creates made.** These routes start from the top stage's starting rows. A
   GET reads a row a create made, by the column its marker request showed. A PUT and a DELETE each get a fresh row,
   made by sending the table's create again just before the request.
7. **Keep the seed rows.** The rows each kept behaviour relied on and didn't make itself come from the stages' saved
   copies. They become the seed rows of the component written for testing.

A table's maker is the create whose 2xx's INSERT into the table bound one of its unique values. A row's state that a
create needs is reached through the [actions](../GLOSSARY.md#action) on the row's path, as the next section sets out.

## Why

A drive of the trial application takes about ten minutes: about two to start, and about seven for its 1,084 requests.
In the last four drives, 48, 48, 27 and 30 POST endpoints succeeded. A fix that let one succeed often broke others
that had nothing to do with it, for example:

1. A [row made with SQL](../GLOSSARY.md#row-made-with-sql) during the survey, before the login, meant the offices
   create was not learned as the creator of the offices table.
2. The fix learned a table's create from the first table its INSERT reached. The offices create looks up its parent
   office first, so the create ended before its INSERT, and again was not learned.
3. A failed try read the signed-in user's row, id 1, which the application reads on every request. The body's
   `officeId` was also 1, so the explorer matched the row to `officeId`, made a fresh user, id 6, and sent 6 as the
   `officeId` of every later create in the run.

Three habits in the code cause these failures:

| Habit | Where it fails |
|---|---|
| A value is matched to a field, a row or a lookup by being equal | Works for a [unique value marker](../GLOSSARY.md#unique-value-marker), such as `1466167`. Fails for a plain value, such as `1`, `true` or the run's date, which many fields and rows hold |
| State kept for the whole run | One wrong guess in one create (a row's replacement, a table's create, a dead end) changes every later create, and the log doesn't show it |
| Results depend on the order the creates run in | A fix that changes one create changes which rows exist, which create is learned first and which row is newest, so other creates change too |

## The plan, in short

1. **One maker of values.** Every value a try sends comes from one class, and carries where it came from: its
   source and, for a row's key, the table and the row. No rule matches a value to a field by equality.
2. **A ledger of each create's guesses.** Each create keeps, per field, each value tried, why, and what the
   application did with it. The next try is chosen from the ledger. Only what a 2xx proves passes to the next
   stage: the request that succeeded, and the table its rows went to.
3. **A test for each POST endpoint.** A JUnit test factory runs the explorer's tries for each POST endpoint, one at a
   time, from its stage's starting rows, through the same code as a drive. Each endpoint writes a folder of its tries
   and its write sequence, and fails if it loses a 2xx it had.
4. **Each POST endpoint runs in isolation, from its stage's starting rows.** Its [stage](../GLOSSARY.md#stage) is 0 if
   its [prerequisites](../GLOSSARY.md#prerequisite) are all in the reference data, otherwise one more than the highest
   stage of their makers, found by running it.
   Before each create the stand-in database is put back to its stage's starting rows, from a copy kept inside H2, table
   by table: only the tables changed since the copy, and a table made since dropped, in a second or two. When a create
   succeeds, the rows it added or changed are kept beside the copy, and H2's script of any table it made. The next
   stage's starting rows are the stage's with each success's kept rows added. Keys aren't set back, so two successes'
   rows never share a key. Each create's guesses stay with that create.
5. **Results that don't depend on the order.** Tests on the small lending API run each stage's creates in several
   shuffled orders, and with every table's keys starting at 1, and require the same POST endpoints to succeed.
6. **Learning tests.** Small tests, run against the trial application kept running, each from a stage's starting
   rows, each asking one question about how the application behaves. Their results set the explorer's rules.
7. **The brittle places listed,** each with the step that removes it.
8. **The gaps the regressions show,** each with what closes it: the small lending API's cases recorded from the
   trial application, a try's changes grouped, the body that got furthest kept, values tried and failed ruled out, and
   values tied to the parameter the code read.

[The steps](#the-steps) build these in another order. Steps 9 to 13, from [What the regressions show](#8-what-the-regressions-show),
come before the rest still open, as each fix waits on them. Saved copies, learning tests and the test for each POST endpoint
come first, as they make every later step quick to measure. The maker of values and provenance come next, as stages
need them to map keys. Stages follow. The ledger comes last, and only where it is still needed.

## 1. One maker of values

### Where values are made now

Values are made or rewritten in about 70 places in about 40 classes, most under
[`explore/creates/`](../airgap-test-bench/api-explorer/src/main/java/io/github/fiftieshousewife/airgap/testbench/explore/creates/). Each
returns a plain `String`, and the body is a `Map<String, String>`, so the source of a value is lost as soon as the
value is put in the body. `FieldStates` keeps a state per field, but not per value, and `MadeRows.pointed` rewrites
values after the state was taken.

| Kind | Class and method | What it makes |
|---|---|---|
| Markers | `FirstBodies.marked`, `UniqueValueMarkers.forField` | Each field's first marker |
| | `FirstBody.fresh`, `FirstBody.freshNumber` (through the function `FirstBodies.of` builds) | A new marker, for a clash or a field needed again |
| | `SentBody.markerAgain`, `SentBody.fresh` | The first marker again, or a new one |
| | `SharedExamples.again` | A number marker for a plain number several fields share |
| | `FirstBody.freshFor` | A whole body with fresh markers, to make another row (`RequestedCreate.madeAgain`) |
| | `UniqueValueMarkers.cut`, from `CreateTries.cut` and `GivenValues.cut` | A marker cut to a column's size |
| Examples | `FirstBodies.given`, `FirstBodies.exampleOf` | The document's example; `true` for a true-or-false field; a type's plain value from `JavaTypes.plainOf` |
| | `OperationCreates.exampleOf`, `DocumentExamples.of` | An example borrowed from a field of the same name elsewhere in the document |
| | `RequestedCreate.exampleOf`, `CheckedRequired.example` | A value that meets a validator's checks, for a field the try lacked |
| | `FailureChanges.missing`, `FirstBody.plainOfType` | A field the document lacks, with a plain value of its type |
| | `FailureChanges.exampleAgain`, `ExampleOrOut.of` | The example again, after a marker was blamed |
| Dates | `FirstBodies.dated`, `FirstBody.dated` | The run's date, in the example's pattern |
| | `FirstBody.later` | A week after the run's date |
| | `FirstBody.plain` (text) | The run's date, for a text field with no example |
| | `GivenDates.of`, `PatternDates.of`, `SentDates.inSentPattern` | A date in a range a message states, or rewritten in a pattern another field sent |
| Plain values | `FirstBody.plain` (number), `CreateTries.plain`, `NumberInputs.PLAIN`, `TypedMessages.plain` | `1`, or a type's plain value |
| | `HeldMarkers.unheld` | The plain number moved up until no other field holds it |
| | `ColumnFits.of` | `1` for a number column, or the value cut to the column |
| Fitted values | `AllowedValues.fitted`, called from `SentBody.moveTo` and `FirstBodies` | Every value, rewritten to fit the field's constants and limits |
| From a failure | `GivenValues.offered`, `ClosedSets.combined`, `OfferedValues.of`, `TypedMessages.listed`, `Rejections.mostCharacters` | A value a message lists or the code holds |
| | `TakenValues.offers`, `TakenValues.after`, `CheckedOffers.of` | A value the code compares with, or one after it |
| | `OtherValues.sentNext` | Each other value of a field's documented set, in turn |
| | `FailureChanges.flipped`, `GivenValues.switchedOff` | A true-or-false value flipped |
| Rows | `LookupChanges.toRow`, through `SqlRows.found` and `ConditionRows.find` | The key of a row that meets a lookup's conditions |
| | `LookupChanges.rowMade`, from `CreatesInOrder.make` (`SqlRows.logged`, `ConditionRows.make`, or another create run) | The key of a row made for the field that asked |
| | `MadeRows.pointed`, from `RequestedCreate.sent`; the pointer set by `ActionStates.fresh` | A fresh row's key in place of the key the field held |
| Path values | `ParentRows.of`, `LastMade.rowOf`, `RowAction.values` | A parent row's key in the path, and an action's fixed values |
| Kept values | `SentBody.drop`, `SentBody.restored` | A value left out and sent again |
| List items | `GrownLists.items`, `GrownLists.grow`, `ListItems.of`, `ListCount` | Items of a list, from a message or the code's values |

### The design

Each value a try sends is a `SentValue`, made only by a class `ValueMaker`, one per create:

| Part of a `SentValue` | What it holds | Example |
|---|---|---|
| `text` | The text sent | `1466167` |
| `source` | One of a closed list: `MARKER`, `EXAMPLE`, `BORROWED_EXAMPLE`, `RUN_DATE`, `LATER_DATE`, `PLAIN`, `FITTED`, `OFFERED`, `OTHER`, `FLIPPED`, `ROW`, `ROW_MADE_WITH_SQL`, `FRESH_ROW`, `PATH`, `ITEM`, `GIVEN` | `ROW` |
| `row` | For a row's key: the table, the key column and the key. Empty for any other value | `m_office`, `id`, `1` |
| `from` | The value it replaced or was fitted from, if any | The marker a fitted value came from |
| `rule` | The rule that chose it, by class and method | `LookupChanges.referenced` |
| `unique` | Whether the text is unique in the run: true for a marker, false for `1`, `true` or a date | `false` |

The rules for the maker:

- The body becomes `Map<String, SentValue>`. Only the sender turns it into text. A rule can't put a plain string in a
  body, so the compiler finds every place that makes a value outside the maker.
- Every place in the table above calls the maker, with its reason. `AllowedValues.fitted` runs inside the maker, so a
  fitted value keeps its source and `from`.
- A rule that needs the field of a value reads the provenance:
  - a lookup in the SQL record is tied to a field only if the field's `SentValue` is `unique`, or is a `ROW` of the
    lookup's table with that key;
  - a value that is not unique and is held by two fields, or by a field and a row read for another reason, is
    **ambiguous**. The rule writes `AMBIGUOUS` in the ledger and doesn't guess. The next try may send one of the fields
    a marker to tell them apart, as `SharedExamples` does now for one case.
- The rows each request reads with any body, such as the signed-in user's, are not the body's. The explorer finds
  them by comparing two tries of the same POST endpoint whose bodies differ only in markers: a row both read is not
  tied to any field, with any value a field sends. A request that changes nothing, sent before the first create,
  gives the first list.

`MadeRows.pointed` goes. A fresh row is a `SentValue` with source `FRESH_ROW` and its own `row`, put in the body by
the create that made it, for that create only.

## 2. A ledger of each create's guesses

### What the ledger holds

`CreateLedger` is one per create, kept across the create's [passes](../GLOSSARY.md#pass). It holds a line per try per
field:

| Part | What it holds |
|---|---|
| The try | Its number and the request's id |
| The field | The field's name |
| The value | The `SentValue`, with its source, row and rule |
| The outcome | What the application did with the value, read from the SQL record, the exception and the response |

The outcomes are a closed list, each with its evidence:

| Outcome | Evidence |
|---|---|
| `WRITTEN` | An INSERT or UPDATE bound the value to a column, which the outcome names |
| `FOUND`, `NOT_FOUND` | A lookup by the value, its table and column, and whether a row met it |
| `CLASHED` | An INSERT that broke a unique key wrote the value |
| `TOO_LONG`, `OUT_OF_RANGE` | The column and its size |
| `BLAMED` | A sentence of the response, or the exception's frame, names the field or quotes its unique value |
| `NOT_TAKEN` | A message lists the field as one the application doesn't take |
| `ACCEPTED` | The try got a 2xx with the value |
| `AMBIGUOUS` | The value can't be tied to this field alone |
| `UNSEEN` | No evidence about the value |

### How the next try is chosen

The rules that choose the next try ask the ledger, not state of their own:

| Question | Today | From the ledger |
|---|---|---|
| Has the field been in this state? | `FieldStates.visited` | Was a value of this source sent to the field? |
| Was this constant sent? | `AllowedValues.alreadySent` | Was this text sent to the field? |
| Which field holds a marker? | `HeldMarkers.held`, `SentBody.fieldHolding` | The current body's `SentValue`s |
| Which lookup did a row field ask for? | `ChosenRows.tables`, `ChosenRows.askedFor` | The `row` of the field's values, and the `NOT_FOUND` outcomes |
| What did a dropped field hold? | `SentBody.dropped`, `HeldMarkers.released` | The field's last value with an outcome other than `BLAMED` |
| Which other values are left? | `OtherValues.left`, `first`, `firstState` | The documented set less the values sent |
| What did the first fallback leave out? | `FallBacks.leftOut`, `failure` | The fields left out in the try the fallback made |

Each step that moves a class onto the ledger keeps the class's rule and its tests. The rule reads the ledger in place
of its own map.

### Local unless proved

Once each create runs in isolation ([section 4](#4-stages-and-starting-rows)), most of this holds by itself: only a
table's maker and a create's write sequence cross from one create to another. The ledger is then built only as far
as a create's own guesses still cause a measured failure, starting with the `outcome` line in the log.

A guess stays in the create's ledger. It passes to the next [stage](../GLOSSARY.md#stage) only with proof:

| Fact | Proof | Until proved |
|---|---|---|
| C is table T's maker | C got a 2xx, and its INSERT into T bound one of C's unique values | Each create that may make T is a candidate; between two, the first by route name (see [section 4](#4-stages-and-starting-rows)) |
| A fresh row replaces row R | Not shared: the fresh row is the create's own | |
| An action leads row R to a dead end | The row's state, read from the database, is the same after each action | Local to the create that walked it |
| A row made with SQL serves a lookup | The create that asked got a 2xx with it; the row is then made again, with the same SQL, in the next stage's starting rows | Offered to the field that asked only, as `MadeKeys` does now |
| A value doesn't work for a field | Not shared | |

### The log

`explore-sources.jsonl` ([schema](../schema/airgap-explore-sources.schema.json)) changes:

- The `try` line's `sources` becomes an object per field: `source`, `rule`, and `row` (table, column and key) where
  there is one. Values from the settings stay withheld, as in `explore.jsonl`.
- A new `outcome` line per try holds each field's outcome and its evidence.
- A new `fact` line is written when a guess is proved, with the create and the try that proved it.

The schema changes in the same commit.

## 3. A test for each POST endpoint

### What it does

`EndpointTests`, in `test-bench`'s tests, is a JUnit `@TestFactory`: one dynamic test for each POST endpoint, in
one container for each stage. It runs the explorer's own create code, `CreatesRun`, one endpoint at a time, against
an application kept running. Each endpoint passes or fails on its own, so a fix that breaks another endpoint shows
as that endpoint failing.

```
stage 0
  ├─ POST /offices          passed
  ├─ POST /clients          failed: no office row, waits for stage 1
  └─ POST /codes            passed
stage 1
  └─ POST /clients          passed
```

Stage 1's container is made only once stage 0's tests have run, as the POST endpoints that moved are known only
then. For each POST endpoint the test:

1. Puts back its stage's saved copy of every stand-in database (see [section 4](#4-stages-and-starting-rows)).
2. Runs the endpoint's tries through `CreatesRun`, with a fixed salt. The salt is the number each run's markers are
   made from, so two runs with the same salt send the same markers.
3. Writes the endpoint's folder.
4. Compares the endpoint's outcome with the approved one.

Once a stage's tests have run, the next stage's starting rows are made from the rows its successes kept, and saved.

### The folders

```
<results>/
  stages/
    stage-0/     a script per stand-in database, for a later run; this run keeps its copies inside H2
    stage-1/
  endpoints/
    post-offices/
      tries.jsonl          each request, its status, the SQL lines it caused, where each value came from
      write-sequence.json  the requests that make its row again, each key kept by the row it stands for
      outcome.json         its stage, how it ended, how many tries
  approved/
    post-offices.json      the approved outcome
```

The stages' copies let one endpoint run in isolation: `-Pairgap.endpoint=post-offices` runs only that
endpoint, from its stage's copy, as Gradle's `--tests` filter can't choose one dynamic test by its name.

### Passing and failing

| Outcome against the approved one | Result |
|---|---|
| The same | Passes |
| An endpoint that had a 2xx has none, or moved to a later stage | Fails |
| An endpoint newly reaches a 2xx, or moved to an earlier stage | Passes, and is listed in the test's report. `-PapproveEndpoints` approves it |
| An endpoint fails from a stage below the one it is approved at | Waits, and passes: a later stage runs it again |
| No approved outcome yet | Passes, and is listed |

An endpoint with no 2xx also holds why, in `outcome.json`: its last try's status, the codes the stand-in database
rejected that try's SQL with, the stop's text, and a `cause` that says whose work is next. None of these is compared.

| `cause` | Shown by | Whose work is next |
|---|---|---|
| `schema` | The database rejected the application's SQL as naming a table or column its schema lacks | The application's, where the schema is its own migrations'; else the schema the loop inferred |
| `server` | A 5xx with no such error | Reading the server error's cause |
| `not_sent` | Another create wrote no row this one needs | That create's |
| `switched_off` | Every try of the endpoint responded 404, as a route the application didn't register does to any body, or a try failed on a branch over a [switch](../GLOSSARY.md#switch) | The explorer's: setting the switch, as [the switches plan](application-switches-plan.md) says; not built |
| `stand_in_needed` | A try reached a system outside the application that no [stand-in](../GLOSSARY.md#stand-in) covers, and the agent blocked the call | The loop's: it puts a stand-in in the system's place and sends the request again (see [When the explorer is done](#when-the-explorer-is-done)) |
| `application` | The application's own fault: a statement that fails on the real database too, or a server error whose cause is the application's code | The application's team: the endpoint gets a generated test expected to fail |
| `values` | A 4xx to the values sent | The explorer's, or a stage's where the row a value refers to is missing |

Outcomes are approved only once two runs in a row agree, so the order tests of [section 5](#5-results-that-dont-depend-on-the-order)
come from the same runs.

### Where it runs

| Application | Where |
|---|---|
| The small lending API | In `./gradlew check`, as `SmallLendingEndpointsTest`: the test starts the API itself, writes its folders to `airgap-test-bench/api-explorer/build/endpoints/`, and compares with the approved outcomes in `approved/` beside the test, in its resources |
| The trial application, kept running | By hand, as `KeptRunningEndpointsTest`, run only when given `-Pairgap.running=<loop folder>/running.json`, with `-Pairgap.results=<folder>`. Its folders and approved outcomes live in the trials' folder, so this repo holds no application's name. Stage 0's copy is saved in the first run into a folder and put back by every later run |

A fix is measured on the endpoints it is for, not on every endpoint:

| Property | Runs |
|---|---|
| none | Every POST endpoint |
| `-Pairgap.endpoints=failed` | Only those whose approved outcome has no 2xx: on the trial application, about a third of the time of a whole run |
| `-Pairgap.endpoints=<folder>,<folder>` | Only those named, by their folders' names, as `post-api-loans` |

A whole run comes once a batch of fixes is done, as the full check does, to find an endpoint a fix lost.

The test class is general. It reads the POST endpoints from the API document, and where the application serves
and its login from `running.json`.

### What it needs from the loop

`running.json` ([schema](../schema/airgap-running.schema.json)) holds what the test needs: `base`, `headers`, `user`,
`record`, `report`, `api_document`, the POST endpoints and their fields; `start`, the command that started the
application, whose class path the code readers (`FaultNullKeys`, `FaultChecks`, `FaultCodeValues`, `BodyConstraints`)
read; and `settings`, the explore settings, with fixed path values and the login.

The exceptions each request met are read from `calls-requests.jsonl` beside the record, by the request id the test
sends in its header, as in a drive.

### The same code path

`CreatesFirst.sent` sends a try through the explorer's `Tries`, which logs it in `explore.jsonl`. The step that adds
the test first moves sending and logging into a class both use, with no change to what a drive sends. The test
builds `CreatesRun` through the same builder `CreatesFirst.ran` uses.

The [test-the-explorer-interactively](../.github/skills/test-the-explorer-interactively/SKILL.md) skill names the
test in place of the replay by hand.

## 4. Stages and starting rows

### How a stage runs

Each POST endpoint runs in isolation, from the [starting rows](../GLOSSARY.md#starting-rows) of its
[stage](../GLOSSARY.md#stage), and the database is put back to them before the next. Its rows are
[dependent rows](../GLOSSARY.md#dependent-row) of its prerequisites, which the creates of the stages below made.

1. **Stage 0's starting rows.** The application starts. The first pass runs every create in order on one database,
   with no put-back, and finds the login, which may be a two-factor login found through the creates. Stage 0 is the
   databases as that pass left them: the [reference data](../GLOSSARY.md#reference-data), the rows of the login, and
   the rows the creates that succeeded made. Only a create at the top level that failed gets an isolated run.
2. **Find each POST endpoint's stage.** Put back stage 0's copy before each POST endpoint and run it. One that gets a
   2xx is at stage 0. One whose lookup finds no row in a table moves to one stage above that table's maker, as proved in
   [Local unless proved](#local-unless-proved). Repeat, from each stage's starting rows, until no POST endpoint moves,
   at most as many rounds as there are stages. A run shows one missing prerequisite at a time, so this loop finds them.
   The schema's foreign keys give only the first order to try.
3. **Keep each success's rows.** When a create gets a 2xx, keep, for each table changed since the stage's copy,
   the rows the table holds and the copy doesn't: the rows it added and the rows it changed. For a table it made,
   keep H2's script of the table.
4. **Make the next stage's starting rows.** Put back the stage's copy, add each success's kept rows in a fixed order
   with checks of foreign keys off, a changed row replacing the row it was, and save a copy. No request is sent
   again, so a create that succeeded once can't fail the second time. A kept row that clashes with one already
   there is listed on the console.
5. **Run each POST endpoint of the next stage** from that copy, and so on up the stages.

| Case | What happens |
|---|---|
| A cycle of creates, each needing a row of the other | The creates of the cycle form one stage, and run together from its starting rows, as `TableLevels` breaks a cycle of tables at a nullable key |
| Two creates may make a table | The maker is the one whose 2xx's INSERT bound one of its unique values; between two such creates, the first by route name, so every drive chooses the same |
| A create needs two rows of one table, such as a transfer between two accounts | The table's maker's write sequence is sent twice when its stage's rows are made, the second time with fresh markers |
| A step sent again clashes with a unique key, as two creates sending the same documented name do | The step is sent once more, with fresh markers in place of the clashing value; logged |
| A step sent again doesn't get its status | Logged as a failed replay. The create's dependents run as if it had no 2xx |
| A prerequisite whose maker has no 2xx | The POST endpoints that need it run with a row made with SQL where the lookup's conditions allow one, marked as such, and that SQL is part of their write sequence |
| A login done again inside a stage | Its stage's copy is saved again after it, so the next put-back keeps the login |
| Another stand-in database, such as the trial application's tenants database | Saved and put back the same way, each from its own H2 server |

### The first version, built

Built before the maker of values and provenance, which the write sequences above need:

| Part | How it works now |
|---|---|
| Finding stages | Every POST endpoint runs in isolation from stage 0. Each still stopped runs again from each next stage's rows, until a stage adds no endpoint. No missing row is read to place an endpoint |
| A stage's rows | `StageRows` puts back the stage below, runs each endpoint that succeeded from it through the explorer again, in route order, with its own test's salt and no put-back between them, and saves the result. The explorer finds the rows each needs, so no key is mapped |
| A row a stage's rows hold | Each run is told which create wrote each table there, as `MadeRows` is told of a row its own run wrote, so the explorer finds the actions on that row, and makes a fresh row by running that create again with a salt of its own |
| The test | A container of tests per stage, made once the stage below has run. A stop below the stage an endpoint is approved at is `WAITING` and passes; a success from a later stage is a loss |

On the small lending API, four endpoints succeed from stage 1 that stopped from stage 0. Replaying write sequences
replaces running the explorer again once steps 5 and 6 are built, if it is faster for the same outcomes.

### Putting back

A stage's copy is a script of each stand-in database, from H2's `SCRIPT TO`. Putting it back runs
`DROP ALL OBJECTS`, then `RUNSCRIPT FROM` that script. One way back covers everything: rows, keys, sequences and
any change to the schema, so a create sent again gets the same keys. `SavedCopies`, in the explorer's `sqlrows`
package, does both over the explorer's own connection to each database's server, through the dialects' `Sql`.

Putting back only the tables that changed, as the dialects' `Baseline` does for reference data, would be faster.
It is left until the learning tests show the 2 to 3 seconds a put-back takes matters.

### The generated tests and the explorer's later steps

These assume one database for the whole run today. With stages:

| Part | Starts from |
|---|---|
| A generated test class | Its stage's saved copy, made again by sending the stage's write sequences in its setup |
| The routes after the creates: GETs, PUTs, DELETEs | The top stage's starting rows |
| The seed rows read back at the end | The stages' copies, not the database at the end of the run |
| The tables' classes, the endpoint-to-SQL mapping | The SQL record, with each line marked with the stage it ran from |

### What the experiments measured

On the trial application kept running, with identity keys and its cache set to "No cache", 287 tables in its main
stand-in database and about 6,000 rows:

| Measure | Result |
|---|---|
| Saving a copy | 50 to 100 ms; a 7.8 MB script |
| Putting it back under the running application | 2.0 to 3.2 s: about 0.1 s to drop, the rest to load. Loading the same script into a new database in another JVM took 0.3 s |
| One request, sent with curl | About 28 ms |
| A drive's time per try not spent on one plain request | About 360 ms: the drive's creates took about 7 minutes for 1,084 requests. A failing request may cost the application more than a plain one; where the time goes is not measured |
| The same 201 requests from a drive, sent twice, each time from the same saved copy | Every status the same. Three 400 responses listed their validation errors in another order |
| The same 201 requests on a fresh start, then again after putting back a copy taken on that start | Every status and all 13 2xx responses the same, keys included. The same three 400s differed in order only |
| The tables 194 failed requests wrote | Two command logs and one catalog table, nothing else |

These show that putting back a copy gives the same state as a fresh start, for one sequence of requests sent in the
order it was recorded. They don't show that a write sequence sent again from another stage's rows, or beside
another create's, gets the same 2xx. The first learning tests ask exactly that.

### Limits

| Limit | What to do |
|---|---|
| An application that caches rows (Spring's caches, Hibernate's second-level cache) keeps rows a put-back took away | A learning test compares a fresh start with a put-back for each application. The agent, in the application's JVM, could clear Spring's caches after each put-back |
| An application that takes keys from a block held in memory (Hibernate's pooled or hi-lo generators) clashes with its own keys after its sequence goes back | A learning test: insert, put back, insert again |
| A background job that writes while a copy is put back | Put back only between requests. A learning test lists the tables written while no request is sent |
| A create that changes the schema, such as one that makes a table | Put back with the full script. Logged |
| `DROP ALL OBJECTS` also drops users other than the one connected | The explorer connects as the application's own user, or the full script is used only where that holds |

### What it costs

| Part | Estimate |
|---|---|
| Putting back before each of about 146 POST endpoints | 5 to 8 minutes at 2 to 3 s each |
| Finding the stages | One more run of each create that moves, per stage it moves |
| Making each stage's rows | One put-back, the stage's write sequences at about 28 ms a request, and one copy |

A drive's budget is set once the learning tests have measured these on the trial application.

## 5. Results that don't depend on the order

| Test | What it requires |
|---|---|
| **Shuffled orders.** `CreatesOnLending` runs each stage's creates in five seeded shuffles, and in reverse | The same POST endpoints succeed in every order, and the same maker for each table |
| **Keys that start at 1.** The small lending API runs twice: once with every table's identity starting at 1, once with each table's starting at its own hundred | The same POST endpoints succeed both times. The first run puts equal plain values in many fields and rows, as the trial application has |
| **Each create in isolation.** Each create runs in isolation from its stage's starting rows | It ends as it does in the full run |
| **No plain strings in a body.** The body's type is `Map<String, SentValue>` | Compiles only if every value comes from `ValueMaker` |
| **The ledger chooses.** A recorded ledger and a recorded outcome, as data | The next try is the same each time: the choice is a function of the ledger |
| **A guess stays local.** A create that makes a fresh row, followed by a create whose field sends the old row's key | The second create sends the old key |

The first two tests may fail on the code as it is. Each holds the number of creates whose result differs across
orders, or across keys, as a ceiling written in the test. Each step after the order tests lowers a ceiling: the
keys-at-1 ceiling is zero after provenance, and the shuffle ceiling after stages.

## 6. Learning tests

A learning test sends the trial application the requests for one question, from a stage's starting rows, and writes
the result to a file. The explorer's rules are checked against the results, and each result becomes a case on the
small lending API too, so the small lending API keeps doing what the real application does.

The runner is general and lives in this repo: it reads `running.json`, logs in, saves and puts back copies, sends a
request and reads the SQL lines the request caused. The cases name the trial application, so they live with the
trials, outside this repo.

| Learning test | What its result sets |
|---|---|
| A create's write sequence, sent again from its stage's starting rows, gets the same 2xx | Whether stages can be made from write sequences at all |
| Two creates of one stage, their write sequences sent one after the other: both succeed, and which keys move | How keys are mapped when a stage's rows are made |
| A login survives a put-back, or has to be saved again | Where stage 0's copy is taken |
| The application keeps keys in memory: insert, put back, insert again | Whether a put-back is safe for this application |
| A put-back gives the same responses as a fresh start | Shown by hand on one sequence; kept as a test |
| The tables a failed request writes | When a put-back is needed (so far: two command logs and one catalog table) |
| The rows every create's tries read with any body: two tries of the same create whose bodies differ only in markers | Reads that aren't the body's, such as the signed-in user's row |
| The rows a create reads before it inserts, in order | Its prerequisites, and so its first stage to try |

Where the explorer's time per try goes is measured with Java Flight Recorder on a drive, not with a learning test.

Each result is kept twice. One copy is in the trials' folder, beside the case that mentions the application. The other
is in this repo, as a recorded fixture that mentions no application, beside the small lending API's case for it. So
`./gradlew check` tests the explorer's rules against it.

## 7. The brittle places found

Each place is a class under
[`explore/`](../airgap-test-bench/api-explorer/src/main/java/io/github/fiftieshousewife/airgap/testbench/explore/), with the method in
brackets where the class has several.

### Matched by an equal value

| Place | What it matches | Removed by the step |
|---|---|---|
| `creates/tries/SentBody.java`, `FieldStates.java` (`fieldHolding`, `onlyHolding`) | The field holding a value: markers held, and fields in the example state with an equal value | Provenance in place of equality |
| `creates/tries/SentBody.java` (`fresh`) | The field whose value broke a unique key | Provenance in place of equality |
| `creates/tries/CreateTries.java` (`plain`, `cut`) | The field whose value was out of range or too long | Provenance in place of equality |
| `creates/tries/LookupChanges.java` (`fromLookup`) | The field a lookup's value came from | Provenance in place of equality |
| `creates/tries/ChosenRows.java` (`replacing`) | The row field whose value a stricter lookup missed | Provenance in place of equality |
| `creates/tries/SharedExamples.java` (`narrowed`) | Every field in the example or plain state sending a lookup's value | Provenance in place of equality |
| `creates/tries/FirstBody.java` (`freshFor`) | Any field whose value equals a held marker or a clashing value | Provenance in place of equality |
| `creates/tries/HeldMarkers.java` (`unheld`, `holding`) | A number held by another field; the fields holding a marker | Provenance in place of equality |
| `creates/tries/FieldStates.java` (`sources`) | "fresh row" for any field whose value differs from the body held | One maker of values |
| `creates/tries/TakenValues.java` (`byField`) (`after`) | A CHECK's allowed values to the field that sent the bound value; a quoted value to a field | Provenance in place of equality |
| `creates/states/ActionStates.java` (`sending`) | The field sending a read row's value | Provenance in place of equality |
| `creates/states/BodyReads.java` | A read is the body's if any field sends its value; any other read is marked "other" for the rest of the run | Provenance in place of equality |
| `creates/states/GuardStates.java`, `EmbeddedStates.java` | Every row a try read, ambient reads included, may be set with SQL | Provenance in place of equality |
| `creates/reading/TryReading.java` | A lookup is traced if its bound value is among the traced values, which hold examples and plain values as well as markers | Provenance in place of equality |
| `creates/reading/MadeIn.java` | The table made is the INSERT that bound the most sent values, plain values counted; an INSERT whose JSON holds any sent value is the request's record | Provenance in place of equality |
| `creates/reading/Clashes.java`, `TooLong.java` | A traced value equal to the value an INSERT wrote | Provenance in place of equality |
| `creates/text/MissingIds.java`, `ColumnFits.java`, `NoneFound.java`, `PatternDates.java` | A value in a message to the field sending an equal value | Provenance in place of equality |
| `endpointsql/ValueOrigins.java` | The value flow for the endpoint-to-SQL mapping, by value across the run. It already drops a value seen in two places | Kept. Outside the creates' path |

### State kept for the whole run

| Place | State | Removed by the step |
|---|---|---|
| `creates/states/MadeRows.java` (`pointed`, `point`), kept by `CreatesFirst` across every depth | A fresh row's key replaces the old key in every create's field of the same name | Stages |
| `creates/states/MadeRows.java` (`made`) | The first create to make a row in a table, `putIfAbsent` | Stages |
| `creates/TableOwners.java` (`learn`) | The first create whose INSERT reached a table owns it | Stages |
| `creates/CreatesInOrder.java` | The second pass's order comes from the table each create reached, so from the survey | Stages |
| `creates/CreatesInOrder.java` (`asked`, `madeWithSql`, `remade`) | Rows asked, rows made with SQL that missed, creates run again | Stages |
| `creates/states/ActionStates.java` (`walks`, `deadEnds`) | A row's walk, and the actions left out on a create's rows, at most `MOST_FRESH_ROWS` for each table's maker, shared by every create that asks | Stages |
| `creates/states/GuardStates.java`, `EmbeddedStates.java` (`done`) | A row's column set once a run | Stages |
| `sqlrows/MadeKeys.java` | Rows made with SQL left out of every later find | Stages: kept per stage, not per run |
| `creates/ParentRows.java`, with `NewestRows` | A path field gets the newest row of its parent's table, which depends on which create ran last | Stages |
| `sqlrows/ConditionRows.java` (`find`) (`first`) | The first row by key that meets a lookup, so the row chosen depends on the rows earlier creates made | Stages |
| The stand-in database | Rows a failed request committed, and rows made with SQL that didn't help | Stages |

## 8. What the regressions show

Drives 7 to 9 of the trial application reached 57 to 59 successes, where an earlier drive reached 69. Each failure
traced from their logs came from one of the six gaps below. Fixing the failures one at a time, each on the small
lending API and then in a drive, moved the count by two or three and lost others, so the gaps come first.

The drive that reached 69 ran before each create had one model of its rules, and before the rules that tie a
comparison to a field were narrowed. Which of the changes since then lost which successes isn't measured yet: the
first step below measures it, with each narrowing turned off in turn.

| Gap | Seen in | What closes it | Where |
|---|---|---|---|
| A failing try can undo what an earlier try proved: the next body is chosen from the last failure alone | A fixed deposit product got past its dates, then lost the chart's `dateFormat` to the required fields only and failed on dates again; a general ledger account was sent again a field whose leaving out had got past a check | Keep the body that got furthest. A change that brings back a failure an earlier try got past is undone | [The decision](decisions/0127-a-creates-next-try-starts-from-the-body-that-got-furthest-and-a-change-that-brings-back-a-failure-an-earlier-try-got-past-is-undone.md); step 11 |
| Evidence is tied to a field by an equal value, and the explorer itself gives two fields one value | An office's id taken for the signed-in user's 1; the chart's `fromPeriod` sent `toPeriod`'s 90, after which the start check on `fromPeriod` could only be matched by the getter's name, which a persistence library had woven as `_persistence_get_fromPeriod` | A value another field holds is chosen only where the evidence leaves no other. The agent keeps the parameter name a JSON reader was asked for with the value it returned, so a value is tied to its field however many fields hold it | Step 6, and step 13 |
| The model doesn't separate values to try from values the code takes, and a value tried and failed stays a candidate | `fromPeriod`'s values to try were 90, 1 and 0, joined from two comparisons; it held 90, so it was offered nothing. A field enters the offered state only once, so a later comparison's values can't be offered | A value sent and compared again at the same place in a failing try is ruled out for that field. The once-only state goes, as the ruled-out values bound the tries | [The simplification plan's](explorer-simplification-plan.md#the-steps) step 5 ("sending the next value refutes the one sent"); step 12 |
| Several readers change the body after one failure, so no change can be tied to its result | One try changed 12 fields after an error that named no field | One place ranks the changes the readers propose and sends the fewest that can be told apart | [The simplification plan's](explorer-simplification-plan.md#the-steps) steps 5 and 8; step 10 first |
| A case on the small lending API can hold a wrong reading of the trial application, and the trial application's successes are not kept | A rule read an error's two arguments as the value expected and the value sent, as a case on the small lending API wrote them; the trial application's are both values sent, and the rule set a range's start to its period. The earlier drive's successful bodies were kept nowhere | Each case on the small lending API is built from a recorded exchange of the trial application: the request, the response and the comparisons, with its case in the agreement check. Each drive keeps its successful bodies and the tries before them, read when a success is lost, not sent as a later drive's start | Step 9; [keeping every run's results](#keeping-every-runs-results) |
| The rules that tie a comparison to a field drop evidence to avoid wrong ties | A comparison after a call to any getter is tied to no field by its value unless a field has the getter's property name, so `getAmount().compareTo(min)` on a field `principal` is lost, as is a JDK getter's such as `getYear()`. A whole number below 100 ties to no field unless a getter names it, so a check on a coded type, such as `== 2`, offers nothing. A set of accepted names refuses fields only where the code looked up two or more names in it, so code that stops at the first unknown key refuses nothing. A field left out is offered the code's values and checks only when a failure names it | Each narrowing measured against the drive before it, on and off. Ties made by where the code read the value (the parameter name a JSON reader was asked for, which the agent would record) in place of these guards | Step 9 |

### Measuring how far a try got

Whether a try went forward is read from what the explorer already records:

| Signal | What it orders | Its limit |
|---|---|---|
| The checks a try failed, each identified by the message's code with the field or arguments it names, or else by the frame of the application's own code that called the shared thrower | A check an earlier try failed and a later try passed, failing again, is a regression | A failure with neither, such as a bare 403, is identified by nothing. One code can cover many fields, such as a code value not found, so the code alone is not enough. A failure that isn't about the body, such as a 403 after the session ended or a stand-in's error, counts as none |
| The comparison places of the application's own classes a request reached, from the comparisons record | Between two tries with no regression, the one reaching more | Not ordered by progress alone: a try that fixed the locale reached 76 places where the one before it reached 87. The first request to a create also loads classes and fills caches, which the count can't tell apart |
| The errors a response lists | Nothing, alone: a framework that gathers errors lists fewer as a request gets better, one that stops at the first lists one each time | |

Over drive 9's tries of the fixed deposit product, the places rose to 107 at the try that got past the dates and fell
to about 80 as the later tries failed earlier checks; the check signal shows the same regression at the first try that failed
on a date again. Undoing a change can bring back an earlier failure in turn, so each create keeps the bodies it undid
and doesn't send one again.

## How a field's value is chosen

The explorer maps each field through the layers it passes, collects the [constraints](../GLOSSARY.md#constraint) each
layer holds into one set of [allowed values](../GLOSSARY.md#allowed-values), and lets each failure narrow that set.
Names, examples and the words of error messages come last. Every value a try sends comes from `ValueMaker`, as a
`SentValue` that holds its source and the rule that chose it ([One maker of values](#1-one-maker-of-values)). Each
rule below lives in the maker, or calls the maker with its reason.

### The layers a field passes

| Link | How the explorer finds it |
|---|---|
| API field to Java, for a handler that reads a JSON tree by name | The names the handler and its callees read the tree by, in their bytecode (`NullKeys`) |
| API field to Java, for a handler bound to a request class | The class's properties, its JSON library's annotations, and generic types from the class file's Signature attribute. For Spring MVC's `@RequestBody` the agent records the property names at run time (`RequestBodies`) |
| Java to SQL column, for values written | A unique value marker sent in the field, found in the SQL the request caused |
| Java to SQL column, for values read back | The stand-in's record of each value a result set returned (`Reading`), matched to the value the code then used (`ValueOrigins`) |

A constraint on a nested field or a list's items is kept by the field's path without its index, such as
`order.allocationRule`.

### The constraints each layer holds

| Layer | Constraints |
|---|---|
| The API document | Type, format, required, example, enum, minimum, maximum, lengths, pattern, and values a description writes as `name=value` (`ProseValues`) |
| The bytecode | The names a JSON tree is read by and their JSON types, enum constants, comparisons with text or number constants, a value parsed as a number or a date with its pattern, a project's own validator's checks, Bean Validation's annotations, a check a row must pass before a throw (`GuardStates`, `EmbeddedStates`) |
| The database schema | A column's type, size, NOT NULL and default, a foreign key, a unique key, a CHECK constraint |
| The SQL data | The rows a lookup or a check read |
| Error messages | A field's name, a value it takes, a length, a date's pattern |

### Reading the code before the first try

The bytecode readers start from the handler the routes record and follow its calls into the project's own classes.
A call to an interface is followed to each implementing class, and a Spring proxy to the class it wraps. The reading
stops at eight calls deep and at 200 classes for a route, and the log keeps where it stopped. Where a dispatcher looks
the handler up by a string, or the route has no handler recorded, the first try's frames are the entry points.

| In the bytecode | The constraint |
|---|---|
| A comparison with a number constant on the branch that throws or returns an error | A range |
| `Integer.parseInt`, `Long.valueOf`, `new BigDecimal` | A number |
| `DateTimeFormatter.ofPattern`, `LocalDate.parse`, with the field the pattern came from | A date in that pattern |
| `equals` or a `switch` on text constants, `Enum.valueOf`, an enum's `values()` | A [closed set](../GLOSSARY.md#closed-set) |
| A null check that throws, or a read with no check | Required |
| A call on a project's validator with constant arguments, after a call that passes the field's name | Required, a range or a closed set |

Each constraint holds the branch it was read on. A branch whose condition is on another field's value makes the
constraint a rule across fields. After a failure, the explorer also reads the classes at the exception's frames
nearest the throw, and a validator's checks only in the methods at those frames.

### Rules across fields

| Source | What it holds | Firmness |
|---|---|---|
| A constraint read on a branch whose condition is another field's value | The values of field B allowed for a value of field A | Firm |
| A map from one enum's constants to another's, filled in a static initializer | The pairs allowed | Firm |
| A body field compared with a column of a row the body refers to | The value allowed, from the row's own values in the SQL record | Firm |
| A failure's sentence that mentions two or more fields together | That the fields go together, without the pairs | A guess |

A rule from the bytecode limits the dependent field to the values allowed for the other field's value. A sentence that
mentions fields together, each with a closed set, makes the explorer try their combinations, firmest sets first, at
most five. A field in a combination keeps its value until the combination is done.

### Combining the constraints

| The constraints | The allowed values | The value sent |
|---|---|---|
| One or more closed sets | Their intersection (`ClosedSets`) | The example where it is in the intersection, else the first value |
| A type with a range, a size or a pattern | Every value of the type that fits | A plain value that fits, or a marker that fits where the column isn't mapped yet |
| Unique, by a key or by a lookup that must find no row | Values no row holds | A fresh marker |
| A type alone | Open | A marker, or the type's plain value from `JavaTypes` where a marker can't fit the type |

Sources are ranked, firmest first, as
[the bytecode, the SQL a request ran and the database schema rank together](decisions/0120-the-bytecode-the-sql-a-request-ran-and-the-database-schema-rank-together-as-a-fields-firmest-evidence-and-the-api-documents-schema-ranks-below-them.md)
sets out:

1. the bytecode, the SQL the request ran with the rows it read, and the schema the stand-in was made from, together;
2. a schema inferred from SQL, or changed by a dialect rule;
3. a message the framework wrote that quotes a value sent and shows its Java type;
4. the API document's schema;
5. the document's example;
6. names;
7. the words of error messages.

The application doesn't check a body against the API document's schema, so that schema ranks below the code and the
database. Where the first rank disagrees, the SQL and the schema decide which row a value points to and what its
column takes, and the bytecode decides the value's type and checks. A general rule on one table is preferred to a rule
for one case. A firm source can still be wrong for a request:

- a constraint read on a branch holds only while the branch's condition holds for the body sent;
- a failure that contradicts a constraint lowers that constraint's rank for the create;
- an empty intersection tries the closed sets one at a time, firmest first, and the log lists the conflict.

### Failures narrow the allowed values

A failure is read from the firmest source first: the SQL, then the exceptions the agent records for the request, then
the field names in the response's JSON, and last the words of its sentences.

| The failure | The next try |
|---|---|
| A lookup by a marker that found no row, on a column a foreign key refers to | The key of a row of that table that meets the lookup, else a row asked for |
| A marker looked up by another column of the create's own table | The marker kept, as a check that the value is unique |
| A response or exception that quotes a marker | The field's example, then the field left out |
| A 400 that mentions a field not sent | The field added with its example |
| An INSERT that broke a unique key | A fresh marker for the field that sent the value |
| A rule about a row the try read | The row's actions sent, each once in each state, then the try sent again (`ActionStates`) |
| Rows read, then compared with a request value in the code | A closed set from those rows |
| An error's arguments, `parameterName`, a sentence | Low-weight constraints |

A set read from a child table, filtered by a parent the body sends, comes from that request's own rows. A set read once
at start and kept is filtered by the parent's key, found from the foreign key between the two tables.

### The bound on tries

Each field goes through each of its states once at most. `SentBody.State` holds the marker, the marker again, a fresh
marker, the example, a row's key, left out, flipped, a plain value, a value a message listed, the run's date and a later date.
Each value of a closed set is sent at most once. The fallbacks after a failure that changed nothing stay as ways of
searching (`FallBacks`), and so does a list grown to the count a failure holds (`GrownLists`). Rows asked for are
bounded by `CreatesInOrder.MOST_ROWS_ASKED`.

### Measuring the mapping

For each create, the log and the console show:

- how many of its fields are mapped to Java before the first try, and to a column after it;
- how many hold a closed set, and from which source;
- how many were sent a guess.

## Server errors

A request that gets a 5xx produces no behaviour. The explorer gathers evidence for each request, sorts each server
error into a cause, and acts on the causes it can fix.

| Part | How it works | State |
|---|---|---|
| A request id | The explorer sends `X-Airgap-Request: <n>` with each request (`ServerFaults.ID_HEADER`). The agent reads the header as the request enters a servlet container's `FilterChain.doFilter` or `HttpServlet.service` (`RequestServedAdvice`) | Built |
| The exceptions | The agent keeps the exception a framework's handler turns into a response (`ExceptionCaughtAdvice`), and one thrown out of `service`. `ServedRequests` writes each as a line of `<report>-requests.jsonl` ([schema](../schema/airgap-requests.schema.json)) through `ThrownLines`: the class, the message, the causes and the deepest cause's frames outside the JDK. At most 20 for a request, each class and message once, and only in a test bench run | Built |
| The comparisons | The agent rewrites the application's own classes, those in the packages its settings list, as they load (`ComparisonHooks`, `ComparisonProbes`), so each comparison calls a probe of `Comparisons` first. Each is a line of `<report>-comparisons.jsonl` ([schema](../schema/airgap-comparisons.schema.json)): where it is, what compared, the getter or field the value was read by, and the values. `ComparedFirst` gives each field the values its try's comparisons show before those read from the class files (see [the code-only plan](code-only-validations-plan.md#the-approach-record-the-comparisons-as-the-code-makes-them)). At most 500 for a request, 3 from one place, and only in a test bench run | Built |
| The application's log | Where the agent kept no exception, `ExploredServerErrors` reads the first stack trace in the lines `start.log` gained during the request (`LoggedTrace`) | Built |
| The id on the SQL record's lines | `RanStatements` in the agent writes `request: true` and the thread on each `ran` line. Only `calls-requests.jsonl` is keyed by the id. The explorer matches statements to a request by thread and SQL (`RequestReading`) | Open: the id on each `ran`, `values` and `rows` line, and on each blocked call in the agent's report |
| The causes | `server-error-causes.json` ([schema](../schema/airgap-server-error-causes.schema.json)) holds the rules, read by `CauseRule`. The first rule that matches decides | Built |
| Tests expected to fail | A server error the application caused gets a generated test expected to fail, in a class ending `ServerError` (`ServerErrorTests`), as [A server error the explorer meets whose cause is the application gets a generated test expected to fail](decisions/0115-a-server-error-the-explorer-meets-whose-cause-is-the-application-gets-a-generated-test-expected-to-fail.md) sets out | Built |

The rules in `server-error-causes.json`, and the action each takes:

| Cause | Action |
|---|---|
| A value the explorer sent reached the SQL's text | Report |
| A statement H2 rejected | Report, for the [fix-a-dialect-gap skill](../.github/skills/fix-a-dialect-gap/SKILL.md) |
| A calculation that divides by zero | Report. Its test expects a 2xx |
| A constraint the values sent break | Report |
| A missing row the application doesn't check for | Each lookup that found no row is trusted, as for a 404 |
| A value the application doesn't check | The value is struck off the field |
| A field the application needs and doesn't check for | The field is sent |

Each action reads the exception as the 400 the application should have sent, so the corrections a 400 makes follow.

Open:

- send the request again to confirm a server error, and cut its body down to the fields that cause it;
- act on a blocked call by adding the system to the start's report, and on a `CALL` with no stub by writing a stub
  draft;
- list server errors by cause, with counts, in the run's summary and the console;
- follow a request that hands its work to another thread, which loses the thread-local id.

## The way of working

A real run of a large trial application takes about a quarter of an hour, and a fix that only a real run shows costs
a run each try. Work in three steps, each only after the one before passes.

### 1. Fast tests, offline

Every route that fails in a run becomes an offline test first:

| Tool | Where | What it does |
|---|---|---|
| The small lending API | `airgap-test-bench/api-explorer/src/test/java/.../explore/lending/` | `SmallLending` serves the routes, `Lending` and `LoanRules` hold the tables and rules, `LendingRecord` writes the agent's SQL record. `SmallLendingExploredTest` runs the real explorer on it |
| Its creates in the order of the tables | `SmallLendingCreatesTest`, `CreatesOnLending` | The tables are an H2 database with foreign keys, made from `lending.sql` and served as the agent serves a stand-in, so `CreatesRun` runs on it as on a real application |
| The small lending API checked against the application | `LendingAgreementTest`, `Agreement`, `agreement-cases.json` | Each case changes a valid body of a create. Both sides must agree on each error's field and code, and on the SQL the case causes. It runs against the application kept running, given by `AIRGAP_AGREEMENT_URL`, `AIRGAP_AGREEMENT_HEADERS` and `AIRGAP_AGREEMENT_BODIES`, and is skipped without them |
| Recorded cases on a scripted server | `airgap-test-bench/api-explorer/src/test/resources/.../explore/routes/api-cases/` | An operation's schema and the recorded requests and responses, replayed by `ScriptedApi` |

For each fix:

1. Find the failing tries in the run's `explore.jsonl`, with their response bodies.
2. Add the application's rule to the small lending API, or the recorded bodies as a case.
3. Write a test that fails the way the run did.
4. Fix the explorer in its general code until the test passes. Check the test fails without the fix.
5. Run `./gradlew check -Pquick -Psandbox` with the JDK paths.

`LendingRecord` must write each line the agent writes: `statement` with `placeholders`, `ran` with `request: true`,
`values` with `thread` and `updated`, and `rows` with columns named `table.column`. A line left out maps nothing.

### 2. Against the application kept running

Use the [test-the-explorer-interactively skill](../.github/skills/test-the-explorer-interactively/SKILL.md). It keeps
the application running on its stand-ins, sends every create, replays one try with curl, and recreates the failure
on the small lending API. [The test for each POST endpoint](#3-a-test-for-each-post-endpoint) runs every POST endpoint, or one, from its
stage's starting rows, and [the learning tests](#6-learning-tests) ask one question each of the application kept running.

### 3. A real run, recorded

Only once the small lending API shows each fix working end to end:

1. Publish the trial version to the local Maven repository, from a `git archive HEAD` copy if the tree holds
   unfinished edits. Check the plugin jar's date.
2. Run the trial with Java Flight Recorder on in every JVM:

   ```
   JAVA_TOOL_OPTIONS=-XX:StartFlightRecording=filename=<folder>/run-%p.jfr,settings=profile,dumponexit=true
   ```
3. Keep the results, as below, before reading them.

### Keeping every run's results

Each run's results are kept under the trials' `results/<application>/runs/run-<n>/`, outside this repo, so later fixes
can be tested on them and they can become fixtures:

| File | What it holds |
|---|---|
| `explore.jsonl` | Every request: method, path, values by field, status, the response body on a 4xx or 5xx, and the statements it caused |
| `console.out` | The run's console, with the totals |
| `loop-folder/` | The loop's folder: the SQL record, the endpoint-to-SQL mapping, the behaviours, the API document, the foreign keys and the failure, if any |
| `jfr/` | A recording of each JVM: the Gradle daemon running the loop, the application, and the test worker |

`maintainer-tools/trials/test-bench-trial.sh` keeps only the console and the build log, numbered. A person copies the
loop folder and the recordings into `runs/run-<n>/`. To make a fixture, take a failing route's tries from
`explore.jsonl` and its statements from `loop-folder/calls-sql.jsonl`, and write them as a case for the scripted
server or as a rule in the small lending API. The fixture in this repo mentions no application.

### Speed

Measure with Java Flight Recorder before changing anything for speed.

| Step | Backlog item |
|---|---|
| Spend at most one 2xx try on a route whose response takes over a few seconds, and keep its time in the log | `a-test-bench-run-is-measured-and-its-slow-parts-made-faster` |
| Show each part's time in the console: Gradle, each start, migrations, the explorer, the tests | The same |
| Keep the stand-in database after the first start, keyed by a hash of the migrations and the dialect rules, and restore it at each later start | The same |
| Find H2's scans in the recording, and check which lookups lack an index the real schema has | The same |
| Measure the loop's time and memory on a real application, and cut its worst costs | `the-test-bench-loop-is-tuned-with-flight-recorder` |
| Measure each slow test task of the repo's own build, then make `check` and CI faster | `the-build-and-ci-take-a-quarter-of-an-hour` |

### Housekeeping

| Work | What to do |
|---|---|
| PMD's advice | Fix the findings in code the next change touches, and near it. In the agent's hooks and the dialects' work on each statement, a loop can stay where a stream costs time on each call |
| Copy-paste advice | Read the largest near-duplicates first |
| Package privacy | Make package-private what `packagePrivacyAdvice` lists, module by module, checking each against the modules that use it. The advice reads one module at a time, so it lists classes both plugins use |
| Versions held on purpose | Each has its reason in `gradle/libs.versions.toml`. A way to mark a version held on purpose, so the versions report stops listing it, belongs in java-conventions |
| java-conventions' test summary | A test task an `onlyIf` skips is still followed by the summary, which reports an earlier run's results. Skip the summary when `onlyIf` skipped the task, but not when the task was up to date |
| A generated test's rows | A test whose expected change depends on a row of a table its state doesn't load. Load the rows a written row's foreign keys refer to |

### Reviewing the real databases' differences

The [Real databases workflow](../.github/workflows/real-databases.yml) holds each run's differences from the stand-in
to `airgap-h2/contracts/approved/real-databases/oracle-free-23/differences.txt`, and fails on any other. A run's
differences are in its artifact, `real-databases-oracle-free-23`:

```
gh run download <run id> -n real-databases-oracle-free-23 -D airgap-h2/contracts/build/dialect-contracts/real-databases
```

Review the differences with the person, one question per difference, each with a recommended answer, in rounds.
Write the answers into the approved file, the cases and the backlog only once the person confirms the whole round.
Approve only the differences the person accepts, not those waiting for a fix.

## When the explorer is done

A run should find everything the application can do. It is done when **every endpoint** the API document and the
registered routes list has succeeded, or holds a `cause` that is someone else's work, with the evidence for it:

| Ends the run | Cause | Evidence |
|---|---|---|
| Yes | A 2xx | The behaviour and its generated test |
| Yes | `application` | The statement the real database rejects too, or the server error's frame in the application's code; a generated test expected to fail |
| Yes | `schema`, where the schema is the application's own migrations | The table or column its SQL names and its migrations lack |
| No | `values` | The explorer's work: a rule it hasn't read yet |
| No | `not_sent` | The work of the create that makes the row this one needs |
| No | `switched_off` | The explorer's work: set the switch |
| No | `stand_in_needed` | The loop's work: put a stand-in in place |
| No | `server`, with no cause read | The explorer's work: read the server error's cause |

- **An outside system is never a reason to stop.** The agent blocks each call to a system outside the application, and
  the loop puts a stand-in in its place: an in-memory mail server for mail, a stand-in server for HTTP, SOAP or a queue,
  answering as the client expects, as [the stand-in servers' responses](../schema/airgap-stand-in-responses.schema.json)
  hold. A request that reaches a system no stand-in covers yet is sent again once one is in place. A create that needs a
  particular answer, such as a credit bureau's score above a bound, gets it by editing the stand-in's answers, not by
  stopping.
- **A budget of tries ends a create, not the run's work.** An endpoint that used its budget keeps a cause from the
  "No" rows, and counts as unfinished.
- **The console and the report count endpoints by cause.** A run with any endpoint in a "No" row says so, with the
  count of each cause, and that it is not complete; a run with none says it is complete.
- **The results are compared run to run,** as [the test for each POST endpoint](#3-a-test-for-each-post-endpoint)
  compares outcomes: an endpoint moving from a "Yes" row to a "No" row fails the test.

## The steps

Each step leaves the explorer working. Each is proved on the small lending API first, with `./gradlew check -Pquick`,
then on the trial application with the learning tests or the test for each POST endpoint. A full drive follows a batch of steps, not
each one.

| Step | What | Proved on the small lending API by | Proved on the trial application by |
|---|---|---|---|
| 1. Saved copies and the runner | `SavedCopies`: a script of each stand-in database per stage, put back with `DROP ALL OBJECTS` and `RUNSCRIPT`, over each stand-in's H2 server. The learning tests' runner: `running.json`, the login, sending a request and reading the SQL lines it caused. The SQL record's lines carry the request's id, as `calls-requests.jsonl`'s do, so the lines a request caused are found by its id, not by its thread | A copy put back under the small lending API, kept running, gives the same responses as a fresh start | The learning test that a put-back gives the same responses as a fresh start |
| 2. The first learning tests | The tests in [Learning tests](#6-learning-tests), each result written to a file, with a recorded fixture and a case on the small lending API for each | Each case passes against its fixture | Each result written, and read before the rules it sets are changed |
| 3. The test for each POST endpoint, from stage 0 | `EndpointTests`, with stage 0 only: each POST endpoint run in isolation from stage 0's copy, its folder written, its outcome compared with the approved one. One that needs a prerequisite stage 0 lacks is listed as waiting for it. The shared sender. `running.json`'s new fields. The run's date is fixed with the salt, so two runs send the same dates | The test runs on the small lending API in `check`, with approved outcomes. Toggling a fix off makes the endpoint it helps fail | Two runs from stage 0 agree, endpoint by endpoint |
| 4. The order tests | The test run in five seeded shuffles and in reverse, and the small lending API with every table's keys starting at 1, on today's code. Each holds the number of endpoints whose outcome differs as a ceiling | The tests pass at the ceilings measured | The test on the POST endpoints whose results changed in the last four drives |
| 5. `SentValue` and `ValueMaker` | Every place in [the table of values](#where-values-are-made-now) goes through the maker, with no change to what is sent. Each value from a row carries its table and the request or statement that made it. The log's new `try` line. The login's secrets, its token and its mailed code, are no source of a value. An example borrowed by a field's name stays with its create. The counts in [Measuring the mapping](#measuring-the-mapping) come from the `try` lines' sources | Every existing test passes. The small lending API's `explore-sources.jsonl` holds the same sources as before, plus rows | The test for each POST endpoint passes against the outcomes approved before the step |
| 6. Provenance in place of equality | The rules in [Matched by an equal value](#matched-by-an-equal-value), one class at a time. The reads every request makes, from the explorer's own request with no writes, checked by the learning test. A field name that means different tables in two creates, such as a product's id, is matched per create, not across the run. A walk on a read row starts only once a lookup ties the row to a field, and walks are bounded | The keys-at-1 ceiling is zero. A test for each class with two fields sending `1` | The test on the POST endpoints the three examples in [Why](#why) broke |
| 7. Stages | Finding each POST endpoint's stage; each run in isolation from its stage's starting rows; write sequences kept, and sent again with keys mapped to make the next stage's rows; the cases in [How a stage runs](#how-a-stage-runs); the generated tests and the later routes from the stages' copies; the test's containers for stages after stage 0. A settings request, such as one setting the business date, is part of a write sequence. A table several creates' requests write is no create's table. A path parameter's parent comes from the stage's rows by where it came from, not the newest row. The later routes act only on rows a create made. The seed rows come from the stages' copies. A decision record replaces the accepted decisions that load a generated test's data as the explorer met it and fill the outermost tables in a registry | The each-alone test; the shuffle ceiling is zero. Tests that depended on state crossing creates (a create run inline for its table, `MadeRows`' pointing, `remade`) are rewritten, each listed in the commit | In two drives the same POST endpoints succeed, compared endpoint by endpoint |
| 8. The ledger, where still needed | The `outcome` line first. A class's own state moves onto `CreateLedger` only where it causes a failure a test shows | The ledger-choice test | Two runs of the test write the same `tries.jsonl` for each endpoint |
| 9. Cases from recorded exchanges, and the narrowings measured | Each new case on the small lending API holds the trial application's request, response and comparisons, and an agreement case beside it. A drive keeps its successful bodies under its results. Each rule that narrows how a comparison is tied to a field is turned off in turn against the same drive | The agreement check passes for each new case | Which of the changes since the drive that reached 69 lost which successes |
| 10. A try's changes grouped by their reader | Each reader's changes after a failure are kept as one group, with the reader, so a group can be undone alone. Where one failure leads several readers to change fields, the groups are sent one try at a time, firmest first | A case where two readers change the body after one failure, each group's result read apart | The fixed deposit product's tries after the failure that names no field |
| 11. The body that got furthest | Each try's failed checks, identified as [Measuring how far a try got](#measuring-how-far-a-try-got) says, kept by the create's tries; a minimal ledger, not step 8's. A try that fails a check an earlier try passed starts the next from the best body so far, less the group that caused it; the bodies undone are not sent again. The comparison places reached break ties | A case recorded from the trial application's fixed deposit product: the dates passed, then a failure that names no field; it succeeds only with the regression undone. Toggling the step off makes it fail | The fixed deposit product and the general ledger account succeed in one drive |
| 12. Values tried and failed ruled out | The part of [the simplification plan's](explorer-simplification-plan.md#the-steps) step 5 that refutes the value sent: a value sent to a field and compared again at the same place in a failing try leaves the field's values to try, and the once-only offered state goes | The same case: `fromPeriod` is offered 1 after 90 fails the start check | The fixed and recurring deposit products |
| 13. The parameter name a value was read by | The agent records, with each value a JSON reader of the application returns, the parameter name it was asked for, so a comparison on that value is tied to its field whatever other fields hold. A first for the agent's comparison hooks, on the readers the trial application and the frameworks it uses have | A lending create reading its body with a named reader, two fields sent one value | The ties lost to the narrowings in step 9 come back |

## What the last creates-only drive left, in the order it is worked

The last creates-only drive on the trial application ended with 67 POST endpoints succeeding, 36 failing and 43 not
sent. Each failure's last message and the exception behind it put it in one of the groups below. The groups are
worked in this order: airgap's own bugs, rows, one class for each kind of rule, the rules still missing, then the
settings. Each item starts with a case on the small lending API or a unit test that fails.

### 1. airgap's own bugs

Done. A date is paired only with the pattern and locale in its own object or one around it; a test computed from a
field, as a password compared with the stored one, gives no rule on its value; and an enum's own test is read only
after a conversion of the field's text, not of a number, parsed first or read as one.

Two failures looked like airgap's but are the application's own: a file's bytes bound to a column the migrations make
`OID` on Postgres, and an insert naming a column no migration adds. A real Postgres refuses both. A rule with a `not
sent` condition on a field the create has no path for holds always, which is right: the explorer never sends that
field.

### 2. Rows

14 failures, and about 30 of the endpoints not sent, which wait on creates in this group. The first case on the small
lending API is a loan naming a client and a group the client isn't in.

| What fails | The general rule |
|---|---|
| An account names a product of the kind it needs. That product's create fails, so the API document's example id is sent | An id is filled from a row of the kind the create needs, made by the create that makes that kind; never from a document's example |
| An id names a row no create made, such as a ledger account | An id field is filled from a row its table holds |
| Two rows the body names must be related, as a client in the group a loan names | Rows named together are related as their foreign keys say, and are made so |
| A row an id field holds is replaced by a constant the code compared the field with, after a failure on another field | Done: a field whose value refers to a table's rows has no values to try, so a comparison's constant doesn't replace its row |
| An id field a failure blames is sent the document's example 1, which other fields send too, so a lookup of it can't be tied to the field | Done: a blamed field whose value refers to a table's rows keeps a row it holds, for a stricter lookup's miss to replace, and is otherwise sent its marker again |
| A row made with SQL lacks the rows the application makes beside it, as a loan with no group | A row is made through the API wherever an API makes it, and with SQL only otherwise |
| A row in the wrong state: a client with no email address; an entry dated before a closing an earlier create made | A row is chosen by the columns the request reads from it, and a date falls after the dates the run's own rows hold |
| "The given id must not be null": a reference id left out | Done: a list item's id was left out because every row meeting its lookup had a key other fields send. A field that needs a row is sent one whose key no other field sends, else any row meeting the lookup |
| A value that passed is replaced by a constant the code compared it with | Done: a value the code found equal to one of the constants it compared it with is among its values to try, and two whole numbers ordered, as an id checked to be above zero, are a bound, which gives no value to try |
| A missing row the application doesn't check for, which ends in a 500 | The row made first; the 500 also gets a generated test expected to fail |

Foreign keys come first, in three steps, each tried live on the trial application with `CreatesLive`:

1. **An id field filled from its table.** `EntityLookups` reads, from the methods a try entered, each body field
   passed as the id to a repository's lookup, directly or through methods passing it on, and the table the
   repository's entity is kept in. Each gives a `references` rule from the bytecode, and the next try sends a row of
   that table, or asks for one to be made, as a lookup that found nothing does now. On the trial application's loan,
   one method looks up the product, client, group, fund, officer and purpose, so one try finds what three found one
   at a time.
2. **Rows related as their keys say.** A try that read a join table by one id the body sends, as a group's members
   by the group's id, and found none of another id the body sends that refers to the join table's other key, as the
   client's, gets the join table's row holding both, made with SQL. Both rows passed their own checks, so neither
   field changes, where leaving one out would lose a loan to a group's client. Built with `JoinTables`, `RelatedRows`
   and a lookup that is `relating`; on the trial application's loan, the client and the group are kept together.
3. **Rows that point back.** A row made with SQL gets a row in each table whose key points at it once per row, as a
   loan product's configurable attributes; and a row is made through its create where one exists.

### 3. One class for each kind of rule

Steps 2 to 11 of [the plan for one class for each kind of rule](explorer-rules-model-plan.md#the-steps). Step 1, the
registry of kinds, is done. The kinds the missing rules below bring are added as classes, not as keyword strings.

### 4. The rules still missing

10 failures.

| Rule | Where it is read from |
|---|---|
| A date parsed with a pattern and a locale other fields hold | The bytecode. The application passes the field's name to its helpers as an argument, so a name passed in has to be traced through the call. The API document's examples already give the rule where they show it |
| A date no later than today, or the business date | The bytecode's comparison with the clock or a business-date helper. Done for one case: of a field's orderings in one try, only the last is taken as failed, and a value offered past it keeps the side the value sent was on of each earlier one, so a date that passed the check against today isn't moved past it |
| A value that depends on other fields' values, as a transfer type that must fit the two account types | The bytecode's branches on the other fields' values |
| A value that must fit a row another field names, as a data table that must belong to the entity sent | The SQL the request ran, and the row's columns |
| A message's closed set narrower than the comparisons' set wins | The ranking in the model: a narrower set from any source is kept beside the wider one, and the value meets both |
| A field a message names is tied to its nested path, as `currency` to `amount.currency` | The create's paths, by their last part |
| At least one item in a list, from "cannot be empty" | The message; the explorer also makes the item |
| A rule the value chooser broke, as an index into an enum's constants | The chooser, with a test of a field held to places |

Left from the work on reading rules before the first try:

- an `int` local used as an index, which `ValueSources` doesn't trace;
- an enum's places read in domain methods, not only in the methods each try entered;
- a `@Pattern` checked with `matches()`, which anchors it;
- rules held in configuration and policy rows;
- route variants for a switch on a query field, once the POST endpoints are stable.

### 5. Settings the code branches on

3 failures: a feature that is turned off, a service with no configuration, and a two-factor token. They are for
[the plan for the settings an application's code switches on](application-switches-plan.md).

### 6. Application faults and routes that don't respond

- A 500 where a 400 belongs, as an unchecked index, an `Optional.get` on a missing row, or a date the application
  parses without checking, gets a generated test expected to fail.
- A route that responds 404 to every request is listed once and not tried again.

## Work carried over from the earlier plans

The open items the stages, the maker of values and the ledger don't cover. Each starts with a case on the small
lending API.

| Item | Where it stands | When |
|---|---|---|
| **Value rules** | | |
| A value the code parses without checking gets a value of the type the parse shows | Open | After the maker of values |
| Bean Validation from the handler's class where the document holds no schema, nested `@Valid` objects and lists, constraints on getters, groups | Top-level properties of the body's class are read | After the maker of values |
| Binding and JSON annotations: `@JsonProperty(required = true)`, an enum-typed property, `@JsonFormat`, `@DateTimeFormat`, `@NumberFormat`, `@RequestParam(required)`, an `@InitBinder` date editor | Open | After the maker of values |
| Types and closed sets from every read of a name, before any failure | Read only after a fault (`FaultChecks`, `FaultCodeValues`) | After the maker of values |
| The code's readers before the first try, from the handler or the first try's frames | Open. Needs the SQL record's change below | After the request id on the SQL record |
| Validation declared in files: Commons Validator's and Struts 2's XML, Bean Validation's XML, XSD, JSON Schema files | Open | Once a trial application has them |
| Rules across fields: branch conditions, a field compared with a row's columns, combinations for a sentence | Open | After the ledger |
| Fields kept together, as a date format and its locale | Open | With rules across fields |
| A date later than one the try read from a row | Open | With rules across fields |
| The explorer's own dates: first bodies' dates some days in the past, so an entry falls after a closing date the run made | Open | With rules across fields |
| Dates written in the date format the same body sends | Open | After the maker of values |
| A text code no row holds, such as a currency cut to its column, gets a value a row holds | Open | After the maker of values |
| Closed sets and ranges from the bytecode and rows read: a constructor's integers, the attributes a sort takes, a term between a product's limits | Open | With rules across fields |
| Required fields stay in the body: those the document marks, those a failure mentioned, those the code reads | Open | With the ledger |
| An example or a closed set's value replaced only by a value from a firmer source | Open | With the ledger |
| A date moved only when the failure is a comparison on that date | Open | With the ledger |
| The body built from the request's schema, with `readOnly` properties left out | Open | After the maker of values |
| A lookup's WHERE clause read with the constants the code binds | Open | After the maker of values |
| The schema before the first try: column size, NOT NULL, CHECK, a fresh marker for a unique key | Applied after a failure only | After the maker of values |
| Getters mapped to columns by values, moving `Comparisons`, `GuardReads` and `StoredValues` off JPA's annotations | Open | After the maker of values |
| Sets loaded from data and checked in Java, a 4xx that throws nothing included | Open | After the request id on the SQL record |
| Each message reader removed once a firmer source sends the same value | Open | Ongoing |
| A list item's checks, read in a loop, named as fields at the top level | Open | After the maker of values |
| A null check inside an `if` in a validator's own code makes the field required, and one in an `else` reads as optional | Open | After the maker of values |
| A number above the highest value its checks allow takes the lowest, which may choose a branch with needs of its own | Open: choose the value by the branch the request takes | With rules across fields |
| A password change sends the login's own password as both the current and the new one | Open | Before the next full drive |
| Each field bounded at five values, and a create at 30 tries for the new searches | Open | With rules across fields |
| A failure about a row's state that comes as a 400 | Every 400 is read as about the body | After stages |
| Delta debugging to narrow a failing body to the fields that cause it, and a catalogue of dependencies between parameters with a solver for them | Open | After rules across fields |
| **Server errors** | | |
| The request id on each line of the SQL record and the agent's report | Open | Before the code's readers run before the first try |
| A server error sent again to confirm it, and cut down to the fields that cause it | Open | After the request id on the SQL record |
| Actions for a blocked call and a procedure with no stub, and server errors by cause in the summary | Open | After the request id on the SQL record |
| **The walk** | | |
| The console lines and `explore-results.jsonl` for reads, updates and deletes | Creates only (`CreateResults`) | After stages |
| The old loop removed. `Budget` still runs the routes after the creates | Open | After stages |
| The coverage chop moved into a create's own stage, straight after its 2xx | Open | After stages |
| **Database and schema** | | |
| Schema inference keeps the columns of an object an entity embeds | Open | Separate |
| A foreign key of several columns | The catalog keeps each key's columns one by one, without the key's name | Before stages need it |
| A cycle of rows made with SQL with no nullable key: one transaction with the constraints deferred, if H2 in the dialect allows it, else the loop stops and lists the cycle's tables | Open | Separate |
| The explorer stops at once on an error H2 raises that the real database wouldn't | Open | Separate |
| The small lending API's case of a savings account made with SQL that holds a filler currency | Open | Next mock case |
| A second application's cases checked against the mock on SQL | Waits on those applications kept running beside the mock | With the learning tests |
| **API applications** | | |
| A blocked create's body from the settings | The settings hold `bodies` by create. Left: the run-the-test-bench skill writing them from the project's tests, and keys in a given body mapped to rows | After stages |
| Values the explorer can't guess, such as `?command=` values | Read from descriptions (`ProseValues`) and from the texts the code compares with (`ActionValues`). Left: the made-up value in [The explorer finds the values a field accepts by sending a made-up value](decisions/0082-the-explorer-finds-the-values-a-field-accepts-by-sending-a-made-up-value-and-recording-what-the-application-compares-it-with.md) | To discuss first |
| Tests written for an API's behaviours, by tag, with the whole approved response and the values that change each run masked | RestAssured tests are written. Left: which response values are masked, by a rule or by comparing two replays | After stages |
| Postgres in the tests: one way to start it, no leaked shared memory, and the reason when `initdb` fails | Each test that starts Postgres is tagged `no-sandbox`. Left: `tests-that-start-postgres-leave-no-shared-memory-and-say-why-they-fail` | Separate |
| Finding endpoints without a document: a JAX-RS registry, the fields each handler reads, as [The explorer finds routes from each framework's registry](decisions/0090-the-explorer-finds-routes-from-each-frameworks-registry-with-annotations-as-the-fallback-and-the-fields-each-route-reads-from-hooks-while-its-requests-run-not-from-static-analysis.md) sets out | Open: `the-agent-records-the-routes-jax-rs-registers`, `the-agent-records-the-fields-each-request-reads` | To discuss first |
| Approved counts for each application, as the examples' are: endpoints with a 2xx, share of requests that succeed, parameters mapped, rows made with SQL, distinct 500s | Open | After stages |
| **Housekeeping** | | |
| The stand-in database kept across starts, keyed by a hash of the migrations and the dialect rules | Open | With speed |
| **Pages and generated tests** | | |
| Pages as well as APIs: a select's options, the framework's own state copied from the page, a flow whose inserts come at its end treated as one maker | Open | After stages |
| Each generated test checks the rows its request wrote, as well as its response | Open | After stages |

## What wasn't verified

- Whether a write sequence sent again, from another stage's rows or beside another create's, gets the same 2xx. The
  first learning tests measure it.
- Where the explorer's time per request goes. Java Flight Recorder on a drive measures it.
- Whether the trial application's scheduled jobs write while no request is sent.
- Whether the application keeps keys in memory, and whether a put-back is as good as a fresh start beyond the one
  sequence tried, or for an application that caches rows.
- Whether a Gradle build of this repo and a trial's drive can run side by side. They must not share a Gradle user
  home that one of them has locked.
- Whether a token in `running.json`'s headers stays valid for as long as the test runs. The trial application's
  two-factor token did for the experiments.

## Open questions

- A field the code checks but no column stores, such as a confirmation flag, has no SQL to read. Are the API
  document and the bytecode enough for its values?
- A closed set from a big table is too large to send whole. Is the first value, then others only where a failure
  points at the column again, enough?
- A stored procedure shows only its IN parameters. How are the tables it writes known?
- Does every validation accept a unique value marker, or do some fields need values from a template row?
- How do H2's identity columns behave after rows are inserted with their keys, in each dialect's mode?
- How many POST endpoints end not sent in an old application, and does the project's own tests' requests give a body
  for each? If many end not sent, recording those requests becomes worth its cost.
- Does a 500 the application responds with on purpose, with a body it chose, count as a behaviour to keep?
- The advice on `Throwable`'s constructor is in the bootstrap class loader's code. The self-check and each JDK's route
  checks must cover it.

- [A create's prerequisites are made through the application's API where it has a request for them, and with SQL kept in
  the reference data only where it has
  none](decisions/0117-a-creates-prerequisites-are-made-through-the-applications-api-where-it-has-a-request-for-them-and-with-sql-kept-in-the-reference-data-only-where-it-has-none.md)
  holds a row made with SQL in the reference data today. With stages, such a row is part of the write sequence of the
  create that asked for it, and made again in each later stage's rows. Does that replace the decision, or do both hold?
- Should a POST endpoint whose prerequisite has no maker with a 2xx run at all, on a row made with SQL, or wait until
  a maker is fixed?
