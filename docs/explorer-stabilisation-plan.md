# Making the explorer's creates stable: the plan

The plan for making the [local-start](../GLOSSARY.md#local-start) explorer's [creates](../GLOSSARY.md#create) give
the same result from one run to the next, so a fix to one create can't quietly break another. It is for the
maintainers who change the explorer. It sits beside [the explorer in the order of the tables](explorer-reach-plan.md),
which sets the order and the rules of a create's tries, and [a field's allowed values](explorer-allowed-values-plan.md),
which sets how a value is chosen. This plan changes how those values are made, how the explorer keeps what it tried,
how it measures a fix, and the state of the [stand-in](../GLOSSARY.md#stand-in) database each create starts from.

The application the explorer is tried on most is a large banking API, called **the trial application** here. A
**drive** is a local start with `-Pairgap.createsOnly`: the application starts, the explorer sends every create in
the order of the tables, and the loop keeps the application running. A POST endpoint is a
[create](../GLOSSARY.md#create) once it has succeeded. The words for the state each POST endpoint starts from,
[stage](../GLOSSARY.md#stage), [starting rows](../GLOSSARY.md#starting-rows),
[write sequence](../GLOSSARY.md#write-sequence), [prerequisite](../GLOSSARY.md#prerequisite) and
[dependent row](../GLOSSARY.md#dependent-row), are in the glossary.

## Why

A drive of the trial application takes about ten minutes: about two to start, and about seven for its 1,084 requests.
The last four drives made 48, 48, 27 and 30 creates. A fix that made one create work often broke others that had nothing
to do with it, for example:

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
3. **One create against the application kept running.** A command in this repo runs the explorer's tries for named
   creates from their stage's starting rows, through the same code as a drive, in seconds. It compares the result
   with a recorded drive.
4. **Each POST endpoint runs alone, from its stage's starting rows.** Its [stage](../GLOSSARY.md#stage) is 0 if
   its [prerequisites](../GLOSSARY.md#prerequisite) are all in the reference data, otherwise one more than the highest
   stage of their makers, found by running it.
   Before each create the stand-in database is put back to its stage's starting rows, from a saved copy, in 2 to 3
   seconds. The next stage's starting rows are made by sending again each create's
   [write sequence](../GLOSSARY.md#write-sequence): every request and SQL statement of its run that wrote rows, in
   order, ending with its 2xx. Each key it holds is mapped to the row it now stands for. Each create's guesses stay
   with that create.
5. **Results that don't depend on the order.** Tests on the small lending API run each stage's creates in several
   shuffled orders, and with every table's keys starting at 1, and require the same creates made.
6. **Learning tests.** Small tests, run against the trial application kept running, each from a stage's starting
   rows, each asking one question about how the application behaves. Their answers set the explorer's rules.
7. **The brittle places listed,** each with the step that removes it.

[The steps](#the-steps) build these in another order. Saved copies, learning tests, the command and the order tests
come first, as they make every later step quick to measure. The maker of values and provenance come next, as stages
need them to map keys. Stages follow. The ledger comes last, and only where it is still needed.

## 1. One maker of values

### Where values are made now

Values are made or rewritten in about 70 places in about 40 classes, most under
[`explore/creates/`](../local-start/src/main/java/io/github/fiftieshousewife/airgap/localstart/explore/creates/). Each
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
| From a failure | `GivenValues.offered`, `ClosedSets.combined`, `OfferedValues.of`, `TypedMessages.listed`, `ExpectedValues.of`, `Rejections.mostCharacters` | A value a message or the code offers |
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

Once each create runs alone ([section 4](#4-stages-and-starting-rows)), most of this holds by itself: only a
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

## 3. One create against the application kept running

### What the command does

The command runs the explorer's tries for one named create, or a short list, against an application that a
[kept-running](../GLOSSARY.md#kept-running) start or a drive left running. It runs the same `CreatesRun` and
`CreatesInOrder` code as a drive, each create from its stage's starting rows.

```
./gradlew :local-start:sendCreates \
    -Pairgap.running=<loop folder>/running.json \
    -Pairgap.creates="POST /offices,POST /clients" \
    -Pairgap.compareWith=<results>/runs/run-<n> \
    -Pairgap.stage=1
```

1. Read `running.json`.
2. Connect to the stand-in database with the most tables, through `calls-h2-servers.jsonl`, as `CreatesRun` does.
3. Put the database back to the stage's starting rows, from its saved copy (see
   [section 4](#4-stages-and-starting-rows)). Stage 0's are the reference data and the explorer's login.
4. Run the named creates, with a fixed salt if one is given. The salt is the number each run's markers are made
   from, so two runs with the same salt send the same markers.
5. Write `explore.jsonl`, `explore-sources.jsonl` and `explore-results.jsonl` into a folder of its own, named for the
   run.
6. Compare with the recorded drive, if one is given.
7. Put the database back to the starting rows, unless `-Pairgap.keepRows` is given.

The command is a `JavaExec` task in this repo, running the classes just compiled, so a fix is measured without
publishing to the local Maven repository. Its logic is in a class in `local-start`, `SendCreates`, with the task in a
plugin in `build-logic/`, as the repo's build rules require.

### What it needs from the loop

`running.json` ([schema](../schema/airgap-running.schema.json)) holds `base`, `headers`, `user`, `record` and
`report` today. The command also needs:

| Field to add | Why |
|---|---|
| `api_document` | The creates and their fields come from the API document the loop read |
| `class_path` | The code readers (`FaultNullKeys`, `FaultChecks`, `FaultCodeValues`, `BodyConstraints`) read the application's class files |
| `settings` | The explore settings: fixed path values and the login |
| `stages` | Each stage's saved copy, and the requests that make its starting rows |

The exceptions each request met are read from `calls-requests.jsonl` beside the record, by the request id the
command sends in its header, as in a drive.

### The same code path

`CreatesFirst.sent` sends a try through the explorer's `Tries`, which logs it in `explore.jsonl`. The step that adds
the command first moves sending and logging into a class both use, with no change to what a drive sends. The
command builds `CreatesRun` through the same builder `CreatesFirst.ran` uses.

### Comparing with a recorded drive

A drive's results are kept under the trials' `results/<application>/runs/run-<n>/`. The command reads that run's
`explore-results.jsonl` and `explore-sources.jsonl` and prints, for each create it ran:

| Line | Example |
|---|---|
| How the create ended, before and now, with the requests each took | `POST /offices: failed after 14 requests -> succeeded after 6` |
| The first try whose body's sources differ, with both | `try 3: parentId row m_office 1 -> row m_office 7` |
| The facts each run proved that the other didn't | `m_office's create: POST /offices (now only)` |

Markers differ between runs with different salts, so the comparison is by source and row, not by text.

### Tests

| Test | What it shows |
|---|---|
| The command on the small lending API, served as `CreatesOnLending` serves it, with a `running.json` written for it | A named create ends as it does in the full run |
| The same create twice from the same starting rows, with a fixed salt | The two runs send the same requests and get the same statuses |
| A recorded run as the comparison | The first differing try is the one the test changed |

The [test-the-explorer-interactively](../.github/skills/test-the-explorer-interactively/SKILL.md) skill names the
command in place of the replay by hand.

## 4. Stages and starting rows

### How a stage runs

Each POST endpoint runs alone, from the [starting rows](../GLOSSARY.md#starting-rows) of its
[stage](../GLOSSARY.md#stage), and the database is put back to them before the next. Its rows are
[dependent rows](../GLOSSARY.md#dependent-row) of its prerequisites, which the creates of the stages below made.

1. **Stage 0's starting rows.** The application starts. The first pass, the survey, runs as today and finds the
   login, which may be a two-factor login found through the creates. Once the explorer is logged in, it saves a
   copy: the [reference data](../GLOSSARY.md#reference-data), the rows of the login, and nothing the survey's
   creates made.
2. **Find each POST endpoint's stage.** Put back stage 0's copy before each POST endpoint and run it. One that gets a
   2xx is at stage 0. One whose lookup finds no row in a table moves to one stage above that table's maker, as proved in
   [Local unless proved](#local-unless-proved). Repeat, from each stage's starting rows, until no POST endpoint moves,
   at most as many rounds as there are stages. A run shows one missing prerequisite at a time, so this loop finds them.
   The schema's foreign keys give only the first order to try.
3. **Keep each create's write sequence.** For each create that got a 2xx, keep every request of its run that wrote
   rows, in order, ending with the 2xx. These are its own tries that committed, the actions that moved a row's state,
   and the creates sent again for a fresh row. Keep every SQL statement the explorer ran for it too, in its place.
4. **Make the next stage's starting rows.** Put back the stage's copy, send again each write sequence of the stage,
   in a fixed order, and save a copy. Each key a body holds is sent as the row it stands for now. A value that came
   from a row carries its table and the request or statement that made it (see
   [One maker of values](#1-one-maker-of-values)). So the key the database gave that row this time is sent. Each step
   is checked against the status it got before.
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
| Putting back before each create, about 146 of them (the document's create operations) | 5 to 8 minutes at 2 to 3 s each |
| Finding the stages | One more run of each create that moves, per stage it moves |
| Making each stage's rows | One put-back, the stage's write sequences at about 28 ms a request, and one copy |

A drive's budget is set once the learning tests have measured these on the trial application.

## 5. Results that don't depend on the order

| Test | What it requires |
|---|---|
| **Shuffled orders.** `CreatesOnLending` runs each stage's creates in five seeded shuffles, and in reverse | The same set of creates made in every order, and the same maker for each table |
| **Keys that start at 1.** The small lending API runs twice: once with every table's identity starting at 1, once with each table's starting at its own hundred | The same creates made both times. The first run puts equal plain values in many fields and rows, as the trial application has |
| **Each create alone.** Each create runs alone from its stage's starting rows | It ends as it does in the full run |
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

| Learning test | What its answer sets |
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

Line numbers are those of commit 266c09bd, under
[`explore/`](../local-start/src/main/java/io/github/fiftieshousewife/airgap/localstart/explore/).

### Matched by an equal value

| Place | What it matches | Removed by step |
|---|---|---|
| `creates/tries/SentBody.java:95`, `FieldStates.java:28` (`fieldHolding`, `onlyHolding`) | The field holding a value: markers held, and fields in the example state with an equal value | 6 |
| `creates/tries/SentBody.java:74` (`fresh`) | The field whose value broke a unique key | 6 |
| `creates/tries/CreateTries.java:114`, `:119` (`plain`, `cut`) | The field whose value was out of range or too long | 6 |
| `creates/tries/LookupChanges.java:78` (`fromLookup`) | The field a lookup's value came from | 6 |
| `creates/tries/ChosenRows.java:25` (`replacing`) | The row field whose value a stricter lookup missed | 6 |
| `creates/tries/SharedExamples.java:26` (`narrowed`) | Every field in the example or plain state sending a lookup's value | 6 |
| `creates/tries/FirstBody.java:84` (`freshFor`) | Any field whose value equals a held marker or a clashing value | 6 |
| `creates/tries/HeldMarkers.java:26`, `:77` (`unheld`, `holding`) | A number held by another field; the fields holding a marker | 6 |
| `creates/tries/FieldStates.java:50` (`sources`) | "fresh row" for any field whose value differs from the body held | 5 |
| `creates/tries/TakenValues.java:106` (`byField`), `:80` (`after`) | A CHECK's allowed values to the field that sent the bound value; a quoted value to a field | 6 |
| `creates/states/ActionStates.java:145` (`sending`) | The field sending a read row's value | 6 |
| `creates/states/BodyReads.java:20` | A read is the body's if any field sends its value; any other read is marked "other" for the rest of the run | 6 |
| `creates/states/GuardStates.java:47`, `EmbeddedStates.java:49` | Every row a try read, ambient reads included, may be set with SQL | 6 |
| `creates/reading/TryReading.java:134` | A lookup is traced if its bound value is among the traced values, which hold examples and plain values as well as markers | 6 |
| `creates/reading/MadeIn.java:53`, `:77` | The table made is the INSERT that bound the most sent values, plain values counted; an INSERT whose JSON holds any sent value is the request's record | 6 |
| `creates/reading/Clashes.java:32`, `TooLong.java:49`, `:65` | A traced value equal to the value an INSERT wrote | 6 |
| `creates/text/MissingIds.java:42`, `ColumnFits.java:45`, `ExpectedValues.java:86`, `NoneFound.java:48`, `PatternDates.java:58` | A value in a message to the field sending an equal value | 6 |
| `endpointsql/ValueOrigins.java` | The value flow for the endpoint-to-SQL mapping, by value across the run. It already drops a value seen in two places | Kept. Outside the creates' path |

### State kept for the whole run

| Place | State | Removed by step |
|---|---|---|
| `creates/states/MadeRows.java:41`, `:55` (`pointed`, `point`), kept by `CreatesFirst` across every depth | A fresh row's key replaces the old key in every create's field of the same name | 7 |
| `creates/states/MadeRows.java:27` (`made`) | The first create to make a row in a table, `putIfAbsent` | 7 |
| `creates/TableOwners.java:19` (`learn`) | The first create whose INSERT reached a table owns it | 7 |
| `creates/CreatesInOrder.java:83` | The second pass's order comes from the table each create reached, so from the survey | 7 |
| `creates/CreatesInOrder.java:43`, `:44`, `:45` (`asked`, `madeWithSql`, `remade`) | Rows asked, rows made with SQL that missed, creates run again | 7 |
| `creates/states/ActionStates.java:42`, `:43` (`walks`, `deadEnds`) | A row's walk, and the actions left out on a create's rows, at most `MOST_FRESH_ROWS` for each table's maker, shared by every create that asks | 7 |
| `creates/states/GuardStates.java:37`, `EmbeddedStates.java:30` (`done`) | A row's column set once a run | 7 |
| `sqlrows/MadeKeys.java:23` | Rows made with SQL left out of every later find | 7: kept per stage, not per run |
| `creates/ParentRows.java:22`, with `NewestRows` | A path field gets the newest row of its parent's table, which depends on which create ran last | 7 |
| `sqlrows/ConditionRows.java:66` (`find`), `:76` (`first`) | The first row by key that meets a lookup, so the row chosen depends on the rows earlier creates made | 7 |
| The stand-in database | Rows a failed request committed, and rows made with SQL that didn't help | 7 |

## The steps

Each step leaves the explorer working. Each is proved on the small lending API first, with `./gradlew check -Pquick`,
then on the trial application with the learning tests or the command. A full drive follows a batch of steps, not
each one.

| Step | What | Proved on the small lending API by | Proved on the trial application by |
|---|---|---|---|
| 1. Saved copies and the runner | `SavedCopies`: a script of each stand-in database per stage, put back with `DROP ALL OBJECTS` and `RUNSCRIPT`, over each stand-in's H2 server. The learning tests' runner: `running.json`, the login, sending a request and reading the SQL lines it caused | A copy put back under the small lending API, kept running, gives the same responses as a fresh start | The learning test that a put-back gives the same responses as a fresh start |
| 2. The first learning tests | The tests in [Learning tests](#6-learning-tests), each result written to a file, with a recorded fixture and a case on the small lending API for each | Each case passes against its fixture | Each result written, and read before the rules it sets are changed |
| 3. The command, from stage 0 | `running.json`'s new fields, but `stages`. The shared sender. `SendCreates` and its task, putting back stage 0's copy of every stand-in database | The command's tests in [Tests](#tests) | Two runs of the offices POST endpoint from stage 0's starting rows send the same requests |
| 4. The order tests | The shuffle and the keys-at-1 tests on today's code, each with its ceiling measured | The tests pass at the ceilings measured | The command on the POST endpoints whose results changed in the last four drives |
| 5. `SentValue` and `ValueMaker` | Every place in [the table of values](#where-values-are-made-now) goes through the maker, with no change to what is sent. Each value from a row carries its table and the request or statement that made it. The log's new `try` line | Every existing test passes. The small lending API's `explore-sources.jsonl` holds the same sources as before, plus rows | The command's results match the recorded drive for the POST endpoints it runs |
| 6. Provenance in place of equality | The rules in [Matched by an equal value](#matched-by-an-equal-value), one class at a time. The reads every request makes, from the explorer's own request with no writes, checked by the learning test | The keys-at-1 ceiling is zero. A test for each class with two fields sending `1` | The command on the POST endpoints the three examples in [Why](#why) broke |
| 7. Stages | Finding each POST endpoint's stage; each run alone from its stage's starting rows; write sequences kept, and sent again with keys mapped to make the next stage's rows; the cases in [How a stage runs](#how-a-stage-runs); the generated tests and the later routes from the stages' copies; `running.json`'s `stages` and the command's `-Pairgap.stage` | The each-alone test; the shuffle ceiling is zero. Tests that depended on state crossing creates (a create run inline for its table, `MadeRows`' pointing, `remade`) are rewritten, each listed in the commit | Two drives make the same set of creates, compared create by create |
| 8. The ledger, where still needed | The `outcome` line first. A class's own state moves onto `CreateLedger` only where it causes a failure a test shows | The ledger-choice test | The command's comparison shows the same tries |

## What wasn't verified

- Whether a write sequence sent again, from another stage's rows or beside another create's, gets the same 2xx. The
  first learning tests measure it.
- Where the explorer's time per request goes. Java Flight Recorder on a drive measures it.
- Whether the trial application's scheduled jobs write while no request is sent.
- Whether the application keeps keys in memory, and whether a put-back is as good as a fresh start beyond the one
  sequence tried, or for an application that caches rows.
- Whether a Gradle build of this repo and a trial's drive can run side by side. They must not share a Gradle user
  home that one of them has locked.
- Whether a token in `running.json`'s headers stays valid for as long as the command runs. The trial application's
  two-factor token did for the experiments.

## Open questions

- [A create's prerequisites are made through the application's API where it has a request for them, and with SQL kept in
  the reference data only where it has
  none](decisions/0117-a-creates-prerequisites-are-made-through-the-applications-api-where-it-has-a-request-for-them-and-with-sql-kept-in-the-reference-data-only-where-it-has-none.md)
  holds a row made with SQL in the reference data today. With stages, such a row is part of the write sequence of the
  create that asked for it, and made again in each later stage's rows. Does that replace the decision, or do both hold?
- Should a POST endpoint whose prerequisite has no maker with a 2xx run at all, on a row made with SQL, or wait until
  a maker is fixed?
