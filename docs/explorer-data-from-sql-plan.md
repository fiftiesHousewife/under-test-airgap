# Plan: the explorer's data comes from the SQL its requests cause

The draft plan for making every request the explorer sends name data that exists. It works the same for any endpoint
of an application: an API operation, a form's submit, a link. The explorer never guesses from a field's name. It reads
the SQL each request causes, recorded by airgap's own JDBC driver. The research behind it, with every source, is
in [the research on the explorer's data from SQL](explorer-data-from-sql-research.md).

## How it works, in short

1. **The explorer finds the application's endpoints.** It reads the application's API document, if it has one. It
   takes the routes the agent reads from the web framework's registry once the application has started: Spring MVC's
   handler mappings, Struts' actions and the like. It follows the forms and links on each page it gets back.
2. **It sends a request to each endpoint, one at a time.** Meanwhile airgap's driver records every SQL statement the
   application runs on its H2 stand-in database, with the values bound to each and what each found. Values are recorded
   only while airgap runs the application on the developer's machine to explore it: never in a project's ordinary test
   runs, and never for a password or a secret.
3. **It matches what it sent to what reached SQL.** Each parameter is sent its best value first, then, in the request
   that changes it alone, its unique value marker: a marker probe. After each request the explorer reads the lines the
   record gained and matches each parameter's value to the values bound, through rules that allow for changes such as a
   date written another way. A unique value marker can only have come from one parameter.
4. **That builds the endpoint-to-SQL mapping.** For each endpoint: the columns each parameter's value reaches, the
   tables it writes, and the lookups that found no row, which show why a request failed. It is written as
   `endpoint-sql-mapping.json`.
5. **The baseline fills the outermost tables.** The reference tables that other tables point to get rows at the
   start, and a registry keeps their ids by table.
6. **The creates come first.** Each create starts with only the fields it requires, and grows as the responses
   ask. Parents go before children, in the order the [prerequisite map](#the-prerequisite-map) sets. A create that still fails is blocked, and the
   report lists it with its last response. Its body then comes from the project's local-start settings, written by a
   person, or by the make-the-application-start-locally skill from the project's own tests.
7. **A route with an id in its path waits for its create.** It is sent only once the create on the same path has
   made a row, and only with that row's id. A route whose create has no 2xx is listed as blocked by that create, and
   isn't sent.
8. **Each request is sent with ids from the registry,** not guesses. So most succeed, and each success becomes a
   generated test. A test of a read, update or delete makes its row in its setup, through the create the explorer
   paired with it, or through the SQL that create caused.
9. **Each generated test checks what its request wrote.** Besides the status, a test of a create, update or delete
   checks the rows its request changed, against the inserts, updates and deletes the SQL record holds for it.

Steps 1 to 4 of this list are built, and the explorer keeps the values in rows, by column, which step 8 reads. The
rest of steps 5 to 9 are [the steps](#the-steps) still to come. In the sections below, what exists is said in the
present tense, and what is still to come is marked as planned.

## Why

On an API application tried, the explorer sent two operations 90 times. 86 of those requests responded 404, and each
traces to a lookup in H2 that found no row:

| Requests | Lookup with no row | Where the value came from |
|---|---|---|
| 22 | The read of a record by the id in the path | Ids taken from other responses; the table was empty |
| 28 | A group, by the id in the body | The API document's example |
| 12 | A product, by the id in the body | The API document's example |
| 23 | A data table, by its name | A suffix added to make the name unique, which made it name nothing |

H2's trace held each statement, its bound values and its row count, so each failure named its table, its column and the
value sent. Nothing had to be guessed. The tables the requests needed were empty at the start: only reference tables,
such as offices and code values, had rows.

A later run on the same application showed why those tables stayed empty. Most of its 404s were for rows of a
few kinds, and each kind's create had failed:

| Why a create failed | Example |
|---|---|
| Two fields the application takes only one of, both sent | A full name, and a first and last name |
| A field the API document lists but the application rejects as unsupported | An option of a newer version |
| An optional setting a business rule rejects | A setting allowed only with another |
| A parent row missing | An account whose product's create had failed |
| A date the application holds to its own business date | An activation date after it |

The explorer filled every field the document lists, optional ones too. Most of those fields clash, are rejected, or
trip a rule. One failed create then leaves every route under it with no row, and those routes were sent anyway, with
ids taken from other responses.

## The plan

| Step | What | Settled by |
|---|---|---|
| 1. Record | The stand-in's driver records each statement with its typed bound values, the keys the database generated, row and update counts, the values read from results, and the thread. Only in local-start runs. The SQLState and constraint of a failure, and the request, are planned | [0098](decisions/0098-the-stand-ins-driver-records-bound-values-generated-keys-and-row-counts-only-in-local-start-runs-and-no-value-is-ever-committed.md) |
| 2. Send unique value markers | The explorer sends each data parameter a unique value marker of its type, so the value can be found in the SQL. Copying framework state, such as a flow's key or a form's token, from the last page is planned | [0097](decisions/0097-the-explorer-maps-each-endpoint-to-the-sql-its-request-causes-and-maps-each-parameter-to-a-column-by-a-unique-value-it-sent.md), [0103](decisions/0103-a-value-on-a-page-that-reaches-no-sql-is-the-frameworks-state-and-is-copied-and-a-flow-whose-inserts-come-at-its-end-is-one-producer.md) |
| 3. Map | The endpoint-to-SQL mapping, for each endpoint: the tables it inserts into, updates, deletes from and reads; for each parameter, the column its value reached and the rule that matched it; for each other bound value, where it came from | [0097](decisions/0097-the-explorer-maps-each-endpoint-to-the-sql-its-request-causes-and-maps-each-parameter-to-a-column-by-a-unique-value-it-sent.md) |
| 4. Find references | Declared foreign keys, then the ORM's mapping, then joins in the recorded SQL, then a value read by one statement and bound by a later one, then a person's declaration. Never the likeness of two names | [0099](decisions/0099-no-link-is-guessed-from-names-references-come-from-declared-keys-the-orms-mapping-and-the-recorded-sql-in-that-order.md) |
| 5. Baseline | The outermost tables, those with no foreign keys of their own that other tables point at, widened by the tables the run only reads whose parents are filled and narrowed by those a request writes, are filled in the baseline, and their keys kept in a registry by table | [0100](decisions/0100-the-outermost-tables-are-filled-in-the-baseline-and-their-keys-kept-in-a-registry-by-table.md) |

In this table, steps 1 to 3 are built, except what is marked planned. Steps 4 and 5, and the sections from 4 on,
are planned.

### 1. Record

The H2 trace showed the idea works, but it can't be the record:

- It writes the row count only when it is above zero, so an empty result is a missing number.
- It writes values as SQL text, so types are lost.
- It has no generated keys, no values read from results, and no request.

The stand-in's own driver records typed values, every row count, generated keys and the values read from results. It
writes them to `calls-sql.jsonl` beside each statement, with the thread, in local-start runs only. A password column's
value is never recorded. Nothing committed holds a value: the endpoint-to-SQL mapping holds parameter-to-column
mappings, rules and the shape of each value. Recording the request, and the SQLState and constraint of a failure, is
planned.

The window of a request runs from its first byte to its last, view rendering and commit included. Hibernate flushes
inserts at commit, in its own order, and Spring's open-in-view runs queries while the page renders. The explorer sends
one request at a time, and the driver records the thread. A short quiet gap between requests, and turning the
second-level and query caches off in local-start runs, are planned. A lookup that ran no SQL is unknown, never "the
parameter is unused".

### 2. Send unique value markers and 3. Map

Matching whatever values happened to be sent maps parameters wrong: two parameters that both send `1` look alike. So
each parameter is sent a unique value marker that its type accepts. The type comes from the API document or the page's
input, never the parameter's name:

| Type | Unique value marker |
|---|---|
| Whole number | A large prime, unique in the run, from 1,000,003 up |
| Date | A day of its own, counting up from 13 February 2021, written as the parameter's example is if that is a date, else as ISO |
| Email address | A short distinct pattern at `example.invalid`, such as `ag1000@example.invalid` |
| Text | A short distinct pattern, such as `ag1000` |
| Unknown | Each of the above in turn, a date first if the example is one |
| True or false, a choice, a hidden input | None: these keep their best value |

Sending each allowed value of a choice in turn, taken from the document, the page's options or the SQL's literals, is
planned.

A value the application changes before SQL is matched by a ladder of named rules, the cheapest first, and the rule is
kept with the parameter-to-column mapping:

| Rule | Example |
|---|---|
| Exact | `"7919"` bound as `7919` |
| Numeric across types | `"042"` bound as `42L` |
| Case and trimming | `" Ab "` bound as `"AB"` |
| Date across formats and zones | `04 March 2009` bound as `2009-03-04` |
| Wrapped for LIKE | `"ab"` bound as `"%ab%"` |
| Spread into an IN list | `"1,2"` bound as `1` and `2` |
| True or false | `true` bound as `'Y'` or `1` |
| A common hash | MD5, SHA-1, SHA-256, in hex or Base64 |

An enum's name bound as its ordinal is planned as a rule of its own. A value encrypted with a key, or swapped for a
code through another table, isn't matched. A code lookup is followed instead: the parameter matches a SELECT's
parameter, and a value that SELECT returned is bound later. That maps the parameter to the later column, and shows a
reference the code makes in Java with no join.

A bound value that no parameter explains is marked by where it came from: a key generated earlier, a value read from a
result, or unexplained. Telling a value a sequence made apart is planned. The logged-in user, the tenant and the clock
are unexplained values: they map to no parameter.

### 4. References

The research found that every tool needs some source of references the schema doesn't declare. The sources, in order,
each edge keeping its source:

1. The schema's foreign keys.
2. The ORM's mapping, read at run time.
3. Joins in the recorded SQL: two columns compared in a join's condition.
4. Value flow: a value read by one statement and bound by a later one.
5. A person's declaration in the project's settings.

A join has no direction: the side that is a primary key or unique is the parent. A polymorphic reference, a type
column beside an id that matches different tables under different types, is found by that shape. Columns whose values
are all contained in another table's key are candidates only, never references: the research found too many false ones.

### 5. The baseline and the registry

The outermost tables are those with no foreign keys of their own, only keys other tables point at. A table's
reference to itself, such as an office's parent office, doesn't count. They are filled in the baseline, the data the
application starts from, and each row's key is kept in the registry under its table.

Their rows come, in order, from:

1. the rows the application writes as it starts, from its migrations or its own code;
2. one row for each literal the application's SQL compares a column of the table against;
3. at least one row, its values made from the column types and constraints;
4. a person's script, for what none of these covers, such as a user whose password the application hashes.

The baseline is kept as a snapshot with its sequences, and restored before each exploration and each generated test.

The research challenges this definition. It names where creating starts; it doesn't say a table is reference data.
Its counterexamples, and what the plan does about each:

| Table | Outermost? | What it is | What the plan does |
|---|---|---|---|
| A state that points at its country | No | Reference data | Filled with the outermost, when the run only reads it |
| A table whose only foreign keys are nullable | No | Either | Filled with the outermost, its keys left null, when the run only reads it |
| An audit, log or session table with no keys | Yes | Written by requests | Left empty: [the run's classes](decisions/0094-each-table-is-classed-by-what-the-explorers-run-did-to-it-and-the-generated-tests-check-they-start-from-the-data-the-explorer-started-from.md) show it is written |
| A settings table no table points at | Yes | Configuration | Its rows at start, as now |

[0100](decisions/0100-the-outermost-tables-are-filled-in-the-baseline-and-their-keys-kept-in-a-registry-by-table.md)
puts the choice: outermost alone, or outermost widened by the tables the run only reads.

### 6. Creates first, and inner rows

The explorer sends the creates before any route that names a row. A create is a POST to a collection: a path with no
parameter at its end, such as `/orders`, or a form whose submit the mapping shows inserting.

#### Bodies grown from responses

A create starts minimal, and grows only as the application asks:

| Request | Fields sent |
|---|---|
| The first | Those the API document or the form marks required, each with its best value |
| After a 400 that names a missing field | That field added |
| After a 400 that names a field it rejects, as unsupported or clashing with another | That field removed, if the same body without it hasn't been sent |
| After a 404 on a value it sent | That field's parent made first, then the create again |
| After a response that names no field, or the same response twice | None: the create is blocked, with its last response |

#### Blocked creates take their body from the settings

A blocked create is listed in the report with its last response. Its body is then given in the project's local-start
settings, by the create's method and path, and the explorer sends it as given, with the ids the SQL shows it holds
replaced by keys from the registry. Every route that waits on it is sent in the next run.

The body usually exists already, in code that calls the application: its own API tests, a front end, a client
library. A body there is built in code, by builders and maps filled across methods, so reading it out takes reading
the code, which an assistant does well and rules don't. The make-the-application-start-locally skill reads the
report's blocked creates, finds each one's body in the project's tests, and writes it into the settings.

Reading the bodies by rule was considered and left out:

| Source | Why not by rule |
|---|---|
| Bean Validation annotations on the request classes | They give required fields and ranges only for applications that use them, and no business rules |
| The project's test code | Its bodies are built at run time, so reading them by rule means running that code |
| Recording the requests the project's tests send to the running application | It works for any client, but needs a hook in the server, the tests pointed at the local-started application, and a way to run tests that start the application themselves. It waits until blocked creates prove common |

A response names a field in a structured part, such as a list of errors with a parameter's name. Where the
response holds no field names, as a Spring Boot application's bare 400 doesn't by default, the application's log
during that request names them. The wording rules that read it follow [the order of evidence](decisions/0110-the-explorer-learns-from-the-sql-a-request-caused-before-a-responses-wording-and-each-wording-rule-is-tested-on-two-response-formats.md):
the SQL first, then the wording, each rule tested on at least two formats of error response. A create gets more tries
than other routes while each response names something new.

Tables further in are made in the order [the prerequisite map](#the-prerequisite-map) sets, parents first. For each,
the map names the create whose request inserts into it; when several do, the one whose insert filled most columns with
no constraint failure. The explorer
sends it with each parameter the mapping maps to a foreign key filled from the registry, and each parameter mapped to a
unique column given a fresh unique value marker. The new row's key is the generated key the driver recorded, so no
response has to be read, and a form that redirects works too.

Each create is paired with the routes on its path that name a row: `/orders` with `GET /orders/{orderId}`, its updates
and its deletes. A paired route waits until its create has made a row, and is sent with that row's key. A route
whose create has no 2xx isn't sent: the report lists it as blocked by that create, with the create's last response.
A generated test of a paired route makes its row in its setup, through the create's request, or through the SQL that
request caused, replayed into H2.

#### The prerequisite map

The [prerequisite map](../GLOSSARY.md#prerequisite-map) holds, for each endpoint that got no 2xx, the rows it needs
first, in the order they have to be made. It is built after a run, from the
[endpoint-to-SQL mapping](../GLOSSARY.md#endpoint-to-sql-mapping) and the SQL record, with no request sent, and
written as `prerequisite-map.json` beside the mapping.

| Step | What it reads | What it keeps |
|---|---|---|
| 1. Where a chain starts | Each lookup a value the explorer sent reached and found no row for | The table looked up, and the field whose value reached it |
| 2. Whether a table holds rows | Its rows at the start, and the inserts the record holds | A table holds rows if it had some at the start, or a request with a 2xx inserted some |
| 3. The table's maker | The creates in the mapping | The create whose 2xx inserted rows into it; else the create paired with a route that looked it up; else SQL |
| 4. The maker's own needs | The maker's lookups that found no row | Step 1 again for the maker, until a table holds rows or a table repeats |
| 5. Where a chain ends | The last maker's responses | Why that maker fails: its last response, or "made by SQL" |

Only lookups a sent value reached start a chain. A lookup that finds no row on every request, such as one of an
audit, a hook or a job table, says nothing about the request, so it is left out. An insert counts only when the record
shows it added rows (an update count above 0) on a request's thread. An update that changed no row isn't a write.

A create is paired with a route as in [creates first](#6-creates-first-and-inner-rows): `POST /orders` with
`GET /orders/{orderId}` when the marker sent as `orderId` reached a lookup of the table. A table that two collections
write, such as accounts of two kinds kept in one table, has a maker for each. The map lists both, and the explorer
tries them in turn.

The chain follows the application's own lookups, not the schema's foreign keys. An old schema often marks every
foreign key nullable, and the application still needs the row: a loan's product, for instance, is checked by the
create's own lookup. The foreign keys fill the columns of a row made by SQL, and nothing else.

The map orders the work. Many failing endpoints often wait on one create: the report lists, for each first row to
make, the endpoints waiting on it and why its maker fails. Fixing that one create, by its body in the settings or by a
new correction, unblocks every endpoint in its chains. The explorer sends the makers in the map's order, outermost
first, before any route that names a row.

The map needs two changes to the mapping. Each endpoint's writes are kept per request, from requests with a 2xx only,
and an insert is kept only with an update count above 0. Both are tested on recorded lines, as the mapping's other
tests are.

#### The foreign-key map, and where the schema and the application disagree

The foreign-key map holds the schema's view: for each table, the tables its foreign keys point at. Local start reads
it from H2 once a run ends, from `INFORMATION_SCHEMA`, so it is the schema as the application's own migrations left
it, with no SQL parsed. It is written as `calls-foreign-keys.json` beside `calls-tables.json`, one entry for each key
column: the table, the column, the table and column it points at, and whether the column is nullable.

| Use | What it reads |
|---|---|
| The order of filling: parents before children | Every foreign key, nullable or not |
| Breaking a cycle | A nullable key in the cycle: the row is inserted with it null, then updated |
| A row made by SQL | Every foreign key, filled from the registry, since a row with a null parent is often one the application can't read |
| The schema mismatches below | Nullability, compared with what the application did |

The prerequisite map holds the application's view, and decides the order of creates. Where the two disagree, the
report lists a [schema mismatch](../GLOSSARY.md#schema-mismatch):

| Mismatch | How it is found | Example |
|---|---|---|
| The schema marks a parent optional, and the application requires it | A create's lookup of the parent found no row and the create failed, while the child's foreign key to that parent is nullable | A loan's product: a nullable foreign key, and the loan's create needs it |
| The application refers to a table the schema doesn't link | A value a create was sent reached a lookup of a table the created table has no foreign key to | A reference an old schema never declared; a row made by SQL needs it filled too |
| The schema requires a parent, and the application never sets it | A `NOT NULL` foreign key column no recorded insert bound a value to | A value the database fills, by a default or a trigger |

A mismatch fails nothing. It explains a chain the schema alone wouldn't predict, and it shows a reviewer of the
generated tests where the application's rules live in its code instead of its schema.

, no SQLState of class 23 (a constraint) followed, and a later read finds the
row.

Where no endpoint inserts into a table, the row is inserted directly into H2, copied from a row of that table the
application wrote in an earlier run, with the registry's keys and fresh unique values put in. A constant every query on
the table carries, such as a soft-delete flag or a tenant, is copied into it too, or the application never finds the
row. A row with no template is made from the schema. The report counts direct inserts: each one is a gap in the mapping.

EvoMaster, the nearest tool, inserts rows directly first. Its own paper found such rows crashed the application until
it read the JPA entities' rules. That supports making rows through the application.

### 7. Ids and cycles

Ids are the keys the stand-in generated. A baseline load with explicit ids resets each sequence past the highest id,
or the application's next insert fails on a duplicate key.

A cycle of foreign keys is broken at a nullable key: the row is inserted with it null, and updated once the other row
exists. With no nullable key in the cycle, the rows go in one transaction with the constraints deferred, if H2 in the
dialect supports that. Otherwise the loop stops and says which tables form the cycle.

A key of several columns is kept whole in the registry. Giving one column a fresh unique value can break a foreign key
another column already matched, so the two are checked together.

### When a request still fails

An empty lookup, or an update that changed no row, before a failure is a candidate cause. It is confirmed by inserting
a row its condition matches and sending the request again: if the response changes, the lookup was the cause. The
time order only chooses which lookup to try first.

What the plan can't fix: business rules the database doesn't hold, such as an activation date after the submission
date. Those stay with the corrections.

### What each generated test checks

A generated test now checks the response's status, and where a redirect ended. A create that responds 201 and writes
nothing, or writes the wrong row, passes. The plan adds a check of the data, from the SQL record of the request the
test replays:

| Request | What the test checks after it |
|---|---|
| A create | A row inserted into each table the recorded request inserted into, with the same values in the columns its fields reached |
| An update | The same columns changed on the same row, and no others |
| A delete | The row gone, or the column that marks it deleted set |
| A read | No row changed |

Values that differ from run to run aren't compared: keys the database generates, times from the clock, and the
logged-in user. A unique value marker is checked by where it went: the field's value reached its column. The test
reads the rows through the stand-in's connection after the request, so the check needs no access to the
application's code.

### Pages as well as APIs

A page carries references as a select's options, radio buttons, hidden fields and ids in its links. The plan treats
them the same as an API's fields:

- A select's option values that equal the values a column returned to the same page's SELECT map that parameter to
  the table. The submit's insert, binding the chosen value into a foreign key, confirms it. No published tool does this;
  options cached from an earlier request, or filled by script, defeat it.
- A hidden value that reaches no SQL is the framework's state, such as Spring Web Flow's `execution` and `_eventId`,
  JSF's view state, or a CSRF token. It is copied from the last page, never made.
- A multi-step flow that inserts only at its last step is one producer: the whole flow, from its first page.

### 8. Measure

A small fixed set of applications, each started from the same baseline snapshot, explored, and its counts approved, as
the examples are:

| Count | Shows |
|---|---|
| Endpoints reached with a 2xx, or a redirect after a POST, by kind | The goal |
| Share of requests that succeed | Whether values are valid |
| Inner tables inserted into, of all inner tables | The making of inner rows |
| Foreign-key fields filled from the registry, and inserts that failed on a constraint | The registry |
| Parameters mapped to a column, by rule | The unique value markers' reach |
| Rows made by direct insert | Gaps in the mapping |
| Distinct statements, and tables read or written | Database coverage with no JaCoCo run |
| Distinct 500s by stack trace | Faults |
| The same endpoints and tables across two runs | Leaks of state |
| Time | Speed |

The mapping, the registry and the ordering are tested in seconds from a recorded SQL log and a schema, with no
application.

## What changes in the code

| Now | After |
|---|---|
| Path values from earlier responses, then the given value, then a filler | From the registry, by the column the field reaches |
| The API document's example ids | Sent once as unique value markers, then from the registry |
| Values a response returned under a similar name fill path parameters | A fresh unique value marker for parameters mapped to a unique column, and keys from the registry |
| A correction strikes off a value after a 404 | The empty lookup names the table; the row is made |
| Every field the document lists is sent, optional ones too | A create starts with the required fields, and adds or removes one as each response names it |
| A route with an id is sent whether or not a row was made, with an id from another response | It waits for the create on its path, and is listed as blocked by that create if it has no 2xx |
| A generated test of a read relies on the rows the explorer left | Its setup makes its row through the paired create, or that create's SQL |
| Create bodies come from every field the API document lists | From the required fields, grown from each response; a blocked create's body from the project's settings |
| A generated test checks the status and the redirect | It also checks the rows its request inserted, updated or deleted |
| H2's trace, switched on by hand | The driver's record, in local-start runs |

## The steps

1. Record typed bound values, generated keys, row counts and result values in the driver, in local-start runs only,
   with tests for each run kind.
   Built, with the thread; the request, and the SQLState and constraint of a failure, are planned.
2. The endpoint-to-SQL mapping from a recorded log: parameter-to-column mappings by unique value marker and rule, value
   flow, sources of other bound values. Tested on logs alone. Built, with marker probes. The name rules for fillers and
   the unique suffix are removed; one remains, values a response returned under a similar name filling path
   parameters, until the registry replaces it.
3. References and the ordering: the prerequisite map from the mapping and the record, with cycles found, and the
   references from the schema and the log for rows made by SQL. Tested on recorded mappings and records alone.
4. The baseline and the registry. The values in rows, by column, are built: the last 16 values each column of a named
   table held, from every value the record shows read and every key the stand-in generated. A parameter whose marker
   probe reached a lookup (`=` or `in`) is sent them after any value in the settings, newest first; a path part looked
   up by a column, and not in the settings, waits until a row holds a value. The baseline and its registry of keys by
   table are planned.
5. Creates first: minimal bodies grown from each response; blocked creates listed in the report and given their
   body in the project's settings, which the skill writes from the project's tests; each create paired with the
   routes on its path, a paired route sent only with its create's row, and each generated test's setup making its
   row. Each failure a trial shows
   is first tried by hand on the running application, its requests and responses recorded as an offline case on a
   scripted server, and the explorer changed only once that case fails for the right reason.
6. Each generated test checks the rows its request wrote, from the SQL record.
7. Making inner rows through the mapping, with direct inserts as the fallback.
8. Pages: select options, framework state, flows.
9. The harness, on the examples and an API application tried.

## Open questions

- How often does each change of value occur in old applications? The ladder's order is a guess until a trial counts
  it.
- Does H2 support deferred foreign keys in each dialect, and how do its identity columns behave after explicit inserts
  in each mode?
- Can the agent carry a request's id through an application's own thread pools on JDK 8 to 25 safely?
- How many tables a run only reads are reference data, and how many are tables it never reached?
- Will every validation accept a unique value marker, or will some fields need values from a template row?
- Stored procedures show only their IN parameters: how are their tables known?
- How many API documents mark their required fields? Where few are marked, the first create sends none, and its
  400s list what is missing. How many tries does that take?
- Does every create pair with the routes on its path? A row made by one path and read under another, such as by an
  external id, needs its pairing from the SQL: the read's lookup finds the row the create inserted.
- How many creates end blocked in an old application, and does the skill find a body for each in the project's
  tests? If many end blocked, recording the requests the tests send becomes worth its cost.
