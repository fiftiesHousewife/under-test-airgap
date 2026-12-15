# Rules only the code holds: the plan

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
| A setting or a row's state | A check on a configuration value or a row's status, not on the request | Not read | Belongs to [prerequisites through the API](decisions/0117-a-creates-prerequisites-are-made-through-the-applications-api-where-it-has-a-request-for-them-and-with-sql-kept-in-the-reference-data-only-where-it-has-none.md), not this plan |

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
local start's report and console. It gets no test: keeping reference data in code is a design choice, not a fault.

## The steps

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
  is that a test of its own?
