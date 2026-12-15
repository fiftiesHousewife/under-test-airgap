# A field's allowed values, from the API, the code and the database: the plan

[Making the explorer's creates stable](explorer-stabilisation-plan.md) changes how values are made and kept, and runs
each POST endpoint alone from its stage's starting rows.

The agreed plan for how the explorer chooses the value of each field it sends. Before it guesses, it does two things:

1. It maps each field through the three layers it passes: from the API, to the Java field or name the application
   reads it by, to the SQL column it reaches or is checked against.
2. It collects the [constraints](../GLOSSARY.md#constraint) each layer puts on the field into one set of
   [allowed values](../GLOSSARY.md#allowed-values).

A failure then narrows that set, instead of each failure being handled by a rule of its own. Names, examples and the
words of error messages come last, as guesses.

This plan changes how a create's tries are chosen, which is set out in
[the explorer in the order of the tables](explorer-reach-plan.md#the-rules-for-a-creates-tries). The order of the
tables, the rows made with SQL and the way of working stay as they are there. The sources of evidence, and the tools
each borrows from, are in [the explorer's sources of evidence](explorer-evidence-sources-research.md). Every case a
field's value can meet, with what the explorer does today, is in [the cases a field's value can
meet](explorer-value-cases-research.md); the general rules in [step 15](#the-steps) come from it.

## Why

The explorer today works from failures:

- the first try sends the API document's body;
- each failure is read by a rule of its own, which changes the body directly;
- the code is read only at the frame of an exception the request met.

That has three costs:

- **Constraints that hold before the first try are found one failure at a time.** For example, a column's size, a
  field bound to a map, or an enum's constants in the code.
- **A 4xx that throws nothing leaves the code readers nothing to read.** Some handlers return a 400 they build
  themselves, and Bean Validation fails in the framework, before the handler runs.
- **The rules overlap.** For example, a number read from a message and a type read from the code can both change the
  same field, and the later change stays, however weak its evidence.

Most of what the explorer has gained since this plan was first written came from reading error messages, the
source this plan ranks last (see [what the message readers did](#what-the-message-readers-did)). The explorer reads
messages because it reads the code and the schema only after a failure, and only where the failure has a frame. Most
of the stops left are prerequisites and rules across fields, which nothing reads yet (see [the stops behind the
first](#the-stops-behind-the-first)).

## 1. Map each field through the layers

| Link | How it is found | Specific to one library? |
|---|---|---|
| API field to Java, for a handler that reads a JSON tree by name | The names the handler and its callees read the tree by, in their bytecode, as [`NullKeys`](../local-start/src/main/java/io/github/fiftieshousewife/airgap/localstart/explore/nullkeys/NullKeys.java) reads them now. This is the first case, as the API trial application reads its bodies this way | No |
| API field to Java, for a handler bound to a request class | For a Spring MVC `@RequestBody`, the agent already records the class's property names at run time ([`RequestBodies`](../agent/src/main/java/io/github/fiftieshousewife/airgap/agent/routes/RequestBodies.java), turned into fields by `RegisteredOperations`), without their types. Beyond that, the class's properties, through its setters, its constructor's parameters or its fields. A JSON library's annotations (`@JsonProperty`, `@JsonCreator`, `@JsonUnwrapped`, a polymorphic type's subtypes) are the binding itself, and read as such. Generic types (`List<ItemRequest>`) come from the class file's Signature attribute | Each JSON library's annotations are read by a rule of their own |
| Java to SQL column, for values written | At run time: a [unique value marker](../GLOSSARY.md#unique-value-marker) sent in the field appears in the SQL the request caused (`endpointsql`) | No: the SQL record sits below every data library |
| Java to SQL column, for values read back | At run time: the stand-in's record of each value a result set returned, by table and column ([`Reading`](../dialects/src/main/java/io/github/fiftieshousewife/airgap/dialects/recorded/Reading.java)), matched to the value the code then used ([`ValueOrigins`](../local-start/src/main/java/io/github/fiftieshousewife/airgap/localstart/explore/endpointsql/ValueOrigins.java)) | No |

The handler comes from the routes the agent records: Spring MVC, the servlet container, Struts 2 and Struts 1 today.
Routes served through JAX-RS have no handler recorded, so a JAX-RS registry read at run time, as
[`SpringMvcRoutes`](../agent/src/main/java/io/github/fiftieshousewife/airgap/agent/routes/SpringMvcRoutes.java) reads Spring's, is part of
step 11.

The readers that map a getter to a column today
([`Columns`](../local-start/src/main/java/io/github/fiftieshousewife/airgap/localstart/explore/guards/Columns.java),
and through it `Comparisons`, `GuardReads` and `StoredValues`' value conversion) read JPA's `@Table`, `@Column` and
`@Convert` only. Step 13 moves them to the run-time links above, and keeps JPA's annotations as the last, low-weight
link.

## 2. The constraints each layer holds

What each layer holds, and when the explorer reads it today:

| Layer | Constraint | Read today | Change |
|---|---|---|---|
| API document | type, format, required, example, enum, minimum, maximum, minLength, maxLength | Yes, before the first try (`FirstBodies`, `AllowedValues`) | Kept, with the document as their source |
| API document | pattern | Only to send the example instead of the marker: text outside the pattern is sent as it is (`AllowedValues`) | A value made to fit the pattern |
| API document | the values a description writes as `name=value`, for a query or path parameter | Yes (`ProseValues`) | Kept |
| Bytecode | the names a JSON tree is read by, and the JSON type each is read as (`NullKeys`, `JsonTypes`) | Only down the frames of a NullPointerException | Read along the handler's path before the first try ([section 3](#3-reading-the-code-before-the-first-try)) |
| Bytecode | an enum's constants (`EnumReads`, through `CodeValues`) | Only after a failure that recorded an exception with a frame: every class in the thrown class's package and the package above it | Read along the handler's path before the first try |
| Bytecode | a comparison of text with a constant (`TextComparisons`, through `CodeValues`) | Only after a failure that recorded an exception with a frame, in the method it was thrown in | The same |
| Bytecode | constant arguments to a project's own validator, such as `parameter("x").value(v).inMinMaxRange(1, 12)` | No | New, in section 3 |
| Bytecode | a comparison of a number with a constant: `x < 1`, `x > 12`, `compareTo(BigDecimal.ZERO)`, `signum()` | No | New, in section 3 |
| Bytecode | a value parsed as a number or a date, and the pattern and locale it is parsed with | Only from a message or an exception's text (`NumberInputs`, `GivenDates`, `PatternDates`) | Read from the parse call on the value's path |
| Bytecode | a comparison with values loaded from the database: `equals`, `contains`, `containsKey`, a `switch` on text, `anyMatch` | No | New: the set is the column's values ([section 6](#6-failures-narrow-the-allowed-values)) |
| Bytecode | the check a row must pass before a throw, on an entity's column or on an object it embeds (`GuardStates`, `EmbeddedStates`, `NullEmbedded`) | After a failure: the value that passes is worked out and the row is set with SQL | The fallback, where the API has no request that puts the row in that state ([prerequisites](#7-prerequisites-through-the-api)) |
| Bytecode | Bean Validation's annotations, such as `@NotNull`, `@Size`, `@Pattern`, `@Min` and `@Email`, with their groups (`@Validated(Create.class)`) and `@Valid` on nested objects | Before the first try, on the body's class found by its schema's name: the top-level properties' constraints, the code's over the document's | Left: the class from the handler, nested `@Valid` objects, getters, groups |
| Bytecode | a constraint on one field read on a branch whose condition is another field's value | No | New: a rule across fields ([section 4](#4-rules-across-fields)) |
| SQL schema | a column's type and size, NOT NULL, a default | Only after a failure: an INSERT the database blocked (`TooLong`, overflows), or a message giving the column's type (`ColumnFits`) | Applied before the first try, once the field's column is mapped |
| SQL schema | a foreign key: the value is a parent row's key | Yes, by lookups (`LookupChanges`) | Kept, as a closed set |
| SQL schema | a unique key: the value is fresh | Only after a clash (`Clashes`) | Applied before the first try |
| SQL schema | a CHECK constraint | No | New, where the stand-in's catalog holds one |
| SQL data | the rows a lookup or a check read | Yes, for a lookup that found nothing (`EmptyLookup`) | Also for a set loaded and then checked in Java |
| Error messages | a field's name, a value it takes, a length, a date's pattern, an expected value among the error's arguments | Yes, by the readers in `creates/text` | Kept last; each reader removed once a firmer source sends the same value |

A constraint on a nested field or a list's items is kept by the field's path without its index, such as
`order.allocationRule`, so the second item of a list (`order[1].allocationRule`) has the same constraints as the first.

## 3. Reading the code before the first try

The bytecode readers exist, but each starts from a failure's frame. Before the first try they start from the
handler instead, and follow its calls:

1. **The entry points.** The handler the routes record holds for the route, and its callees, as far as calls can be
   followed in the project's own classes. Where the path passes a dispatcher the bytecode can't follow, such as a
   command looked up by a string, the first try's frames are the entry points: the project's frames of each statement
   it ran, and of each exception it met ([section 6](#6-failures-narrow-the-allowed-values)). Routes served through
   JAX-RS have no handler recorded yet, so for them the first try's frames are the only entry points. The SQL record
   keeps one caller, the first time it sees a statement, so this needs [the record's change](#what-the-agents-sql-record-needs)
   first. A 400 from the framework, from reading the JSON or from Bean Validation, has no frame in the project's code:
   for it the request class's annotations are the source.
   A call to an interface is followed to each of the project's classes that implement it, a Spring proxy to the class
   it wraps. The reading stops at eight calls deep and at 200 classes for a route, and the run's log keeps where it
   stopped.
2. **The names.** Each value read from the body by a name, as `NullKeys` reads them now, or bound to a request
   class's property, is a field.
3. **The constraints on each name's value**, read where the value is used:

| In the bytecode | The constraint |
|---|---|
| A comparison with a number constant (`IF_ICMPLT`, `LCMP` then `IFGT`, `compareTo` with a constant or `BigDecimal.ZERO`, `signum()`) on the branch that throws or returns an error | A range: the value sent is one on the other side |
| `Integer.parseInt`, `Long.valueOf`, `new BigDecimal` | A number |
| `DateTimeFormatter.ofPattern`, `LocalDate.parse` and the like, with the name of the field the pattern came from | A date written in the pattern another field holds |
| `equals` or a `switch` on text with constants, `Enum.valueOf`, an enum's `values()` | A closed set |
| A null check that throws, or a read with no check | Required |
| A Bean Validation annotation on the request class's property | Its range, size, pattern or required |
| A call on a project's own validator class with constant arguments, after a call that passes the field's name (`parameter("x").value(v).notNull().inMinMaxRange(1, 12)`, `isOneOfTheseValues(...)`) | Required, a range or a closed set, by the method's name and its arguments |

Each constraint holds the branch it was read on. A branch whose condition is on the field's own value is the
constraint itself; a branch whose condition is on another field's value makes it a rule across fields.

The run counts, for each create, the fields mapped this way before the first try ([measuring the
mapping](#measuring-the-mapping)), so a handler the readers can't follow shows as a count of none.

## 4. Rules across fields

One field's allowed values can depend on another field's value: a transfer's type allowed only for some pairs of
account types, a date pattern for the field beside it, a period that must start at zero where the first range
starts. Nothing reads these yet. Three sources hold them:

| Source | What it holds | Firmness |
|---|---|---|
| The bytecode: a constraint read on a branch whose condition is another field's value | The rule itself: for this value of field A, these values of field B | Firm, once the branch is mapped to the body |
| The bytecode: a map from one enum's constants to another's, filled in a static initializer | The pairs allowed | Firm, though reading the pairs means following the instructions that fill the map |
| A failure's sentence that names two or more fields, as "the transfer type is not an account transfer for the given account types" does | That the fields go together, without the pairs allowed | A guess: it says where to search, not what to send |

| The bytecode or the data: a body field compared with a column of a row the body refers to, such as a deposit period between the product's minimum and maximum terms, or a date after a closure's date | The value allowed, from the row's own values, which the SQL record holds | Firm |

How the tries use them:

- A rule from the bytecode limits the dependent field to the values allowed for the value the other field holds.
- A sentence naming fields together, where each holds a closed set, makes the explorer try their combinations: firmest
  sets first, each combination once, at most five combinations for a create. A field that is part of a combination
  keeps its value until the combination is done.
- A rule read from a field's value as the example document sends it holds only while the field keeps that value: a
  change to the other field reads the rule again.
- A field compared with a row's column is sent a value that meets the row's value. Where no value can, as a row made
  with markers for its limits allows none, the row is made again with plain values, through its create.

## 5. Combining the constraints

Each field holds its constraints. Each constraint holds its source and, for one read from the code, the branch it was
read on. Combining them makes the field's allowed values:

| The constraints | The allowed values | The value sent |
|---|---|---|
| One or more closed sets: an enum, constants, a parent table's keys, the rows of a table the code checks against | Their intersection | The example where it is in the intersection, else its first value |
| A type with a range, a size or a pattern | Every value of the type that fits | A plain value that fits, or a marker that fits where the field's column isn't mapped yet |
| Unique, by a key or by a lookup that must find nothing | Values no row holds | A fresh marker |
| A type alone | Open | A marker |

Sources are ranked, firmest first, as [the bytecode, the SQL a request ran and the database schema rank
together](decisions/0120-the-bytecode-the-sql-a-request-ran-and-the-database-schema-rank-together-as-a-fields-firmest-evidence-and-the-api-documents-schema-ranks-below-them.md) sets out:

1. the bytecode, the SQL the request ran with the rows it read, and the schema the stand-in was made from, together;
2. a schema inferred from SQL (see [schema discovery](schema-discovery-plan.md)), or changed by a dialect rule;
3. a message the framework wrote that quotes a value sent and names its Java type;
4. the API document's schema;
5. the document's example;
6. names;
7. the words of error messages.

The API document's schema ranks below the code and the database because nothing enforces it: the application doesn't
check a body against it, and its types and required fields can be wrong.

Where the sources of the first rank disagree, the SQL and the database schema decide which row a value names and what
its column takes, and the bytecode decides a value's type and the application's checks; a value has to pass both.
Where any two other sources disagree, the firmer one is used. The run's log keeps both. For example, the document lists a
field as text, and the code reads it with `Long.valueOf`, so the field is sent a number.

A firm source can still be wrong for this request, as a comparison on a branch the request doesn't take is. So:

- a constraint read on a branch holds only while the branch's condition holds for the body sent, where the condition
  is on another field of the body;
- a failure that contradicts a constraint lowers that constraint's rank for the create;
- an empty intersection doesn't end the create: the closed sets are tried one at a time, firmest first, and the log
  lists the conflict.

A rule across fields is held as a condition on the constraint, as [section 4](#4-rules-across-fields) sets out.

## 6. Failures narrow the allowed values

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

## 7. Prerequisites through the API

Many creates stop on a prerequisite, not on a value of their own body: a parent row, a row in a state, a setting
switched on, or a second row of a table. Each is made through the application's API where it has a request for it,
and with SQL only where it has none ([the decision](decisions/0117-a-creates-prerequisites-are-made-through-the-applications-api-where-it-has-a-request-for-them-and-with-sql-kept-in-the-reference-data-only-where-it-has-none.md)):

| Prerequisite | Through the API | With SQL, where the API has no request |
|---|---|---|
| A parent row | Its create, run first by the foreign keys; a create that failed on a missing parent runs again once the parent's create has made a row | A row from the failed lookup's conditions, as now |
| A row in a state: an active account, a disbursed loan, an account with a balance, a loan assigned to an officer | The requests that change a row after its create, such as `POST /accounts/{id}?command=activate` or a deposit, found in the API document by the row's path and chosen by the state the check compares with | The columns the check reads set to the value that passes it (`GuardStates`), where the state isn't derived from other rows |
| A setting switched on | The settings request, where a failure's frame reads the setting | The setting's row |
| A second row of a table, such as two accounts that must differ | The table's create, run again | A copy of the first row with fresh keys |

The state a check needs comes from the same evidence as a field's allowed values: the check's comparison in the
bytecode, such as `SavingsAccountStatusType.fromInt(status).isActive()`, gives the column and the enum constant's
number. A row made with SQL that a create then works with is kept in the [reference data](../GLOSSARY.md#reference-data),
so the generated tests start with it.

## The bound on tries

Each field still goes through each of its states once at most. `SentBody.State` holds eleven: its marker, its marker
again, a fresh marker, its example, a row's id, left out, flipped, a plain value, a value offered, the run's date and
a later date. A value from the allowed values is one more state, and each value of a closed set is sent at most once;
the plan bounds a field at five values, which the code doesn't do yet.

Today these states, the two fallbacks and the 20 rows a create may ask for are the only bounds. The searches the new
sections add, none of them built yet, will count against one bound for the create, 30 tries, whichever comes first:

- the combinations for a rule across fields, at most five, each counted as one try;
- the closed sets tried one at a time after an empty intersection;
- a rule read again after the other field changed, which costs no try of its own;
- a SELECT run again on the stand-in to filter a set, which costs no try.

A field in a combination doesn't also go through its own five values while the combination runs.

Three steps of the search aren't readers, and stay as ways of searching the allowed values:

- the fallback after a failure that changed nothing: a field's other documented values, then the markers no try
  confirmed left out, then only the required fields; and a failure that comes back once the left-out fields are sent
  their markers again, which gives those fields their examples
  ([`FallBacks`](../local-start/src/main/java/io/github/fiftieshousewife/airgap/localstart/explore/creates/tries/FallBacks.java));
- a list grown to the count a failure holds ([`GrownLists`](../local-start/src/main/java/io/github/fiftieshousewife/airgap/localstart/explore/creates/tries/lists/GrownLists.java)).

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
| A range read from the code, before any failure | A create whose handler checks a number against constants, with no range in the document |
| A rule across fields, read from the code | A create whose second field's allowed values depend on the first's, checked on a branch |
| A rule across fields, from a sentence alone | The same, with the branch in a class the readers can't follow, so only the sentence names the two fields |

Two of these are changes to the mock, not cases it can hold now:

- its record writes only the first row a result set returned (`LendingRecord.query`), and has to write every row;
- its Bean Validation case declares the constraints on a request class beside it, read from its class file, and checks
  the same limits by hand, as no validator is in the test dependencies.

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
| **Query parameters not sent** | 3 | Looked at again, each had another cause (step 2) |
| **The run's own settings:** the current password of the user the explorer logged in as | 1 | The explorer's login |
| **No body reaches it:** a route the application didn't register, a setting switched off in a configuration row, another system, a bug in the application, or a gap in the dialect rules | 10 | The routes record, the data, and the server-errors plan |

A stop can have more than one cause. The first row matters most: when a mandatory field was left out, each later try
failed too.

## What the message readers did

Since the stops above were sorted, each fix was built on the mock and measured on a fresh start of the API trial
application. A drive of every create there went from 58 to 62 of 89 made, with none lost; the other two trial
applications were unchanged at their last drive. Most of those fixes read error messages:

| Reader | What it reads | The evidence a firmer source holds |
|---|---|---|
| `ColumnFits` | A value too long for a column whose type the message gives. For a number column it still cuts the value to the column's width, and has to send a plain number | The schema's size, before the first try |
| `ExpectedValues` | An error with no field whose arguments hold the value expected beside one the body sent | The code's comparison with a constant |
| `PatternDates` | A date pattern a sentence quotes or names the field of; the run's date written in it for the fields of that sentence | The parse call, with the field its pattern came from |
| `FaultNullKeys` | A NullPointerException whose message is a name alone | The null check on the handler's path |

Each is kept until the reader of the firmer source sends the same value on the same create, and is then removed
(step 13). The stops left on the API trial application include a rule across fields (a transfer type and the
account types), a list read as an array where the document gives text, and rows in a state. The next section
replays each of them.

## The stops behind the first

A count of creates by their first stop says nothing of the stops behind it. So each of the 27 creates the API trial
application still stopped on was replayed by hand against the application, from the drive's last body: each stop was
fixed as the plan's readers would fix it, and the next one read, until a 2xx or a stop outside the plan's reach.

| What the create needed, in order | Creates | Ends |
|---|---|---|
| A closed set from the code: a type id the code accepts | 1 | Made |
| A rule across fields: the transfer type allowed for the two account types | 1 | Made |
| A value from rows, paired with the row's own other column: a datatable that exists, with its entity | 1 | Made |
| The document's body kept, where the fallback had left it empty: an object the search reads, or a flag the example sets true that divides by zero | 2 | Made |
| A number that fits its column, which `ColumnFits` didn't send | 1 | Made |
| A setting switched on through the settings request | 1 | Made |
| Run again once its parent's create had made a row; a client that exists; a list left out | 1 | Made |
| A date after a closure's date; debit and credit accounts that differ; two accounts that take manual entries, made through their create | 1 | Made |
| The currency in every amount (the document marks it required; the code allows three letters), then an account made active through its commands | 1 | Made |
| The same, and then a balance, through a deposit | 2 | Not driven further |
| A list where the document gives text, then a loan assigned to the officer, through its command | 1 | Not driven further |
| A loan made whole, then approved and disbursed through its commands, and for a refund repaid in advance; the drive's loan has a principal of 0 and no schedule | 2 | Not driven further |
| A loan holding the external id the search sends | 1 | Not driven further |
| The allocation types, each once; the mandatory fields the fallback had left out; a breach row; then five rules across fields | 1 | Not driven further |
| A deposit period within the product's terms and a multiple of them, then an interest chart that covers it: the product made with markers for its limits allows no period | 1 | Not driven further |
| A date in the pattern the field beside it holds, which the exception quotes the value of but not the pattern; a report that exists; then a NULL in a column the entity writes | 1 | Probably a bug in the application |
| A dialect gap: a Postgres date minus a date is a number, and in H2 an interval | 1 | A dialect rule |
| A route the application didn't register, a feature switched off at start | 4 | Reported |
| Another system: a credit bureau | 2 | Reported |
| A bug in the application: a column its own schema lacks | 1 | Reported |

So:

- **10 of the 27 were made by hand,** each one to three stops deep, with fixes this plan covers.
- **8 more reach a further stop of a kind this plan covers,** most of them a row in a state through the API.
- **1 needs a dialect rule,** and 1 probably ends on a bug in the application, to be checked on Postgres.
- **7 are outside the explorer:** unregistered routes, other systems and a bug, to be reported as causes.

What the 27 need, by the creates each would make or bring closer:

| Need | Creates | Where |
|---|---|---|
| Prerequisites through the API: rows in a state through commands, settings, a second row, a create run again after its parent | 10 | [Section 7](#7-prerequisites-through-the-api), step 7 |
| Keep what the evidence settled: the document's required fields and body kept through the fallback | 7 | Step 9 |
| Closed sets, types and ranges from the code before the first try | 5 | [Section 3](#3-reading-the-code-before-the-first-try), step 5 |
| Rules across fields, and fields compared with a row's columns | 5 | [Section 4](#4-rules-across-fields) |
| A value from rows: a datatable, an external id, a report | 3 | Step 10 |
| `ColumnFits` sending a plain number for a number column | 1 | A fix to the reader |
| A dialect rule | 1 | The dialect rules |
| Reporting the cause | 7 | [The server-errors plan](server-errors-plan.md) |

A create counts in each need it has.

## What stops the creates still not made

The drive that made 63 of the API trial application's 89 creates left 26, each traced through its tries and the code
that chose each value. They fall into the causes below; a create can meet more than one.

| Cause | Creates | Where it lies | What would reach them |
|---|---|---|---|
| A row chosen for the loosest of several lookups of one value | fixed deposit accounts | A check that the product exists reads `id = ?`, the assembler after it `id = ? AND deposit_type_enum = ?`, so the row met by the first fails the second | Done, with the row below: a row's id that a stricter lookup of its table misses is replaced by a row meeting that lookup whenever one does, and a row is asked for once for each lookup (`ChosenRows`); a required field's example a row holds by its key alone asks for a row too. The mock's term deposits read a product by its id, then by its id and type. The trial application's stricter lookup holds the type `IN (?)`, which the conditions now read as equality, and `NOT IN` as no condition. Its account create runs before the product create in the survey, so the row it asks for is made later, by that create; the second pass then takes it, where the replacing was once only before. The mock makes its term products by a create of their own, after the term deposits. Beneath both, the record's reader dropped every value of a run that bound more values than the statement's shape holds placeholders, as the agent's shape writes a list as one `IN (?)` and the application binds a value for each item; that run's lookups were lost, so the create never asked for a row. A shape's one list now takes the extra values, held to its first; a shape with several lists still drops them |
| A row's id sent is no longer traced | fixed deposit accounts | `SentBody.traced` leaves out fields in the row state, so a stricter lookup of the id on a later try was unseen | Done: each reference any value bound that found no row is read, and matched to a row's id by its table |
| A try's own request record read back as a row it needed | about one wasted command per failed try, some 290 a drive, on the transfer's rows | The transfer's only INSERT is the record of its request, so the record is its table; each try of any create writes its own record, reads it back by id with no generated key recorded, and the walk sends the transfer's commands to it | Done: a row read back that holds every value an INSERT of the try bound into its table, two at least, is the try's own (`OwnRows`). The mock's payments and receipts keep such a record. That still missed the trial application's record, some 120 commands a drive: it gives the record its result and status before reading it back, so the status read no longer matched the one inserted. A column an UPDATE of the try sets is now left out of the match; the mock's record is updated, status included, before it is read. Still open: a lookup that misses in such a table walks its newest row, which may be another create's record |
| A row walked whatever the failure | interoperation transfers, 30 tries of one body | `ActionStates.test` walked the rows a failed try read on every failure, a 500 from validation included | Done: a 400, or a server error naming a field sent, walks no row. The mock's interoperation requests require a note after reading the account |
| A null blamed on every value at the line | the three interoperation creates | `NullKeys` named each value the exception's line used and kept the longest path, the account's currency's code, though the JDK's message named the currency the application looked up; the path then made the account's id an object | Done: a message naming the null local follows only that local, and a local the method set itself, not a parameter, walks no further frame; a name nested under a field the try sent a value for is no field of the body |
| A lookup that found nothing before a server error taken as a uniqueness check | the three interoperation creates, the search of loans by external id | A marker looked up by a column no foreign key refers to was changed only if the failure said nothing was found; a bare 500 says nothing | Done: the last lookup of a marker before a server error is the cause when it found nothing, so the field is sent a value a row holds, and no row is walked for that error. The mock's interoperation transfers look up two currencies and use them unchecked |
| Two markers cut to the same value | interoperation transfers | A marker cut to a short column kept its start, which every text marker shares, so two currencies cut to three characters were the same and neither field could be told | Done: a text marker is cut from its end, and a cut that is taken already moves along it (`MarkerCuts`) |
| Fields of a nested object or a list's items named as the body's own | interoperation quotes and requests, loan products | `ValidatorMethod` names a check by the text its value was read by, whatever object it was read from | Name a value read from a nested object or an item by its path, from the object it was read from |
| A rule across fields | standing instructions (transfer type and account types), recurring deposit accounts (the period within the product's terms), advanced search (a group with a client) | Section 4, not built | Conditions read on a branch, held as rules |
| A value that must come from rows and is checked in Java | rescheduled loans (an installment's due date), working-capital loan products (accounts of set types), templates (a type id), savings products earlier | The plan's step 13, sets loaded from data | Read the column the value is compared with from the code, and offer its values |
| A field's documented set tried only by the fallbacks | working-capital loan products (accounting rule) | The account mapping, checked after the rule is read, needs accounts of set types; a 403 naming no field sent changes nothing, and the fallbacks then break the payment allocations | Done: a failure that changes nothing sends each field holding its example or marker each other value its document lists, the rest of the body kept, before the fallbacks (`OtherValues`). The mock's fee products need an income account no row is, under accrual only |
| A list that must not be empty | the search of loans at a date | `GrownLists` grows a list only on a count a message gives | A list a check requires to hold items gets one |
| A date read by a type, not a pattern sent | advanced search | A Jackson `LocalDate` takes ISO dates; the explorer sends the example's pattern | Read the field's Java type and send its form |
| A feature switched off in the configuration | business date, two-factor (three routes), the credit bureau (two routes) | A setting row; the two-factor routes aren't registered | A setting through the application's own configuration API, as a prerequisite |
| A row of a table no create reaches | entity datatable checks (a datatable), provisioning entries | Needs a create of another kind, such as a datatable's DDL | Out of reach of the creates for now |
| A server error that hides its cause | loan reassignment, report mailing jobs, the credit report saved, external asset owners' search, office transactions | Each ends on a 404 or 500 naming no field; the server errors' sorting (see the server errors plan) | Sort each by the exception the request met |

Traps found in the code while tracing these, not yet met as a stop:

- A walk's commands may move a row other creates' tries already depend on, as a client walked to closed is no use
  to the loans that follow; walks run on rows any create made, not only on rows made for the create walking them.
- `AllowedValues.inRange` now sends the lowest value of a range; a quantity whose lowest value is valid but useless,
  such as a term of one month where the product's minimum term is twelve, meets a rule across rows instead.
- The bound of 20 rows asked counts every ask, so a create reached late in the order, after many asks for its
  prerequisites, stops sooner than one reached early.

## The steps

Each step is built on the mock first. It counts as done when a drive of every create, on a fresh start of each trial
application, makes no fewer creates than the drive before it, and more on at least one. Steps that change only the
record or the code's shape are exempt from "more", and still must not make fewer. The steps go in the order of the
creates each makes, largest first; several are built before each drive, as each drive takes a while.

Done:

1. **The document's own constraints:** a value from its enum, and its minimum, maximum and lengths, applied in the
   first try (`FirstBodies`, `AllowedValues`); its pattern only chooses the example over the marker.
2. **Query parameters** (3 stops): looked at again, none was a query parameter left out. One parameter takes only
   values the document writes in a response's description (`scheduler?command=start`), now read; one is a row in a
   state, a division by zero the real database raises too.
3. **From messages, a value and the field it is parsed with** (6 stops): a date is written in the pattern a sentence
   quotes or names the field of, and a field the document gives `format: date` is sent an ISO date. Reading it from
   the parse call is part of step 5.

To do. The code's constraints come first, ahead of the rest, so the explorer reads the firmer source before the
messages it reads today; the maintainers chose this order over the order of the creates each step makes:

4. **`ColumnFits` sends a plain number for a number column.** Done: a value too long for a number column is sent 1.
5. **The code's constraints** ([section 3](#3-reading-the-code-before-the-first-try)), each kind of validator read
   the way it is written, in this order:
   1. **Bean Validation,** read before the first try from the annotations on the request body's type and its nested
      types: `@NotNull`, `@Size`, `@Min`, `@Max`, `@DecimalMin`, `@Digits`, `@Pattern`, `@Email`, `@Past`, `@Future`,
      Hibernate Validator's own, and groups. Every API trial application uses it, and it needs no reading of flow.
      Done: the body's class is found by the name of the document's schema for the body, which springdoc and
      swagger-core take from the class, among the classes of that name the one holding the body's fields; each top-level
      property's constraints are its field's, by the name Jackson or Gson sends it, up through its superclasses, and
      are put over the document's limits. On the API trial application, 21 creates' bodies are named after such a
      class; there the constraints mirror the columns and the application doesn't check them, so a value past one
      fails at the insert. Left: the class from the routes record's handler where the document names no schema,
      nested `@Valid` objects and lists, constraints on getters, and groups.
   2. **A coded validator read whole.** A failure's frames, nearest first, give the classes whose checks are read,
      every check in them, so one failure gives every field's constraints. A check's meaning is read from its own
      bytecode: the comparison between the value and a bound on the path to an error (a `throw`, an `add` to a list
      of errors, or a call such as `rejectValue`), such as `value.length() > max`, is a maximum length, whatever the
      check is called. A field's name comes from a setter on the chain (`parameter("name")`), from the error call's
      own argument (`rejectValue("name", ...)`), or from the path the value was read by, for checks that carry no
      name, such as `Preconditions.checkArgument`. This covers hand-made builders, Spring's `Validator`, `Assert`,
      `Preconditions`, Commons Lang's `Validate` and an `ActionForm`'s `validate`. Done: the reader, with fields of
      a list's items named by the list and the field, bounds held in constants such as `BigDecimal.ZERO`, and the
      methods a builder is passed to read one level deep. After a failure, the explorer reads the classes of the
      exception's first three frames in the application's own packages, matches each field by the last part of its
      name, and offers one of the closed set or the value fitted to the limits. On the API trial application's
      recorded validation failures it reads rules on 621 fields in 67 of 105 classes; most of the rest are services
      and handlers, not validators. The mock's repayment plans show it: a 400 that names no field, and every field
      fitted on the second try. A field the code requires and the try lacked is added, at
      the top level only, with a value its checks take when they bound a number or close a set. Left: rules across
      fields, which step 6 covers.
   3. **Binding and JSON annotations:** `@JsonProperty(required = true)`, an enum-typed property as a closed set,
      `@JsonFormat` and `@DateTimeFormat` patterns, `@NumberFormat`, `@RequestParam(required)`, and a date editor an
      `@InitBinder` registers with its pattern.
   4. **Types and closed sets from the code's reads:** the type each name is read as, from the call that reads it
      (`extractLongNamed`, `new BigDecimal`, `LocalDate.parse` with a pattern another field holds), for every name,
      not only after a null; `Enum.valueOf`, an enum's lookup from a number, a `switch` on text, `equals` with a
      constant, and a list of an enum's constants sent each constant once.
   5. **Before the first try for coded validators:** the readers of 2 and 4 from the handler, or from the first try's
      frames where a dispatcher looks the handler up by a string. This needs the SQL record's change (step 8).
   6. **Validation declared in files,** once a trial application has them: Commons Validator's and Struts 2's XML,
      Bean Validation's XML mappings, XSD for SOAP and JAXB services, JSON Schema files.
6. **Rules across fields** ([section 4](#4-rules-across-fields)): constraints read on a branch held as conditions, a
   field compared with a row's columns, and combinations tried for a sentence that names fields together.
7. **Prerequisites through the API** ([section 7](#7-prerequisites-through-the-api)): the requests that change a row's
   state found by the row's path, a setting's request, a create run again for a second row or after its parent made
   one; `GuardStates` and SQL as the fallback, kept in the reference data. Done for a row in a state: a try that
   failed after reading a row has the commands the document has on the rows of the create that made it sent, each
   once in each state the row reaches, in the document's order (`ActionStates`), so a command that fails before
   another moves the row, as a disbursal before an approval does, is sent again after it. The row is read from the
   stand-in after each command: one that takes it to a state it hasn't been in is kept and the try sent again; one
   that takes it back to an earlier state undid the command before it, which is sent again, and the row read again;
   one that fails changes nothing. A row's state is its columns but its key, dates and times, as a date such as
   when it was last changed moves with every command. A not-found sentence that quotes the marker a field was sent ties the lookup to that
   field. The mock's interop requests show it: an account found by its external id, then approved and activated,
   past the undo and the reject between them. Where the document lists no values for a text in the command's query,
   the command is sent once to the row with a value no code takes, which the application blocks without changing the
   row, and its values are the texts the method its
   exception was thrown in compares the parameter with, in the code's order (`ActionValues`). The parameter's name
   is the one its framework binds, on that method or on a method of the class that passes it on, as a JAX-RS
   resource's public method passes its `@QueryParam` to a private one. On the API trial application this reads every
   command of its savings accounts, loans and clients. A row left where no command moves it on, such as a rejected
   account, or found there, as an earlier run left it, is replaced (`ActionStates`): the command that led there is
   left out on that create's rows, the create's body that made a row is sent again with fresh markers, and once more
   with a fresh marker for each value that broke a unique key. The fresh row is the one whose key wasn't in the table
   before, and the try sends its value in the place of the old one's (`MadeRows`), at most three times a create, only
   in the field that sent the old row's value and only where one field sent it: another field may send the same
   value for a row of another table. The tables each create made are kept through every
   depth of a run. The mock's savings handler compares the reject command first, as the API trial application's
   does, and its interop requests still reach their 2xx. A lookup whose table's create made rows, none of them in the
   state the lookup needs, has the commands on that create's newest row sent until a row meets it, and a row is made
   with SQL only if none does (`CreatesInOrder`). Left: settings, a second row, and a create run again after its
   parent.
8. **The SQL record: the request's id and the project's frames on each run of a statement,** in the agent and its
   schema, replacing the matching by thread.
9. **Keep what the evidence settled** (7 creates; 16 stops in the first sort). Done: a field the fallback left out
   comes back with its value when a failure names it; an example is offered again only if the field wasn't sent it
   before. Left:
   - a field the document marks `required`, a field a failure named, and a field the code reads stay in the body;
   - a document example or a value from a closed set is replaced only by a value from a firmer source;
   - a date is moved only when the failure is a comparison on that date;
   - the body is built from the request's schema, with its `readOnly` properties left out.
10. **A value from rows** (3 creates; 7 stops in the first sort). Done: a field a row is found by is sent a value a
    row holds there, and a marker looked up by a column no foreign key refers to gets a row holding it. Left: the
    lookup's WHERE clause with the constants the code binds.
11. **What no body reaches** (8 creates): an unregistered route, another system or a bug in the application reported
    as the cause, through [the server-errors plan](server-errors-plan.md); a Postgres date minus a date as a number of
    days, in the dialect rules; a JAX-RS registry for the routes record; the run's own login sent where the code
    compares a field with the user's password.
12. **The schema before the first try:** each column's size and NOT NULL, a CHECK constraint, and a fresh marker for a
    unique key, once an earlier try mapped the field.
13. **What remains:**
    - the allowed values, one reader at a time, with `FieldStates` kept while each reader moves;
    - getters to columns by values, moving `Comparisons`, `GuardReads` and `StoredValues` off JPA's annotations;
    - sets loaded from data and checked in Java, a 4xx that throws nothing included;
    - messages last, each message reader removed once a firmer source sends the same value.
15. **The general rules,** from [the cases a field's value can
    meet](explorer-value-cases-research.md#the-general-rules-the-grids-suggest). Each replaces several special cases
    with one table kept as data and one piece of code, and each table's rows are tested on the mock. In this order:
    1. **Read the body's class before the first try:** each field's Java type, a list's item class, an enum's
       constants or `@JsonValue` codes, `@JsonFormat` and `@DateTimeFormat` patterns,
       `@JsonProperty(required = true)`, read-only access, `@JsonTypeInfo` subtypes, nested `@Valid` classes and
       custom constraints. The class is found for a Spring `@RequestBody` too, from the routes record's handler.
    2. **One table from a Java type to its values:** for each type, its JSON shape, a marker that fits it, a plain
       value, and the document formats that mean it. It replaces the seven views held now, so a text field falling
       back gets a value of its type rather than the run's date, and `char`, `UUID`, the java.time types,
       `Currency`, `Locale`, `byte[]` and `BigInteger` are rows of it. Built first: the table from a Java type to a
       format and a plain value, kept as data (`localstart/types/JavaTypes`, `java-types.json`), in a package of
       its own so the API document's reader can use it too. The body class's reader, the bytecode's JSON types,
       the document's formats and the choice of which fields get a marker all read it now. A field of a type a
       marker can't hold is sent the type's plain value, `USD` for a currency, `UTC` for a time zone
       (`TypedValuesTest`, `TypedMarkerTest`). A row marked `marked`, such as a locale, a URI or an email address,
       which its reader takes any text for, keeps its marker. A lacked field's plain value and the numbers a
       validator compares with read it too. The views that type an HTML input (`routes/FieldNames`), a SQL column
       (`sqlrows/RowValues`) or the kinds of marker (`UniqueValueMarkers`) keep their own, as they type something
       other than a Java value. `SharedTablesTest` fails if a file outside the table names a Java type, and does the
       same for an error code outside `DatabaseErrors` and a path's index outside `FieldPaths`.
    3. **One table of messages that quote a value and name a type:** the JDK's, Jackson's, Spring's, Gson's and
       org.json's wordings, each a pattern with named groups tested on two wordings. A match gives the field the
       closed set the message lists, or the type it shows; the type table then chooses the value. Built: the table
       (`explore/types/TypedMessages`, `typed-messages.json`) holds Jackson's, older Jackson's, Spring's, Gson's and
       the JDK's wordings, each tested (`TypedMessagesTest`). It reads the response and the exception the request
       met, as an application's 400 for a body it can't read may hold the message only in the exception. The field
       is the only one sent the value the message quotes, else the one it names. A match offers the values the
       message lists; for a type it names, the field is sent the type's plain value as a number field is, so a
       lookup that finds no row for it moves the field on. org.json's older and newer wordings are rows too.
    4. **One table of database error codes by kind,** for each database: unique, parent missing, not null, check,
       too long, out of range, conversion, date and time, division by zero. A NOT NULL failure makes its column's
       field required through the markers; a CHECK failure reads the check's expression from the stand-in's catalog.
       Built first: the table, kept as data (`explore/record/DatabaseErrors`, `database-errors.json`), with H2's
       codes, as the SQL record holds the code the stand-in returned; `DatabaseErrorsTest` checks each against H2's
       own `ErrorCode`. `Ran`'s `isOutOfRange`, `isTooLong`, `isUniqueKeyBroken` and `isKeyRefused` read it, and it
       holds the kinds no reader acts on yet: NOT NULL, CHECK, a child row still referring to a row, conversion,
       date and time, division by zero, and a value an enum column doesn't list. Making a field required from a NOT
       NULL failure is built: its INSERT binds no value the markers trace, so the refused column comes from the
       schema, a NOT NULL column the INSERT bound a NULL to (`RefusedColumns`). The field not sent whose name has
       the column's words, if one alone has them, is then a field the try lacked (`NullColumnFields`). The name is
       the low-weight link: a body class's field that writes the column replaces it once the Java-to-column link
       of section 1 reads one. A CHECK failure is built too: the catalog reader reads each CHECK on one column
       alone (`CatalogChecks`), `CheckClauses` reads its list of values or its bounds, and the field that sent the
       value bound to that column is offered them. Other databases' codes wait for a real database standing in, as
       the record holds only H2's: the table holds Oracle's, SQL Server's and MySQL's beside H2's, read only once a real
       database stands in, and none of Postgres's, whose driver gives each error the code 0.
    5. **One parser for a field's path,** taking Bean Validation's, Spring's, Jackson's, Gson's and RFC 7807's forms
       and a word in a sentence, used by every reader. Built first: `openapi/errors/FieldPaths` reads each form but
       a word in a sentence as the explorer keys a field, `items[0].price`, and finds the sent field a path means
       (`FieldPathsTest`). The error entries' JSON pointers and the typed messages' Jackson chains and Gson paths
       use it; a pointer's index, read before as `items.0.price`, is now `items[0].price`. The given dates, the
       document's field for a name, the validators' checks and the error entries use it too, and every reader that
       splits a name into words uses `words/NameWords`.
    6. **Closed sets meet in one place:** the document's enum, the enum type, `Enum.valueOf`, text comparisons, a
       message's list, a CHECK constraint and a parent table's keys, combined as [section
       5](#5-combining-the-constraints) sets out. Built first: `creates/allowed/ClosedSets` keeps the values every
       set holds, in the firmest set's order, and falls back to the firmest set where they hold none in common
       (`ClosedSetsTest`). A field's code values and the document's list meet there, where before the code's values
       replaced the document's. After a failure, the values it offers a field, from the code, a validator, a CHECK
       or a message, meet the field's own set there too. A parent's keys, an enum column and the routes' corrections
       move to it next.

    **Where each rule's cases are today.** The paths are under `local-start/.../localstart/explore/`, but for
    `web/` and `openapi/`, under `localstart/`.

    | Rule | Today | What is missing |
    |---|---|---|
    | 1. The body's class | `declared/BodyConstraints` finds it from a JAX-RS resource (`ResourceBodies`) or by the schema's simple name; `BodyProperties` reads its fields, `@JsonProperty` and `@SerializedName` names and the date types; `ConstraintLimits` reads Bean Validation. `creates/OperationCreates.fieldsOf` reads it before the first try. The code's checks (`FaultChecks`, `validators/Bounds`) and values (`FaultCodeValues`) are read only after a fault | A field's Java type as a type, a list's item class, an enum's constants and `@JsonValue`, the `@JsonFormat` and `@DateTimeFormat` pattern, `@JsonProperty(required = true)`, read-only access, `@JsonTypeInfo`, nested `@Valid`; a Spring `@RequestBody`, as `web/RegisteredRoute` holds the handler but no body class |
    | 2. A type's values | Seven views: `nullkeys/JsonTypes` (a Java type's JSON type, `char` as an integer), `creates/tries/FirstBody.plain` (text falls back to the run's date) and `PLAIN_BY_TYPE`, `endpointsql/UniqueValueMarkers.BY_TYPE`, `declared/BodyProperties.ISO_DATES`, `routes/FieldNames` `FORMS` and `FILLERS`, `sqlrows/RowValues.byType`, `FirstBodies.dated` | One table; a number is `1` in three views, a date the run's or `2000-01-01`, a boolean four different ways |
    | 3. Messages that quote a value | `creates/text/NumberInputs`, `openapi/errors/OfferedValues`, `Rejections`, `Mentions`, `creates/text/ColumnFits`, `GivenDates`, `PatternDates`, `endpointsql/SentDates`, `ExpectedValues`, `creates/tries/lists/ListCount`, `nullkeys/Instructions`, `creates/text/MissingIds` and `NoneFound`, `openapi/errors/MissingRows`, all read through `creates/tries/GivenValues.fromText` | Jackson's "Cannot deserialize value of type" and "not one of the values accepted for Enum class", Spring's "Failed to convert", "No enum constant", Gson's and org.json's |
    | 4. Database error codes | `record/Ran` reads H2's 22003, 22004, 22001, 23505 and 23506, for `creates/reading/` `TooLong`, `Clashes` and `MissingParents`, `endpointsql/RequestReading`, `optionalcheck/` `FailedTry` and `OptionalCheck`, and `routes/Candidates`; `sqlrows/NewestRows` drops class 22; `servererrors/CauseRule` and `server-error-causes.json` read division by zero and exception classes | NOT NULL (23502), CHECK (23513), conversion (22018), date and time (22007, 22008), and every other database's codes; `tables/Catalog` reads no CHECK constraint |
    | 5. A field's path | `openapi/errors/ErrorEntries` and `ErrorEntry` (naming keys, RFC 7807, JSON pointers, a quoted name), `GivenDates.atPath`, `CreateRequests.documented` and `PASSED_WITH`, `creates/text/FailureText` with `SentenceWords` and `NamedFields`, `CauseRule.named`, `FaultNullKeys.BARE_NAME`, `nullkeys/Instructions`, and last parts and indexes in `CheckedOffers`, `TakenValues` and `NestedValues` | Gson's `$.a.b` and Jackson's "through reference chain" |
    | 6. Closed sets | `OperationCreates` takes the code's allowed values or the document's, not both; `creates/allowed/AllowedValues`; `nullkeys/EnumReads` and `TextComparisons` joined in `CodeValues`; `TakenValues.offers`; `validators/Bounds` through `CheckedOffers` and `CheckedRequired`; a message's list through `GivenValues` and, for routes, `routes/Corrections` and `offers/Offers`; `entities/EnumColumns`; a parent's keys in `RowValues.filler`, `MissingParents`, `ChosenRows` and `LookupChanges` | One place combining them; a CHECK constraint |

    Five packages are at their limit of 20 classes (the explorer's own, `nullkeys`, `routes`, `guards` and
    `creates/tries`), so each rule's table and code go in a package of their own, and the classes they replace leave.
14. **What the drives after the commands showed** (the API trial application, drives 10 to 12; the other two trial
    applications drive 7):
    - Done: a validator's checks are read from the methods at the exception's frames alone. Reading every method of
      its class added the fields its close, reject and withdraw checks require to a create, and lost seven creates;
      the mock's plan validator holds a close check that a create doesn't take, and its plan is made in two tries.
    - Done: a fresh row stands in for the old one only in the field that sent the old row's value; standing in for
      the value in every field sent row 5 in place of every 1, and lost thirteen creates.
    - Done: a check on a builder that runs only under a condition, as one inside `if (parameterExists(x))`, doesn't make
      its field required. Reading it as required added the optional fields a validator checks once sent (an account
      number, a staff flag, a fee's day of the month, a deposit's minimum and maximum), which took creates into branches
      with requirements of their own, and brought back a list the failures had left out; clients, two deposit products
      and a savings product stopped. The mock's plans hold an optional reference that must name a plan made before.
    - Done: a row a failed try's own INSERT made, read back by its generated key, isn't among the rows the try read. A
      request that records each command it serves reads its own record back, and the walk sent a command to every such
      row as if it were a row of the create that first made one there: some 350 requests in one drive, and with no end
      on the mock's savings imports, which save an account before checking the request.
    - Done: a call passed a text first that also takes a value read by a name, as a repository's
      `findByCodeNameAndId("ChargeOffReasons", id)` does, finds a row; it reads no field, so a null check on what it
      gives names none. Read as a field, the code's name was sent as one.
    - Done: a number above the highest value its checks allow takes the lowest, where there is one. Clamped to the
      highest, a marker sent a product's accounting rule accrual accounting, which needs accounts of set types no
      message names, and a savings product and two deposit products stopped. The mock's plans hold an accounting rule
      of 1 to 3 whose 3 needs an expense account.
    - Done: a value cut to its column's size is held as the field's marker, so a unique key it then breaks gives the
      field a fresh value; held as an offered value, no field was found for it, the same value was sent again, and the
      create stopped. The mock's branches hold a code whose example is too long and whose cut example a branch holds.
    - An example is shared by every create's field of the same name, so one create's example can be sent to another
      create's field it means nothing to, as a branch's code was sent as an invitation's code.
    - A create whose only INSERT is the record of its request takes that table as the one it made rows in. A later
      lookup in that table that finds no row then walks the table's newest row, another request's record, with that
      create's commands, some 300 requests a drive; a table more than one create's requests write to should be no
      create's own.
    - The checks on each item of a list, read in a loop over the items, are named as fields of the top level, as an
      expense account read from each item of a list of mappings was added to the body.
    - A null check in the validator's own code inside an `if` block still makes its field required; only the builder's
      checks honour the condition. A check in an `else` branch is now taken as optional, though the field is required
      on that branch.
    - Each row a failed try reads starts a walk of its own, with no bound on the walks a create starts.
    - A dead end is left out of the walks already under way on the same create's other rows, not only of those
      built after it (`ActionStates.walkOf`).
    - A row walk on a row a failed try read sends the try again unchanged before the next change to the body, as the
      working-capital loan's first try was sent twice; the walk should run only once a lookup ties the row to a
      field.
    - An example several fields share, such as 1 for an office, a group, a legal form and a staff member, ties no
      lookup to a field; a lookup that then finds no row, as "Staff with identifier 1 does not exist" does, has
      nothing to ask a row for.
    - A value cut to its column's size that then breaks a unique key is held by no field the unique-key reader looks
      at, which takes only a marker or an example (`SentBody.fieldHolding`), so the create stops where a fresh value
      would go in; an incident type cut to twelve characters met the row an earlier drive made.
    - A password change needs the login's current password: the login's own password sent as both the current and
      the new one changes nothing, and keeps the login working for the rest of the run.

## Open questions

- **A rule across fields that the code keeps in a map.** Reading the pairs means following the instructions in a
  static initializer, which may call other methods.
- **A field with no column.** A value the code checks but doesn't store, such as a confirmation flag, has no SQL link.
  Its constraints come from the API document and the bytecode alone.
- **Sets too large to send whole.** A closed set from a big table is sampled: the first value, then others only if a
  failure points at the column again.
