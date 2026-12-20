# Rules only the code holds: the plan

**Superseded**, apart from its generated tests, by [the explorer's new core plan](explorer-core-plan.md): the rules
come from the paths to each error site, read before the first request, not from comparisons recorded on tries. The
generated tests it sets out (a field the API document marks optional that the code requires, and the like) stay, fed
by the core's rules view. See [The explorer's core chooses a POST endpoint's body from the paths to its error sites,
and a rule is a view written beside them, not the
model](decisions/0130-the-explorers-core-chooses-a-post-endpoints-body-from-the-paths-to-its-error-sites-and-a-rule-is-a-view-written-beside-them-not-the-model.md).

A **code-only rule** is a rule a request's values must meet that the application's code checks and its API document
doesn't state. Clients learn it from an error, and the explorer can't read it from the document. This plan covers
how the explorer reads each kind from the bytecode, and what the generated tests do about each.

It extends [How a field's value is chosen](explorer-plan.md#how-a-fields-value-is-chosen) in the explorer plan, and
follows [the ranking of evidence](decisions/0120-the-bytecode-the-sql-a-request-ran-and-the-database-schema-rank-together-as-a-fields-firmest-evidence-and-the-api-documents-schema-ranks-below-them.md):
the bytecode first, the messages last.

## What it is

| Where a rule can be stated | Example | Who can see it |
|---|---|---|
| The API document | `"type": {"type": "integer", "enum": [0, 2]}` | Clients and the explorer, before any request |
| The database schema | A `CHECK`, a foreign key, `NOT NULL` | The explorer, through the schema; not clients |
| Only the code | `Arrays.stream(Type.values()).filter(each -> each.getId() == id)` | Nobody, until a request fails |

The third row is what this plan is about. Drives on a real application meet these rules often: a type held as an
enum's ids, a count of allocation rules, a number between 1 and 2, a field needed only with another.

## The approach: record the comparisons as the code makes them

Reading each shape of check from the bytecode needs a reader for each shape, and each misses the same check written
another way. Instead, in the explorer's own runs, the agent records the comparisons the application's code makes on
the values a request sent, as it makes them. Each failed try then shows what the code checked, against what, and
which way it went, wherever the check is: a validator, an entity, a lambda, behind an interface.

### What the agent records

The agent rewrites the application's own classes as they load, and adds a probe before each comparison. A probe
records only in a request the explorer sent, and only when one of the values compared is one the request sent.

| The code | The probe records |
|---|---|
| A call returning `boolean` on two values: `equals`, `equalsIgnoreCase`, `contains`, `containsKey`, `startsWith`, `matches`, `Objects.equals`, a helper of the application's own | Both values and the result; for a collection or a map, its items or keys, up to 50 |
| `Enum.valueOf`, a class's own `valueOf(String)` | The text and the enum's constants |
| An `int` compared with another (`if_icmpeq` and the rest) or with 0 | Both values, and which way the branch went |
| A `switch` | The value and the cases |
| An array read at an index | The index and the array's length |
| A date compared with another: `isBefore`, `isAfter`, `isEqual` and `compareTo` of `java.time`, `before` and `after` of `Date` | Both dates, as ISO text. The explorer sends the day just past the other date, on the side the sent day isn't, written in the pattern the field was sent in |
| `compareTo` or `compareToIgnoreCase` of any two values | Both values. Two numbers give the explorer the value one step of their last place past the other, on the side the sent one isn't; text gives the other text |

Each record is one JSON line in `<report>-comparisons.jsonl`, with the request's id and the class, method and line of
the comparison, at most 500 for a request.

### Which field a value is

| The value | How its field is found |
|---|---|
| A marker, which only one field sent | By the marker: the explorer sends each request with a header listing the values it sent, and the record holds the value |
| A simple value: a boolean, a small number, an enum's name, a date | By where the code read it: when the agent rewrites a comparison, it reads the bytecode just before it, once for each place, for a getter (`isActive()` is `active`), a JSON read by a constant name, or a parameter a framework binds by name, and puts the name in every record from that place. A boolean's branch, `if (active)`, is recorded this way, with no marker |
| Neither | By flipping it: the explorer sends the same body again with only that field changed, and the records that differ are that field's. One request more for each such field, only after a failure it doesn't explain |

### Very simple fields

A boolean, a small number, an enum's name or a date can't carry a marker: `true` is `true` wherever it is sent. These
fields need the other two ways, and a rule of their own for what the probes record:

| Field | What the agent records | What the explorer does |
|---|---|---|
| A boolean | Each branch on a boolean the request's body was read into, by the place's name: `if (dto.isActive())` records `active` and which way it went. A boolean the code didn't read from the request isn't recorded | When a failure follows a branch on the boolean, sends the other value. A boolean has two values, so trying both costs one request |
| A small number, such as a type's id | Each comparison of an `int` read from the request, by the place's name, with the constant it was compared with | The constants it was compared with are its closed set, or the ends of a range |
| An enum's name | `valueOf` and the enum's constants, by the place's name | The constants are its closed set |
| A date | The parse and its pattern, by the place's name | Sends a date in the pattern |

The agent decides once, as it rewrites a class, which comparisons take a value read from the request: by reading the
bytecode just before each one. A branch on any other boolean costs nothing at run time, since it gets no probe.

### From records to checks

The explorer turns the records into checks of the kinds below, one model for every kind (see
[One model of a rule](#one-model-of-a-rule)):

| Records | Check |
|---|---|
| A field's value compared with constants, all false | A closed set of those constants |
| `valueOf`, a collection's `contains`, a `switch`, all missing | A closed set of the constants, items or cases |
| An array read at the value's index, past its length | A place from 0 to the length less one |
| An `int` compared with constants on both sides | A range |
| A list's `size()` compared with a constant | A count of items |
| Field B compared only when field A held a value, or a branch on a boolean A | A pair, or a rule across fields |

The checks rank with the bytecode as evidence: they are what the code did, not what a message says.

### Proving it without long runs

The small lending API runs in the test's own JVM, so its classes are rewritten by the same transformer through a class
loader of the tests', and its checks are recorded as a real application's are. Each kind of check gets a case there
first, with a unit test; a real application's drive comes once for the whole approach, not once for each kind.

## The kinds

Each kind, with the forms it takes in bytecode, and what the explorer reads today.

| Kind | Forms in the bytecode | Read today | Missing |
|---|---|---|---|
| A closed set of text | `Enum.valueOf`, `equals` with text constants, a `switch` on text | `EnumReads`, `TextComparisons` | A `switch` on text, `Set.contains` on a constant set |
| [Reference data in code](../GLOSSARY.md#reference-data-in-code), by a column | `values()` filtered by a getter compared with a parameter | `LookupsAlong`, the stream form | A loop over `values()`, a `switch` in `fromCode`, a map built once in a static initializer, `@JsonCreator` and `@JsonValue` |
| Reference data in code, by place | `values()[n]` | `EnumReads.byPlace` | An index read through a local |
| A range | A comparison with a number constant on the branch that throws or returns an error | Messages only ("must be between 1 and 2") | The bytecode form |
| Required | A null check that throws; a read with no check | `NullKeys`, after a null value's exception | The check before any failure |
| A count of items | `size() != 12` on the branch that throws | Messages only (`ListCount`) | The bytecode form |
| A format | `DateTimeFormatter.ofPattern` and the parse that uses it | The date's pattern from the body's `dateFormat` | The pattern a parse takes from a constant |
| A pair of fields | Field B read only when field A is present, and a throw when B is missing | Messages only ("requires a `dateFormat` parameter") | The bytecode form |
| A rule across fields | Field B's closed set chosen by field A's value | Messages only | The branch on A's value |
| A setting or a row's state | A check on a configuration value or a row's status, not on the request | Not read | A setting is a [switch](../GLOSSARY.md#switch), in [the switches plan](application-switches-plan.md); a row's state belongs to [prerequisites through the API](decisions/0117-a-creates-prerequisites-are-made-through-the-applications-api-where-it-has-a-request-for-them-and-with-sql-kept-in-the-reference-data-only-where-it-has-none.md). Neither is this plan's |

## One model of a rule

Each reader returns the same thing, so the explorer and the test writer read one model:

| Part | What it holds |
|---|---|
| Field | The field's path, as a request sends it, such as `paymentAllocation.paymentAllocationOrder.order` |
| Kind | One of the kinds above |
| Values | The closed set, the range's ends, the count, the format's pattern, or the other field of a pair |
| Where | The class, method and line the rule was read at |
| Evidence | Bytecode, SQL, the database schema, the API document or a message, ranked as the ranking of evidence says |
| In the document | Whether the API document states it, and how, read from the field's schema |

Today the readers return a map of field to values, and a rule's kind is implied by who read it. The model makes the
kind explicit, so one rule can be stated once and checked against the document once.

## Reading before the first failure

Today the readers start from an exception's frames, so the explorer reads a rule only after a try fails on it. Most
rules sit in a method the request's handler calls a few frames down. Reading them before the first try:

1. From each POST route's handler (from the registered routes), follow the calls into the application's own classes,
   a few calls deep, as the null value reader already does for getters.
2. Run each reader on each method reached, keeping the rules whose value is a request's field, by the name it was
   read by.
3. Send the first try with those values.

A framework's routes that the registered routes don't list yet, such as JAX-RS's, still start from the frames.

## What the explorer does with a rule

| Kind | What it sends |
|---|---|
| A closed set, reference data | The first value; the next after a failure that mentions the field |
| A range | The lower end |
| Required | The field, always |
| A count of items | That many items, each whole number counting from 1 |
| A format | A value in that pattern |
| A pair | Both fields, or neither |
| A rule across fields | Field B's values for the value of A it sends |

A number field takes a closed set only of numbers, and a text field any closed set.

## The generated tests

### The schema deficiency test, expected to fail

For each conflict between the database schema, the Java classes and the API document (a `Conflict`, as the
[simplification plan](explorer-simplification-plan.md#conflicts) describes), a generated test sends the create's
successful body with the field set to the value only the looser source takes, or left out where the looser source
holds it optional, and expects a 4xx. It fails while the application responds with a server error, as one whose
column is shorter than its document allows does.

- One test per conflict, in a class of its own beside each operation's, tagged `schema-deficiency`, and marked with
  the generated `@ExpectedToFail`, which records the two rules and their sources.
- A conflict with no value only the looser source takes gets no test; it is listed in the class's report.
- It sends a request that fails, unlike the tests of successes, as the tests of server errors the application caused
  do: it sits apart from them and is expected to fail.

### The API schema test, expected to fail

For each rule the code holds that the API document doesn't state, a generated test reads the API document and
checks that the field's schema states the rule. It fails today, and passes once the document states it, so the
marker comes off. See [A rule the application's code holds that its API document doesn't state gets a generated test expected to fail](decisions/0122-a-rule-the-applications-code-holds-that-its-api-document-doesnt-state-gets-a-generated-test-expected-to-fail.md).

| Kind | What the field's schema must state |
|---|---|
| A closed set, reference data | `enum` with the values |
| A range | `minimum` and `maximum` |
| Required | The field in the object's `required` |
| A count of items | `minItems` and `maxItems` |
| A format | `pattern` or `format` |
| A pair | `dependentRequired` (OpenAPI 3.1); in OpenAPI 3.0, the description |
| A rule across fields | The description, as OpenAPI 3.0 can't state it |

- One test per field, holding every rule of that field in one `assertAll`.
- The tests sit in a class of their own beside each operation's, tagged `api-schema-gap`, and marked with the
  generated `@ExpectedToFail`, which records why.
- The test reads the document the application serves, at the address the loop found it, so it checks the document
  as built, not a copy.
- It sends no request to the operation, so it keeps to the rule that the generated tests cover only successes.
- A rule read only from a message isn't firm enough for a test: the console lists it, and no test is written.

### The database schema: listed, no test

A rule the code holds that the database schema doesn't, such as reference data in code with no `CHECK`, is listed in
the test bench's report and console. It gets no test: keeping reference data in code is a design choice, not a fault.

## The steps

[The explorer simplification plan](explorer-simplification-plan.md) builds the model of a rule and reads every
try's comparisons into it first; the steps below then add kinds of rule to it.

Each step is shown first on the small lending API, with a test that fails without it.

1. **One model of a rule.** Make each reader return rules of a kind, and keep the explorer's use of them as it is.
2. **The API schema test.** Compare each rule with the field's schema, and write the tests for the kinds read today:
   closed sets and reference data. Extend the small lending API's document with a field whose schema states its
   values, which gets no test.
3. **The other forms of reference data.** A loop over `values()`, a `switch` in `fromCode`, a map built once, then
   `@JsonCreator` and `@JsonValue`.
4. **Ranges and counts from the bytecode.** The comparison with a constant on the throwing branch, and `size()`
   compared with one.
5. **Reading before the first failure,** from the handlers of the routes registered.
6. **Pairs and rules across fields,** from the branch that reads field B on field A.

## Open questions

- How deep should reading from a handler go before the cost of reading the class files shows in a drive?
- A rule a validator class holds, called through an interface the frames don't show: is a handler's call graph
  enough, or does it need the class hierarchy?
- When the document states a rule that the code contradicts, such as `enum: [0, 1, 2]` where the code takes 0 and 2,
  is that a test of its own? Settled: it is a [conflict](../GLOSSARY.md#conflict), and gets a
  [schema deficiency test](#the-schema-deficiency-test-expected-to-fail) that sends 1.
