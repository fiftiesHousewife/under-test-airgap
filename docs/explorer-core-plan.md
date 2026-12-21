# The explorer's new core: the plan

The plan for replacing how the [test bench's](../GLOSSARY.md#test-bench) explorer chooses the values it sends to a
POST endpoint. It is for the maintainers who change the explorer. It replaces the steps of
[the explorer plan](explorer-plan.md) that change the current way of choosing values; the evidence readers, replay
and the generated tests stay as that plan describes them.

## Why a new core

The explorer started as a search: send a request, read the failure, change one field, send again. Each field moves
through up to 13 states, once each, with halving of optional fields, sweeps through a field's allowed values and
marker strings that tie fields to the SQL. Every later step of the explorer plan (each value's source, the ledger of
guesses, one set of rules before the first request, tracing a failure to its site) has added certainty to that search
from outside, touching about 50 places that change values.

Two spikes on the trial application showed the core can work the other way round, with nothing learned from a failed
request:

```
the handler's bytecode  ->  every path to an error site  ->  the body no path reaches  ->  send once
                                                                                            |
                               a failure: a gap in the analysis, fixed in general  <--------+
```

- **Every rule up front.** From the method handling each request alone, before any request, the second spike found
  all 38 kinds of failure the last search-based run met on the loan, loan product and client endpoints, each tied to
  its field, in under 4 seconds an endpoint.
- **A 2xx on the first request.** Solving those paths into a body and sending it once, the client, the loan product
  and the loan each succeeded, the loan's solve taking 45 seconds. Each failure on the way was a gap in the analysis,
  fixed in general, so the next run of the same analysis succeeds on its first request.

No published tool does this. [EvoMaster](https://github.com/WebFuzzing/EvoMaster) reads the bytecode of a REST API
too, but searches with many requests; [Respector](https://par.nsf.gov/servlets/purl/10537946) reads parameter
constraints from Spring code into an API document but solves no body; [JAEX](https://yinzhicao.org/JAEX/JAEX.pdf) and
[SWAT](https://www.its.uni-luebeck.de/en/research/tools/swat) solve path conditions for web requests, but to reach a
vulnerability, iterating on live requests; IDLReasoner solves dependencies between parameters, but only ones written
by hand. The parts exist apart;
the core joins them.

## Words

| Word | Meaning |
|---|---|
| [body](../GLOSSARY.md#body) | The JSON a request sends |
| [request's values](../GLOSSARY.md#request-s-values) | Every value a request sends: in its path, its query and its body |
| [error site](../GLOSSARY.md#error-site) | An instruction that ends a request in an error |
| path | The conditions under which one error site runs, from the method handling the request: a conjunction of conditions, each a comparison of two values in terms of the request |
| path reading | Reading every path to an error site from the bytecode, outside the application and before the first request, and writing the paths, the rules view, the cases and the discrepancies |
| rules view | The rules the paths hold that read one body field each (required, a range, one of a set, a type, a row that must exist), each other condition written as when it applies: written for people and for the API document's comparison, not read to choose a body |
| discrepancy | A disagreement between the rules view and the API document, such as a field the code requires that the document marks optional |
| fires, clear, undecided | A path fires for a body when every condition holds; it is clear when one is false; it is undecided when none is false and the core can't evaluate one |
| [selector](../GLOSSARY.md#selector) | A field whose value selects which other fields apply, and which tables they refer to |
| [case](../GLOSSARY.md#case) | One value of a selector: the fields it requires, the fields it forbids, and the tables it switches other fields to |
| [switch](../GLOSSARY.md#switch) | A setting the code branches on that no request sends, such as the business date |

The core works on a POST endpoint, not a [create](../GLOSSARY.md#create): an endpoint is only known to be a create
once it has succeeded.

## How it works

### Reading the paths

The analysis starts at the method handling the request and follows every call, with ASM (the bytecode library the
explorer already uses), to a bound. For each method it keeps a summary: each path to an error site in that method or
any it calls, the value it returns, and the values it stores in its own fields. A caller lifts a callee's paths into
its own terms, putting its arguments in place of the callee's parameters, until each condition is in terms of the
request. A value is an expression over the request:

| Value | Example |
|---|---|
| A body field, an item of a list, each key of the body | `body[principal]`, `body[charges][].id` |
| A constant, a static field, an enum constant's field read from its class's static initializer | `"advanced-payment-allocation-strategy"`, `LoanType.INDIVIDUAL.value` |
| A call on values, left as a call | `JsonParserHelper.localeFromString(body[locale])` |
| A field of a value, through the calls that made it: a builder's field, the value a constructor stored | `DataValidatorBuilder.value` as the value passed to `value(...)` |
| A merged value: one of several, each with the condition of the branch that made it | `isLinked = exists && extractBoolean(...)` as `1` when both hold, else `0` |
| A lambda, run where it is made or where a caller binds it | `orElseThrow(() -> new NotFound(id))` runs when the optional is empty |
| The contents of a collection a method made | The errors a validator adds to its list |

What makes a site, each found in every framework the same way and named by a code read as text:

| Site | Example |
|---|---|
| A `throw` not caught in its own method (one caught there is only the catch block's) | `throw new LoanProductGeneralRuleException(...)` |
| An add to a list the same method throws for when it isn't empty | `errors.add(error)` before `if (!errors.isEmpty()) throw ...` |
| Making an item of the application's error type: the items of a list one of its exceptions is made with, read from the constructor's generic signature, wherever that exception is thrown | `ApiParameterError.parameterError(...)` in a validator's builder, thrown later as `PlatformApiDataValidationException(List<ApiParameterError>)` |
| A catch block, holding "this call in the try block throws" | A date that doesn't parse |
| A read of a body value as an object, an array or a number, which throws on a value of another type | Gson's `getAsJsonObject` on text |
| A field not on the list the endpoint allows | `checkForUnsupportedParameters` |

Where an interface call has many implementations, as through a command bus, the analysis keeps those whose
annotations match the constants the handler sets (`@CommandType(entity = "LOAN", action = "CREATE")`).

A callee's paths are lifted in two passes over each value. Its parameters become the caller's values, and then each
call in it is read again, now that its receiver and arguments are the caller's. A helper that loops over its parameter
knows nothing of JSON. Once that parameter is the body's `charges`, the loop is a loop over `body[charges][]`, and the
read of each item as an object is a wrong-type site. A lambda given to `orElseThrow` doesn't throw: it returns the
exception, so the sites of a method that returns an exception it made are kept apart, and lifted only where a lambda
is given to `orElseThrow` or `orElseGet`, under the condition that the optional is empty.

What keeps it within bounds and still exact:

| Rule | Why |
|---|---|
| A branch that can only end in a throw is no way to reach later code | That throw is its own error site, and the core keeps every site clear; without this the ways to reach a late check multiply with every check before it |
| Two paths to one site with the same conditions on parameters and the body are one | Paths that differ only in the user's rights or the tenant choose the same body |
| A condition on nothing from the request holds | The user's rights, the tenant, a batch: the generated test runs in the same context |
| A value past a size bound is unknown; a merged value past it keeps its values but not their conditions | Memory, on the largest endpoints |
| 16 calls deep, a bound on paths for each site, each bound logged when it is reached | A bound reached is a reason a rule may be missed, not a silent loss |

### Evaluating a path

The paths are read outside the application, once for each endpoint, and written to a file. The body is chosen inside
the running application: the agent hooks the method handling the request, and a request carrying a marker runs the
core in place of the handler, with the handler's real arguments, its real object, the logged-in user, the tenant and
the database the test bench started. Each call in a condition is then the application's own call on its own objects:
a repository reads the real row, a service's injected state is there, and a Spring proxy is unwrapped to the object
behind it. The response holds the chosen body and the log; the core then sends that body as an ordinary request.

The core evaluates each condition on a body: true, false or unknown. Values come from:

| Source | Example |
|---|---|
| The body | `body[numberOfRepayments]` is 12 |
| The JSON library's own reading | Gson's `getAsBoolean` of `1` is false, of `"true"` true |
| A row read by id, from the chain | `clientRepository.findById(5)` is a row if the chain made client 5, else none |
| The application's own method run on known values, in a JVM on its class path | `JsonParserHelper.localeFromString("en_GB")`, an enum's `fromInt(2)`, a number's parse |
| An instance method on the application's own objects, reached from the handler's object | `loanProductRepository.findById(1)`, a validator's private method |
| A switch, read from the running application | The business date |
| A final field of an object a path makes | `new Context(wrapper, command, flag).wrapper` is `wrapper`, whatever `flag` is |

A method that throws when no argument depends on the body failed for want of the application's context (a tenant,
the business date): its value is unknown, not an error. A method that throws on the body's value is that value's
failure: a catch block's site holds, and a path whose condition throws on the body's values, every condition before it
holding, fails there, as a lookup of an id the body left out does.

A merged value whose branches lost their conditions is known only when every branch that gives a value gives the same
one, numbers compared by value. A list the body leaves out has no items: the code loops over it only when it is there.

Each condition and call is evaluated once for each body the choice tries, and the last few bodies keep what was
evaluated for them, since the choice often goes back to one.

### Choosing the body

1. Start from the API document's example body.
2. While a path fires, take the first: for each field its true or throwing conditions read, try leaving the field
   out, or setting it to a value the conditions suggest: the constants compared and one either side, each quoted text
   in the condition (the `"x"` of `"x".equals(field)`), an enum's names and values, the ids the chain made, what a row
   the chain made holds under the same name (a loan's number of repayments from its product's), each date the
   condition compares the field's date with and one day either side, in the body's own date format and locale (a
   product's start date, a disbursal date plus the minimum days to the first repayment), a locale. A field of a
   list's items is not left out alone, since the item kept would lack it: the whole list is left out instead.
Steps 3 to 5 are interim: each works round a path the analysis leaves undecided, and goes once the fix in brackets
is in (see "The steps").

3. Keep the edit that clears the path with the fewest paths firing, even when more paths then fire: a valid value lets
   the request reach later checks, so the total rising is progress. An edit costs more for each clear path it makes
   undecided, as leaving out a mandatory field does when its check reads a list of errors the core can't follow, and
   an edit that only makes the path undecided comes after every edit that clears it (until error lists are followed
   across methods). Never keep one that makes a path the request meets earlier fire, where it was clear: that moves
   the failure forward and repairs nothing. A path is met earlier when the request runs its site first: the order the
   handler's code reaches the sites, not the order the paths are listed in. A path the
   edit only decides, such as a date check once the client is chosen, doesn't count. Never return to a body already
   tried.
4. An edit that makes another check on the same field fire is kept only with a second edit that clears both, as
   moving a loan's submitted date after its product's start date moves its disbursal date too. A second edit that
   clears both comes before one that leaves them undecided (until fields read by one condition are chosen together,
   from the condition's kind).
5. Once no path fires, set the fields of each undecided path where an edit clears it and leaves fewer undecided and
   no more firing, as an object's member a check reads is given a value. A field of the example stays in the body
   unless a firing path says otherwise: an undecided path is no reason to leave out a field the API document's
   example sends. A field of a list's items is left out with its whole list (until the item's own checks are decided).
6. Send once. The log holds, for each field, the edit and the path that made it, and for each field left out, why.

The same analysis on the same bytecode gives the same body every run.

## What the spikes found

**Measuring first.** The repo's analysis (`FrameRules`), run before any request from the method handling each
endpoint, found no rules: the handler reaches the validator only through the command bus. Run from every method the
last search-based run's requests entered, it found 2 of the loan's 12 kinds of failure, none of the loan product's 12
and none of the client's 6, and some of its rules contradicted the failures (a field checked only when sent read as
required).

**Every rule up front.** The second spike, kept outside the repo, found every kind from the handler alone:

| Endpoint | Kinds | Found | From the bytecode | Needs the application's method run | Needs the application's state | Time |
|---|---|---|---|---|---|---|
| Loan | 18 | 18 | 9 | 5 | 4 | 4 s |
| Loan product | 14 | 14 | 4 | 0 | 10 | 2 s |
| Client | 6 | 6 | 3 | 1 | 2 | under 1 s |

**A 2xx on the first request.** The spike's paths, solved into a body and sent once to the trial application on a
fresh database, its two-factor login working:

| Endpoint | Result | Paths: fire, undecided, clear |
|---|---|---|
| Client | 2xx | 0, 39, 900 |
| Loan product | 2xx | 0, 178, 3,816 |
| Loan | 2xx | 3, 52, 26,068 |

The client and the loan product were solved outside the application, with its objects emulated from the rows the
chain made; the loan, inside the running application (decision 27). The loan's three firing paths don't fire in the
real request: their conditions were lost in merges (see "Open work").

It took these general fixes, each found by one failed request and traced to its site. Each becomes a test on a small
fixture in the core:

| Failure | Gap in the analysis | Fix |
|---|---|---|
| 500, `Not a JSON Object` | The document's example sends text where the code reads an object | A wrong-type site at each typed read of the body |
| Locale check undecided | The application's method was run without its libraries; array items not evaluated | Its whole class path; arrays indexed |
| A boolean sent as `1` | Gson's `getAsBoolean` taken as returning the value | Left as a call, evaluated as Gson does |
| 403, fixed length needs a strategy | A merged value forgot which branch made each of its values; the ways to reach a late check spent on branches that only throw | Merged values keep each branch's condition; a branch that only throws is no way to reach later code |
| A caught `ParseException` as a site | A throw caught in its own method | Only its catch block is a site |
| 400, number of repayments out of range | One half of `a < min \|\| a > max` dropped as a duplicate | Paths are duplicates only with the same conditions on parameters and the body |
| 400, principal fixing | A conversion no method run could evaluate left a path undecided | Leave out fields undecided paths read |
| 403, multiple disbursals | An entity's constructor checks its own fields, read through the accessors JPA weaving adds | A field read is the value the method stored in it earlier; `_persistence_get_x()` is a field read |
| A date sent as `0` | A parse's throw not run; the business date's lookup failing outside the application flowed on as a value | Every call that can be run is checked for a throw; one that throws with no body in its arguments is unknown |
| Out of memory | Merged values' conditions not counted in the size bound | Counted; past the bound a merge keeps only its values |
| 403, client not active | A path holding only the user's rights and the tenant judged clear outside the application | Judged inside it, with the real user and rows; one that fires whatever the body is reported apart, not repaired |
| Product's flags unknown | A field read on an object made with an undecided argument | A final field of a made object is the argument its constructor stored there |
| 403, submitted before the product's start | No candidate from the product's start date; `en_GB` read as no locale, so dates written `Jul` | Dates from each part of a condition that doesn't read the field, ±1 day, in the body's format; `en_GB` read as `en-GB` |
| 400, a date left out with its format | A pair repair took the first second edit, one that left both checks undecided | A second edit that clears both comes first |
| 400, `loanType` and `principal` mandatory | Undecided paths' fields left out at the end | The example's fields stay unless a firing path says otherwise |
| 400, `interestCalculationPeriodType` mandatory | An edit that made the mandatory check undecided counted as clearing it | An edit costs more for each clear path it makes undecided |
| 403, `The given id must not be null` | A list item's id left out, the item kept | A list's item field is never left out alone; a condition whose call throws on the body fails its path; an absent list has no items |
| 403, days to the first repayment | The first repayment date, past the size bound, became unknown whole | Past the bound a value keeps its outer shape, each part sharing the room, so a merge of the body's date with a long derivation still reads the date |
| A merge read as today's date | A merge with no branch conditions gave its first value | Known only when its branches agree |

The speed, measured with Java Flight Recorder on the loan's 26,000 paths:

| Found | Fix |
|---|---|
| The same calls into the application run once for each path holding them | Each call and condition evaluated once for each body tried |
| Half the time spent writing the body as JSON to key each path's verdict | The body's text written once for each body; maps hashed directly |
| Each path classified on every evaluation by rendering its conditions as text | Classified once, by its structure |
| The heap full after a few solves: caches never cleared, each new copy of the core's classes keeping the old copy's paths | Cleared after each solve; the old copy released before a new one loads |
| A time limit read before the body's argument was known, so never set | Read after; the solve stops at it |

Left undecided: loops over a library's iterator (Guava's `Splitter`), a `switch` over an enum, calls into services
with injected state, and the business date, which is a switch.

## The decisions

### What the core does

| # | Decision |
|---|---|
| 1 | The core works on one POST endpoint at a time and chooses all of the request's values: path, query and body |
| 2 | A field holding a stored record's id: the core goes back through the endpoints that add those records until it reaches one with no prerequisites, sends it, keeps the id the response holds, and uses it in the requests that depend on it, working forward again |
| 3 | Each endpoint gets fresh prerequisites of its own: no id is reused across endpoints, so each chain of requests replays alone as one generated test |
| 4 | Which endpoint adds records to a table is read from the bytecode before the first request (the entities or tables each endpoint's code saves), and confirmed by the SQL of its first 2xx. The words of the path are only a last guess, where the code shows nothing |
| 12 | A rule that needs a stored record in a state (an active savings account) or tied to another (the loan's client): the chain includes the command requests that move it there (approve, then activate), found from the bytecode as the commands that set the state column to the value the check tests. The maker's own body comes first (decision 31) |
| 15 | The core is built beside the current explorer and chosen by a test bench setting, until it becomes the default |
| 13 | Reference data, a table no POST endpoint adds to: the first starting record that meets the rules, shared by every endpoint. Only where none meets them is a record inserted with SQL that meets the table's schema and the rules, kept in the baseline |

### Paths and values

| # | Decision |
|---|---|
| 6 | The model is the paths to error sites, each a conjunction of conditions over values in terms of the request, evaluated three ways. Each condition is classified once, when it is read: a field present, a field against a constant or a set, a field against another field, a row that exists, a row's column in a state, a value the code computes, a switch, the user and tenant. The body's edits come from a condition's kind. The rules view is the paths whose conditions on the body read one field, each other condition written as when it applies; it is written for people, for comparing with the API document and for the generated tests' names, and the choice doesn't read it. This replaces one class for each kind of rule ([The explorer's core chooses a POST endpoint's body from the paths to its error sites, and a rule is a view written beside them, not the model](decisions/0130-the-explorers-core-chooses-a-post-endpoints-body-from-the-paths-to-its-error-sites-and-a-rule-is-a-view-written-beside-them-not-the-model.md)) |
| 7 | The body starts from the API document's example and is edited only where a path fires, by the steps in "Choosing the body". A column with a unique index gets a value no stored record holds, from a counter fixed for the run. The same body every run |
| 8 | No marker strings. Fields are tied to checks by the name the code reads, followed through every call. The request's recorded comparisons and SQL, and the methods it entered, confirm the ties; a tie found by neither is a gap in the analysis |
| 9 | The request sends each field of the example that no firing path stops, whether the paths reading it are clear or undecided: an undecided path is a gap in the analysis, not a reason to leave out a field the API document's example sends. Each field left out is logged with the path that stopped it. This replaces the groups of optional fields and halving |
| 10 | A selector's cases are read from the conditions on its paths: each value a condition compares the field with is a case |
| 11 | One request for each case of each selector, with the other selectors at their first case, each with fresh prerequisites and each its own generated test. The number of requests grows by addition, not multiplication |
| 14 | Values only the application's code computes come from running that method on known values, inside the running application (decision 27). Outside it, as for a fixture, they come from a separate JVM on the application's class path, under the airgap agent, and only methods whose bytecode shows no database, file or network use. A method that throws with no argument from the body is unknown |
| 27 | The body is chosen inside the running application: the agent hooks each handler, and a request carrying a marker runs the core with the handler's real arguments, user, tenant and database. The paths are read outside it, once, and written to a file, so the application's memory holds only one endpoint's paths at a time. Each solve has a time limit, and what is undecided at it is logged as such |
| 25 | A condition on nothing from the request holds: the generated test runs as the same user and tenant |
| 26 | Every bound the analysis has (calls deep, paths for each site, a value's size) is logged when an endpoint reaches it, as a place a rule may be missed |

### Failures

| # | Decision |
|---|---|
| 5 | A failure the paths didn't predict is a gap in the analysis. The endpoint stops, the failure is traced to its site, and the fix goes in the analysis, in general, with a fixture test. The core doesn't change values in the run |
| 16 | A 5xx is a failure like any other: the endpoint stops, the exception's frames are traced to the site, and it is reported as a gap in the analysis (a site the paths missed, such as a typed read) or an application error (no value from the request reaches the site). No retries |

### Sites and frameworks

| # | Decision |
|---|---|
| 19 | A site is anything that makes a request fail, all read before the first request: a throw not caught in its own method; a response returned with a status of 400 or more (`ResponseEntity.badRequest()`, a JAX-RS `Response`, `ResponseStatusException`); a status set on the servlet response (`sendError`, `setStatus`); an error added to a list the framework or the application reports (`BindingResult.rejectValue`, Struts `ActionErrors` and `addFieldError`, JSF `FacesMessage`, an application's own list); a typed read of the body; and a framework check read from declarations. Exception handlers and mappers show each throw's status |
| 20 | The analysis is the same for every framework. Each framework adds one adapter for each of five points: the method that handles the request, how a field's name becomes a value (Gson, Jackson, a form), failure in code, declarations (Bean Validation, Struts and Commons Validator XML, JSF views, Jackson's settings, JPA and Hibernate mappings and their woven accessors), and how a failure becomes a response. Each adapter is tested on a small fixture application in its framework. Order: JAX-RS with Gson and Spring MVC with Jackson, then servlets, Struts 1 and 2, then JSF |
| 21 | Success is the SQL inserting the record, not the status: a form shown again with a 200 is a failure, traced to the site whose condition held in what the agent recorded |

Beyond the adapters, the analysis has to deal with: calls chosen at run time (dependency injection, a command bus,
reflection, listeners), from annotations, the container's registry or the methods the first request entered; proxies
that block by values (`@PreAuthorize` over the arguments); rules held as data (configuration rows, code values), whose
values come from the starting data; rules in the database (constraints from the schema; triggers and procedures in
[the PL/SQL plan](plsql-without-oracle-plan.md)); Groovy's dynamic calls, which only the methods entered show; and
classes older than Java 6, whose `jsr` and `ret` instructions ASM's `JSRInlinerAdapter` removes first. Validation that
runs after the response, in a background job, is reported, not solved.

### Secrets and logins

| # | Decision |
|---|---|
| 22 | A secret is a rule: the field must equal a value from one of seven places: the settings, an earlier response (body, header, cookie, `Location`), a page fetched with a GET (a CSRF token, a form's hidden field), the mail stand-in (a mailed code, a confirmation or reset token), the database (a token stored as text), the configuration (an HMAC key, a TOTP secret), or computed from a key and the clock (TOTP, a signature, a hash by the application's own encoder run as in decision 14). The bytecode shows which: `PasswordEncoder.matches`, a read from the session, a comparison with a stored token, `Mac.doFinal`. A hash can't be reversed, so a password checked against one is the value the core set earlier in the chain |
| 23 | The chain has four kinds of step: a request that adds a record, a GET (a CSRF token, a form page), a login as a given user (a role the request needs, maker-checker's second user approving), and a computed value. Logins cover Basic, API keys, form login with a session, OAuth tokens from the stand-in login server, JWTs signed with its key, and two-factor codes from the mail stand-in or TOTP; a session or token is sent again when it expires. A captcha, or single sign-on with no stand-in, is turned off by a switch or reported |
| 24 | Secrets stay out of the logs and the generated tests, as the `passwords` setting already keeps the login's |
| 28 | Where the login can't be done, the explorer can have the agent stand in for it: the agent marks each request as made by a stored user of the application, so the login itself is skipped. The user's rights are still checked by the application as that user's, so a permission rule is met, not passed over. Off by default; the generated tests record that the login was stood in for |

### Chains, variations and document mismatches

| # | Decision |
|---|---|
| 29 | Inside the running application, a path that fires because a row read by an id from the body is missing (`findById` then `orElseThrow`), or because that row is in the wrong state (`client.isActive()` false), is a [prerequisite](../GLOSSARY.md#prerequisite): a row of a table, and the values its columns must hold. The solve reports its prerequisites rather than using rows already in the database |
| 30 | Where several endpoints add the row a prerequisite asks for, the chain chooses the one with the fewest prerequisites of its own, so the chain is shortest. A tie goes to the endpoint whose path names the table, then to the first in the routes file |
| 31 | A row in a state is reached through its maker's own body first: the state's column and value become a goal of the maker's solve, met by the paths that set it (a client created active with `active` and an activation date). A command request is used only where no create sets the state, and commands on a query field wait for the route variants |
| 32 | A maker whose solve doesn't reach a 2xx gives way to the next maker by fewest prerequisites. Where none reaches one, the endpoint stops and the failure is traced to its site, as a gap in the analysis. A table some endpoint adds to never gets a row by SQL, so a gap can't hide; SQL is only for reference data (decision 13) |
| 33 | The new row's id is the key of the row the agent saw inserted into the needed table during the maker's request, as success is the insert (decision 21). Where the response also holds an id, the two are checked against each other |
| 34 | Every significant [variation](../GLOSSARY.md#variation) of a POST endpoint is recorded, not only the first that reaches a 2xx: each case of each selector (decisions 10 and 11), each state a create's body can set (a client created active and one created pending), and each maker a prerequisite could use. Each is written with the body that reaches it and its chain, so a generated test can be added for each; one that can't be sent yet, such as a command on a query field, is recorded with why |
| 35 | The [document mismatches](../GLOSSARY.md#document-mismatch) are recorded as each endpoint is solved, not only when its paths are read: a field the code requires that the document marks optional, a field the document lists that the code rejects, a type, a range or a set of values that differs, a value in the document's example that the code refuses, and a field the code reads that the document doesn't list. Each is written with the endpoint, with the path that shows it, and reported; the code decides the body, and each mismatch is ready for the generated test decisions 0111, 0114 and 0119 set out |
| 36 | The prerequisites are found before the solve, not after it. A row is taken as made when its field is one the body must send: a site fires when the body leaves the field out, and nothing else the body sends keeps it from firing (a product id the code requires, a client id where no group id is sent). The solve then evaluates that row's lookup as unknown, and the paths that need the row missing, or in a state every site needs the other way, are left out before the first round. So the solve neither works round a missing row, by leaving its field out, nor reads the stand-in database for it, and it has fewer paths to judge. A row whose field the body may leave out is not taken as made, so the solve may still leave it out. While the chains are built this is a setting, `"rows": "made"`; without it the solve reads the rows the database holds, as the spike's check needs |

### What is written down

| # | Decision |
|---|---|
| 18 | Path reading writes, for each endpoint before the first request, the paths, the rules view, the cases and the discrepancies with the API document (step N2). For each endpoint, in `paths.json`: each path to an error site, with the site's class, line and code, its conditions as text, and its state for the body sent; the rules read from them, also as a JSON Schema; each bound reached. For each request, each value with how it was chosen (the document's example, an edit and the path that made it, a unique counter, or the id an earlier named request in the chain returned) and each field left out with its path. For each stopped endpoint, the failure traced to its site, as a gap in the analysis or an application error. `SentValue` (its source and fit) is reshaped to this; it replaces the states on the log's `try` line |

## What stays and what goes

| Stays | Goes when the core is switched on |
|---|---|
| The evidence readers: the comparisons and methods entered recorded by the agent, the exceptions each request met, the SQL record, the endpoints' SQL, tables and foreign keys, routes, login, prerequisites, rows made with SQL | The search: `creates/tries`, `creates/states`, `creates/faults`, `binarychop`, `struck`, `offers`, `mismatches`, and the parts of `creates/text` nothing else uses |
| The general flow code (control flow, post-dominators), rebuilt on the new model of a value | `FrameRules` and the readers that read a rule from the nearest check, once the analysis replaces them |
| Fitting a value to a type, bounds, lengths and a pattern (`AllowedValues`, `PatternValues`): the edits the body's choice tries | Marker strings and `HeldMarkers` |
| `SentValue`, reshaped by decision 18 | The 13 field states and the bound of once per state |
| The logs' schemas, replay, the generated tests, the small lending API and its tests | |

Login, the order the run takes endpoints in, replay and the generated tests are outside the core and don't change.

## The steps

The spike is rebuilt in the repo as a new package of the test bench, a slice at a time, each slice tested on small
fixture classes compiled in the tests, so each of the spike's fixes is a test that fails if it breaks. The core is
then built beside the current explorer, chosen by a test bench setting (decision 15), and measured on the trial
application against the spike's results.

**The analysis.** In the order each depends on the one before:

| Step | What | Done when |
|---|---|---|
| A1. Values | The model of a value (body fields, constants, calls, fields through their makers, merged values with their branch conditions, lambdas, collections) and its size bound | Each kind of value has a test building it from a fixture method's bytecode |
| A2. Paths in a method | Control flow, post-dominators with branches that only throw left out, the conditions on the way to each instruction, catch blocks | A fixture with nested checks, a check that throws early and a try block gives each site its exact conditions |
| A3. Sites | Each kind of site (decision 19), with its code read as text: concatenations, builder fields, exception constructors, a mapper's `toResponse` | A fixture holding each kind of site gives each its code |
| A4. Calls | Summaries, lifting a callee's paths into the caller, fields through receivers and constructors, woven accessors, lambdas, enum constants' fields, dispatch by annotation, duplicates, every bound logged | The fixtures for each fix in "What the spikes found" pass, and the trial application's three endpoints give their 38 kinds |
| A5. Adapters | The five points (decision 20) for JAX-RS with Gson and Spring MVC with Jackson | The small lending API's endpoints give their paths from their handlers |

**Evaluating and choosing.**

| Step | What | Done when |
|---|---|---|
| E1. Evaluating | Three-way evaluation of a condition: the body, the JSON library's reading, rows from the chain, conditions on nothing from the request | A fixture's paths evaluate as expected for a set of bodies |
| E2. Running the application's methods | Inside the running application (decision 27): the hook on each handler, the paths file read once, the real arguments bound to the handler's parameters, the application's objects reached from the handler's, proxies unwrapped, private methods called; the time limit; caches for each body tried. A separate JVM for fixtures (decision 14) | An enum's lookup, a number's parse with a locale, a date's parse and a row read through a repository each decide their paths |
| E3. Choosing the body | The steps in "Choosing the body", with the log of decision 18 | The small lending API's endpoints with no prerequisites reach their 2xx on the first request |

**Next, in order.** A review of the spike, the port and the plans set this order, smallest risk first. Each step
makes the next measurable, and steps N4, N5 and N8 remove the interim choosing steps:

| Step | What | Done when |
|---|---|---|
| N1. Undecided with a cause | Each condition classified by kind (decision 6); each undecided path reported with why: a merge without its conditions, an error list not followed, the size bound, a call not run, an injected service. The spike's path files replayed offline as golden tests | The loan's undecided paths are counted by cause, and the rules view lists the 38 kinds the trial application's last search met |
| N2. What path reading writes | Settings that hold across the application are told apart from an endpoint's rules and handled once, not solved path by path: the login, the user's rights and the tenant, from the framework's calls such as a security context (the agent stands in for the login, decision 28); a convention every body follows, such as a locale and a date format sent as fields, found once and applied to every endpoint; and switches, the application's settings, read once as the run's state (see [the application switches plan](application-switches-plan.md)). A check of a field against a setting stays a rule about the field, the setting giving its constant, and each setting found is written for the generated tests to set. Then, for each endpoint, before the first request: `paths.json` (each path, each condition's kind); the rules view as a JSON Schema; the cases, each selector's valid variants, from the constants each selector field is compared with; and the discrepancies, each disagreement between the rules view and the API document (a field the code requires that the document marks optional, a field the document lists that the code rejects, a range or set that differs), each ready for the generated test decisions 0111, 0114 and 0119 set out | The trial application's loan gives its rules, its loan types as cases, and its discrepancies with its API document, with no request sent; its conditions on the login, the locale and the date format are counted as settings, not as the application's state |
| N3. A second framework read | The paths of Petclinic's POST handlers, read with no solving: Spring MVC, forms, `BindingResult`, JPA | Each handler gives its sites with codes, or names the adapter it lacks, and its rules, cases and discrepancies are written |
| N4. Merges keep their conditions | No nested merge made bare; condition nodes shared, so the size bound counts each once; a merge without conditions known only when its branches agree | A nested-merge fixture evaluates exactly, the loan's paths hold no merge without its conditions, and its three firing paths are clear offline |
| N5. Error lists followed across methods | A list tracked by where it was made, through parameters, a builder's fields and returns | A validator builder fixture gives one site for each add, the loan's mandatory checks are decided, and choosing step 3's cost for paths made undecided goes, its fixtures still passing |
| N6. The judge in the repo | The hook on each handler from the routes file, the marker in a header, the response through each framework's adapter, the chain's rows | The small lending API's endpoints with prerequisites succeed on the first send through the judge |
| N7. Methods with no writes run whole | Inside the judge, a validator whose bytecode shows no writes runs whole on the candidate body, and its throw marks the site | No field the example sends is left out on the trial application's three endpoints |
| N8. One choice over fields read together | Fields one condition reads chosen together from its kind; choosing steps 3 to 5 deleted | Two runs on a fresh database send identical bodies, each of the three endpoints succeeds on the first send, and the choice has no numeric weights |

**The core.** The chain is proved first on the trial application's loan create, through the spike's hook, because
the chain is the open question and the hook's place is not. Each piece is unit tested offline on small fixture
classes before any live run. Then the hook moves to where every application's requests enter, and the same chain
checks it. Then the fixture applications give each kind of application its offline test. Until the empty-database
check passes, the solve keeps a setting that uses rows already in the database, so each step can still be compared
with the spike's result; the setting goes once that check passes. Long methods are split as each file changes.

| Step | What | Done when |
|---|---|---|
| C1. Prerequisites | The solve reports its prerequisites (decision 29), keeping the setting for rows already there | The loan's solve reports a loan product and an active client as prerequisites on a database without them, and still matches the spike with the setting on |
| C2. Makers | From the walk, for each POST endpoint, the entities or tables its code saves and the columns it sets to constants (decision 4) | The trial application's loan product, client and loan each name what they add, and fixture classes test each way of saving |
| 1. Chains | Fields holding a stored record's id, with fresh prerequisites for each endpoint, chosen and checked by decisions 30, 32 and 33, sent from outside the application through the marker request | The trial application's loan create reaches its 2xx on the first request on a fresh database, the loan product and the active client made by the chain |
| C3. The hook where requests enter | The solve hook moves into airgap's agent, for test bench runs only, the solver's classes coming from the test bench's jar. It catches the marker where every application's requests enter: a servlet's `service` and the filter chain, and the JDK's `HttpHandler.handle`. The handler is found from the routes the agent reads (Spring MVC, servlets, Struts 1 and 2, JAX-RS), a plain servlet's `doPost` being its own, and else from the methods an ordinary request entered. The body is read at the lowest level: `getParameter`, or the reader and stream given to a JSON library or the application's own parsing. The answer is written to that response. The solve's arguments become named keys, not an array | The trial application's loan chain gives the same result through the new hook, and the test bench's start and an explorer run take no longer with it than without, measured against the example applications' baseline, and the agent's tests pass |
| C4. Fixture applications | A small JAX-RS application with Gson (a loan product, a client created active or pending, and a loan), a plain servlet application, and the small lending API run in its own JVM on the JDK's HTTP server, each under the agent in the tests; each a case in [what airgap has to cover](what-airgap-has-to-cover.md) | Every endpoint of each fixture with prerequisites reaches its 2xx on the first request from an empty database, each chain replaying alone |
| 2. Selectors and cases | Cases from the values each path compares a field with; one request for each case, each variation recorded (decision 34) | A test endpoint with two selectors sends one request for each case, and each succeeds |
| 3. Records in a state | A state through the maker's own body, commands where no create sets it (decision 31) | An endpoint needing an active record reaches its 2xx, and each state reached is recorded as a variation |
| 4. Reference data | Starting records, else SQL kept in the baseline | An endpoint needing a record of a table no endpoint adds to reaches its 2xx |
| 5. Switches | The running application's value for each switch a path reads, such as the business date | A date compared with the business date is decided |
| 6. Switch over | The core becomes the default; the search is deleted in the same change | The small lending API reaches every 2xx it reached before; the trial application's loan chain is measured |

At each step the document mismatches are recorded as the endpoints are solved (decision 35).

**The bar.** After step 5, the trial application's loan chain is sent on a fresh database, its login working: how much
of it succeeds on the first request. Each failure is a gap in the analysis, traced to its site and fixed in general.

## Where it stands

Path reading and the solve are in `explore.paths.walk`, each fix a fixture test:

| Part | State |
|---|---|
| Path reading (A1 to A4) | Reads every way to each error site of the trial application's loan product, client and loan, with the conditions on each in terms of the body. Equal terms are kept as one object, and each repeated part is counted once against the size bound. A catch of a checked exception is reached only through a call that declares it. A field of an object the handler just made reads as what its constructor stored |
| Prerequisites found before the solve (decision 36) | Behind the setting `"rows": "made"`. A handler counts as a maker only of the rows it makes (step C2, begun) |
| The solve in the application (E2, E3, N6) | The judge runs inside the trial application through the spike's hook on its JAX-RS handlers. The loan's solve takes about 30 seconds |
| The solve's safety | A call the solve would run in the application is never run when it saves a row, itself or through any method it reaches, so solving makes no rows |
| Results on the trial application | The chain runs from the stand-in database with nothing changed by hand. The loan product is solved in about 13 seconds and created on its first request, its unique values made fresh. The client is solved in about 6 seconds and created on its first request. The loan, given the new product's and client's ids, is solved in about 47 seconds. One choice is still wrong: the solve leaves out the principal, which the validators allow, and the schedule the application then computes has no installments. With the principal sent, the loan is created |
| What the loan still needs | The rule on installments is read on the loan the handler builds, whose parts are cut at the size bound. Running the application's own methods that write nothing (N7), now that a call that saves a row is never run, gives the schedule and decides the rule |
| The explorer | Still wired to the earlier engine (`explore.paths.calls`, `bytecode`, `evaluate`, `choose`, `run`, `expressions`) through `ChosenBodies`. The census is counted on that engine too |

## The order from here

Each step is tested offline on fixture classes first, and measured on the trial application only after its tests
pass. Timings are taken on mains power with nothing else running, and recorded with JFR.

| Step | What | Done when |
|---|---|---|
| R1. Finish the review's fixes | Path reading's speed measured against the last commit. The loan's path reading took 58 seconds before the review's fixes and 151 after them. It takes 56 now: a term is interned before it is measured, a large term's cut-down form is kept on it, and `Branches.each` copies a list only from its first change. Counting each repeated part once is what the time pays for: without it the paths lose checks the loan needs. `Summaries` keyed by `MethodRef` was measured and gave nothing, so it was left out. The review's smaller fixes left, each measured: `Unknown` interned. A check that a constant's hash is the same in every JVM, so a term read from a file equals the one the solve builds | The loan product's and the loan's path reading take no longer than before the review, and the loan's solve no longer than 30 seconds |
| R2. Prerequisites found and made | The run's settings, made once before any endpoint: the login (two-factor included), the tenant, the locale and the date format (N2). Then the chains by foreign key (C2 and step 1): each POST endpoint's makers, the maker with fewest prerequisites chosen, each new row's id kept from the insert the agent saw | On a fresh database, the loan create reaches its 2xx on its first request, its loan product and active client made by the chain |
| R3. Calls by reflection | `Method.invoke`, `Class.forName` with `newInstance`, and a bean found by name: each call's targets read from the constants it is given (a class or method name, an annotation), else from the methods the first request entered | A fixture calling a validator by reflection gives the validator's sites, and the trial application's calls by reflection are counted, with how many are followed |
| R4. One way to rebuild a term | `Term` gets `parts()` and `withParts(...)`, and one helper maps a term over its parts: it keeps each result for the term it was given, returns the same object when nothing changed, and interns what it makes. Substitution, renaming, sizes, slots and pruning become short uses of it, so their cost grows with the shared parts, not with the tree they stand for. The seven walks over a term by its kind go | Every fixture's paths are unchanged, and the loan product's path reading takes no longer than R1 measured |
| R5. The explorer on path reading | `ChosenBodies` and the census read paths from `explore.paths.walk`. The earlier engine's packages and the old `discovery` package are deleted | The explorer's tests and the census run on the new engine, and the deleted packages have no users |
| R6. Paths simplified into rules | Each endpoint's paths reduced before the solve: duplicates dropped, a path whose conditions hold another's dropped, near-twins (the same site and conditions but one constant) merged, and the rest grouped by site and the kind of rule they check. This is the rules view of decision 0130 and N2, written with the census | The loan's 26,000 ways are hundreds of rules, and solving from them gives the same body |
| R7. The solve from rules | The solve meets each rule by its kind (a field required, a range, a set of values, fields that go together, a row that must exist) and judges the paths only to check the body chosen. The repairs made path by path go | The three endpoints reach their 2xx with the same or fewer requests, and two runs send identical bodies |
| R8. The hook where requests enter | Step C3: the hook in the agent, on a servlet's `service`, the filter chain and the JDK's `HttpHandler.handle`, so no framework's handlers are named in it. The handler found from the routes the agent reads. Then the fixture applications (C4) | The trial application's loan chain gives the same result through the new hook, and each fixture application's endpoints reach their 2xx from an empty database |
| R9. Variations recorded, and a test for each | Selectors and their cases (step 2), states (step 3), and each maker a prerequisite could use (decision 34). The generated tests get one test for each significant variation, with its body and chain | A test endpoint with two selectors and two states gives a generated test for each case, and each passes on replay |
| R10. Document mismatches as tests | Decision 35, with a failing example narrowed to its cause: where the document's example is refused, the parts of the example are put back one at a time into a body that succeeds until the smallest part that is refused is found. Each mismatch becomes a generated test expected to fail, holding only that part | The loan product's example gives a test holding only the part the code refuses, and the test fails as expected |
| R11. Reference data, switches and switch over | Steps 4, 5 and 6 | As those steps say |

Why this order:

- R1 and R2 finish what is open and reach the plan's goal: a loan made on a fresh database through its chain.
- R3 to R5 come before the rules because R6 needs paths read once, on one engine, with terms that rebuild cheaply.
- R6 and R7 make the solve smaller and the same from run to run before the hook moves (R8), so the new hook is
  measured against a stable result.
- R9 and R10 write tests, which need the variations and mismatches to stay the same from run to run.
