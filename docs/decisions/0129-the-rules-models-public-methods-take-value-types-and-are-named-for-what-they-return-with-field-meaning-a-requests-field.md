---
status: accepted
decision-makers: Airgap maintainers
group: How it works
---

# The rules model's public methods take value types and are named for what they return, with "field" meaning a request's field

## Context and Problem Statement

The model of a create's rules, `CreateRules`, is what the rest of the explorer asks about a field's values. Its public
methods were hard to read:

* almost every one took `String path` and `Map<String, String> body`, so the reader had to know what the path was to
  and what the body belonged to;
* a kind of rule could be passed as a `String` keyword or as the enum `Kinds`, and the enum sat beside an interface
  `Kind`;
* names were past participles or metaphors: `decided`, `deciding`, `judged`, `combined`, `ordered`, `holdsFor`;
* `judged` returned `Optional<Boolean>`, where empty meant the rule couldn't check the value;
* `limitsByPath` handed out a field's limits as text, one more form of a rule beside `Rule`;
* "field" meant both a field of a request and a field of a Java class, which the explorer reads from bytecode.

## Considered Options

* **Qualified parameter names** (`fieldPath`, `chosenBody`)
  Nothing new to write, but each name only explains the type beside it, and every caller still passes bare strings
  and maps.
* **Value types for the path and the values**
  Signatures explain themselves, parameter names stay short, and the helpers that work on a path as a string go.
  Each caller converts once, where it reads a path or a body.
* **"Property" for a request's field**, as JSON Schema and OpenAPI say
  Never confused with a Java field, but the glossary, the docs, the sources log and its schema all say "field", and
  applications' own messages mostly do too.

## Decision Outcome

Chosen in conversation by the maintainers: value types, with "field" kept.

* **Types.** `FieldPath` is a field's whole path in a create request, such as `charges[0].chargeId`, and gives its last
  part. `RequestValues` is one create request's values by field path, both while values are chosen for a try and for
  a past success's body.
* **"Field"** means a field of a request. A field of a Java class is always written "Java field", in names
  (`JavaField`) and in text.
* **Kinds.** Public methods take only the enum, renamed `RuleKind`; the keyword text is used only when reading JSON
  and writing the log. What each kind does is package-private, reached through `RuleKind`.
* **Names.** A method that changes something is a verb (`add`). One that returns something is named for what it returns
  (`effectiveRule`, `candidates`, `conflicts`). One that returns yes or no starts with `is`, `has` or `can`. No past
  participles and no metaphor verbs.
* **Checking a value** returns `Verdict`: `MEETS`, `BREAKS` or `UNKNOWN`, from `verdict(rule, values)`.
* **The model**, renamed `CreateRequestRules`, has these public methods and no others: `add(Collection<Rule>)`,
  `version()`, `candidates(FieldPath, RequestValues)`, `effectiveRule(FieldPath, RuleKind, RequestValues)`,
  `effectiveRules(FieldPath, RequestValues)` and `conflicts(List<RequestValues> successes)`. `candidatesByPath` and
  `limitsByPath` go: a caller asks for each of its fields.
* **A rule's parts** are `fieldPath`, `kind`, `values`, `source`, `readAt` (the place in the code or SQL it was read
  from) and `onlyWhen` (a condition on other fields' values). `Evidence` becomes `RuleSource`, `rank()` becomes
  `firmness()` and `holdsFor` becomes `appliesTo`.
* **Packages.** `rules` holds the public types and the internals they call, the smaller kinds merged to keep within 20
  classes; the readers move to `rules.reading`.

### Consequences

* Good: a signature says what it takes; the model hands out only `Rule`s, candidate values and verdicts; one public
  name for a kind instead of two.
* Good: the rename removes the last place a field's limits leave the model as text.
* Bad: a rename across the constraints and api-explorer modules and their tests, done in one pass, and the plans that
  name the old classes updated with it.
* The explorer's other public classes are reviewed later, under the same rules.

## More Information

* Builds on: [Each create's rules are one ruleset, found before the first try and never changed, kept apart from the values to try and from what the tries showed](0128-each-creates-rules-are-one-ruleset-found-before-the-first-try-and-never-changed-kept-apart-from-the-values-to-try-and-from-what-the-tries-showed.md)
* The rules model: [the plan for one class for each kind of rule](../explorer-rules-model-plan.md)
