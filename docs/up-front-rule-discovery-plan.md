# Finding a create's rules before its first try: the plan

**Superseded** by [the explorer's new core plan](explorer-core-plan.md), which reads the paths to each error site and
solves the body from them inside the running application, rather than turning the paths into rules. Its spike's
findings are in the core plan's "What the spikes found". See [The explorer's core chooses a POST endpoint's body from
the paths to its error sites, and a rule is a view written beside them, not the
model](decisions/0130-the-explorers-core-chooses-a-post-endpoints-body-from-the-paths-to-its-error-sites-and-a-rule-is-a-view-written-beside-them-not-the-model.md).

The draft plan for how the explorer finds, from an application's bytecode, the rules a POST endpoint's body must
meet, before its first try or straight after it, and chooses the whole body from them. Its goal is a plan for each
create that is settled up front: the first try's values come from the rules found, a failure that still happens is
traced to the rule it broke, and the body isn't halved to find out which field a failure is about.

It replaces [Reading before the first failure](code-only-validations-plan.md#reading-before-the-first-failure) in
[the plan for rules only the code holds](code-only-validations-plan.md), and keeps that plan's kinds, its
[one model of a rule](code-only-validations-plan.md#one-model-of-a-rule) and its generated tests. It follows
[the ranking of evidence](decisions/0120-the-bytecode-the-sql-a-request-ran-and-the-database-schema-rank-together-as-a-fields-firmest-evidence-and-the-api-documents-schema-ranks-below-them.md):
the bytecode, the SQL a request ran and the database schema together first, the API document below them, messages
last. It builds on [the explorer plan](explorer-plan.md) and [the simplification plan](explorer-simplification-plan.md).

## Why

The readers in [constraints](../airgap-test-bench/constraints/README.md) each read one form of check: a branch that
jumps over a throw in the throwing method (`GuardReader`), a builder's chain (`ValidatorMethod`), an enum's
`valueOf` (`EnumReads`), text compared with constants (`TextComparisons`). Each misses the same rule written another
way, and most start from an exception's frames, so a rule is read only after a try fails on it. Each new form found
in a real application has meant one more reader.

The last drive of the trial application left 30 creates with no 2xx. The loan create alone shows the cost:

| What happened | Tries spent | The rule the code holds |
|---|---|---|
| The type sent changed from the document's example, which passed, to the enum's sentinel constant, then left out, then a fresh text. Every later response held "must be between 1 and 4" | All the later rounds | A name looked up in an enum by a loop over its constants, whose number must be from 1 to 4 |
| Six fields the API document lists, sent in every round, each blocked as unsupported | 5 a round | Each key of the body must be in a constant set of 76 names |
| "requires a locale", "requires a dateFormat" | 2 a round | A number read with a locale needs `locale`; a date needs `dateFormat` and `locale` |
| A charge and the loan in different currencies; a linked savings account not active | Several | A rule across rows, and a row's state |

Elsewhere: a loan product's body halved from 236 fields to 8 after a 403, its halves failing for want of `locale`; a
savings account's product changed to one that doesn't exist after a failure about a client and a group; a standing
instruction's locale cycled through four values while its dates stayed in English month names; a working capital
product's rate tried 60 times against a minimum held by another field.

Each of these rules is in the bytecode, in a form a general analysis reads, as the spike below shows.

## Words used here

| Term | What it means here |
|---|---|
| Error site | An instruction that ends a request in an error: a `throw`, the making of an object of the type the application's error list holds, or an add to a collection whose emptiness decides a later throw |
| Control dependence | Instruction B depends on branch A when one side of A always leads to B and the other side can avoid it. The conditions an error site depends on are the conditions under which the request fails there |
| Post-dominator | Instruction B post-dominates A when every path from A to the method's end passes B. Control dependence is computed from post-dominators |
| Summary | What one method does, read once and reused at every call: its error sites with their conditions, the value it returns, whether it returns `this`, and the fields it stores its parameters in |
| Operand | A value a condition tests, as the analysis sees it: a body field, whether a field is present, each key of the body, a constant, a row read by a body field, a setting, or a call on one of these |
| Body read | A call that reads a field of the request by its name: a JSON library's read by name, a map parsed from the body, or a getter of the class the body is bound to |
| Methods entered | The application's methods a request entered, recorded by the agent for each request |

## The spike

A throwaway program, kept outside the repo, read the trial application's class files with ASM and nothing else:
about 400 lines on `Analyzer`, `SourceInterpreter` and `MethodNode`. For each method it builds the control-flow
graph, the post-dominators and, for each error site, the conditions it depends on, as a disjunction of conjunctions.
At a call into the application's own classes it reuses the callee's summary, putting the caller's arguments in place
of the callee's parameters and resolving `this.field` back along the receiver chain through the callee summaries of
methods that store a parameter in a field and return `this`. A lambda's body is read where the lambda is created, its
captured values bound to the body's parameters. Operands are followed back to the reads of the request by name:
`JsonObject.get` and `has` of one JSON library, and the equivalents of another.

### What it found

| Run | Classes indexed | Methods read | Error paths | Time |
|---|---|---|---|---|
| From the loan validator's create method, every call followed 7 deep | 11,256 | 556 | 874 | 13 s |
| From the loan service's create method, following only classes the comparisons record shows ran, plus two calls beyond | 11,256 | 1,095 | 1,106 | 1.6 s |
| From the loan service's create method, every call followed | 11,256 | | | Stopped after 3 minutes |
| From the working capital product validator's create method | 11,256 | 219 | 495 | 0.1 s |

From the service run, 92 body fields have at least one rule, in 507 distinct pairs of an error site and the fields
its conditions test; 47 paths test no body field (settings and row reads alone).

Against the loan create's failures in the drive:

| Failure in the drive | Found up front | What came out |
|---|---|---|
| Type "must be between 1 and 4" | Yes | The error with parameter `loanType` when `fromName(body.loanType).value < 1` or `> 4`. Run in a JVM of its own, the lookup of each of the enum's names: `invalid` 0 fails, `individual`, `group`, `jlg`, `glim` 1 to 4 pass, a fresh text 0 fails. The sentinel the explorer sent is ruled out |
| Six fields unsupported | Yes, after one change | First missed: the check adds to a list, and a later `isEmpty` decides the throw, so control dependence alone links the throw to nothing. With an add to such a list counted as an error site: "each key of the body must be in the validator's constant set". The set's 76 names read from the static initializer; the six fields are not among them |
| A field unsupported on another command of the same path | Not on this entry | `fixedEmiAmount` is in this validator's set. It was blocked on the schedule calculation command, a different entry. The methods entered by that request choose the entry |
| `loanTermFrequency` requires a locale; a date requires `dateFormat` | Yes | The missing-locale error when the field is present and `localeFromString(body.locale)` is null: a pair |
| `productId` mandatory; client or group mandatory | Yes | `body.productId == null`; `clientId` required when the type is individual: a rule across fields |
| A product, client, group, charge or savings account not found | Yes, as a row read | A lookup by the body field that throws when empty. The condition sits in a lambda passed to `orElseThrow`, so the spike lost the link to the lookup; the SQL record holds it anyway |
| Linked savings account not active; not the same client | Yes | `row(linkAccountId).isNotActive()`; `body.clientId.equals(row(linkAccountId).clientId())`: a row's state and a rule across rows |
| A charge and the loan in different currencies | Yes | `row(productId).hasCurrencyCodeOf(row(charges[].chargeId).currencyCode)`: a rule across rows |
| A charge not active | Yes | The charge row's state |
| A percentage less than the minimum | Yes | `body.fixedPrincipalPercentagePerInstallment` from 1 to 100, with a locale |
| A repayment day of month only for semi-monthly repayments | Yes | The error when the day is present and `repaymentFrequencyType` isn't the semi-monthly constant's value |
| A strategy not one of the values; only for one schedule type | Partly | The check and its field are found; the values are an array the caller builds from an enum, which needs the evaluation step |
| A charge's `chargeId` mandatory | Yes, but flattened | Read as `body.chargeId`: the spike kept the name and lost which object it was read from, an item of `charges` |
| Down payment not enabled for the product (403) | Not on this entry | The schedule calculation command's validator, as for `fixedEmiAmount` |
| Server errors | Not read | Out of scope here; see [server errors](explorer-plan.md#server-errors) |

On the working capital product, the rule the explorer tried 60 times came out whole: the error on
`periodPaymentRate` when `isLessThan(body.periodPaymentRate, body.minPeriodPaymentRate)`, and its pair on the maximum.
A rule between two fields, settled by sending the rate equal to the minimum.

### What didn't work, or not yet

- **Following every call from a service does not end.** The create's service reaches the schedule calculation, the
  assemblers and the persistence layer. The walk has to be bounded by what ran.
- **The comparisons record is a poor record of what ran.** It lists a method only when it compared something. The
  loan validator's create method compared nothing the probes record, so filtering by method cut the whole
  validator off; filtering by class worked. A record of the methods entered is needed.
- **Paths multiply.** Every check after a throw depends on the throw's branch not being taken, so every later path
  carries every earlier check's condition. Keeping three paths for each site, and dropping a conjunction that holds
  both `x == null` and `x != null`, kept it to about 1,100. The conditions that only say "an earlier check passed"
  belong to the earlier rules and should be dropped from a later rule.
- **Some values need more than substitution.** A builder field set to a constant by a call such as `ignoreIfNull()`
  stays unresolved; a varargs array built from a stream of an enum's names is an opaque value.
- **A persistence library's woven methods** add error sites of their own (an unfetched attribute). The spike
  skipped methods by the weaver's name prefixes.
- **The trial drive's records can't be joined by request.** In `explore.jsonl` 2,064 of 3,268 lines hold the same
  request id, and the agent's request ids start again from 1 at each run of the application, 412 times in the
  comparisons record. Tracing a failure needs each request's records under one id unique in the drive.

The spike supports the direction: the rules come from one general analysis, not from a reader for each form. Its
recall on the loan create was high where the right entry was used; the misses were the entry (fixed by the methods
entered), accumulated errors (fixed by one more kind of error site), and values only the code can compute (fixed by
evaluating candidates).

## Approaches compared

| Approach | What it produces | Why or why not here |
|---|---|---|
| Path conditions to error responses by static symbolic execution, as Respector does with Soot | Rules with their conditions before any request; reported 96% precision, 50% recall, the misses in libraries and dynamic dispatch | The approach taken, in a lighter form: control dependence and summaries in ASM, the repo's existing library, in place of Soot's whole-program analysis. The misses it reports are what the methods entered and reading libraries' own bytecode close |
| Concolic execution, as JDart or Symbolic PathFinder do | Exact path conditions for one run | Runs inside Java PathFinder, its own JVM, which can't host a Spring application with a database and a servlet container, and needs a constraint solver, most of them native. Not workable on a company machine |
| Dynamic taint tracking, as Phosphor does | Which input bytes reach each comparison | Needs an instrumented copy of the JDK's classes. The agent's comparisons record and the agent's record of the name each JSON read was asked for already tie most values to fields |
| Comparison feedback, as Jazzer's CmpLog and EvoMaster's heuristics do | The operands of each comparison a run compared, sent as the next values | Built already: the comparisons record. It is kept, as confirmation and for tracing, but it shows a rule only once a try reaches it, one check at a time |
| Calling the validator again inside the application, with changed bodies | A fast test of each candidate on the real code | Needs the bean, its thread's tenant and transaction context, and side-effect-free checks. Kept as a later option for operands the separate JVM can't evaluate |
| The application's own tests and their fixture bodies | Bodies that pass, written by the project | A source of examples, ranked with the document's; it shows values, not rules. Worth a plan of its own |
| An SMT solver such as Z3 | Values for any conjunction of conditions | Native libraries, not assumed on a company machine. The conditions found are almost all on one field against constants, or two fields against each other, which a small finite-domain search settles in Java |

**The combination recommended:**

1. Static discovery of each create's error paths by control dependence and summaries, in the explorer's JVM.
2. Bounded and completed by the methods each request entered, recorded by the agent: the entry point and every call
   static analysis can't resolve (a command bus keyed by an annotation's text, JAX-RS, a proxy) come from what ran.
3. Operands that only the code can compute, such as an enum lookup, evaluated on candidates in a JVM of its own, as
   `SeparateJvmPassingValues` does now.
4. Operands read from rows settled by the SQL record and the stand-in's rows, as the explorer does now.
5. The comparisons record kept, to confirm a rule found statically and to trace a failure to its site.

## The model of a rule

[One model of a rule](code-only-validations-plan.md#one-model-of-a-rule) and `rules.Rule` hold a field's path, a
keyword, values, evidence, where, and one condition. Rules found from error paths need three more things: a rule can
tie two fields or a field and a row, its condition can test several fields, and it holds the error site it guards.

| Part | What it holds | Example |
|---|---|---|
| Path | The field's whole path | `charges[].chargeId` |
| Keyword | `required`, `minimum`, `maximum`, `enum`, `pattern`, `format`, `dependentRequired`, `notAccepted`, `acceptedKeys`, `relation`, `rowState`, `rowRelation`, `setting` | `relation` |
| Values | The bound, the closed set, the pattern, the accepted names | `["1", "4"]` |
| Other | For a relation: the other field's path or the row's column, and the operator | `minPeriodPaymentRate`, `>=` |
| When | The conditions on other fields under which the rule holds, each a path, an operator and values | `loanType` in `individual` |
| Site | The error site, as class, method and line, and the error's code where the site holds one as a constant | `inMinMaxRange:273`, `is.not.within.expected.range` |
| Evidence | Bytecode, comparison, SQL, schema, document or message | Bytecode |
| Confirmed | Whether a request has reached the site and the comparisons record showed its condition | `false` before the first try |

A rule's identity is its site with its path. A failure is matched to a rule by that identity, not by the words of its
message.

## The pipeline

| Step | What it does | Runs in | Input | Output |
|---|---|---|---|---|
| 1. Entry | The create's entry methods: the handler from the registered routes, or the outermost application method entered by the first request | Explorer | Routes record; methods entered | Entry methods |
| 2. Summaries | Each method's summary, read once and kept on disk by the class file's hash | Explorer | Class files on the application's class path | Summaries |
| 3. Lifting | From each entry, the error paths with their conditions in terms of the entry's request | Explorer | Summaries; methods entered | Error paths |
| 4. Rules | Each error path turned into rules of the model above | Explorer | Error paths | `rules.json` for the create |
| 5. Evaluation | Operands only code can compute, and constant sets the static initializer doesn't show, evaluated on candidates | Separate JVM, under the agent | Rules with computed operands; candidates | Values that pass |
| 6. Plan | The first body chosen from the rules, rows and evaluation | Explorer | Rules; the stand-in's rows; the document | The body and, for each field, the rule its value came from |
| 7. Trace | After a failure, the site it reached, and the fields that site's conditions test | Explorer | Response; exception record; comparisons; methods entered | The rule broken |

### 1. Entry

- Spring MVC, servlets and Struts: the handler the routes record holds.
- Any framework, JAX-RS and a command bus among them: the first try's methods entered. The analysis starts at the
  outermost application method entered and follows the calls among them.
- Before any request, for a route with no handler recorded, the entry is unknown. The first try is then sent from the
  document and the database schema, and discovery runs straight after it. That is the one try a create may need
  before its plan is complete.

### 2. Summaries

For each method, read with ASM's `Analyzer` and `SourceInterpreter`:

| Part | How |
|---|---|
| Control flow | The edges `Analyzer` reports; exception edges left out |
| Post-dominators | Iterated over the instructions, with one exit node for every return and throw |
| Error sites | `athrow`; a call or constructor that makes the error element type; an add to a collection whose `isEmpty` or `size` decides a throw in the same method; a lambda returning a `Throwable` handed to a call such as `orElseThrow`, whose condition is that the call's receiver is empty |
| Conditions | For each site, the branches it depends on, followed up through the branches those depend on, as a disjunction of conjunctions; each condition the branch's operator and its two operands |
| Returned value, stores | The operand each return returns; whether it returns `this`; each field of `this` set from a parameter or a constant |

The error element type is learnt from a run, not named in code: the class of the exception a failed request met, and
the class of the items of its error list, from the agent's exception record. Before any run, every `throw` is a site.

A summary depends only on its method's bytecode, so it is cached by the class file's hash for the whole drive.

### 3. Lifting

| Case | How the callee's conditions become the caller's |
|---|---|
| A parameter | The caller's argument |
| `this.field` | Followed back along the receiver chain: a call whose summary stores the field supplies the value stored; a call returning `this` passes to its own receiver |
| A returned value | Put in place of the call when it reads the body or only `this`'s fields; else kept as a call |
| A lambda | Its body read where it is created, the captured values bound to its first parameters |
| A call to an interface | The implementing classes the request entered; else every implementing class up to three |
| An earlier check | A condition that only says an earlier site wasn't reached is dropped from the later path |
| Contradictions | A conjunction holding a condition and its opposite on the same operands is dropped |

Calls are followed into the application's classes and into its libraries' classes alike: a check in a shared JSON
helper is read as one in the application. The walk follows the methods entered, and goes two calls past the last
method entered, so checks after the point a try failed are still read. Each site keeps at most three paths.

### 4. Rules

Each error path is read from its last conditions back:

| The conditions on the error's side | The rule |
|---|---|
| A body field `== null`, or not present | `required` |
| A body field compared with a number constant | `minimum` or `maximum` |
| A body field equal to text constants, `valueOf`, a `switch`, or `contains` on a constant collection | `enum` |
| Each key of the body not in a collection | `acceptedKeys`, the collection's items |
| Field B present and field A missing, or a read of B that needs A | `dependentRequired` |
| Field B present while field A holds a value | `notAccepted` beside A |
| Two body fields compared | `relation` |
| A row read by a body field, tested on its own value | `rowState` |
| A row's value compared with a body field or another row's | `rowRelation` |
| A setting read, with no body field | `setting`, for [the switches plan](application-switches-plan.md) |
| A call on a body field the analysis can't read through | Kept with the call, for evaluation |

The conditions before the last ones, on other body fields, become the rule's `when`.

### 5. Evaluation

A condition on `f(body.x)`, where `f` is application code, is evaluated in a JVM of its own, started as
`SeparateJvmPassingValues` starts one, under the agent, with every call to another system blocked.

| What | Candidates |
|---|---|
| A lookup on an enum | Each constant's text values, read from the enum's own getters |
| A constant collection a static initializer fills from constants | Read from the initializer's bytecode, without running it |
| A collection filled in another way | The static field's items, read in the separate JVM |
| Any other call | The constants of the class called, and the values the comparisons record showed at that place |

The values that pass are kept in the rule as its `enum`; those that fail, a sentinel among them, are left out.

### 6. Plan

The first body comes from the rules alone; messages are not read:

| The rule | The value sent |
|---|---|
| `required` | The field, always |
| `enum`, `minimum`, `maximum` | A value inside them, the document's example where it is one |
| `acceptedKeys` | Only fields in the set; a field the document lists outside it is left out, and its conflict kept for the generated tests |
| `dependentRequired` | Both fields, or neither |
| `notAccepted` beside A | One of the two |
| `relation` | Chosen after the field it is relative to |
| `rowState`, `rowRelation` | A row that meets it, from the stand-in's rows; else the row's prerequisites through the API, as [the decision on prerequisites](decisions/0117-a-creates-prerequisites-are-made-through-the-applications-api-where-it-has-a-request-for-them-and-with-sql-kept-in-the-reference-data-only-where-it-has-none.md) sets out |
| A format with `dateFormat` and `locale` | The date written in that pattern and locale, so a change of locale changes the date's text with it |
| `setting` | Left to the switches plan |

The fields a rule ties together are chosen as a group: a relation's two sides, a pair, a date with its pattern and
locale. A group's values change together or not at all.

### 7. Trace

A failure is traced to the site it reached, with no field removed:

| Evidence, firmest first | What it shows |
|---|---|
| The exception record's frames | The throwing method and line: a site, or the method that throws an accumulated list |
| The response's error code and parameter name | Which of the accumulated sites, by the code's constant parts and the field |
| The comparisons record at the site's branches | Which branches went to the error side, so which condition failed |
| The methods entered | Which path the request took, so which `when` held |

The fields the failed condition tests are the fields the next try may change, and only them. A failure that matches none of the
sites is kept as untraced: the create stops for it, and the console lists it with its response. It is not searched.

## How the regressions in the drive end

| What happened | What ends it |
|---|---|
| A type changed from a passing value to the enum's sentinel after a failure about a charge | The failure traced to the charge's site, whose conditions test only the charge's fields; the type isn't changed. The sentinel fails evaluation and is not a value of the rule |
| A product changed to one that doesn't exist after "client not in group" | The site's conditions test the client's and the group's rows; the product isn't changed. A failure is matched by its site and path, so the earlier "product not found" would be seen as a regression |
| Locale cycled while dates stayed in English | The date, its pattern and the locale are one group; a locale is chosen with dates written in it |
| A rate tried 60 times against a minimum held by another field | The `relation` rule: the rate is sent equal to the minimum |
| Halves sent without `locale` | The body isn't halved. `locale` is in every body whose reads need it |

[The decision on keeping the body that got furthest](decisions/0127-a-creates-next-try-starts-from-the-body-that-got-furthest-and-a-change-that-brings-back-a-failure-an-earlier-try-got-past-is-undone.md)
stays, with a failure's identity taken from its site in place of its message's code.

## What replaces the halving

Halving is used for four questions today. Each is settled by the rules or the trace:

| Use today | Where | What replaces it |
|---|---|---|
| Which optional fields a request needs, after a 400 that leads to no correction | `BinaryChop`, started from `Corrections` | The `required` and `dependentRequired` rules, read before the first try; a 400 traced to a site whose condition is a field missing |
| Which field a 400 naming none, or a 403 from a rule in the code, is about | `CoverageChop` treating any failing status as a 400; the body halved from 236 fields to 8 | The trace: the exception's frames hold the site, and the site's conditions hold the fields |
| Which optional fields the application takes, after the first 2xx | `CoverageChop` sending the fields no try sent in groups, as [the decision on optional fields](decisions/0113-after-a-routes-first-2xx-the-explorer-sends-the-optional-fields-no-try-sent-in-groups-it-halves-on-a-400.md) sets out | One try with every optional field the rules accept, each meeting its rules; a failure traced to its site, the field it tests dropped or changed. The SQL shows each field's column as before |
| Which field is rejected only beside another | `Suspect` | `notAccepted` and `dependentRequired` rules from a site whose conditions test two fields |

### What is left for search

| Case | Why it can't be settled up front | What is done |
|---|---|---|
| A computed operand the separate JVM can't evaluate, as one needing a service or rows | Its value exists only in the running application | Its candidates sent in order, one try each, each traced. A search over one field's list, not over the body |
| A rule held in a script, a database row or a rules engine | Not in the bytecode | Read from the SQL record when it is a row; else untraced |
| A failure with no exception record and no code, as a filter's bare 403 | It can't be tied to a site | Untraced; the console lists it |
| A row's state or a setting | Not a body rule | The prerequisites and [the switches plan](application-switches-plan.md) |

The count of untraced failures is the measure of this plan: the drive's console reports it for each create.

## The halving code to retire, in order

| Order | Code | Retired once |
|---|---|---|
| 1 | `binarychop/BinaryChop` and its start in `routes/Corrections` | The plan sends every `required` and `dependentRequired` field; the small lending API's cases that a chop got past reach a 2xx on their first try |
| 2 | `binarychop/Suspect` | `notAccepted` rules are read; the pair cases reach a 2xx with one try for each pair |
| 3 | `CoverageChop`'s halving on a failure, and `FailingStatuses` | The trace names the field for a 400 and a 403 on the small lending API's cases |
| 4 | `CoverageChop` and `BinaryChops` whole; the optional groups of [the decision on optional fields](decisions/0113-after-a-routes-first-2xx-the-explorer-sends-the-optional-fields-no-try-sent-in-groups-it-halves-on-a-400.md), superseded by a new decision | One try of the accepted optional fields gives each its column on the small lending API, and a drive of the trial application loses no column found before |
| 5 | `Budget` and `Turns` counting a chop's tries | The steps above have removed every start of a chop |

## The readers it subsumes, and the order to retire them

Each reader stays until a census, run in the tests on the small lending API and on the trial application's recorded
class files, shows discovery finds every rule the reader found.

| Order | Reader | Subsumed by |
|---|---|---|
| 1 | `guards/GuardReader` | A site's conditions in the throwing method |
| 2 | `validators/Walks`, `Jumps`, `Failings`, `TopComparisons`, `Bounds`, `Relation` | Control dependence and rule reading |
| 3 | `validators/ValidatorMethod`, `CheckMethods`, `CodedChecks`, `Origins`, `Origin` | Summaries and lifting along the receiver chain |
| 4 | `nullkeys/EnumReads`, `TextComparisons`; `referencedata/LookupsAlong` | `enum` rules and evaluation |
| 5 | `nullkeys/NullKeys`, `ValueSources`, `FrameWalk` | `required` rules, once a dereference of a body field with no null check before it counts as a site |
| 6 | The message readers in `creates/text`, for rules the code holds | Kept last in rank; the console lists a message that matches none of the rules |

`guards/SeparateJvmPassingValues`, `InProcessPassingValues` and `PassingValuesProgram` stay, as the evaluation's JVM.
`comparisons/` stays, for confirmation and the trace.

## The code

Packages keep to 20 classes, files to 150 lines, methods to 20 lines and three parameters.

### In the agent, in the application's JVM (Java 8)

| Class | Package | What |
|---|---|---|
| `EnteredProbe` | `agent.comparisons` | A probe at each method's start in the application's own classes, rewritten as the comparisons are: marks the method entered for the request being served, once |
| `Entered` | `agent.requests` | The methods each request entered, written as one line when the request ends |

The record is `<report>-entered.jsonl`: `{"id": "...", "methods": ["class.method(descriptor)", ...]}`, in the order
first entered, at most 5,000 for a request. Its schema is `schema/airgap-entered.schema.json`.

Each request's id is unique in a drive: the explorer sends `<run>-<n>` in its `X-Airgap-Request` header, and every
record keeps it as sent.

### In the explorer's JVM (Java 8), in `constraints`

| Class | Package | What |
|---|---|---|
| `Operand` and its kinds | `explore.discovery` | A value a condition tests |
| `Operands` | `explore.discovery` | Each stack value followed back to an operand |
| `BodyReads` | `explore.discovery` | The library methods that read a request by name, as a table |
| `ControlFlow` | `explore.discovery` | A method's edges and post-dominators |
| `Reach` | `explore.discovery` | The conditions an instruction depends on |
| `Test` | `explore.discovery` | One condition: operator and two operands |
| `ErrorSites` | `explore.discovery` | A method's error sites |
| `Summary`, `Summaries` | `explore.discovery` | A method's summary, and their cache by class file hash |
| `Lifting` | `explore.discovery` | Substitution at a call, and the receiver chain |
| `Dispatch` | `explore.discovery` | A call's targets: the class hierarchy, lambdas and the methods entered |
| `ErrorPath`, `CreatePaths` | `explore.discovery` | One path, and a create's paths from its entries |
| `PathRules` | `explore.rules` | An error path read as rules |
| `RelationRule`, `When` | `explore.rules` | The model's new parts |
| `StaticSets` | `explore.discovery.values` | A constant collection's items from its static initializer |
| `ComputedOperands` | `explore.discovery.values` | Candidates for a computed operand, sent to the separate JVM |

The rules a create's discovery found are written to `endpoints/<name>/rules.json`, schema
`schema/airgap-create-rules.schema.json`. `explore-sources.jsonl` gains, for each value, the rule it came from, and
`endpoints/<name>/tries.jsonl` the site each failure was traced to; their schemas change with them.

### In the explorer's JVM, in `api-explorer`

| Class | Package | What |
|---|---|---|
| `CreatePlan` | `explore.plan` | Each field's value with the rule it came from, and its group |
| `PlanSolver` | `explore.plan` | Chooses values from the rules: one field's domain, then the relations, then the groups |
| `FailureTrace` | `explore.plan` | The site a failed try reached |
| `TracedChange` | `explore.plan` | The fields the next try may change |

## How each step is proved

Each step first adds the form it reads to the small lending API, with a test that fails without the step. The forms
are written as the trial application writes them, in a package of their own under
`explore/lending/validation`, and each create the small lending API serves through them is added to
[the agreement check](explorer-plan.md#6-learning-tests) with a recorded exchange of the trial application:

| Form | Case on the small lending API |
|---|---|
| A builder collecting errors: `parameter(name).value(x).inMinMaxRange(1, 4)` | A loan's type, a number checked through the builder |
| A name looked up by a loop over an enum's constants, with a sentinel constant | The type sent as a name; the sentinel's number fails the range |
| A constant set of accepted names, checked by adding each unknown key to a list then throwing | A field the document lists and the set doesn't hold |
| A number read with a locale, a date with `dateFormat` and `locale` | A term and a disbursement date |
| A field compared with another | A rate against its minimum |
| A row's state and a rule across rows | A linked account that must be active; a charge in the product's currency |
| A command bus: the handler looked up by an annotation's text | A create whose handler static analysis can't reach without the methods entered |
| A field read from an item of an array | A charge's id in `charges[]` |

The class files the analysis reads in unit tests are the `constraints` module's fixture classes, as the readers'
tests read them today. The small lending API's classes are rewritten by the agent's transformer through a class loader
of the tests', so its methods entered are recorded as an application's are.

## The steps

Each step is small, and ends with its test passing and `./gradlew check -Pquick`.

1. **Unique request ids.** The explorer sends `<run>-<n>`; `explore.jsonl`, the comparisons and the exception
   records keep it. Test: two isolated runs' records join to their own tries.
2. **The failing forms on the small lending API.** Each form above as a create, with a test of the first try's
   status that fails today.
3. **Control flow, post-dominators and conditions.** Tests on fixture methods: `if`, `&&`, `||`, a `switch`, a loop,
   a throw inside a `try`.
4. **Operands and body reads.** Two JSON libraries' reads by name, a map parsed from the body, a bound class's
   getters, an array's items with their path.
5. **Error sites.** A throw, the error element created, an add to a list a later `isEmpty` decides, a lambda passed to
   `orElseThrow`.
6. **Summaries and lifting.** A builder's chain, a helper's parameter, a constant stored by a builder method; the
   cache by hash.
7. **The methods entered.** The agent's probe and its record, with a test in the agent's own tests; `Dispatch` using
   it; the command bus case reached.
8. **Rules from paths.** Each keyword of the model from a fixture; `rules.json` and its schema; the census against
   the existing readers on the small lending API.
9. **Evaluation.** Static sets from initializers; an enum lookup's candidates in the separate JVM; the sentinel left
   out.
10. **The plan.** The first body from the rules; each of the failing forms reaches a 2xx on its first try.
11. **The trace.** A failure matched to its site; the next try changes only that site's fields; a regression found
    by site. The savings account and loan regressions recreated and fixed.
12. **Optional fields in one try.** The coverage chop's work done by one try and a traced failure; the decision on
    optional fields superseded by a new record.
13. **The halving retired,** in the order above, each with its cases still passing.
14. **The readers retired,** in the order above, each once the census shows every rule it read is still found.
15. **A drive of the trial application,** measured by creates with a 2xx, tries for each create, and untraced
    failures, against the last drive.

## Open questions

- How many calls past the last method entered should the walk go? The spike used two; the loan create needed them
  for the checks after the point its first try failed.
- Should a site's paths be capped by count, or should conditions that only say "an earlier check passed" be dropped
  first and the cap raised?
- The application's libraries are read as its own code. Should the summaries of a library's common classes, a JSON
  library's or a validation framework's, ship with the explorer, or be read from each application's class path every
  drive?
- Calling a validator again inside the running application would test candidates on the real code in milliseconds.
  Is it worth the risk of side effects, for operands the separate JVM can't evaluate?
- The trace needs the comparisons at each site's branches. Should the agent record a branch's direction at every
  error site's branches, not only where a request's value is compared?
