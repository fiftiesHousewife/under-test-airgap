# A field's allowed values, from the API, the code and the database: the plan

The draft plan for how the explorer chooses the value of each field it sends. Before it guesses, it does two things:

1. It maps each field through the three layers it passes: from the API, to the Java field or name the application
   reads it by, to the SQL column it reaches or is checked against.
2. It collects the [constraints](../GLOSSARY.md#constraint) each layer puts on the field into one set of
   [allowed values](../GLOSSARY.md#allowed-values).

A failure then narrows that set, instead of each failure being handled by a rule of its own. Names, examples and the
words of error messages come last, as guesses.

This plan changes how a create's tries are chosen, which is set out in
[the explorer in the order of the tables](explorer-reach-plan.md#the-rules-for-a-creates-tries). The order of the
tables, the rows made with SQL and the way of working stay as they are there. The sources of evidence, and the tools
each borrows from, are in [the explorer's sources of evidence](explorer-evidence-sources-research.md).

## Why

The explorer today works from failures:

- the first try sends the API document's body;
- each failure is read by a rule of its own, which changes the body directly;
- the code is read only at the frame of an exception the request met.

That has three costs:

- **Constraints that hold before the first try are found one failure at a time.** For example, a column's size, a
  field bound to a map, or an enum's constants. The document's own enum reaches each field of a create
  (`OperationCreates`), but no try sends one of its values.
- **A 4xx that throws nothing leaves the code readers nothing to read.** Some handlers return a 400 they build
  themselves, and Bean Validation fails in the framework, before the handler runs.
- **The rules overlap.** For example, a number read from a message and a type read from the code can both change the
  same field, and the later change stays, however weak its evidence.

## 1. Map each field through the layers

| Link | How it is found | Specific to one library? |
|---|---|---|
| API field to Java, for a handler that reads a JSON tree by name | The names the handler and its callees read the tree by, in their bytecode, as [`NullKeys`](../local-start/src/main/java/io/github/fiftieshousewife/airgap/localstart/explore/nullkeys/NullKeys.java) reads them now. This is the first case, as the API trial application reads its bodies this way | No |
| API field to Java, for a handler bound to a request class | The class's properties, through its setters, its constructor's parameters or its fields. A JSON library's annotations (`@JsonProperty`, `@JsonCreator`, `@JsonUnwrapped`, a polymorphic type's subtypes) are the binding itself, and read as such. Generic types (`List<ItemRequest>`) come from the class file's Signature attribute | Each JSON library's annotations are read by a rule of their own |
| Java to SQL column, for values written | At run time: a [unique value marker](../GLOSSARY.md#unique-value-marker) sent in the field appears in the SQL the request caused (`endpointsql`) | No: the SQL record sits below every data library |
| Java to SQL column, for values read back | At run time: the stand-in's record of each value a result set returned, by table and column ([`Reading`](../dialects/src/main/java/io/github/fiftieshousewife/airgap/dialects/recorded/Reading.java)), matched to the value the code then used ([`ValueOrigins`](../local-start/src/main/java/io/github/fiftieshousewife/airgap/localstart/explore/endpointsql/ValueOrigins.java)) | No |

The handler comes from the routes the agent records: Spring MVC, the servlet container, Struts 2 and Struts 1 today.
Routes served through JAX-RS have no handler recorded, so a JAX-RS registry read at run time, as
[`SpringMvcRoutes`](../agent/src/main/java/io/github/fiftieshousewife/airgap/agent/routes/) reads Spring's, is part of
step 7.

The readers that map a getter to a column today
([`Columns`](../local-start/src/main/java/io/github/fiftieshousewife/airgap/localstart/explore/guards/Columns.java),
and through it `Comparisons`, `GuardReads` and `StoredValues`' value conversion) read JPA's `@Table`, `@Column` and
`@Convert` only. Step 6 moves them to the run-time links above, and keeps JPA's annotations as the last, low-weight
link.

## 2. The constraints each layer holds

| Layer | Constraint | Read today | Change |
|---|---|---|---|
| API document | type, format, required, example | Yes, by `openapi/Nodes` | Kept, with the document as their source |
| API document | enum | Read into each field's `allowed`, unused by the creates | Sent, in step 1 |
| API document | minimum, maximum, minLength, maxLength, pattern | No | Read and applied, in step 1 |
| Bytecode | the JSON type the code reads (`JsonTypes`) | After a null only | Read before the first try |
| Bytecode | a value parsed as a number or a date | From a message, and from a `NumberFormatException`'s quoted value (`NumberInputs`, `GivenDates`) | Read from the parse call on the value's path |
| Bytecode | a null check, or a value read without one | After a null only (`NullKeys`) | Kept, and read from the request's path too |
| Bytecode | a comparison with a constant, or an enum's constants | `Comparisons`, `ComparedValues`, `CodeValues`, `EnumReads` | Kept, as [closed sets](../GLOSSARY.md#closed-set), each with the branch it was read on |
| Bytecode | a comparison with values loaded from the database: `equals`, `contains`, `containsKey`, a `switch` on text, `anyMatch` | No | New: the set is the column's values (section 3) |
| Bytecode | Bean Validation's annotations, such as `@NotNull`, `@Size`, `@Pattern`, `@Min` and `@Email`, with their groups (`@Validated(Create.class)`) and `@Valid` on nested objects | No | New: read from the request class |
| SQL schema | a column's type and size, NOT NULL, a default | [`tables/Column`](../local-start/src/main/java/io/github/fiftieshousewife/airgap/localstart/explore/tables/Column.java), used after a failure (`TooLong`, overflows) | Applied before the first try, once the field's column is mapped |
| SQL schema | a foreign key: the value is a parent row's key | Yes, by lookups (`LookupChanges`) | Kept, as a closed set |
| SQL schema | a unique key: the value is fresh | Yes, after a clash (`Clashes`) | Applied before the first try |
| SQL schema | a CHECK constraint | No | New, where the stand-in's catalog holds one |
| SQL data | the rows a lookup or a check read | Yes, for a lookup that found nothing (`EmptyLookup`) | Also for a set loaded and then checked in Java |

A constraint on a nested field or a list's items is kept by the field's path without its index, such as
`order.allocationRule`, so the second item of a list (`order[1].allocationRule`) has the same constraints as the first.

## 3. Combining the constraints

Each field holds its constraints. Each constraint holds its source and, for one read from the code, the branch it was
read on. Combining them makes the field's allowed values:

| The constraints | The allowed values | The value sent |
|---|---|---|
| One or more closed sets: an enum, constants, a parent table's keys, the rows of a table the code checks against | Their intersection | The example where it is in the intersection, else its first value |
| A type with a range, a size or a pattern | Every value of the type that fits | A plain value that fits, or a marker that fits where the field's column isn't mapped yet |
| Unique, by a key or by a lookup that must find nothing | Values no row holds | A fresh marker |
| A type alone | Open | A marker |

Sources are ranked, firmest first:

1. the SQL schema the stand-in was made from, and the rows the request read;
2. the bytecode;
3. a schema inferred from SQL (see [schema discovery](schema-discovery-plan.md)), or changed by a dialect rule;
4. the API document;
5. the document's example;
6. names;
7. the text of error messages.

Where two sources disagree, the firmer one is used, and the run's log keeps both. For example, the document lists a
field as text, and the code reads it with `Long.valueOf`, so the field is sent a number.

A firm source can still be wrong for this request, as a comparison on a branch the request doesn't take is. So:

- a constraint read on a branch holds only while the branch's condition holds for the body sent, where the condition
  is on another field of the body;
- a failure that contradicts a constraint lowers that constraint's rank for the create;
- an empty intersection doesn't end the create: the closed sets are tried one at a time, firmest first, and the log
  lists the conflict.

A rule across fields, where one field's allowed values depend on another field's value, is held as a condition on the
constraint, as above.

## 4. Failures narrow the allowed values

A failure adds or tightens constraints, from the same sources:

| What the failure leaves | What it adds |
|---|---|
| The SQL it caused: a lookup that found nothing, an INSERT a constraint blocked | The column's constraint, as now |
| The rows it read | A closed set, when the code then compared a request value with them |
| The project's frames for each statement, and an exception's frames where there is one | Where on the request's path to read the bytecode. Frames narrow the search, and the values decide |
| The response: an error's arguments, `parameterName`, the words of its sentences | Low-weight constraints. A value among an error's arguments that equals a value a row held maps the field to that row's column |

So a 4xx with no exception still has a path to read: the statements the request ran, each with the project's frames
that sent it.

**A set from data belongs to its parent.** A set read from a child table, filtered by a parent the body sends (a
template's fields, read by the template's name), comes from that request's own rows. When the code read only some of
them, the SELECT runs again on the stand-in with the same values bound as the request's run. A set read once at start
and kept has lost that filter: its rows are filtered by the parent's key, found from the foreign key between the two
tables.

## The bound on tries

Each field still goes through each of its states once at most. `SentBody.State` holds eleven: its marker, its marker
again, a fresh marker, its example, a row's id, left out, flipped, a plain value, a value offered, the run's date and
a later date. A value from the allowed values is one more state, and each value of a closed set is sent at most once,
up to five values for each field.

Three steps of the search aren't readers, and stay as ways of searching the allowed values:

- the fallback after a failure that changed nothing: only the fields shown to work, then only the required ones
  (`CreateTries.fallBackOrStop`);
- a failure seen before, which sends the fields back to what worked ([`ReturnedFailure`](../local-start/src/main/java/io/github/fiftieshousewife/airgap/localstart/explore/creates/tries/ReturnedFailure.java));
- a list grown to the count a failure holds ([`GrownLists`](../local-start/src/main/java/io/github/fiftieshousewife/airgap/localstart/explore/creates/tries/GrownLists.java)).

## What the agent's SQL record needs

The record is precise enough for one request at a time, but not to tie a value to the code that loaded it:

- **The request's id on each line.** Lines now hold the thread, and
  [`RequestReading`](../local-start/src/main/java/io/github/fiftieshousewife/airgap/localstart/explore/endpointsql/RequestReading.java)
  matches by thread and SQL. The id the agent already keeps for the request
  ([`requests`](../agent/src/main/java/io/github/fiftieshousewife/airgap/agent/requests/)) goes on each `ran`, `values`
  and `rows` line.
- **The project's frames for each run of a statement.** [`SqlFile`](../agent/src/main/java/io/github/fiftieshousewife/airgap/agent/jdbc/SqlFile.java)
  keeps the caller only the first time it sees a statement's text, and only the first project frame. It should record
  the chain of project frames whenever the pair of statement and chain is new.
- **The values a result set returned, per column.** `Reading.MOST_VALUES` caps a result set at 200 values read through
  a getter. A wide row, or an eager join, reaches that before a small reference table's column is read. The cap
  becomes per column.

Each change goes into [the SQL record's schema](../schema/airgap-sql.schema.json) in the same commit.

## Measuring the mapping

The principle puts mapping first, so the run counts it. For each create, the log and the console show:

- how many of its fields are mapped to Java before the first try, and to a column after it;
- how many hold a closed set, and from which source;
- how many were sent a guess.

## Proving it on the mock

Each kind of constraint gets a create on [the small lending
API](../local-start/src/test/java/io/github/fiftieshousewife/airgap/localstart/explore/lending/),
each also in the agreement check against the API trial application, by statuses, text and SQL:

| Constraint | The mock's create |
|---|---|
| A field bound to a map, read with no null check | Settings whose keys must match a table's rows. A null map is a 500, text is a 400, and each missing key is a 400 |
| The same, with no exception | A 400 the handler returns itself, with the keys among the error's arguments |
| The same, read at start | The keys loaded once and kept, so the request runs no SELECT, and the rows come from the start's record |
| A value parsed as a number where the document lists text | Built: account transfers' office id |
| The document's enum, range and pattern | A create whose fields fail outside them |
| A column's size and NOT NULL, before any failure | A create whose first try fits every column |
| A CHECK constraint | A status column with a CHECK of three values |
| A Bean Validation constraint | A request class with `@Size` and `@Pattern`, checked by a validator |

Two of these are changes to the mock, not cases it can hold now:

- its record writes only the first row a result set returned (`LendingRecord.query`), and has to write every row;
- it parses JSON by hand on the JDK's own HTTP server, so the Bean Validation case needs a request class bound by a
  JSON library and a validator in the test dependencies.

The mock reads its tables with plain JDBC, so no test can pass by reading one data library's annotations.

## What the trial applications' stops showed

A drive of every create on the three trial applications, each on a fresh start, left 36 creates without a 2xx. For each
one, the last try was sent again with its request's id, the exceptions it met were read, and the application's source
was followed until a body that works was found or nothing could reach it. The trial applications and each create's
evidence are in the commit that added this section.

| Cause | Stops | Where the right value was |
|---|---|---|
| **The search lost what it had found:** a fallback left out a field that is mandatory, a document example that worked was replaced, a date was moved past a limit, or a `readOnly` property was sent | 16 | The API document's `required`, `example` and `readOnly`, or an earlier failure |
| **A value parsed with a field beside it:** a date read with a `dateFormat` and `locale` sent in the same body, or an ISO date where the document gives `format: date` | 6 | The bytecode, where the field is passed to a date-format or locale call; the document's `format` |
| **A closed set from the code:** an enum's ids, `Enum.valueOf`, text compared with `equals`, or a list that must hold each of an enum's constants once | 6 | The bytecode. Its readers run today only after a NullPointerException |
| **A value checked against rows:** a lookup by code, by foreign key or by a column the API calls an external id | 7 | The failed lookup's SQL: its table, and its conditions, constants the code binds included |
| **A row in a state:** an active account, a loan with repayments made, a place in the user's caseload | 5 | The data, through the application's commands that change a row's state |
| **Query parameters not sent** | 3 | The API document lists them |
| **The run's own settings:** the current password of the user the explorer logged in as | 1 | The explorer's login |
| **No body reaches it:** a route the application didn't register, a setting switched off in a configuration row, another system, a bug in the application, or a gap in the dialect rules | 10 | The routes record, the data, and the server-errors plan |

A stop can have more than one cause. The first row matters most: when a mandatory field was left out, each later try
failed too.

## The steps

Each step is built on the mock first. It counts as done when a drive of every create, on a fresh start of each trial
application, makes no fewer creates than the drive before it, and more on at least one. Steps that change only the
record or the code's shape are exempt from "more", and still must not make fewer. The steps go in the order of the
creates each makes, largest first; several are built before each drive, as each drive takes a while.

1. **Done: the document's own constraints:** a value from its enum, and its minimum, maximum, lengths and pattern,
   applied in the first try (`FirstBody`, `AllowedValues`).
2. **Keep what the evidence settled** (16 stops):
   - a field the document marks `required`, a field a failure named, and a field the code reads stay in the body;
   - a field left out by the fallback is sent again, with its value, when a failure names it;
   - a document example or a value from a closed set is replaced only by a value from a firmer source;
   - a date is moved only when the failure is a comparison on that date;
   - the body is built from the request's schema, with its `readOnly` properties left out.
3. **A value and the field it is parsed with** (6 stops): a field the code passes to a date-format or locale call is
   sent a valid pattern or locale, and the date fields beside it are written in that pattern; a field the document
   gives `format: date` or `date-time` is sent an ISO date.
4. **Closed sets from the code on every failure** (6 stops): the enum and comparison readers run on the frames of
   each failure that has them, not only after a NullPointerException; a list of an enum's constants is sent each
   constant once.
5. **A row that meets the failed lookup's conditions** (7 stops): the lookup's table and its WHERE clause, constants
   the code binds included, choose an existing row, or a row is made with SQL to meet them. This brings forward the
   comparison with loaded values from step 9.
6. **Query parameters** (3 stops): looked at again, none was a query parameter left out. The explorer sends a
   create's query parameters with its body's fields, but the replay that sorted the stops sent only the logged body.
   One parameter takes only values the document writes in a response's description (`scheduler?command=start`) and
   the code compares it with, now read from both; one waits on a real drive; one is a row in a state, a division by
   zero the real database raises too.
7. **What no body reaches** (10 stops): a route the routes record lacks is left out of the drive, once the record
   holds JAX-RS routes (step 9); a switched-off
   setting, another system or a bug in the application is reported as the cause, through
   [the server-errors plan](server-errors-plan.md); a dialect gap is fixed in the dialect rules. The run's own login
   is sent where the code compares a field with the user's password.
8. **The request's id on each line of the SQL record,** in the agent and its schema, replacing the matching by thread.
9. **What remains of the earlier steps:**
   - the schema before the first try: each column's size and NOT NULL, and a fresh marker for a unique key, once an
     earlier try mapped the field;
   - the request class's types before the first try, for a Spring MVC handler's `@RequestBody`;
   - the allowed values, one reader at a time, with `FieldStates` kept while each reader moves;
   - getters to columns by values, moving `Comparisons`, `GuardReads` and `StoredValues` off JPA's annotations;
   - sets from data and the code on the request's path, a 4xx that throws nothing included, and a JAX-RS registry;
   - Bean Validation, with its groups and nested objects;
   - messages last, each message reader removed once a firmer source sends the same value.
10. **Rows in a state,** through the commands that change a row after its create, such as approving or activating it.
    It needs a plan of its own.

## Open questions

- **A rule across fields that the code keeps in a map.** One field's allowed values can depend on another's, held
  in a map built from enum constants. The bytecode holds the map's entries only as the instructions that fill it.

- **A field with no column.** A value the code checks but doesn't store, such as a confirmation flag, has no SQL link.
  Its constraints come from the API document and the bytecode alone.
- **Sets too large to send whole.** A closed set from a big table is sampled: the first value, then others only if a
  failure points at the column again.
