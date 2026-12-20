# One class for each kind of rule

**Superseded** by [the explorer's new core plan](explorer-core-plan.md): a rule is a view of the paths to each error
site, not the model, so no class for each kind of rule is built. Its mapping of each kind to a JSON Schema keyword is
kept, for writing the rules view. See [The explorer's core chooses a POST endpoint's body from the paths to its error
sites, and a rule is a view written beside them, not the
model](decisions/0130-the-explorers-core-chooses-a-post-endpoints-body-from-the-paths-to-its-error-sites-and-a-rule-is-a-view-written-beside-them-not-the-model.md).

The draft plan for restructuring how the explorer's model of a [create](../GLOSSARY.md#create) treats each kind of
rule, for the maintainers who change it. A rule's kind is its keyword, such as `enum` or `maxLength`. What each keyword
means is spread across about 20 classes today, each with its own `if` on the keyword. This plan puts each keyword's
meaning in one class, writes each create's rules as a JSON Schema, and sets out the steps.

It builds on [the explorer simplification plan](explorer-simplification-plan.md), whose steps 2 to 5 built the model
this plan restructures, and on [the explorer plan](explorer-plan.md#how-a-fields-value-is-chosen).

## Where each keyword's meaning is today

A rule is `Rule` in `constraints`' `explore/rules` package: a path, a keyword string, values, evidence, where, and an
optional `onlyWhen` condition. Every class below tests the keyword string.

| Class | Module | What it decides by keyword |
|---|---|---|
| `Meets` | constraints | Whether a body meets a rule: `required`, `sameAs`, `enum`, the four bounds, `type` |
| `MeetsAll` | constraints | Whether a value meets every deciding rule: `examples`, `required`, `notTaken`, `references` always met; `not`, `pattern`; the rest through `Meets` |
| `Candidates`, `CreateRequestRules.candidates` | constraints | The values to offer: `sameAs` first, else `enum`, `examples`, less `not` |
| `Rule.limitsOf` | constraints | Which keywords are limits: all but the seven in `NOT_LIMITS` |
| `Combined` | constraints | Rules of equal rank as one: `enum` intersected, `examples` and `not` joined, bounds the tightest |
| `MeetBoth` | constraints | Whether every stating source can be met at once: `enum` sharing a value, bounds |
| `Stricter` | constraints | The stricter of two rules, and a value only the looser takes: `enum`, bounds, `type` |
| `Conflicts` | constraints | Which keywords are compared across sources (not `required`, `examples`); `enum` sets that are one set seen in parts |
| `Required` | constraints | A `required` from a firm source that the API document doesn't hold |
| `RuleIndex` | constraints | Keys each rule by its keyword string; no meaning of its own |
| `RulesShown` | constraints | A `notTaken` rule shown as unmet |
| `ComparedPaths`, `SameAs` | constraints | Readers: `pattern`, `enum` or `examples`, `sameAs` |
| `PathRules` | constraints | Reader: a branch's operator to `minimum`, `maximum`, `enum`, `required`, `notTaken` |
| `ReadRules`, `StartingRules` | constraints | Readers: `Declared`'s limits by key, `required`, `enum`, `examples`, `notTaken` |
| `ConstraintLimits`, `CheckClauses`, `Relation`, `TopComparisons` | constraints | Readers: annotations, `CHECK` clauses and validators' comparisons to limit keys |
| `TypeRules` | api-explorer | `type` and `format` from a message, and the plain value each type is sent |
| `MessageRules`, `SentValueRules`, `TriedRules`, `LeftOut` | api-explorer | Readers: `enum`, `maxLength`, `minimum`, `references`, `required`, `notTaken` |
| `FieldValues` | api-explorer | Whether firm evidence holds a value: `enum`, `examples` |
| `AllowedValues`, `CheckedRequired` | api-explorer | A value fitted to `Declared`'s bounds, lengths and pattern |
| `HeldRule` | api-explorer | Reads a rules line back: a `notTaken` rule isn't broken |

Two kinds of use stand out:

1. **Meaning.** `Meets`, `MeetsAll`, `Candidates`, `Combined`, `MeetBoth`, `Stricter`, `Conflicts`, `Required`,
   `TypeRules`, `AllowedValues` and `HeldRule` each hold part of what a keyword means.
2. **Words.** The readers only write a keyword string. A rule with a misspelt keyword is read by no class, and no test fails.

## The design

### One interface, one class for each family of keywords

The kinds go in a new package, `explore/rules/kinds`. A kind sees a rule only through a small interface, `Held`, so the
package imports no class from `rules` and the two packages form no cycle. `Rule` implements `Held`. A field's path and a
request's values are the types `FieldPath` and `RequestValues`, in `explore/request`, below both packages.

```java
public interface Held {
    FieldPath getFieldPath();
    List<String> getValues();
    int firmness();                                // the source's firmness, 0 firmest
}

public interface Kind {
    String keyword();
    default Verdict verdict(Held rule, RequestValues values) { return Verdict.UNKNOWN; }
    default boolean isMetBy(Held rule, RequestValues values) { return verdict(rule, values) != Verdict.BREAKS; }
    default boolean isLimit() { return false; }
    default boolean isComparedAcrossSources() { return true; }
    default Combination combination(List<? extends Held> sameRank) { return Combination.first(sameRank); }
    default boolean canMeetAll(List<? extends Held> stating) { return false; }
    default Order order(Held one, Held other) { return Order.byRank(one, other); }
    default void offered(Held rule, Offer offer) { }
    default Optional<String> plainValue(Held rule) { return Optional.empty(); }
    void written(Held rule, SchemaPart part);
}
```

- `verdict` is today's `Meets.of`, used to settle a [conflict](explorer-simplification-plan.md#conflicts). `isMetBy`
  is today's `MeetsAll.meets`. The two differ for `not` and `pattern`, so both stay. Making them one is a separate,
  tested change.
- `Combination` holds which rule to keep and its values. `Order` holds the stricter, the looser and the value only the
  looser takes. `CreateRequestRules` turns each into a `Rule` or a `Conflict`, so a kind builds no `Rule` itself.
- `Offer` collects a field's values to try: an exact value (`sameAs`), a [closed set](../GLOSSARY.md#closed-set),
  values to try, values refused. `Candidates` reads the `Offer`, with its rules for the value held and the next value.

| Class | Keywords | Overrides |
|---|---|---|
| `Bound` | `minimum`, `maximum`, `exclusiveMinimum`, `exclusiveMaximum`, `minLength`, `maxLength`, `minItems`, `maxItems` | `verdict`, `isLimit`, `combination` (tightest), `canMeetAll`, `order` (higher lower bound, text of the looser length) |
| `ClosedSet` | `enum` | `verdict`, `combination` (intersected), `canMeetAll`, `order` (set inside the other), `offered` |
| `Refused` | `not` | `isMetBy`, `combination` (joined), `offered` |
| `Examples` | `examples` | `combination` (joined), `isComparedAcrossSources` false, `offered` |
| `Typed` | `type` | `verdict`, `order` (number over text, `x`), `plainValue`, `isLimit` |
| `Format` | `format` | `plainValue`, `isLimit` |
| `Matching` | `pattern` | `isMetBy`, `isLimit` |
| `Required` | `required` | `verdict`, `isComparedAcrossSources` false, and the check now in `Required.unheld` |
| `NotTaken` | `notTaken` | shown unmet in a rules line |
| `References` | `references` | none: the row's id is chosen apart |
| `SameAs` | `sameAs` | `verdict`, `offered` (the other field's value) |
| `Other` | any keyword not listed | none |

### Interface or enum

| | Interface and classes | Enum with a body for each constant |
|---|---|---|
| Java 8 | Yes, with default methods | Yes |
| File length | Each class short | Every keyword in one file, well past 150 lines |
| A new keyword | A new class; the other classes stay as they are | A new constant in the one file |
| Finding a kind by its keyword | Needs a registry | `valueOf`-style lookup built in |
| Behaviour shared by a family | One class with a field, such as `Bound.lower(LENGTH)` | Repeated, or a helper beside it |

**Recommended: both, each for its strength.** The classes hold the behaviour. An enum, `RuleKind`, is the registry: each
constant holds its keyword and its kind, such as `MIN_LENGTH("minLength", Bound.lower(Measure.LENGTH))`.
`RuleKind.of("minLength")` finds it, and an unknown keyword finds `Other`. The package holds about 18 classes, under the
limit of 20.

`Rule` keeps its `keyword` string, so `RuleIndex`, the rules line and every test's `Rule.builder().keyword(...)` stay as
they are. It gains one method:

```java
public Kind kind() { return RuleKind.of(keyword).kind(); }   // a lookup in a map built once
```

### How the model uses a kind

| Today | After |
|---|---|
| `Meets.of(rule, body)` | `rule.kind().verdict(rule, body)` |
| `MeetsAll.meets`'s three `if`s | `rule.kind().isMetBy(rule, body)` |
| `Combined.of(rules)` | `first.kind().combination(rules)`, applied by `CreateRequestRules` |
| `MeetBoth.canMeetAll` | `first.kind().canMeetAll(stating)` |
| `Stricter.of(one, other)` | `one.kind().order(one, other)`, made a `Conflict` by `Conflicts` |
| `NOT_LIMITS.contains(keyword)` | `!rule.kind().isLimit()` |
| `CreateRequestRules.candidates`' three `decided` calls | each deciding rule's `kind().offered(rule, offer)`, then `Candidates` |

What stays outside the kinds:

- **Evidence.** The ranking is the model's, the same for every kind: `CreateRequestRules.firmest` filters refuted rules and
  rules whose `onlyWhen` the body doesn't meet, `MeetBoth` keeps the firmest rank. A kind sees `rank()` only to break a tie
  in `order`.
- **`when`.** The model filters by `Rule.holdsFor(body)` before a kind sees the rules, as now. `Conflicts` still leaves
  a rule under a condition out. The schema writer reads `when` itself (see below).
- **`where`.** Only shown and written. No kind reads it.

### How the value source and the readers use it

- **The value source.** `FieldValues` and `TakenValues` keep their methods. `FieldValues.isKnownByTheCode` reads
  `RuleKind.ENUM` and `RuleKind.EXAMPLES` rather than strings. `AllowedValues.fitted` moves onto `Bound.fitted(rule, value)`
  and `Matching`, in a later step, once `Declared`'s limit map is read as rules.
- **The readers.** `ReadRules`, `ComparedPaths`, `SameAs`, `PathRules` (and through it `FrameRules`), `TypeRules`,
  `MessageRules`, `SentValueRules` and `TriedRules` write rules through the builder below. `ReadRules.declared` maps each
  of `Declared`'s limit keys with `RuleKind.of(key)`. `ConstraintLimits` and `CheckClauses` write `Declared`'s keys with
  `RuleKind.MINIMUM.keyword()` and the like.
- **The rules line.** `RulesShown` and `HeldRule` read `NotTaken`'s behaviour through `RuleKind.of`, so the writer and the
  reader of `explore-sources.jsonl` agree.

## Each create's rules as a JSON Schema

### The mapping

The model writes the rules that decide each field, as `CreateRequestRules.deciding` returns them, as one JSON Schema
(2020-12) for the create's body. A path such as `order.allocationRule` becomes nested `properties`. A list's items
become `items`, which the writer reads from the field's type.

| Rule | JSON Schema |
|---|---|
| `type`, `format`, `enum`, `examples`, `pattern`, the bounds | The keyword of the same name, on the field |
| `not` | `"not": {"enum": [...]}` on the field |
| `required` | The field's name in its parent's `required` |
| `notTaken` | `false` as the field's schema: `"properties": {"staffId": false}` |
| `references` | `"x-references": "m_group.id"`, an annotation |
| `sameAs` | `"x-sameAs": "/password"`, a keyword of our own (see below) |
| `required` when another field is sent | `"dependentRequired": {"clientId": ["repeatPassword"]}` |
| `notTaken` when another field is sent | `"dependentSchemas": {"clientId": {"not": {"required": ["staffId"]}}}` |
| Any rule when another field holds certain values | `allOf` of `if` / `then`, as below |
| At least one of two fields | `"anyOf": [{"required": ["a"]}, {"required": ["b"]}]`, from `required` on `b` when `a` is not sent, as the model now holds it |

Each rule's evidence and where go beside its keyword as annotations, `x-evidence` and `x-where`. JSON Schema
2020-12 collects an unknown keyword as an annotation, and the `x-` prefix is OpenAPI's for its extensions, which the
explorer already reads. A field with two deciding rules of one keyword, such as bounds from two sources, writes each
in its own `allOf` entry, so each keeps its annotations.

```json
{
  "$schema": "https://json-schema.org/draft/2020-12/schema",
  "type": "object",
  "required": ["password"],
  "properties": {
    "password": {"minLength": 8, "x-evidence": "BYTECODE", "x-where": "UserService.create"},
    "status": {"enum": ["ACTIVE", "PENDING"], "x-evidence": "COMPARISON", "x-where": "req-12"},
    "staffId": false
  },
  "dependentRequired": {"clientId": ["repeatPassword"]},
  "allOf": [
    {"if": {"required": ["rateType"], "properties": {"rateType": {"enum": ["2"]}}},
     "then": {"properties": {"rate": {"minimum": 1, "x-evidence": "BYTECODE"}}}},
    {"if": {"required": ["clientId"]},
     "then": {"properties": {"repeatPassword": {"x-sameAs": "/password"}}}}
  ]
}
```

- **`sameAs`.** `$data` was a proposal for an earlier draft and isn't in 2020-12; only some validators read it. The
  schema writes `x-sameAs`, a JSON Pointer to the other field, and a meta-schema of our own declares it in a
  `$vocabulary`. A validator that doesn't know the vocabulary treats `x-sameAs` as an annotation and passes the body.
- **Values are text.** A body is chosen as `Map<String, String>`. The writer writes a bound as a number and an `enum`'s
  values in the field's `type`, and a body is typed the same way before it is checked.

### Where it is written

- A new line in `explore-sources.jsonl`, `"line": "schema"`, after each create's last try: the create, its last
  request id, and the schema as the model held it then. The `rules` line for each try stays: it holds every rule
  with `met`, which a schema can't show.
- `schema/airgap-explore-sources.schema.json` gains the `schema` line's definition, and a new
  `schema/airgap-explore-rules-vocabulary.schema.json` defines `x-evidence`, `x-where`, `x-references` and `x-sameAs`.
- The schema deficiency tests the simplification plan's step 5 plans can read a create's conflicts beside it.

### A validator as a second opinion in tests

The build already uses networknt's json-schema-validator 3.0.9, in the agent's `ReportSchema` test and in the repo
checks' `YamlSchemaChecker`. The 3.x line is built on Jackson 3, which needs Java 17. `constraints` compiles its main
code with `--release 8`, but its tests compile and run on the build's JDK, so the validator is a test dependency
only.

The second opinion is a test in `constraints`:

```java
@ParameterizedTest
@MethodSource("meetsAllCases")
void theValidatorAgreesWithMeetsAll(final List<Rule> rules, final RequestValues body) {
    final JsonNode schema = RulesSchema.of(model(rules), body.paths());
    assertEquals(MeetsAll.meets(...), Validated.field(schema, path, typed(body)).isValid());
}
```

It covers the keywords JSON Schema defines. Three differences are expected and listed in the test, each a case:

1. `MeetsAll` takes a pattern Java can't compile; the validator reports it.
2. `MeetsAll` holds `required` and `notTaken` as about the field, not its value, so a body-level case checks them.
3. `x-sameAs` passes unless the test registers the keyword with the validator, which networknt supports for a
   project's own keywords. Whether 3.0.9's interface for that is simple enough is the first thing to try.

## A DSL for rules

| | A Java builder | A textual DSL |
|---|---|---|
| Typed, found by the IDE | Yes | No: a parser of its own, and errors at run time |
| The repo's rule "Java only, another language built with a DSL" | Meets it | Adds a language, kept as strings in tests |
| For people reading a run | No | The JSON Schema above already serves them |

**Recommended: a Java builder, `RuleOf`, in `rules`.** It uses the JSON Schema words, except `enum` and `not`, which
Java reserves: `closedSet` and `refused` stand in for them. Each method holds at most three parameters.

```java
Rule rule = RuleOf.field("repeatPassword")
        .sameAs("password")
        .when(Condition.sent("clientId"))
        .from(Evidence.BYTECODE, "UserService.create");

Rule bound = RuleOf.field("name").maxLength(50).from(Evidence.DATABASE_SCHEMA, "m_client.name");
```

- `field(path)` returns a `FieldRule` with a method for each kind: `closedSet(values)`, `refused(values)`,
  `examples(values)`, `minimum(text)`, `maximum(text)`, `minLength(int)`, `maxLength(int)`, `pattern(text)`,
  `type(text)`, `format(text)`, `required()`, `notTaken()`, `references(table, column)`, `sameAs(path)`.
- Each returns a `Drafted`, with `when(condition)` and `from(evidence, where)`, which builds the `Rule`.
- Readers that read a keyword at run time, such as `ReadRules.declared` from a limit key, keep
  `Rule.builder().keyword(RuleKind.of(key).keyword())`.
- New tests use the builder. Existing tests keep `Rule.builder()`.

## The steps

Each step is one commit, small enough to review alone, and keeps every existing test as it is. Each runs
`./gradlew check -Pquick` and, for the explorer, `SmallLendingEndpointsTest`. These steps are step 18 of
[the explorer plan](explorer-plan.md#step-18-one-ruleset-with-a-class-for-each-kind-of-rule):
they come after the outcomes, the ties by place and the rows made with SQL, and before any new kind of rule is added.
That step also makes each create's ruleset one that is built before the first try and never changed.

| Step | What changes | What proves it |
|---|---|---|
| 1. The registry (done) | `Held`, `Kind` with its defaults, `RuleKind` with every keyword mapped to `Other`; `Rule` implements `Held` and gains `kind()`. The model doesn't call them yet | `KindsTest`: each keyword in the rules line's schema description and each string literal the readers write has a constant |
| 2. Bounds (done) | `Bound` holds what `Meets.within`, `Combined.tightest`, `MeetBoth`'s bounds and `Stricter.bounds` decide; those methods call it | `CreateRulesTest`, `ConflictsTest`, `MeetsAllTest`, which reach those classes; a new `BoundTest` |
| 3. Closed sets (done) | `ClosedSet`, the same way, with `Conflicts.partOfTheSameSet` | As above; `ClosedSetTest` |
| 4. Values to try and refused | `Examples`, `Refused`, `Offer`; `Candidates` reads the `Offer` | `CandidatesTest`, `CreateRulesTest`, `FieldValuesTest` |
| 5. Types (done, but for `TypeRules.plainOf`) | `Typed`, `Format`; `TypeRules.plainOf` moves onto them | `TypeRulesTest`, `ConflictsTest` |
| 6. Patterns (done) | `Matching` | `MeetsAllTest` |
| 7. Rules about the field (in part: the `Required` kind; `Rule.limitsOf` and `Conflicts` read `isLimit` and `isComparedAcrossSources`) | `Required` (with `Required.unheld`), `NotTaken`, `References`; `Rule.limitsOf`, `RulesShown` and `HeldRule` read `isLimit` and the kind | `ConflictsTest`, `RulesShownTest`, the mismatches tests |
| 8. `sameAs` (the kind done; `parsedWith` still judged in `MeetsAll`) | `SameAs` kind; `CreateRequestRules.candidates` reads `Offer.exact` | `SameAsTest`, `CreateRulesTest` |
| 9. The builder (in part: `Rule`'s builder takes `kind(Kinds)`, `Rule.is(Kinds)` asks a rule's kind, and no reader writes a keyword as a literal; the readers' other literals, such as `getLimits().get("format")`, remain) | `RuleOf`; the readers write through it or through `RuleKind` | Each reader's tests; `KindsTest` now finds no keyword literal outside `RuleKind` |
| 10. Old classes go (done, but for `Required`, which finds the conflicts of its own kind) | `Meets` folds into `MeetsAll`, `Combined` and `MeetBoth` into `EffectiveRule`, `Stricter` into `Conflicts`. They have no tests of their own | The tests above, unchanged |
| 11. The schema | `RulesSchema` writes the `schema` line; the two schema files; the second-opinion test | `RulesSchemaTest` per row of the mapping table; the second-opinion test; the repo checks validate the new line against its schema |

Until step 10, each old class stays and calls the kind, so the tests that reach it run unchanged against the new code.

The rules still missing, listed in [the explorer plan](explorer-plan.md#4-the-rules-still-missing), bring new kinds:
a date no later than today, and a value that depends on other fields' values. Each is added as a class once step 9
is done, not as a keyword string before it.

## Risks

| Risk | What guards against it |
|---|---|
| A kind decides a little differently from the `if` it replaces, as `Meets` and `MeetsAll` do for `pattern` | Steps 2 to 8 change no test; `verdict` and `isMetBy` stay apart |
| `MeetsAll` runs for each candidate of each field on each try, so a slow `kind()` slows every create | `RuleKind.of` is one lookup in a map built once; a field could cache it later if a recording shows the need |
| A cycle between `rules` and `rules/kinds` | Kinds see only `Held` and return `Combination` and `Order` |
| A misspelt keyword string leaves a rule unread | `KindsTest` from step 1; the builder from step 9 |
| The schema shows a body passing that the application refuses | The schema holds only what the model decides; the `rules` lines and the conflicts stay the record of the rest |
| The work in progress on the same classes | Start after it is committed; each step touches one kind's code |

## Where it overlaps the other plans

- **[The simplification plan](explorer-simplification-plan.md#one-model-for-each-create).** Its model, its ranking and
  its conflicts are unchanged. This plan restructures how a keyword behaves inside that model. Its step 8 needs "a rule
  for fields that can't be sent together": that is `notTaken` under `when`, written as `dependentSchemas`. Its step 9
  moves what isn't a field's rule out of `constraints`; the `kinds` package is part of what stays.
- **[The explorer plan](explorer-plan.md#combining-the-constraints).** Its tables of combining the constraints and of
  [rules across fields](explorer-plan.md#rules-across-fields) are what `combination`, `canMeetAll` and `when` carry out.
  Its one maker of values is `FieldValues`, which keeps its methods here.
- **[The plan for rules only the code holds](code-only-validations-plan.md).** Its one model of a rule is `Rule`,
  unchanged. Its generated test for each rule the API document doesn't state can compare the create's schema with the
  document's.

## Open questions

- Whether `verdict` and `isMetBy` can become one once every kind has its own tests.
- Whether the schema line is written once per create or once per try.
- Whether the API document's own schema for the create should be written beside the model's, for a reader to compare.
