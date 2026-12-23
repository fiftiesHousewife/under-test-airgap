# The explorer: the plan

**Replaced in part** by [the explorer's new core plan](explorer-core-plan.md): the ways it sets out to choose a
create's values by trying (the ledger of guesses, the halving, the flaws in the search and their fixes) end when the
core is switched on. The evidence readers, replay, the generated tests and the way of working stay as this plan
describes them. See [The explorer's core chooses a POST endpoint's body from the paths to its error sites, and a rule
is a view written beside them, not the
model](decisions/0130-the-explorers-core-chooses-a-post-endpoints-body-from-the-paths-to-its-error-sites-and-a-rule-is-a-view-written-beside-them-not-the-model.md).

The plan for the [test bench's](../GLOSSARY.md#test-bench) explorer, for the maintainers who change it. Its centre
is making the explorer's [creates](../GLOSSARY.md#create) give the same result from one run to the next, so a fix to
one create can't quietly break another: how values are made, how the explorer keeps what it tried, how it measures a
fix, and the state of the [stand-in](../GLOSSARY.md#stand-in) database each create starts from. It also holds how a
field's value is chosen, server errors, the way of working, and the open work carried over from the explorer's
earlier plans, which it replaces. The research behind it is in the research documents linked from
[the agent guide](../AGENTS.md).

**Replaced in part.** How the explorer chooses the values it sends is being rebuilt, as
[the explorer's new core plan](explorer-core-plan.md) describes. The steps here that change the current way of
choosing values (marker strings, field states, halving, the moves after a failure) are replaced by it and won't be
built; the evidence readers, replay and the generated tests stay as this plan describes them.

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
9. **The causes under the failures, and the design that removes them.** Every rule the explorer missed was in the
   evidence it held, and was lost where evidence is tied to a field or in what the model can hold. The agent records
   each comparison's outcome; evidence is tied to a field by place, learned once; each create has one ruleset, found
   before the first try and never changed, kept apart from the guesses and the observations; the rows a create names
   are one model; rows made with SQL keep the application's rules; and fields that go together change together.

[The steps](#the-steps) build these in another order. Steps 14 to 23, from [Why rules are still missed](#9-why-rules-are-still-missed-the-causes-under-the-failures),
come before every other step still open, in the order that section sets out. Steps 9 to 13, from
[What the regressions show](#8-what-the-regressions-show), come next. Of the earlier steps, saved copies, learning tests
and the test for each POST endpoint came first, as they make every later step quick to measure. The maker of values and provenance come next, as stages
need them to map keys. Stages follow. The ledger comes last, and only where it is still needed.

## 1. One maker of values

### Where values are made now

A survey of the code found about 50 places in about 35 classes that make or rewrite a value a create sends. Each
returns a plain `String`, and the body is a `Map<String, String>`, so a value's source is lost as soon as it is put
in the body. Most of them don't write the body themselves: they hand the value to one of
[`SentBody`](../airgap-test-bench/api-explorer/src/main/java/io/github/fiftieshousewife/airgap/testbench/explore/creates/tries/SentBody.java)'s
methods that change a field (`moveTo`, `marked`, `offer`, `markerAgain`, `fresh`, `leaveOut`, `drop`, `restored`),
each with the state the field moves to. The first body is built by `FirstBody`'s `marker`, `example`, `copied`,
`dated` and `inSentPattern`, and every row's key goes through `LookupChanges.toRow`. Only a few places sit outside
these:

| Place | What it makes |
|---|---|
| `GrownLists.take`, `grow`, `items`; `ListItems.of` | A list's items |
| `RequestedCreate.sent` through `MadeRows.pointed` | A fresh row's key in place of the key the field held, at send time |
| `OperationCreates.sent` | The path's values, and an action's fixed values (`RowAction.values`), merged in at send time |
| `GivenBody` | A body the settings give, sent as it is |
| `NestedValues` | A list filled up to an index, with copies of a value, while the body is written as JSON |

`FieldStates` keeps a state per field, but not per value.

### The design

Each value a try sends is a `SentValue`, in the package `creates.values`:

| Part | What it holds | Example |
|---|---|---|
| `text` | The text sent | `1466167` |
| `source` | One of a closed list: `MARKER`, `EXAMPLE`, `COPIED`, `RUN_DATE`, `LATER_DATE`, `PLAIN`, `OFFERED`, `OTHER`, `FLIPPED`, `ROW`, `ROW_MADE_WITH_SQL`, `FRESH_ROW`, `PATH`, `ITEM`, `GIVEN` | `ROW` |
| `fit` | How the value was fitted to the field's rules: `AS_PROPOSED`, `RESHAPED` (cut or rewritten to meet a limit), `ALLOWED_VALUE` (one of the field's allowed values in place of the value proposed), or `UNMET` (sent though it breaks a rule, as nothing else was known to meet it) | `AS_PROPOSED` |
| `row` | For a row's key: the table, the key column and the key, and for a row made with SQL, the statement | `m_office`, `id`, `1` |

A value fitted to the rules keeps its source: a marker the rules cut to a maximum length is still a `MARKER`,
`RESHAPED`. The `fit` says only what the rules did: a value cut or moved before it reached them, as a marker cut to a
column's size after a database error is, is as proposed. A value swapped for one of the field's allowed values is `OFFERED`, as the rules chose it. Whether a value is unique in
the run follows from its source and text: a `MARKER` whose text is still a marker.

No new class makes values. They are made where they are made now, and each place says the source:

- Each place that changes a field hands `SentBody.moveTo` a `SentValue` with its source, beside the state the field
  moves to; the state stays for the bound of once per state. `SentBody`'s map becomes `Map<String, SentValue>`.
  Fitting to the rules (`BodyValues`) runs inside `moveTo`, and gives the `fit`. A value it changes keeps its source
  but is no longer a row's key.
- `FirstBody` makes the first body's values: `MARKER`, `EXAMPLE`, `RUN_DATE`, and `COPIED` for a field held equal to
  another.
- `LookupChanges.toRow` makes a `ROW`, or a `ROW_MADE_WITH_SQL`, with the lookup's table and column.
- `GrownLists` makes each `ITEM`, `RequestedCreate.sent` each `FRESH_ROW`, `OperationCreates` each `PATH`, and a body
  the settings give is `GIVEN`.

`Next`, the sender and `RequestedCreate` take `Map<String, SentValue>`, and the body becomes text only in the sender,
after the path's values are merged in. Below that point (`CreatesRun.Sender`, `TriesFile`, `explore.jsonl`, replay,
behaviours and the generated tests) everything stays text. A rule can't put a plain string in a body, so the compiler
finds every place that makes a value without saying its source. The copies `NestedValues` makes while writing JSON
are below that point, and carry no source.

`SentValue` has no `equals` of its own: every comparison of values stays on their texts, as `GrownLists.grow` and
`FallBacks` compare bodies, so no rule starts comparing sources by accident.

Not yet, as nothing reads them: the rule or class that chose a value, the value it replaced, and the request or
statement that made a row found in the database (step 17 gives every starting row its origin). The login's secrets,
its token and its mailed code, never become a `SentValue`, and the log never writes a value's text.

The log's `try` line holds an object for each field in place of a word:
`{"state": "marker_again", "source": "marker", "fit": "as_proposed"}`, with `row` for a row's key. `state` is the
word the line held before, so a run before and after the change can be compared by it.

`MadeRows.pointed` stays shared across the run until stages make a fresh row the create's own
([section 7](#state-kept-for-the-whole-run)).

Later steps read the sources in place of equal values ([step 6](#the-steps)):

- A rule that needs the field of a value reads the provenance:
  - a lookup in the SQL record is tied to a field only if the field's `SentValue` is a `MARKER` whose text is still a marker, or is a `ROW` of the
    lookup's table with that key;
  - a value that is not unique and is held by two fields, or by a field and a row read for another reason, is
    **ambiguous**. The rule writes `AMBIGUOUS` in the ledger and doesn't guess. The next try may send one of the fields
    a marker to tell them apart, as `SharedExamples` does now for one case.
- The rows each request reads with any body, such as the signed-in user's, are not the body's. The explorer finds
  them by comparing two tries of the same POST endpoint whose bodies differ only in markers: a row both read is not
  tied to any field, with any value a field sends. A request that changes nothing, sent before the first create,
  gives the first list.

## 2. A ledger of each create's guesses

### What the ledger holds

`CreateLedger` is one per create, kept across the create's [passes](../GLOSSARY.md#pass). It holds a line per try per
field:

| Part | What it holds |
|---|---|
| The try | Its number and the request's id |
| The field | The field's name |
| The value | The `SentValue`, with its source, fit and row |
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

- The `try` line's `sources` is an object per field: `state`, `source`, `fit`, and `row` (table, column and key)
  where there is one ([step 5](#the-steps)). Values from the settings stay withheld, as in `explore.jsonl`.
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
| **No plain strings in a body.** The body's type is `Map<String, SentValue>` | Compiles only if every place that makes a value says its source |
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

## 9. Why rules are still missed: the causes under the failures

The fixes in [What the last creates-only drive left](#what-the-last-creates-only-drive-left-in-the-order-it-is-worked)
were each made for one failure. A live run of the nine POST endpoints those fixes were for, on the trial
application, showed them moving the failures, not removing them. This section traces every one of those failures to
its cause. It sets out the flaws in the current design that the causes come from, the design that removes them, and
the changes, class by class, in the order they are built. Its steps are steps 14 to 23 in [The steps](#the-steps),
and they come before every other open step.

The finding in one sentence: **every rule the explorer missed was in the evidence it already held.** Each was in the
bytecode, and most were also in the comparisons or the SQL of a try that failed. None was lost for lack of a source.
Each was lost in one of two places: where evidence is tied to a field, or in what the model of a create can hold.

### What was traced

- The two live runs of the nine POST endpoints, before and after the last three fixes: each try's request, response,
  `explore-sources.jsonl` lines and console lines.
- The agent's records of the same requests (comparisons, methods entered, exceptions met, SQL), read by request id.
- The stand-in database's rows, read with SELECT only, and the stage copies the runs started from.
- The application's own source, for each check a create failed.
- The assessment of the drive before them, with the replays that reached a 2xx by hand.

Three facts changed how the runs read.

| Fact | What it means | What follows |
|---|---|---|
| The application had last started hours before the agent change in the last fix was committed | The run meant to measure the agent's new `intOrder` kind ran on the old agent, whose rewritten classes still wrote `ints`. Every rule line for a product id in the run still held `examples ["1"]` from a comparison. The fix was never measured | A live run must refuse to start on an agent older than the code it measures. Step 14 |
| The starting rows hold rows made with SQL in earlier drives, with filler values | A loan with no product, no client and no group, and currency `air`; a loan product in currency `air`; two active savings accounts with no client and no product; two staff with no office; three active clients with no activation date. The only currency the organisation has is `USD` | These rows have the lowest keys, so the first-by-key choice takes them first. Four of the failures below are a null or a mismatch from one of them, not the create's own rule. Step 17 |
| Request ids repeat across runs | The comparisons record holds 33 requests with id `68`, one from each run since the application started. The explorer reads only what was added since it opened the file, so it is safe. A person or a skill reading the record by id mixes runs | Ids of the form `<run>-<n>` everywhere, as the reruns in isolation already have. Step 14 |

### The flaws in the current design

Seven flaws. Each is stated, shown in the code, and shown in the runs. None is a missing heuristic: each is a gap in
what the agent records or in what the explorer's model can hold, and each heuristic added since has been a way round
one of them.

#### Flaw 1. Evidence is tied to a field by an equal value, worked out again on every try

**What the code does.** A comparison belongs to a field when one of its values equals a value only that field sent,
or when the name of the getter it read ends like the field's name (`ComparedPaths.byValue` and `byRead`). A SQL lookup
belongs to a field when its bound value is the marker the field holds (`SentBody.fieldHolding`,
`LookupChanges.fromLookup`). [Matched by an equal value](#matched-by-an-equal-value) lists 17 places that work this
way. Each runs again on every try, from that try's values alone.

**What it can't see.**

| Kind of evidence | Why value equality loses it | Seen in |
|---|---|---|
| A plain value, as `1`, `2`, `4` or `true` | Several fields and rows hold it, so it ties to none. The guards that stop a wrong tie drop it on purpose: a whole number below 100 ties to no field (`ComparedPaths.SMALL_NUMBER`), a row whose key another field sends is passed over (`Lookup.avoiding`), and a plain number is moved up until no other field holds it (`HeldMarkers.unheld`) | A standing instruction's account types, never changed from 1; a deposit's charge left out because every charge row's key was sent by another field |
| A value the code converts before it compares | The comparison's values are no longer the value sent: a number turned into an enum's constant (`1` into `LOAN`), a name turned into a constant and then into its number, a term in months turned into days | The standing instruction's check that a transfer between accounts names no loan, recorded exactly as `equals ["LOAN","LOAN"]` and tied to nothing; a loan type's name, checked after conversion against a range 1 to 4 |
| A row's value compared with another row's | No value the body sent is in the comparison | A charge's currency compared with the loan product's |

**Why it is the root.** A tie between a comparison and a field is a fact about the code, not about one try's values.
The comparison at a given line of a validator always tests the same field. The SQL statement a given line sends, at a
given placeholder, always binds the same field. The agent already writes where each comparison is (`at`, the class,
method and line) and the line each statement came from (`caller`). But `ComparisonRecords.read` drops `at`, so the
explorer can't learn a tie by place even once, and works it out again from values every try.

#### Flaw 2. The agent records what was compared, not how it came out

**What the agent records.** `ProbedMethod` rewrites the application's classes. Before each `IF_ICMPxx` jump it records
the two whole numbers; before a jump on a boolean a getter returned it records the boolean; before a call that compares
(`equals`, `contains`, `compareTo`, `isAfter` and the rest in `CompareCalls`) it records the two operands.

| Not recorded | So the explorer can't see |
|---|---|
| Which way a jump went, and which relation it tests (`ints` covers `==` and `!=`; `intOrder` covers `<`, `>=`, `>` and `<=`) | Whether a value passed `> 0`, or failed it |
| The result of a comparing call: it is probed before the call | Whether `equals` found the name, whether a date was after today |
| A null check (`IFNULL`, `IFNONNULL`) | That a field is required, or that a row's column is null |
| A jump on a whole number that no boolean getter returned (`IFEQ` to `IFLE`), as after `x % y` or after `compareTo` | `(period - minimum) % multiple == 0`; the sign of an ordering the code compares with zero |
| A comparison of two longs, floats or doubles (`LCMP`, `FCMPx`, `DCMPx`) | A bound on a long id or an amount kept as a double |
| Which error a comparison guards | Which of a try's comparisons is the one the failure came from |

**What the explorer does without them: it guesses.**

- `OrderedSides` assumes, in its own words, that "the value sent is the one that failed".
- `PassedOrderings` assumes only the last ordering of a field in a try failed.
- `FoundAmong` assumes a value found equal among several compared the same way is an enum's lookup that passed.
- Every other comparison's constants become `examples`, values to try, at the firmest rank (`ComparedPaths.add`).

`FieldValues.isKnownByTheCode` then calls any value outside those examples "unknown to the code", and
`TakenValues.offer` replaces it with the first example. So **a check a value passed produces a replacement for that
value.** That one chain explains four of the failures below: a product's id checked `> 0` and replaced by 1, a loan
type's name replaced by the enum's first constant `invalid`, a date that passed the check against today moved past
today, and a locale swept through every ISO language code one try at a time.

**Under it lies a flaw in the model.** A value to try is kept as a rule, beside the rules the code requires, at the
same rank. A guess then outranks what a try proved, and the model can't tell the explorer's guess from the
application's requirement. Part 3 of the design keeps them apart.

#### Flaw 3. A reference is not a rule in the model

**What the code does.** A field gets a `references` rule only from `EntityLookups`, which reads the bytecode for a
body field passed to a repository's `findById`. A row the SQL lookups choose lives in `ChosenRows` and in the field's
`ROW` state in `SentBody`. `CreateRequestRules` and `FieldValues`, which the value chooser asks, never hear of it.

**What follows.**

- Any firm rule from another source outranks a row. A comparison's `examples` replaced the product row in two
  creates.
- The guard that a field referring to a table's rows has no values to try (`ExampleOrOut.refersToRows`) keys off
  `references`, so it doesn't cover a field whose row came from SQL alone.
- Two readers of one fact, at the same line of code, are never joined. The lookup that chose the product row came
  from the same line `EntityLookups` read.

**Why `EntityLookups` misses.** It asks `Columns.table` for the entity's own `@Table`. An entity kept in its
superclass's table, as a fixed deposit product is under single-table inheritance with a `@DiscriminatorValue`, has
none, so no rule is made. It reads only top-level fields, so an id read inside a loop over a list (a charge's id) gets
no rule either.

#### Flaw 4. The rows a create needs are chosen one field at a time

**What the code does.** Each id field gets a row from the first lookup that misses, through `ConditionRows.find`: the
first row by key meeting the lookup's WHERE clause. Relations between rows are added only after a failure names them
(`JoinTables`, `RelatedRows`).

**What the creates need.** None of these fits "a field refers to a table":

| Kind | Example from the runs |
|---|---|
| A row of a subtype | A product whose `deposit_type_enum` is the fixed deposit's |
| A row in a state | An active savings account; an approved and disbursed loan; an overpaid loan |
| A row related to a field the body sends | A savings account whose client is the body's `clientId`; a loan whose officer is the body's `fromLoanOfficerId` |
| Two rows related to each other | A charge in the product's currency; a client in the group |
| A field that picks which table another field refers to | `fromAccountType` 1 sends `fromAccountId` to the loans table, 2 to the savings accounts table |
| A row only the application's actions reach | A loan approved and disbursed; a savings account activated; a repayment above what is due |

Each failure found one of these at a time, often after the row had been replaced by a worse one.

#### Flaw 5. Rows made with SQL meet the schema, not the application

**What the code does.** `RowValues` copies the first row of the table, or fills each NOT NULL column: the lowest
foreign key, 1, the run's date, `false`, or a short word cut to the column (`air`). A nullable column stays NULL even
where the application always sets it, as a loan's product. `ConditionRows` can set the column a check needs (status
active) without the columns that go with it (an activation date, a client). The rows stay in the reference data, under
[decision 0117](decisions/0117-a-creates-prerequisites-are-made-through-the-applications-api-where-it-has-a-request-for-them-and-with-sql-kept-in-the-reference-data-only-where-it-has-none.md).
Their keys are the lowest, so they are chosen first. A `NullPointerException` they cause matches no rule in
`ServerFaults`, so it falls through to "the application's own fault", and a generated test expected to fail would be
written for a fault the test bench made.

#### Flaw 6. Fields that go together are changed one at a time

A date, the pattern it is written in and the locale it is read in are read by one call. A deposit's period, its
frequency, the minimum and maximum terms and the multiple are checked in one sum. A message naming the locale made
the explorer sweep the locale; a message naming the date moved the date in the same try. The standing instruction
never sent an English date with the locale `en`: when the date was English, the locale was `aa`.

#### Flaw 7. Rules are read late, and the kind of failure decides which reader runs

- **Before the first try**, the readers start from the handler and follow its calls. They don't reach a Bean
  Validation validator on the request's class, which the framework calls by reflection, nor a domain method called on
  the entity after it is assembled.
- **After a failure**, `CreateTries.after` runs fixed steps, and `rowNeeded` takes the first lookup change, or else
  the readers of the message's text. Each changes the body on its own. The same model gives two bodies depending on
  whether the failure happened to carry a lookup that missed: a fixed deposit kept its product row, and a recurring
  deposit, whose next failure carried no lookup, lost it.
- **The fallbacks** leave out every optional field at once (`FallBacks.cutDown`). That left out a reschedule's loan
  id and a deposit's charges, neither of them at fault.

### Each failure traced

| Create | What the application needs | What the explorer did, and the chain | Flaws |
|---|---|---|---|
| Fixed deposit account | A product of the fixed deposit type: the lookup reads the savings products table with the type's discriminator | The marker try's product id was compared `> 0` with 1, so `examples ["1"]` was written at the firmest rank. The lookup then found row 31, kept only in `ChosenRows`. After an unrelated 403, `TakenValues` judged 31 unknown to the code and sent 1: "Fixed deposit product with identifier 1 does not exist" | 1, 2, 3, 7 |
| Recurring deposit account | The same, for its own type | The same chain, 30 replaced by 1. The fixed deposit kept its row in the second run only because its next failure carried a lookup that missed, so the readers of text never ran | 2, 3, 7 |
| Fixed deposit account | A charge row of the savings kind, in the account's currency | Rows 2 and 4 met the lookup. Other fields sent 2 and 4, so `avoiding` passed both over, and the optional charge id was left out while its amount was still sent. The application then looked up a charge with a null id | 1, 3 |
| Loan | `loanType` a name the code knows, other than its first constant | The code looks the name up by comparing it with each constant's name. The first constant, `invalid`, became an example and replaced `individual` after an unrelated failure | 1, 2 |
| Savings account | `submittedOnDate` no later than today and no earlier than the client's or group's activation | The code checks both and collects both errors. The try's date passed the first and failed the second. With no outcome recorded, both were taken as failed and the date moved past today | 2 |
| Fixed deposit account | The period, less the minimum term, a multiple of the term's multiple | The check is `x % y == 0`, a jump on a whole number the agent doesn't record. The values are days computed from three fields, so no value equals a field. The check is in a domain method the readers don't reach before the first try. The fallback then left out every optional field | 1, 2, 6, 7 |
| Loan | A linked savings account that is active and the client's own; charges in the product's currency; the client in the group | The first savings row meeting the lookup was a row made with SQL: active, with no client. No savings row of the client was active. The product's currency was the filler `air`. The client and group were chosen apart, then joined with SQL after the failure | 4, 5 |
| Standing instruction | Both account types 2, transfer type 1, the locale `en` with an English date, and two active savings accounts | Covered below | 1, 2, 4, 6, 7 |
| Loan reschedule | An approved, disbursed loan, and a reason code | Covered below | 4, 5, 7 |
| Loan reassignment | Loans whose officer is the body's `fromLoanOfficerId` | Covered below | 4, 5 |
| Refund by transfer | An overpaid loan, and an active savings account in its currency | Covered below | 1, 4, 5 |

### The four creates no fix had been aimed at

**The standing instruction.** A validator on the request's class checks, in order: the dates parse with the body's
date pattern and locale; the month and day parse with theirs; an amount is sent for a fixed instruction; a target
savings account takes only fixed, recurring instructions; and a transfer between accounts names no loan. Then the
service reads the account types to choose the table each account id refers to: savings or loans.

| Field | What was sent | Why |
|---|---|---|
| `fromAccountType`, `toAccountType` | 1, every try | The marker was fitted to the `minimum 1` from `@Min(1)`, and nothing sweeps a range: `OtherValues` sweeps only a documented set of more than one value |
| `transferType` | 1 | The document's example |
| `locale` | `aa`, `ab`, `ae` and on, one a try | The code compared the locale with every ISO language, so each became an example. Each message about the month and day named the locale, so the next value was offered each try |
| `validFrom` | A marker, then an English date in the same try the locale became `aa` | The message named it |

Every try recorded the failing check exactly: an equality of the account type's constant with `LOAN`, after a branch
on the transfer type. The constant is converted from 1, so no field holds it, and 1 is below 100, so it ties to
nothing. With these values sent by hand, the create responds 200.

**The loan reschedule.** It needs a loan the application made and moved to active: approved and disbursed. The lookup
missed the marker and took loan 1, a row made with SQL with no product. The application failed with a
`NullPointerException` on the product. `ServerFaults` read it as the application's fault, so nothing changed the row,
and the fallback then left out the loan id: "The given id must not be null". **Both failures are the explorer's.** No
test expected to fail should come from them.

**The loan reassignment.** It needs every loan listed to have `fromLoanOfficerId` as its officer. Two of its 500s are
the application's own: a text in place of the loans list ("Not a JSON Array"), and a text in place of an id
(`Long.parseLong`). Each should get a test expected to fail, expecting a 400. Its last 500 is a
`NullPointerException` in the loan's office, from loan 1 again: the explorer's. With a real loan the response is a
403 naming the officer, the next rule.

**The refund by transfer.** It needs a loan that is disbursed and overpaid, and an active savings account in the same
currency. Its `NumberFormatException` 500s, from a text sent as an id, are the application's. Its plain ids 3 to 7
come from `HeldMarkers.unheld` keeping values unique, which points ids at arbitrary rows, one of them a filler. Its
last 500 is loan 1's again: the explorer's.

### Why each rule was missed

| Rule | Held by | Lost where |
|---|---|---|
| A product of the fixed deposit's type | The bytecode (the call site, the superclass's `@Table`, the `@DiscriminatorValue`); the lookup's SQL, tied by the marker | `EntityLookups` reads only the entity's own table; the SQL lookup chooses a row and writes no rule |
| A loan type's name the code knows | The bytecode (a lookup by name, then a range on the number); the comparisons | Converted value; no outcome |
| A charge's id refers to the charges table | The bytecode, in a loop over the list; the SQL | List items not read; rows passed over by `avoiding` |
| A date between an activation and today | The bytecode; two orderings in the comparisons | No outcome, so the explorer guessed which failed |
| A period a multiple of the term | The bytecode, in a domain method | Not reached; `x % y == 0` not probed; values computed |
| A linked account, active and the client's own | The bytecode; a comparison of the row's client with the body's | No relations between rows and fields in the model |
| A charge in the product's currency | The bytecode; a comparison of two rows' values | No relations between rows; a filler currency |
| A transfer type that fits the account types | The bytecode of a validator the framework calls; a comparison in every try | Validator not reached; converted value and a small number; no outcome |
| Dates in the body's locale | The bytecode: one call reads the date, the pattern and the locale | No groups |
| Account ids refer to the table the account type picks | The bytecode: a branch on the type before each lookup | No field that picks a table |
| A loan that is active | The bytecode: a state check guarding a failure | No row states; a filler row |
| A loan whose officer is the body's | The bytecode; the schema's foreign key | No relation between a row and a field |
| An overpaid loan in the savings account's currency | The bytecode; the rows | A state only actions reach; filler rows |

### The interim fixes, judged

Each of the last fixes removes one symptom of flaw 1 or 2. None removes the flaw, and each makes the engine more
particular to the cases seen. Each is kept until the step named retires it.

| Fix | What it does | What is wrong with it | Retired by |
|---|---|---|---|
| The agent's `intOrder` | An ordering of two whole numbers is a bound, which gives no value to try | Still no relation and no outcome, so a range's real bounds are dropped too: a charge's interval of 1 to 12 now depends on the message reader alone. Not yet measured live | Step 14, which records the relation and the outcome |
| `FoundAmong` | A value found equal among several compared the same way is one the code knows | Guesses an outcome the agent can record. Wrong for a lookup that isn't a loop, as a map or a `switch` | Step 15 |
| `PassedOrderings` | Only a field's last ordering in a try is failed | Its own comment says it is wrong for a validator that collects every error, the trial application's way. It worked on the savings account only because the future-date check comes first | Step 15 |
| A blamed field keeps its row | A field with a `references` rule keeps the row it holds | Right in intent, but `references` is rarely there for the fields that need it | Steps 19 and 20, where every row a create needs is a rule |
| Any row when all are shared | An optional field takes any row meeting its lookup when every one's key is sent by another field | Narrows a guard that exists only because of value tying | Step 16, which ties by place and drops the guard |

### The new design

Five parts. Each says what it records or models, what it replaces, and what is hard about it.

#### Part 1. The agent records each comparison's outcome and relation, and the jumps it misses

Every comparison line gains two fields:

| Field | What it holds |
|---|---|
| `relation` | The relation tested: `eq`, `ne`, `lt`, `ge`, `gt` or `le` for a jump on two numbers or on one number and zero; `null` or `nonnull` for a null check; the method's name for a comparing call, as today's `kind` |
| `outcome` | What the comparison came to: `true` or `false` for a jump (whether the relation held, that is, whether the jump was taken) and for a call returning a boolean; `-1`, `0` or `1` for an ordering's sign, as `compareTo` returns; `found` for `Enum.valueOf` that returned a constant; `threw` for a comparing call that ended in an exception |

How each is recorded:

| Comparison | How | Cost |
|---|---|---|
| A jump on two whole numbers (`IF_ICMPxx`) | The relation is fixed by the opcode when the class is rewritten, and kept in the `Place`. The probe already has both values, so it works the outcome out itself | None beyond today's probe |
| A jump on one whole number (`IFEQ` to `IFLE`) that isn't on a boolean a getter returned | A new probe, with the value and zero | One probe a jump. Most are on a boolean's or a count's; each place is capped at three lines a request, as now |
| A jump on a boolean a getter returned | The value is the outcome; the relation is `eq` or `ne` with false | None |
| A null check (`IFNULL`, `IFNONNULL`) | A new probe with the object, shown as today | One probe a check. Null checks are the commonest jump, so their share of the 500 lines a request is measured; if they crowd out other kinds, they get a cap of their own |
| A comparing call | Probed twice: before the call, as today, the operands are kept on a stack for the thread; after the call, the result is copied and a second probe writes the line with both. A call that throws leaves its operands on the stack; the next call's second probe at an outer place writes each left above it with the outcome `threw` | One more probe a comparing call. The line count is the same |
| An item read from an array by its place | The outcome is whether the place is inside the array | None |
| Two longs, floats or doubles (`LCMP`, `FCMPx`, `DCMPx`) | Later: the instruction replaced by a call to a probe that records and returns the same result, NaN's handling included, with the jump after it giving the relation | Left for a later step, as no failure traced needs it yet |

`at` and the outcome are kept by the explorer: `Comparison` gains `at`, `relation` and `outcome`, and
`ComparisonRecords.read` reads them. The schema `airgap-comparisons.schema.json` gains both fields. The small lending
API's `ComparisonRecord` writes them as the agent does, so the explorer's tests read what the agent writes.

**What it replaces.** `OrderedSides`' assumption, `PassedOrderings`, `FoundAmong`, and `isKnownByTheCode` on a bare
comparison. A comparison whose outcome is the same in a try that passed it and a try that failed later is evidence the
value is accepted there. A comparison whose outcome differs between a try that failed at it and one that got past it
gives the side that got past.

**What is still hard.** An outcome says which way the code went, not which way is the failing one. Until part 6 ties
each failure to its site, the signal is the difference between tries: the outcome at a place in the try that failed
there, against the outcome in a try that got past it.

#### Part 2. Evidence is tied to a field by place, learned once, not by value on each try

On the marker try, where each field holds a value no other holds, each comparison place and each statement's line and
placeholder that holds a field's marker is tied to that field. The tie is kept for the create: **place to field path,
with the conversion between them**, as a number turned into an enum's constant. Later tries read the outcome at that
place, and the value bound at that placeholder, as that field's, whatever value the field holds: plain values and
shared keys included. The parameter name a JSON reader was asked for, which step 13 adds to the agent, confirms a
tie where the place alone is shared.

**What it replaces.** `ComparedPaths.byValue` and `byRead`, `SentBody.fieldHolding` for lookups, `Lookup.avoiding`,
`HeldMarkers.unheld`, `SharedExamples` and `SMALL_NUMBER`: the rows of
[Matched by an equal value](#matched-by-an-equal-value) for comparisons and lookups.

**What is hard.** A shared helper, as a validator's check that a whole number is above zero, is one place reached
with many fields' values in one try. Its `at` is not enough. The place is then the helper's caller: the static call
site where the readers know it, or else the place is tied only where one field reached it in the marker try. Tagging
the objects a reader returns by identity doesn't work: a `Long` from −128 to 127 is one cached object, so `2` from
two fields is the same object.

#### Part 3. One ruleset for each create, found before the first try and never changed

Today `CreateRequestRules` changes under the tries. Readers add rules after each failure, `refute` strikes a rule a try
disproved, and `settled` keeps how each conflict was resolved. The values to try, the `examples` a comparison gives,
are kept as rules beside what the code requires, at the same rank. So the model mixes three things that are not alike:
what the application requires, the explorer's guesses, and what the tries showed. Because it changes as the tries go,
one failure gives two bodies in two creates, depending on what came before it.

The design keeps the three apart:

| What | Where it lives | How it changes |
|---|---|---|
| **The rules**: what the application requires of a value. A bound, a closed set, a type, a pattern, required, a reference with its conditions, a relation to a field or a row, a row's state, a selector, a group | One `CreateRequestRules` for each create, built before the first try from the bytecode, the schema, the API document, and the marker try's comparisons and SQL, tied by place | Never changed. A rule found later, from a message or from a try that reached code the readers didn't, makes a new version holding the try as its evidence. Every version is kept, and each try records the version its body was chosen from |
| **The guesses**: values to try, and the order to try them in | Worked out from the rules and the observations, where values are made ([section 1](#1-one-maker-of-values)) | Worked out again for each try. Never kept as rules |
| **The observations**: each try's values, the outcome at each place it reached, its failure and the failure's site | The create's ledger, as [section 2](#2-a-ledger-of-each-creates-guesses) sets out | Only added to |

Each kind of rule is a class, as [the plan for one class for each kind of rule](explorer-rules-model-plan.md) sets
out, written through its builder `RuleOf`. A new kind, such as a reference with conditions, a relation, a row's
state, a selector or a group, is one class with its own tests, not a keyword string read in several places. A rule
from the SQL or the schema is added only through the builder.

**What it replaces.** `CreateRequestRules.add` after the first try; `refute`, `refuted` and `settled`; `examples` as a
kind of rule, which becomes the chooser's; and `FieldValues.isKnownByTheCode`.

**What is hard.** Some rules can only be found after a failure: those in code the readers can't reach, and those only
a message states. Each makes a new version, so the order of versions still follows the tries, but every version and
what made it is recorded, and the steps of [the up-front rule discovery plan](up-front-rule-discovery-plan.md) shrink
how many there are.

#### Part 4. One model of the rows a create names

`CreateRequestRules` gains a **row slot** for each id field, a list item's included. A slot holds:

| Part | From |
|---|---|
| The table and its key column | The SQL lookup tied by place (part 2); `EntityLookups`, which reads a superclass's `@Table` and the `@DiscriminatorValue`, and list items |
| Conditions on the row's own columns: its subtype and its state | The lookup's WHERE clause; the discriminator; comparisons of the row's columns with constants, with their outcomes |
| Relations to fields the body sends | A comparison whose values are, by place, a row's column and a body field |
| Relations to other slots | A comparison of two rows' columns; a join table, as `JoinTables` reads now |
| A selector | The field whose value decides which repository is called: a branch on the field before each lookup in the bytecode, or the table changing with the field's value in the record |
| Where its rows come from, in order | A row the table's maker made through the API in this stage; a row in the reference data; and only where no create makes the table, a row made with SQL |

The rows for all slots are chosen together, by one query a create built from its slots: joins for relations, WHERE
clauses for conditions, the body's own fields bound. Choosing a field related to a slot, such as a `clientId`, is part
of the same choice. A slot's key is a `SentValue` with the source `ROW` and the slot. It has no values to try, so no
comparison's constant replaces it.

**What it replaces.** `ChosenRows`, the row choice in `LookupChanges`, the first row by key in `ConditionRows.find`,
`MadeRows`' pointing, `ParentRows`' newest row, and `RelatedRows` as a path of its own.

**What is hard.** A state only actions reach, as an overpaid loan, is not a row to find but a write sequence to run:
the slot holds the state wanted, and the stages and `ActionStates` reach it, bounded as today. A relation the code
computes may not be readable from the bytecode; the comparison at its place, with its outcome, still gives it once a
try reaches it. An application with no stand-in database has no SQL record, so its slots come from the bytecode alone.

#### Part 5. Rows made with SQL keep the application's rules, or aren't made

1. **Every starting row carries where it came from:** a create's 2xx, SQL made for a create, or the reference data.
   The stage copies already know which create made what; the rows made with SQL get a mark, a table of their keys.
2. **A row is made with SQL only where no create makes its table,** as decision 0117 says. Where the maker exists but
   failed, the create that needs the row waits, listed as waiting on that maker. It doesn't run on a filler.
3. **A row made with SQL copies a row the application made,** not the table's first row. Fillers are the last resort,
   and a nullable foreign key the entity maps as a relation is set, not left NULL.
4. **A 500 whose frames read an entity from a row made with SQL is the explorer's.** `ServerFaults` checks the rows a
   request read against the rows made with SQL before it falls back to the application's own fault. No test expected
   to fail is written for it.

**What it replaces.** `RowValues.fill` as the default; the filler rows in the reference data; the application's own
fault as the default for a `NullPointerException`.

#### Part 6. Fields changed together, and each failure traced to its site

- **Groups.** Fields one call reads together, as a date with its pattern and locale, form a group. The first body writes
  a date in its group's pattern and locale, and a group changes together. A message that names one member doesn't
  sweep it.
- **Sums.** A field used only in arithmetic before a comparison is sent a small plain number after its marker try, not
  a marker. Until the lifting in [the up-front rule discovery plan](up-front-rule-discovery-plan.md) can solve
  `(p - m) % k == 0`, the fields take the values the product's own row uses.
- **The trace.** A failure is matched to the place it came from: the exception's frame, or for collected errors the
  place where the error was added. The comparisons on that place's branches, with their outcomes and their ties, name
  the fields that may change, and only those change in the next try. This replaces the first-match order in
  `CreateTries.after`, the fallbacks' leaving out of every optional field, and `TakenValues`' narrowing by named
  fields.
- **Readers reach validators frameworks call.** The methods the first try entered, which the agent already records,
  give the readers the entry points they can't find by following calls: a Bean Validation validator, a domain method
  on an entity.

### The changes, in the order they are built

Steps 14 to 23 in [The steps](#the-steps). They come before every other open step.

#### Why this order

- **Evidence before the model, the model before new kinds of rule.** Steps 14 to 17 change what the explorer knows:
  the outcomes, the ties, and which rows are real. None of them adds a kind of rule, so none waits on the rules model.
  Step 18 builds the rules model: one class for each kind, the builder, and one ruleset that never changes. Steps 19
  to 22 then add the new kinds (a reference with conditions, a relation, a row's state, a selector, a group), each as
  a class through the builder. Adding them before step 18 would put four more keywords into the strings step 18
  removes, and build each twice.
- **The rules model is not first.** It changes no behaviour, so it fixes no failure. The outcomes are new evidence
  that every later step reads, and the rows made with SQL hide four creates' real rules behind faults the test bench
  made. Both pay off at once and measure the steps after them.
- **Rows made with SQL before row slots.** Until rows carry where they came from, a slot's query would still choose a
  filler row first.
- **The trace last.** It leans on the static lifting in the up-front rule discovery plan, and on every earlier step's
  evidence.
- **One restart of the trial application, in step 14.** Only step 14 changes the agent. Every later step changes the
  explorer alone, so `CreatesLive` measures it against the application kept running, in minutes.

#### How each step is checked

| Check | What it is | When it is worth it |
|---|---|---|
| Unit tests | A test beside each class changed, failing without the change | Every step |
| A case on the small lending API | A recorded exchange of the trial application, with its agreement case, failing on the code before the step, toggled off to show it is the step that fixes it | Every step that changes behaviour |
| `SmallLendingEndpointsTest` and the order tests | No lending endpoint loses its 2xx; the shuffle and keys-at-1 ceilings hold or fall | Every step |
| The nine creates live | `CreatesLive` on the nine POST endpoints of the live runs, on the trial application kept running, each from its stage's starting rows. About five minutes | A step that changes how a create's values or rows are chosen |
| A creates-only drive | About six minutes. Every POST endpoint, writing no tests | A step that changes which creates run, their stages, or the rows made with SQL |
| A full drive | About 40 minutes, writing the generated tests | After the last step, and before a push that changes the generated tests |

The counts read after each live check come from `explore-sources.jsonl` and the console: the creates with a 2xx; the
tries a create took; the values a comparison's constant replaced; the rows made with SQL; and each create's last
failure, against the baseline step 14 records.

#### Step 14. Outcomes recorded, and no live run on a stale agent

**Changes.**

- `ProbedMethod` keeps the relation of each jump in its `Place`. `Comparisons` writes `relation` and `outcome` on every
  line.
- A comparing call is probed after it as well as before. The operands are kept on a stack for the thread until the
  call returns. A call that throws is written with the outcome `threw` by the next probe after it at an outer place.
- New probes record null checks, and jumps on one whole number that no boolean getter returned. An item read from an
  array records whether its place was inside the array.
- `airgap-comparisons.schema.json` gains both fields. In the explorer, `Comparison` gains `at`, `relation` and
  `outcome`, and `ComparisonRecords.read` reads them. The small lending API's `ComparisonRecord` writes them as the
  agent does. Nothing in the explorer uses them yet.
- The agent writes its jar's digest into `calls-run.json`. `CreatesLive` refuses to run when it differs from the
  agent the build makes.
- Request ids are `<run>-<n>` in every pass, as the reruns in isolation already have.

**Tests.**

- An agent test for each kind of jump and call, beside `WholeNumberOrderingsTest`, on a rewritten class: `x % y == 0`
  both ways; a null check both ways; `equals` found and not found; `isAfter` both ways; `compareTo`'s sign;
  `Enum.valueOf` found and thrown. Each asserts the relation and the outcome. They run on JDK 8, 11, 17, 21 and 25.
- The schema test on the agent's own records.
- `ComparisonRecordsTest` reads `at`, `relation` and `outcome`.
- A unit test of `CreatesLive`'s refusal.
- The lines a request writes on the small lending API, counted by kind before and after.

**Succeeds when** every existing test passes unchanged; every line the agent writes meets the schema; the small
lending API's `explore-sources.jsonl` is the same as before the step; and no request reaches the 500-line cap that
didn't before. If null checks crowd out other kinds, they get a cap of their own, as part of the step.

**Live check.** The trial application is started again on the new agent, once, by a person outside the sandbox
(about 15 minutes). Then the nine creates. This is the measurement the last fix never had, and **the baseline for
every later step.**

**Expected on the trial application.**

| Create | Expected |
|---|---|
| Fixed and recurring deposit accounts | Each keeps its product row: the product id's check `> 0` no longer offers 1. Each fails next on its charge or its period |
| A charge's fee interval | Still sent within 1 to 12, now from the message reader alone. If not, a bound from an ordering with its outcome is restored in step 15 |
| The other seven | No change. Their last failures are recorded as the baseline |
| The comparisons record | Its growth for each request is measured; it is the cost of this step |

**Retires** nothing yet: `intOrder` is now measured, not removed.

**Where it stands.** Built and tested offline: the relations and outcomes, the probes after comparing calls and for
null checks and jumps on one number, the jump after a comparing call left unprobed as the call's own line holds its
outcome, `Outcome` on each `Comparison`, the small lending API's outcomes, `calls-run.json`'s `agent_jar` and
`agent_built` with `CreatesLive` refusing a jar written since, and each drive's request ids stamped with the time it
began (`d<time in base 36>-<n>`, and `-run<n>-<n>` for an isolated run). The explorer gives the two new kinds no
values to try, so its behaviour is unchanged. Left: the restart of the trial application and the baseline run, which
a person starts; and the probes' cost, measured on that run. The rewriting's tests run on JDK 25 only, as no test
with the agent attached covers comparisons yet.

#### Step 15. Outcomes used

**Changes.**

- `ComparedPaths` reads the outcome. A comparison that came out the same way in a try that got past it gives no value
  to try. A comparison whose outcome differs between a try that failed there and one that got past gives the side that
  got past.
- An ordering with its relation and outcome is a bound again, with the side that holds.
- `FoundAmong`, `PassedOrderings` and `OrderedSides`' assumption that the value sent failed are removed.
  `FieldValues.isKnownByTheCode` stops treating a bare comparison's constants as all the code knows.

**Tests.** Cases on the small lending API, each recorded from the trial application's exchange, each failing on the
code before the step:

- a savings account whose validator collects both date errors and checks the activation before today, the reverse of
  the order `PassedOrderings` relied on;
- a product id checked `> 0` that keeps its row after an unrelated failure;
- a loan type looked up by comparing its name with each constant, which keeps `individual`;
- a locale compared with every ISO language that isn't swept when the failure isn't about the locale.

Each case also comes in a second form: an exception thrown at the first failure, and a lookup by a map. The
`ComparedPathsTest` cases for `FoundAmong` and `PassedOrderings` are rewritten with outcomes.

**Succeeds when** these cases pass and fail with the step toggled off, and `SmallLendingEndpointsTest` loses no
endpoint.

**Live check.** The nine creates.

**Expected on the trial application.**

| Create | Expected |
|---|---|
| Loan | Keeps `loanType` `individual`. Still fails on the linked savings account (step 17) |
| Savings account | Still succeeds, without `PassedOrderings` |
| Standing instruction | The locale is no longer swept. Still fails on the account types |
| Every create | No value that passed a check is replaced by that check's constant, counted from `explore-sources.jsonl` |

**Where it stands.** Built and tested offline. `PassedPlaces` finds, for each place of a try's comparisons, an
earlier try of the same create, told by its fields, that reached the place and then reached a place this try never
did:
- where it came out the same way, the place is passed, and its comparisons give no value to try;
- where it came out otherwise, the value it sent there is the side that got past, and the comparison gives that value
  and none of its own. The value is what the earlier comparison held that this one doesn't, as both hold the
  constants the code compared with.

`PassedOrderings` offers values past each ordering no try got past that keep the side of each one passed. `FoundAmong`
reads the outcomes: the value sent is known where one place found it equal and found others not.

Kept, and why:
- `OrderedSides` reads which side of the other value the value sent was from the values, not from the relation and
  outcome. Both give the same side wherever the two values can be read, and where they can't, no value past the other
  can be written either.
- `isKnownByTheCode` stays. Removing it leaves a field unchanged on a first try where the code compared it with its
  constants and the failure names no field (`CodeValueTest`). With places got past giving no values, the values it
  reads come only from comparisons no try got past, so it no longer replaces a value that passed a check.

Left: the lending cases recorded from the trial application's exchange, which need it running. `ComparedFirstTest`
holds the date case offline: a date that passed the check against today, moved past today on the next try, gets its
first value back.

The first try of a create has no earlier try, so it offers the values past each ordering, as the step expects.

**The live check.** On a fresh start of the trial application on the current agent, with a creates-only drive first,
the nine creates ran with `CreatesLive`. The loan kept `loanType` `individual` and no longer failed on the currency;
it failed next on the repayment strategy of the product it was sent. The savings account succeeded, and so did its
group form. The standing instruction no longer swept the locale.

#### Step 16. Ties by place

**Changes.**

- A map, kept for each create, from a comparison's `at`, and from a statement's caller and placeholder, to a field
  path and the conversion between them. It is learned on the marker try.
- `ComparedPaths` and `LookupChanges` read the map first, and tie by value only a place the map doesn't hold.
- A shared helper reached by several fields in one try is tied only where one field reached it on the marker try, or
  where the readers know the call site.
- `Lookup.avoiding`, `HeldMarkers.unheld`, `SharedExamples` and `SMALL_NUMBER` are removed, with the any-row fallback
  in `LookupChanges`.

**Tests.**

- On the small lending API: two fields both sent 2, one checked at a place tied on the marker try, and the tie holds;
  a number converted to an enum's constant, tied by place; a shared helper reached by two fields, tied to neither by
  value.
- A charge whose only rows have keys other fields send gets its row, replacing `SharedKeyRowTest`.
- The order tests with every table's keys starting at 1.

**Succeeds when** the keys-at-1 ceiling falls, toward zero; no lending endpoint is lost; and each class removed takes
its tests with it, their cases kept as cases of the map.

**Live check.** The nine creates.

**Expected on the trial application.**

| Create | Expected |
|---|---|
| Fixed deposit account | Keeps its charge row. Fails next on the period (step 23) |
| Standing instruction | The check of the transfer type against the account types is tied to both account types, and its outcome gives the side that passes. The types should move off 1, to fail next on the dates and locale (step 22) |
| Refund by transfer | Its ids are no longer 3 to 7 chosen to stay unique |

**Where it stands.** The comparisons' half is built and tested offline. `PlacedFields` learns, for each create, the
field each place compares from the tries tied to one field by value, and `ComparedPaths` ties a comparison at a
learned place to that field whatever it holds then, a small number or a value two fields share. A place two fields
reached, a shared helper, is learned as shared: it ties no field by place, and its comparisons are tied by value
alone, as before.

The SQL's half is built too. Each lookup carries its place, the statement and the placeholder its value was bound
to; a lookup of a marker one field held ties that place to the field, and a later lookup there, of any value, is that
field's while the field still sends it, so another field sending the same id is left as it is. `Lookup.avoiding`,
the `avoided` numbers a row found had to miss, and the any-row fallback in `LookupChanges` are removed with
`AvoidedRowTest`, whose case `PlacedLookupTest` now holds. Two removals the step named turned out wrong:
`HeldMarkers.unheld` and `SharedExamples` are how a place is learned for a field that never holds a marker, a number
parsed as such or an example from the API document, and without them `SharedNumberLookupTest` and 26 lending tests
fail. They stay. `SMALL_NUMBER` stays too: at a place no try tied, a whole number below 100 is as likely a loop's
counter as a field's value, and tying it by value would tie the counter to any field sent that number.

The keys-at-1 test is built: `KeysAtOneTest` runs the lending creates twice, once with every table's keys starting
at 1 and once with each table's starting at its own hundred (`OwnHundreds`), and holds the number of creates that
succeed only one way as a ceiling. The ceiling is 0, and both runs make loans, the second with keys from 100. The
cases unit tests hold already: a place tied on the marker try keeps its field whatever it holds later
(`PlacedFieldsTest`), a shared helper ties no field by place (`PlacedFieldsTest`), a lookup at a placed statement leaves
another field sending the same id as it is (`PlacedLookupTest`), and a charge whose only rows have keys other fields
send gets one (`SharedKeyRowTest`). Left: the live check on the nine creates, which waits for a run on the trial
application.

**The live check.** The first drive on the current agent sent its two-factor login's token `true` or `false`: the
branch on the one-time code's own `isValid()` is on the line that compares the token, so it was tied to the token by
place and closed it to two values, and the mailed code was never sent. A comparison of a getter of a property the
body lacks is now tied to no field by place, as it already was by value (`PlacedFieldsTest`). On the drive after the
fix, and the nine creates on it:

| Create | Expected | Live |
|---|---|---|
| Fixed deposit account | Fails next on the period | Fails on its terms, the maximum below the minimum (step 23) |
| Standing instruction | The account types move off 1 | Still 1 and 1. It fails on `validFrom`'s date, which the date group fixes (step 22) |
| Refund by transfer | Ids no longer 3 to 7 | Still 2 to 7, and the locale swept |

The loan reassignment succeeded, which none of these steps expected.

#### Step 17. Rows made with SQL

**Changes.**

- Every starting row carries where it came from. The rows made with SQL are kept in a table of their keys.
- A create whose maker exists but failed waits, listed as waiting on that maker. It doesn't run on a row made with SQL.
- `RowValues` copies a row the application made, and sets a nullable foreign key the entity maps as a relation.
- `ServerFaults` checks the rows a request read against the rows made with SQL before it falls back to the
  application's own fault.
- The filler rows earlier drives left in the trial application's reference data are removed.

**Tests.**

- On the small lending API, a loan reschedule whose loan was made with SQL with no product: no test expected to fail
  is written, and the reschedule waits on the loans create.
- A `ServerFaults` unit test with a recorded `NullPointerException` and a row made with SQL.
- A `RowValues` test that copies a row the application made, and one that sets a relation column.

**Succeeds when** no generated test expected to fail comes from a 500 on a row the test bench made, and the order
tests hold.

**Live check.** A creates-only drive, since the step changes which creates run and the rows in each stage. Then the
nine creates.

**Expected on the trial application.**

| Create | Expected |
|---|---|
| Loan reschedule, loan reassignment, refund by transfer | No 500 from a filler loan. Each is listed as waiting on the loans create, or, where a loan was made through the API, fails next on its own rule: an active loan, the officer, an overpaid loan. None is expected to reach a 2xx yet |
| Loan | The currency mismatch goes: the product comes from the products create |
| The drive | Fewer rows made with SQL; no create that succeeded before is lost |

**Where it stands.** In part, offline:
- `CreatesInOrder` blocks a create on a maker that failed;
- a server error is put down to a row made with SQL by row, not by table: `MadeWithSql` holds each row the explorer
  made, by its table and key, and each table it set rows in with an update. A request that read one of those tables
  and sent the key of a row made there met it, and so does one that read a table rows were set in; a request that
  sent another row's key is the application's own fault, and keeps its test expected to fail (`BehaviourTest`).

- `RowValues` copies only a row the application made, never one made with SQL before it (`MadeKeys.notMadeIn`), and a
  row of a table with no such row refers to the lowest row of each table it refers to, by a foreign key that may be
  NULL too, so the application's code that follows the relation finds a row (`CopiedRowsTest`, `ConditionRowsTest`).
  It sets every such foreign key, not only one the entity maps as a relation: reading the entity's columns would add
  a dependency on schema inference for a difference no case has shown.
- A maker that failed before its INSERT is known by its code: `SavedTables` reads, in the methods each try entered,
  each call of a repository's `save`, and the `@Table` of the entity the repository's type arguments hold, whether
  or not the try reached the call. A table only one create's code saves in, and no create's INSERT reached, is that
  create's, and a create that needs its row waits on it, blocked, as part 5 says, rather than getting a row made with
  SQL; a table several creates' code saves in, as a record of each command, is no create's (`SavedTablesTest`,
  `CreatesInOrderOwnersTest`, `TriedTablesTest`). Learning the maker from the entity the request built didn't work:
  in the last trial run's record, none of the 60 loan creates that failed entered the loan's constructor, as each
  failed before the code that builds the loan.

**The live check.** The creates-only drive after a fresh start ended with 69 of 146 POST endpoints succeeding, from
2,618 requests; the drive before had 67, from 3,491. It gained the mail, the loan reassignment, the savings account
and its group form, and the working capital loan, and lost the account transfer, the loan search at a date and the
provisioning entries. A fresh start leaves no filler rows. The loans create wasn't sent: it waited on the loan
products create, which fails now on the payment allocation its strategy needs, past the ledger account it failed on
before.

The refund by transfer and the loan reschedule don't wait on the loans create, as the step expected. Neither saves
a loan: each reads one, by an id with no foreign key behind it, and learns of the table only from a failure's
message, so no maker is known for what it needs. Step 19's references and step 20's row slots hold what such a
create reads.

#### Step 18. One ruleset, with a class for each kind of rule

**Changes.**

- Steps 2 to 10 of [the plan for one class for each kind of rule](explorer-rules-model-plan.md#the-steps): bounds,
  closed sets, values to try and refused, types, patterns, the rules about a field, `sameAs`, the builder `RuleOf`,
  and the old classes removed.
- Then part 3 of the design. `CreateRequestRules` is built once before the first try, and a later rule makes a new version.
  `refute` and `settled` go. Values to try move out of the rules, to where values are made. Each try's line names the
  version it was chosen from.

**Tests.**

- Each of that plan's steps keeps every existing test as it is. `KindsTest` finds no keyword string outside `RuleKind`.
- A test that a built ruleset can't be changed, and that a rule found after a failure makes a new version that holds
  the try.
- The small lending API's `explore-sources.jsonl`, compared before and after.

**Succeeds when** the lending run's sources are the same, apart from the version on each line. The step changes no
behaviour.

**Live check.** None.

**Expected on the trial application.** No change.

**Where it stands.** Built offline, in part:
- the kinds for bounds, closed sets, values to try and refused, types, formats, patterns, `required` and `sameAs`:
  steps 2, 3, 5, 6 and 8 of the rules model's plan, with step 4's joining and part of step 7;
- the old classes folded into the kinds, `EffectiveRule`, `MeetsAll` and `Conflicts`, step 10;
- `Rule`'s builder takes a kind, and no reader writes a keyword as a literal, step 9 in part;
- `refute` and `settled` removed: a failure no longer removes a rule, and a conflict is settled from the bodies of
  the create's successes when its conflicts are asked for, not kept in the model;
- each `add` that brings a rule or a value makes a new version of the create's rules, and each try's rules line in
  `explore-sources.jsonl` names the version its values were chosen from;
- the values to try kept apart from the rules: `CreateRequestRules` holds them in an index of their own, read only when
  choosing values to offer. They make no version, judge no value, and aren't on a try's rules line;
- one form for a field's rules: the explorer asks the model for a field's closed set, format, limits and whether it
  is required, rather than the copies its `Field` held; `Field` holds only what the API document gives, and the
  sources log describes each field from the starting model.

Left:
- `Declared` is still what the readers of the class files, the database schema and the document write, turned into
  rules at one place, `ReadRules.declared`. The readers could write rules directly once each knows the field's path;
- the ruleset built once before the first try. Today the readers that run after a failure add to the same model,
  making a new version; a try's values are chosen from the version current when it is sent;
- the `Offer` read by `Candidates`.

#### The login before the first create

Built after the nine creates that check steps 15 to 17, before step 19.

**Why.** A creates-only drive on the trial application runs its login as one more create, in the order of the
tables: the create that sends back a mailed code came 82nd. The 78 creates before it were refused with a 403, and
none after it was. Pass 2 then sent them again, logged in. The drive took about as long either way, since a refused
request ends at once, but pass 1's totals counted 78 failures that weren't, and a login the explorer broke showed only
once the whole pass had ended. A login the application needs can be seen before any create:

- the first request, sent with the settings' login, is refused;
- a servlet filter the application's classes declare checks every request, before its route;
- the API document holds the steps: one request that asks for a code, one that sends it back for a token.

**Changes.**

- Before pass 1, the explorer sends one request with the settings' login. A refusal there, a 401 or a 403, means a
  login is still needed.
- It then finds the login's steps, from the API document and the filter that refused the request, as `LoginSteps`
  already reads them once a create reaches them, and runs them first: ask for the code, read it from the mail
  stand-in, send it back, keep the token in its header.
- The creates then run in the order of the tables, every one logged in.
- Where no login is found, the explorer stops and says so, rather than sending every create to be refused.
- Pass 2 sends again only the creates that waited for rows.

**Tests.**

- On the small lending API, with its two-factor login on: the login runs before the first create, and no create's
  first try is refused with a 403.
- A unit test of the probe: a refused request with the settings' login means a login is needed; an accepted one
  means none is.
- A unit test of the stop: a refused probe and no login steps found end the run with a message naming the refusal.

**Succeeds when** the small lending API's creates all run in pass 1 logged in, and its pass 2 holds only the creates
that waited for rows.

**Live check.** A creates-only drive.

**Expected on the trial application.** No create in pass 1 refused with a 403. At least the 67 POST endpoints of the
last good drive reach a 2xx, and pass 2 sends a few creates, not some 70.

#### Step 19. References with their conditions

**Changes.**

- A SQL lookup tied to a field by place writes a reference with its WHERE conditions, a discriminator among them, as
  SQL evidence.
- `EntityLookups` reads a superclass's `@Table` and the `@DiscriminatorValue`, and the ids in a list's items.
- The two are joined by the call site, so one reference holds both sources.
- A reference has no values to try. `ExampleOrOut`'s path for a blamed field that refers to rows goes, and so does
  `ChosenRows`' own map.

**Tests.**

- A fixed deposit product kept in a table shared with savings products, checked `> 0`, keeps its row after an
  unrelated failure whose response carries no lookup.
- `EntityLookupsTest` cases with an inherited entity and with a list item.
- A join test: a SQL lookup and a bytecode lookup at one call site give one reference.

**Succeeds when** the fixed and recurring deposits behave alike whatever the next failure carries, on the small
lending API.

**Live check.** The nine creates.

**Expected on the trial application.** Both deposits keep their product rows as rules, not by the luck of the next
failure. The charge ids get references. No create's next failure changes otherwise.

#### Step 20. Row slots and relations

**Changes.**

- Part 4 of the design, apart from selectors. Each id field has a slot holding its table, conditions, state and
  relations.
- The rows for all slots are chosen by one query for each create.
- `RelatedRows`, `MadeRows`' pointing, `ParentRows`' newest row, and the first row by key in `ConditionRows.find`
  are removed.

**Tests.**

- On the small lending API: a loan's linked savings account that must be active and the client's own; a charge in
  the product's currency; a client in the group. Each reaches a 2xx on the first try after the marker try.
- The order tests: the shuffle ceiling holds at zero.

**Succeeds when** those cases pass without the join being made after a failure.

**Live check.** A creates-only drive, then the nine creates.

**Expected on the trial application.**

| Create | Expected |
|---|---|
| Loan | A 2xx with an active savings account of its client linked, or with the link left out only where no such account can be reached |
| Loan reassignment | Fails on a loan whose officer is `fromLoanOfficerId` only if no loan with an officer can be made. Otherwise a 2xx |
| The drive | No create that succeeded before is lost |

#### Step 21. Selectors

**Changes.** A field whose value picks the repository another field is looked up in. It is read from a branch on the
field before each lookup in the bytecode, and from the table changing with the field's value in the record. A slot
holds its selector, and the chosen row fixes the selector's value.

**Tests.** The small lending API's standing orders: account types picking loan or savings rows, and a transfer type
refused with a loan.

**Succeeds when** the standing orders' account types follow the rows chosen, with no sweep.

**Live check.** The nine creates, after step 22, as the standing instruction needs both.

**Expected on the trial application.** The standing instruction's account types are 2 and 2, with two savings
accounts.

#### Step 22. Groups

**Changes.** Part 6's groups. Fields one call reads together form a group. The first body writes a date in its group's
pattern and locale, and a group changes together. A message naming one member doesn't sweep it.

**Tests.** The standing orders: no try sends an English date with another locale.

**Succeeds when** that case reaches a 2xx in fewer tries than before the step.

**Live check.** The nine creates.

**Expected on the trial application.** **The standing instruction reaches a 2xx**, with the values the replay by
hand showed.

#### Step 23. The trace

**Changes.**

- Part 6's trace. Each failure is tied to its site. Only the fields tied to that site's branches change in the next
  try.
- The methods the first try entered are entry points for the readers.
- The first-match order in `CreateTries.after`, the fallbacks' leaving out of every optional field, and
  `TakenValues`' narrowing by named fields are removed.
- It uses the up-front rule discovery plan's steps for control flow, operands and error sites, as far as they are
  built.

**Tests.**

- A deposit's period rule on the small lending API's deposit terms: after the period's failure, only the term fields
  change.
- A Bean Validation validator on the request's class read before the first try.

**Succeeds when** those cases pass, and the tries a lending create takes fall.

**Live check.** The nine creates, then a full drive with the generated tests.

**Expected on the trial application.**

| Create | Expected |
|---|---|
| Fixed and recurring deposit accounts | A 2xx |
| Loan reschedule | Fails next on its due date, or a 2xx where an active loan exists |
| Refund by transfer | Waits on an overpaid loan: a state only actions reach. Not expected to reach a 2xx |
| The drive | More creates with a 2xx than the last creates-only drive's 67, none lost, and fewer tries a create |

#### Pushes

Following [the way of working](#the-way-of-working), a push follows a live check that shows a gain: after step 15,
after step 17's drive, after step 20's drive, and after step 23's full drive. Each push runs the full check first.

### What wasn't verified

- Why the fixed deposit kept its row in the second run is read from `CreateTries.after` and the logs, not replayed.
- Whether a charge's interval still gets 1 to 12 from the message reader alone, now that `intOrder` gives no values.
- The lookup's bound values: the record shows the discriminator `IN (?)` with three values bound. Two statements may
  share an id.
- That the locale `aa` fails to parse an English date: read from the error persisting across every locale tried.
- Which code set the filler rows' status to active: most likely the column a check needs, set by `ConditionRows`.
- A reschedule's later rules, a due date among them: no run reached them.
- What part 1 costs the application: the comparisons record is already over a gigabyte for a day of runs. Step 14
  measures the lines a request writes by kind, and whether the 500-line cap is reached.
- Applications other than the trial application. The flaws are general; their forms (a builder that collects errors,
  an enum looked up by a loop) are the trial application's. Each case on the small lending API carries a second form,
  such as an exception thrown at the first failure or a lookup by a map.

## How a field's value is chosen

The explorer maps each field through the layers it passes, collects the [constraints](../GLOSSARY.md#constraint) each
layer holds into one set of [allowed values](../GLOSSARY.md#allowed-values), and lets each failure narrow that set.
Names, examples and the words of error messages come last. Every value a try sends is a `SentValue`
that holds its source and how it was fitted to the rules ([One maker of values](#1-one-maker-of-values)).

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
| One or more closed sets | Their intersection (the `ClosedSet` kind) | The example where it is in the intersection, else the first value |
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
| The comparisons | The agent rewrites the application's own classes, those in the packages its settings list, as they load (`ComparisonHooks`, `ComparisonProbes`), so each comparison calls a probe of `Comparisons` first. Each is a line of its request's file, `<report>-comparisons/<id>.jsonl` ([schema](../schema/airgap-comparisons.schema.json)): its number, and the method and call that led to its method, by their numbers in the table `<report>-comparison-places.jsonl` ([schema](../schema/airgap-comparison-places.schema.json)), which holds where it is, what compared and the getter or field the value was read by; its outcome; and the values, where the explorer wants them. `ComparedFirst` gives each field the values its try's comparisons show before those read from the class files (see [the code-only plan](code-only-validations-plan.md#the-approach-record-the-comparisons-as-the-code-makes-them)). At most 200,000 for a request, and only in a test bench run | Built |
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
| 5. `SentValue`: each value with its source | Each value a create sends is a `SentValue` holding its source, how it was fitted to the rules and, for a row's key, its table, column and key, and the statement for a row made with SQL ([the design](#the-design)). In four parts, each sending what was sent before: the type, the first body and every change through `SentBody`; row keys; list items, path values, fresh rows and bodies the settings give; then `Next` and the sender take only `SentValue`s. The log's `try` line holds an object for each field, its old word as `state`. The login's secrets, its token and its mailed code, are no source of a value. Of the counts in [Measuring the mapping](#measuring-the-mapping), only the fields sent a guess come from the `try` lines; the others need ties by place | Every existing test passes, its assertions changed only where the code it tested was removed. A test of the requests each of the creates tests sends, the same before and after. In the sandbox, the create tests run as each part is built | Each endpoint's `tries.jsonl` of the small lending API, run twice on the code before the step to show two runs match, is the same byte for byte after it, ports aside, and each `try` line's `state` the same word |
| 6. Provenance in place of equality | The rules in [Matched by an equal value](#matched-by-an-equal-value), one class at a time. The reads every request makes, from the explorer's own request with no writes, checked by the learning test. A field name that means different tables in two creates, such as a product's id, is matched per create, not across the run. A walk on a read row starts only once a lookup ties the row to a field, and walks are bounded | The keys-at-1 ceiling is zero. A test for each class with two fields sending `1` | The test on the POST endpoints the three examples in [Why](#why) broke |
| 7. Stages | Finding each POST endpoint's stage; each run in isolation from its stage's starting rows; write sequences kept, and sent again with keys mapped to make the next stage's rows; the cases in [How a stage runs](#how-a-stage-runs); the generated tests and the later routes from the stages' copies; the test's containers for stages after stage 0. A settings request, such as one setting the business date, is part of a write sequence. A table several creates' requests write is no create's table. A path parameter's parent comes from the stage's rows by where it came from, not the newest row. The later routes act only on rows a create made. The seed rows come from the stages' copies. A decision record replaces the accepted decisions that load a generated test's data as the explorer met it and fill the outermost tables in a registry | The each-alone test; the shuffle ceiling is zero. Tests that depended on state crossing creates (a create run inline for its table, `MadeRows`' pointing, `remade`) are rewritten, each listed in the commit | In two drives the same POST endpoints succeed, compared endpoint by endpoint |
| 8. The ledger, where still needed | The `outcome` line first. A class's own state moves onto `CreateLedger` only where it causes a failure a test shows | The ledger-choice test | Two runs of the test write the same `tries.jsonl` for each endpoint |
| 9. Cases from recorded exchanges, and the narrowings measured | Each new case on the small lending API holds the trial application's request, response and comparisons, and an agreement case beside it. A drive keeps its successful bodies under its results. Each rule that narrows how a comparison is tied to a field is turned off in turn against the same drive | The agreement check passes for each new case | Which of the changes since the drive that reached 69 lost which successes |
| 10. A try's changes grouped by their reader | Each reader's changes after a failure are kept as one group, with the reader, so a group can be undone alone. Where one failure leads several readers to change fields, the groups are sent one try at a time, firmest first | A case where two readers change the body after one failure, each group's result read apart | The fixed deposit product's tries after the failure that names no field |
| 11. The body that got furthest | Each try's failed checks, identified as [Measuring how far a try got](#measuring-how-far-a-try-got) says, kept by the create's tries; a minimal ledger, not step 8's. A try that fails a check an earlier try passed starts the next from the best body so far, less the group that caused it; the bodies undone are not sent again. The comparison places reached break ties | A case recorded from the trial application's fixed deposit product: the dates passed, then a failure that names no field; it succeeds only with the regression undone. Toggling the step off makes it fail | The fixed deposit product and the general ledger account succeed in one drive |
| 12. Values tried and failed ruled out | The part of [the simplification plan's](explorer-simplification-plan.md#the-steps) step 5 that refutes the value sent: a value sent to a field and compared again at the same place in a failing try leaves the field's values to try, and the once-only offered state goes | The same case: `fromPeriod` is offered 1 after 90 fails the start check | The fixed and recurring deposit products |
| 13. The parameter name a value was read by | The agent records, with each value a JSON reader of the application returns, the parameter name it was asked for, so a comparison on that value is tied to its field whatever other fields hold. A first for the agent's comparison hooks, on the readers the trial application and the frameworks it uses have | A lending create reading its body with a named reader, two fields sent one value | The ties lost to the narrowings in step 9 come back |
| 14. Outcomes recorded, and no live run on a stale agent | The agent writes each comparison's relation and outcome, probes after each comparing call, and probes null checks and jumps on one whole number; the explorer reads `at`, `relation` and `outcome`; `CreatesLive` refuses a stale agent; request ids `<run>-<n>` everywhere. [Step 14](#step-14-outcomes-recorded-and-no-live-run-on-a-stale-agent) | Agent tests for each kind of jump and call on JDK 8 to 25; the lending sources unchanged | One restart, then the nine creates: the baseline; the deposits keep their product rows |
| 15. Outcomes used | A comparison that passed gives no value to try; `FoundAmong`, `PassedOrderings` and `OrderedSides`' assumption go. [Step 15](#step-15-outcomes-used) | Cases recorded from the trial application, each in a second form | The nine creates: no value that passed a check replaced by its constant |
| 16. Ties by place | Place to field path, learned on the marker try; `avoiding`, `unheld`, `SharedExamples` and `SMALL_NUMBER` go. [Step 16](#step-16-ties-by-place) | Two fields sent 2; the keys-at-1 ceiling falls | The nine creates: the deposit's charge row kept |
| 17. Rows made with SQL | Where each starting row came from; a create waits on a failed maker; `ServerFaults` blames the explorer for a row it made. [Step 17](#step-17-rows-made-with-sql) | A reschedule on a loan made with SQL writes no test expected to fail | A creates-only drive: no 500 from a filler row |
| 18. One ruleset, with a class for each kind of rule | Steps 2 to 10 of the rules model plan; the ruleset built once, versioned, with the guesses moved out. [Step 18](#step-18-one-ruleset-with-a-class-for-each-kind-of-rule) | The lending sources the same, apart from versions | None: no change in behaviour |
| The login first | A refused first request means a login is needed: its steps, from the API document and the filter that refused the request, run before the first create. [The login before the first create](#the-login-before-the-first-create) | No create's first try refused with a 403 | A creates-only drive: no 403 in pass 1, pass 2 only for rows |
| 19. References with their conditions | A lookup tied by place writes a reference with its WHERE conditions; `EntityLookups` reads inherited tables and list items. [Step 19](#step-19-references-with-their-conditions) | A product in a table shared by single-table inheritance keeps its row | The nine creates |
| 20. Row slots and relations | One query a create chooses every row it names. [Step 20](#step-20-row-slots-and-relations) | A loan's linked account, its charges' currency, its client's group, each right first time | A creates-only drive: the loan succeeds |
| 21. Selectors | A field that picks which table another refers to. [Step 21](#step-21-selectors) | The standing orders' account types | With step 22 |
| 22. Groups | A date, its pattern and its locale changed together. [Step 22](#step-22-groups) | No English date with another locale | The nine creates: the standing instruction succeeds |
| 23. The trace | Each failure tied to its site; only the fields on its branches change. [Step 23](#step-23-the-trace) | A deposit's period rule changes only the term fields | A full drive: more than 67 creates, none lost |

## What the last creates-only drive left, in the order it is worked

The last creates-only drive on the trial application ended with 67 POST endpoints succeeding, 36 failing and 43 not
sent. Each failure's last message and the exception behind it put it in one of the groups below. The groups are
worked in this order: airgap's own bugs, rows, one class for each kind of rule, the rules still missing, then the
settings. Each item starts with a case on the small lending API or a unit test that fails.

The items marked done below were each fixed for one failure. [Why rules are still missed](#9-why-rules-are-still-missed-the-causes-under-the-failures)
judges them: each is kept until the step it names replaces it with the cause removed.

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
| A date no later than today, or the business date | The bytecode's comparison with the clock or a business-date helper. Done for one case: an ordering at a place an earlier try of the create came out the same at and got past is passed, and a value offered past the orderings not passed keeps the side the value sent was on of each passed one, so a date that passed the check against today isn't moved past it |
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
