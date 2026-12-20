# Simplifying the explorer around one model for each create

**Superseded** by [the explorer's new core plan](explorer-core-plan.md): the paths to each error site are the one
model of a create, and a rule is a view written beside them. Its survey of the current explorer still describes the
code the core replaces. See [The explorer's core chooses a POST endpoint's body from the paths to its error sites, and
a rule is a view written beside them, not the
model](decisions/0130-the-explorers-core-chooses-a-post-endpoints-body-from-the-paths-to-its-error-sites-and-a-rule-is-a-view-written-beside-them-not-the-model.md).

The draft plan for restructuring the explorer, for the maintainers who change it. The explorer is about 18,400 lines in
[api-explorer](../airgap-test-bench/api-explorer/README.md), and 5,700 more in
[constraints](../airgap-test-bench/constraints/README.md). It grew one rule at a time, each added where a real
application's failure pointed. This plan reads what it does now, then sets out a shape with each decision made once,
and the steps to get there without losing a 2xx.

It builds on [the explorer plan](explorer-plan.md), [the plan for rules only the code holds](code-only-validations-plan.md)
and [the ranking of evidence](decisions/0120-the-bytecode-the-sql-a-request-ran-and-the-database-schema-rank-together-as-a-fields-firmest-evidence-and-the-api-documents-schema-ranks-below-them.md).

## What the code does now

A survey read each package. The plan follows from five findings.

### 1. Two engines choose a create's values

| Engine | Where | Used for |
|---|---|---|
| The creates | `creates/` and its packages, about 7,000 lines: `CreateTries`, `SentBody` and its 13 states, `FailureChanges`, `GivenValues`, `TakenValues`, the readers in `creates/text` | Each POST in the API document, in foreign-key order, when a stand-in database sits beside the SQL record |
| The routes | `routes/Candidates`, `Corrections`, `Turns`, with `struck`, `offers`, `binarychop` and `optionalcheck`, about 1,900 lines | Every route, GETs included; and a POST when there is no stand-in database (`CreatesFirst.run` returns early), when a chop or an optional-field check is due after the creates (`Budget.created`), or when only a page or the registered routes show it |

They share only the markers. Each reads failure text its own way, tracks the rows it made its own way, and decides
which fields are required its own way.

### 2. The firmest evidence is read only after a failure

| Source | When it is read today |
|---|---|
| The SQL each try ran | Every try, the marker try included. The one source already read from the start |
| The comparisons the code made | Only when the try met an exception: `RequestedCreate.outcomeOf` asks for code values only if the response had a fault, and only for the last request. A 400 the application wrote itself, with no exception, is not read |
| The database schema | Only to explain a rejected INSERT. A column's length, `NOT NULL` and `CHECK` don't shape the first value |
| The API document | From the start |
| The bytecode | Bean Validation annotations from the start. Validators, enums and constants compared only from an exception's frames |
| Error messages | After each failure. About 940 lines of `creates/text` match words and patterns in English sentences |

`TakenValues` then keeps the code's values only for the fields a failure's text names. A server error is turned into
a made-up 400 body, `{"errors": [...]}`, so the 400 readers can read it again as text.

### 3. Each try's SQL is read twice

`endpointsql/RequestReading` and `creates/reading/TryReading`, about 700 lines each, read the same record lines.

| They both decide | The mapping's reader | The create's reader |
|---|---|---|
| A parent row is missing | `RequestReading.refused` | `MissingParents` |
| A unique key is broken | `LastRequest.uniqueKeyBroken` | `Clashes` |
| The keys an insert made | `RowValues.keysIn` | `ReturnedKey` |
| The tables written | `Endpoint.writes` | `MadeIn` |
| A lookup found no row | `Endpoint.foundNoRow` | a lookup with `found` false |

They match a sent value to a bound one differently: the mapping by a ladder of rules (exact, numeric, case, date,
LIKE, list, hash), the create by the marker alone. A field can map to a column in one and not in the other.

### 4. The same decision is made in several places

| Decision | Places |
|---|---|
| A field's closed set | 6 readers in `constraints`, combined in 4 places in `creates` |
| Whether a field is required | 5 readers, decided in 4 places |
| A value too long for its column | `TooLong` from the SQL, `ColumnFits` from H2's message, `Rejections.mostCharacters` from text, `CreateTries.cut` |
| A lookup that found no row | The SQL's lookups, `MissingParents`, `NoneFound` and `MissingIds` from text, `MissingRows` in the routes |
| Which create makes a table | `prerequisites.Makers`, `TableOwners`, `MadeRows`; none is the proved rule (the 2xx whose INSERT bound a unique value) |
| A row's key | 5 ways, from the lowest key to the newest identity to a name guess |
| The field a value is | By equal value in 7 places |
| The database schema | `tables.Catalog`, and `keys.ColumnFacts` from the stand-in's logs |
| A method's frames, constants and parameters in bytecode | 4 helpers for frames, 6 for a constant, 3 for a parameter, 4 for a getter's property |

The last part of a field's name keys the code's values, so two nested fields with the same last name merge.

### 5. The highest-ranked source is unproved on the small lending API

Nothing in the explorer's tests reads comparisons: the small lending API writes none, `ComparedFirst` has no test,
and `ComparedValues` has one. Every step below that leans on comparisons starts by closing that gap.

## The shape after

```
for each POST, in foreign-key order:
    model = rules from the schema, the API document and the bytecode       before any request
    marker try:  send unique markers  -> add the SQL each reached and the comparisons made on each
    loop:        choose each value from the model -> send -> read the try -> add what it showed
    until a 2xx, or the model has nothing left to change
```

### One model for each create

Each source adds rules to one model, and value choice reads only the model. A rule, as the
[code-only plan](code-only-validations-plan.md#one-model-of-a-rule) describes it, holds:

| Part | What it holds |
|---|---|
| Path | The field's whole path, such as `order.allocationRule`, not its last part |
| Keyword | The API document's word for it: `enum`, `minimum`, `maximum`, `minLength`, `maxLength`, `minItems`, `maxItems`, `format`, `pattern`, `required`, `type` |
| Values | The closed set, the bound, the pattern, or the other field of a pair |
| Evidence | Where it came from, ranked below |
| Where | The class, method and line; the table and column; or the document's pointer |
| When | Empty, or another field and its values: the rule holds only while that field sends one of them |

`Declared`, which the readers return today, already uses the document's words. It becomes the first `Rule`'s source.

### The ranking

As [the ranking of evidence](decisions/0120-the-bytecode-the-sql-a-request-ran-and-the-database-schema-rank-together-as-a-fields-firmest-evidence-and-the-api-documents-schema-ranks-below-them.md)
says:

| Rank | Sources |
|---|---|
| Firmest | The comparisons the code made on a marker; the SQL a marker reached; the database schema; the bytecode |
| Next | The API document |
| Next | A failure's message |
| Last | A field's name, only where a value would otherwise be random |

- For one path and keyword, the firmest rule wins.
- At equal rank, closed sets intersect and bounds take the tighter end. An empty intersection keeps the firmest single
  source.
- Where the sources that state a field's rules disagree, the model holds a `Conflict` (see [Conflicts](#conflicts)).
- A failure that contradicts a rule marks it refuted for this create. The next firmest rule is used.
- A value that isn't unique, such as `1`, `true` or today's date, is tied to no field. The marker try sends unique
  values so its comparisons and SQL can be.

### Conflicts

The sources that state a field's rules can disagree: a column of 50 characters behind a field the API document allows
100 for, an enum in the Java class narrower than the document's, a `NOT NULL` column behind a field the document holds
optional. Each such disagreement is one `Conflict`, read in one place, `CreateRequestRules.conflicts()`, from the rules the
model holds:

| Part | What it holds |
|---|---|
| Path and keyword | The field and the rule they disagree on |
| Stricter | The rule that refuses more: a closed set inside the other, the higher lower bound, the lower upper bound, a number type over text; otherwise the firmer source's |
| Looser | The other source's rule. A field it holds optional is its `required` rule holding `false` |
| A value only the looser takes | The looser set's first value outside the stricter, the looser bound, text of the looser length, `x` for a number typed as text; none where one can't be written |

- The sources compared are those that state rules: the database schema, the Java classes, the SQL and the code's
  comparisons, and the API document. A failure's message and a field's name show what happened, not what a source
  states, so they are left out.
- A rule under a condition is left out until conditions can be compared.
- The resolution strategy, for the value the create sends:

  | Case | What is sent |
  |---|---|
  | Bounds, or closed sets that share a value | A value every stating source takes: the tightest bound, the shared values, firmest source's order first, whatever their ranks |
  | Closed sets that share no value, or types or patterns that differ | The firmest source's; a failure that refutes it gives way to the next source's |

- The create's first success settles each conflict, by whether the value sent met each rule: met by both, which leaves
  the value only the looser takes to a deficiency test; the stricter held; or the looser held, which shows the
  stricter source is wrong for that field. A conflict whose values can't be judged stays open.
- Each conflict is ready for a schema deficiency test (see the code-only plan's
  [schema deficiency tests](code-only-validations-plan.md#the-schema-deficiency-test-expected-to-fail)): the
  application should respond to the value only the looser source takes with a 4xx, not a server error.

### The database schema in the model

The schema is a firm source, but the model holds little of it today, and only after an INSERT wrote a field's value:

| Schema rule | In the model today | To do |
|---|---|---|
| A `CHECK` on one column | The values it allows, tied to the one field that sent the value written | Kept |
| A text column's size | `maxLength`, the same way | Kept |
| A number column's precision and scale | No | `maximum` and `minimum`, such as 999.99 for `NUMERIC(5, 2)` |
| `NOT NULL` | A move to required after an INSERT bound a NULL | A `required` rule from the schema |
| A unique key | A fresh value after a clash | A `unique` rule, so a generated test knows its value must change from run to run |
| A `CHECK` over several columns | No | A rule under a condition, as a rule across fields is |
| Any of these before the first try | No | Read through the link from each Java field to its column (`@Column`, `@Table`, `@JoinColumn`), so the first try already meets them |

Each becomes a rule at the schema's rank, so it takes part in [conflicts](#conflicts) with the Java classes and the
API document.

### One reader of each try

One reading per try, keyed by its request id, gives the model what the two SQL readers give now, and the comparisons
made in that request, fault or not. The mapping file and the prerequisite map are written from it.

### One path for every POST

Every POST goes through the model: one with no stand-in database (no row lookups then), and one only a page or the
registered routes show (its model starts from the form's inputs). The routes engine keeps GETs, path values and pages.

### Row states stay apart

Getting a row into the state a check needs (`creates/states`, `GuardStates`, `EmbeddedStates`) is a rule on rows, not
on a body's field. It stays as it is, through the API's actions first, as now.

## What goes, shrinks and stays

Line counts are the survey's estimates.

| Part | Becomes | About |
|---|---|---|
| `TakenValues`, `GivenValues`, `ExampleOrOut`, `OtherValues`, `CheckedOffers`, `CheckedRequired` | Rules added to the model | −450 |
| `SentBody`, `FieldStates`, `FailureChanges` | Value choice that reads the firmest rule not refuted; the 13 states become each rule's evidence | −350 |
| `ColumnFits`, `NumberInputs`, `GivenDates`, `PatternDates`, `MissingIds`, `NoneFound` | Message rules at the lowest rank, or gone where the SQL shows the same | −400 |
| `ComparedFirst`, `FaultCodeValues`, `FaultChecks`, `FaultNullKeys` as gates | One update of the model from each try | −200 |
| The made-up 400 body for a server error | A rule: this value is wrong, or this field is required | −60 |
| One of the two SQL readers | One reading per try | −600 |
| `ColumnFacts`, and `Catalog` read again on each call | One schema for each stage | −150 |
| `Makers`, `TableOwners`, `MadeRows.made`, the name guess in `NewestRows` | One rule for a table's maker, one for a row's key | −300 |
| `Corrections`, `Turns` and the body half of `Candidates`; `binarychop`, `struck`, `offers`, the body half of `optionalcheck` | Gone, once every POST goes through the model | −1,300 |
| The duplicated bytecode helpers | One toolkit, the differences kept as options | −500 |
| `TryReading`'s parts, `ConditionRows`, `TableLevels`, markers, login, servers' error sorting, `routes` discovery, row states | Stay | |

That is about 4,300 lines, near a fifth of the two modules. The larger gain is that each decision is made once.

## The steps

Each step is shown first on the small lending API, with a test that fails without it, and ends with
`SmallLendingEndpointsTest` keeping every approved outcome. No step changes what an endpoint reaches without a test
saying so.

1. **Close the gaps in the tests.** Make the small lending API record the comparisons its own checks make, as it
   records its exceptions. Add tests for `ComparedFirst` and for `ComparedValues` (dropping the sent value, `size`,
   places past 50). Add a lending create whose 400 has no exception and whose closed set only a comparison shows.
2. **The model's types.** `Rule`, `RuleSource` and a model for each create, in `constraints`, with the ranking above.
   Nothing reads it yet.
3. **Comparisons from every try.** Read each try's comparisons by its request id, the marker try's included, into the
   model, matched by the marker's value alone. The new lending create reaches a 2xx on the first try after the marker.
4. **The static readers into the model.** `BodyConstraints`, `CheckClauses`, the schema's columns and the API document
   add rules before the first request. Value choice still reads the old way; a test compares the two.
5. **Value choice reads the model.** Replace the state machine in `SentBody` with the firmest rule not refuted, with
   a budget of tries. The failure readers add rules instead of moving state.
   What each of `SentBody`'s states becomes:

   | States | What they are now | What they become |
   |---|---|---|
   | `OFFERED` | The values a failure shows: the code's values and checks, a `CHECK` clause, a column's length, a message's list, a date range | Rules, from the code, the SQL or the schema at the firmest rank, a message at its own. Sending the next value refutes the one sent |
   | `LEFT_OUT` after "not supported", the trigger of `PLAIN`, the trigger of `LATER_DATE`, a field turning out required | A move to a state, with what the failure showed lost | Rules: `notTaken`, `type`, `minimum` and `required` on the field, each from where it was read |
   | `ROW` | A field sent a row's id | A rule that the field refers to a table's column, with any conditions the lookup held; which row's id is sent stays apart |
   | `MARKER`, `MARKER_AGAIN`, `FRESH`, `NUMBER` | Unique values traced through the SQL | They stay: markers are how a try's SQL is tied to a field, not a rule on its value |
   | `EXAMPLE`, `OTHER`, `FLIPPED`, `RUN_DATE` | Guesses when nothing firmer is known | They stay, and come after every rule, as the lowest rank does |

   Today a create ends only because a field enters each state once; nothing caps its tries. Step 5 starts with a
   budget of tries for each create, then moves the states to rules in the order of the table, each on the lending API.
   Where it stands: a message's type is a `type` or `format` rule, and the next try sends the plain value of the
   firmest type that has one. A later date is a `minimum` rule at a message's rank, below the day past a date the
   code compared it with. A field whose value the SQL found by a referred-to column holds a `references` rule. The
   run's date written in a quoted pattern, a guess, goes only to a field nothing else changed in the try.
   **Conflicts.** `Conflict` and `CreateRequestRules.conflicts()`, from the model's rules, with the resolution strategy and
   each conflict's resolution, as [Conflicts](#conflicts) says. Next: the run writes each create's conflicts to a file
   with its own schema, and the generated schema deficiency tests read it. Then
   [the database schema in the model](#the-database-schema-in-the-model), rule by rule.
6. **One reader of each try.** Merge the two SQL readers. The mapping file and the prerequisite map are written from
   its records.
7. **One schema, one maker, one key.** One `Catalog` for each stage, read again when a try names a table it lacks; the
   proved maker; a row's key from its lookup or from the column its marker reached.
8. **Every POST through the model.** With no stand-in database, and from pages. Then the body half of the routes engine
   goes, with the chops, once the model has a rule for fields that can't be sent together.
9. **The bytecode toolkit, and the packages.** Merge the helpers. Move what isn't a field's rule out of `constraints`:
   the optional-field check to the routes, the message readers to the lowest rank, the row states into a package of
   their own.

Steps 1 to 5 are [the code-only plan's](code-only-validations-plan.md#the-steps) first step done fully; its later
steps then add kinds of rule to a model that exists.

## Risks

| Risk | What guards against it |
|---|---|
| The 13 states are the only guard today against a create trying the same thing forever | Each rule is refuted at most once per create, and a create has a budget of tries |
| The chops find fields the application rejects together, which no evidence may show | The model gets a rule across fields from the bytecode first; the chops go only once the lending tests that need them pass without them |
| A page's POST has no document, so its model starts thin | The form's inputs, their types and their `required` attributes are its first rules |
| Keying by whole path changes which nested field a code value reaches | The lending tests for nested fields, `NestedNameTest` and `MissingObjectTest`, run at each step |
| The text readers find rules for applications that throw no exception | They stay, at the lowest rank |
| A schema made after the explorer starts | `Catalog` is read again when a try names a table it lacks |

## Open questions

- Whether a POST the creates already ran is tried again by the routes engine. The survey reads it as yes, through
  `Budget.created`; a lending test should show it before step 8.
- Whether looser matching (case, date, LIKE) may tie a non-marker value to a column, as the mapping does today.
- Whether `FaultChecks` needs the exception in practice, or reads the same validators from the handler.
