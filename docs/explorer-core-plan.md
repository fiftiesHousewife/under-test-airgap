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

The evidence readers now find most of an endpoint's rules before the first request. A spike on the trial
application's loan endpoint read 10 of its 14 kinds of failure fully from the bytecode, and 2 more in part, in under
2 seconds. So the core can work the other way round:

```
evidence  ->  the endpoint's rules  ->  the request's values  ->  send
                                                                   |
                         a failure: a defect in the readers  <-----+
```

## Words

| Word | Meaning |
|---|---|
| [body](../GLOSSARY.md#body) | The JSON a request sends |
| [request's values](../GLOSSARY.md#request-s-values) | Every value a request sends: in its path, its query and its body |
| [selector](../GLOSSARY.md#selector) | A field whose value selects which other fields apply, and which tables they refer to |
| [case](../GLOSSARY.md#case) | One value of a selector: the fields it requires, the fields it forbids, and the tables it switches other fields to |

The core works on a POST endpoint, not a [create](../GLOSSARY.md#create): an endpoint is only known to be a create
once it has succeeded.

## The decisions

### What the core does

| # | Decision |
|---|---|
| 1 | The core works on one POST endpoint at a time and chooses all of the request's values: path, query and body |
| 2 | A field holding a stored record's id: the core goes back through the endpoints that add those records until it reaches one with no prerequisites, sends it, keeps the id the response holds, and uses it in the requests that depend on it, working forward again |
| 3 | Each endpoint gets fresh prerequisites of its own: no id is reused across endpoints, so each chain of requests replays alone as one generated test |
| 4 | Which endpoint adds records to a table is read from the bytecode before the first request (the entities or tables each endpoint's code saves), and confirmed by the SQL of its first 2xx. The words of the path are only a last guess, where the code shows nothing |
| 12 | A rule that needs a stored record in a state (an active savings account) or tied to another (the loan's client): the chain includes the command requests that move it there (approve, then activate), found from the bytecode as the commands that set the state column to the value the check tests |
| 13 | Reference data, a table no POST endpoint adds to: the first starting record that meets the rules, shared by every endpoint. Only where none meets them is a record inserted with SQL that meets the table's schema and the rules, kept in the baseline |

### Rules and values

| # | Decision |
|---|---|
| 6 | Each kind of rule is a small class of our own. It tests a value, narrows the values a field can hold, and holds where it was found: a class and line, a foreign key, the schema. A field's value comes from all its rules together. JSON Schema is an output, for the log and for a validator in the tests, not the model |
| 7 | The value sent is the API document's example where it meets every rule; else the first value the narrowing leaves (the lowest number, the shortest text, the first in a list). A column with a unique index gets a value no stored record holds, from a counter fixed for the run. The same values every run |
| 8 | No marker strings. Fields are tied to checks and columns from the bytecode, by the name the code reads. The first request's values meet the rules and differ from field to field wherever the rules allow, so its recorded comparisons and SQL, and the methods it entered, confirm the ties and fill gaps. A tie found by neither is a defect in the readers |
| 9 | The request sends every field the document or the bytecode shows whose rules can be met together. A field left out is logged with the rule that excludes it. This replaces the groups of optional fields and halving |
| 10 | A selector's cases are read from the branch in the bytecode that each check sits on |
| 11 | One request for each case of each selector, with the other selectors at their first case, each with fresh prerequisites and each its own generated test. The number of requests grows by addition, not multiplication |
| 14 | Values only code computes (an enum's lookup by name, a set of constants built in a static initializer, an array built from an enum) come from running just those methods in a separate JVM on the application's class path, under the airgap agent, and only methods whose bytecode shows no database, file or network use. Results are kept by the class file's hash |

### Failures

| # | Decision |
|---|---|
| 5 | A failure on a rule the core didn't find is a defect in discovery. The endpoint stops, the failure is traced to the check in the code that raised it, and the fix goes in the bytecode or SQL readers. The core doesn't change values in the run. Other ways of finding rules are built only if the readers are stuck |
| 16 | A 5xx is a failure like any other: the endpoint stops, the exception's frames are traced to the site, and it is reported as a reader defect (the site tests a field the rules missed) or an application error (no field's value reaches the site). No retries |

### Sites and frameworks

| # | Decision |
|---|---|
| 19 | A site is anything that makes a request fail, all read before the first request: a throw; a response returned with a status of 400 or more (`ResponseEntity.badRequest()`, a JAX-RS `Response`, `ResponseStatusException`); a status set on the servlet response (`sendError`, `setStatus`); an error added to a list the framework or the application reports (`BindingResult.rejectValue`, Struts `ActionErrors` and `addFieldError`, JSF `FacesMessage`, an application's own list); and a framework check read from declarations. Exception handlers and mappers show each throw's status |
| 20 | The analysis is the same for every framework: the control flow, the conditions a site depends on, and each value followed back to the request. Each framework adds one adapter for each of five points: the method that handles the request, how a field's name becomes a value, failure in code, declarations (Bean Validation, Struts and Commons Validator XML, JSF views, Jackson's settings, JPA and Hibernate mappings), and how a failure becomes a response. Each adapter is tested on a small fixture application in its framework. Order: JAX-RS with Gson and Spring MVC with Jackson, then servlets, Struts 1 and 2, then JSF |
| 21 | Success is the SQL inserting the record, not the status: a form shown again with a 200 is a failure, traced to the site whose condition held in what the agent recorded |

Beyond the adapters, the readers have to deal with: calls chosen at run time (dependency injection, handlers found by name, reflection, listeners), from the methods the first request entered or the container's registry; proxies that refuse by values (`@PreAuthorize` over the arguments); rules held as data (configuration rows, code values), whose values come from the starting data; rules in the database (constraints from the schema; triggers and procedures in [the PL/SQL plan](plsql-without-oracle-plan.md)); Groovy's dynamic calls, which only the methods entered show; and classes older than Java 6, whose `jsr` and `ret` instructions ASM's `JSRInlinerAdapter` removes first. Validation that runs after the response, in a background job, is reported, not solved.

### Secrets and logins

| # | Decision |
|---|---|
| 22 | A secret is a rule: the field must equal a value from one of seven places: the settings, an earlier response (body, header, cookie, `Location`), a page fetched with a GET (a CSRF token, a form's hidden field), the mail stand-in (a mailed code, a confirmation or reset token), the database (a token stored as text), the configuration (an HMAC key, a TOTP secret), or computed from a key and the clock (TOTP, a signature, a hash by the application's own encoder run as in decision 14). The bytecode shows which: `PasswordEncoder.matches`, a read from the session, a comparison with a stored token, `Mac.doFinal`. A hash can't be reversed, so a password checked against one is the value the core set earlier in the chain |
| 23 | The chain has four kinds of step: a request that adds a record, a GET (a CSRF token, a form page), a login as a given user (a role the request needs, maker-checker's second user approving), and a computed value. Logins cover Basic, API keys, form login with a session, OAuth tokens from the stand-in login server, JWTs signed with its key, and two-factor codes from the mail stand-in or TOTP; a session or token is sent again when it expires. A captcha, or single sign-on with no stand-in, is turned off by a [switch](../GLOSSARY.md#switch) or reported |
| 24 | Secrets stay out of the logs and the generated tests, as the `passwords` setting already keeps the login's |

The first application measured is the trial application's loan endpoint: its chain holds the loan product endpoint
(the largest validator), an active client, selectors (the loan type, the repayment frequency), records in a state, and
rules across records.

### What is written down

| # | Decision |
|---|---|
| 18 | For each endpoint, its rules, in `rules.json`: each rule's kind and where it was found, also as a JSON Schema. For each request, each value with how it was chosen (the document's example, the first value left, a unique counter, or the id an earlier named request in the chain returned) and the rules it meets. For each stopped endpoint, the failure traced to its site, as a reader defect or an application error. `SentValue` (its source and fit) is reshaped to this; it replaces the states on the log's `try` line |

## What stays and what goes

| Stays | Goes when the core is switched on |
|---|---|
| The evidence readers: the comparisons and methods entered recorded by the agent, the exceptions each request met, the SQL record, the endpoints' SQL, tables and foreign keys, routes, login, prerequisites, rows made with SQL | The search: `creates/tries`, `creates/states`, `creates/faults`, `binarychop`, `struck`, `offers`, `mismatches`, and the parts of `creates/text` nothing else uses |
| Fitting a value to a type, bounds, lengths and a pattern (`AllowedValues`, `PatternValues`): these become the narrowing of the rule kinds | Marker strings and `HeldMarkers` |
| `SentValue`, reshaped by decision 18 | The 13 field states and the bound of once per state |
| The logs' schemas, replay, the generated tests, the small lending API and its tests | |

Login, the order the run takes endpoints in, replay and the generated tests are outside the core and don't change.

## The steps

Discovery is built first, since the core can only send what discovery finds; then the core, as a new package beside
the current one, chosen by a test bench setting (decision 15).

**Measuring first.** An hour, offline: the existing analysis run before any request from the method that handles the
trial application's loan endpoint, and from those of its chain (the loan product, the client and its activation). What
it finds and misses sets the order of the discovery steps.

**Discovery.** A new package that starts from the method handling a request and runs before the first request. It
reuses the general `flow` code (control flow, post-dominators); the readers are written again against the new model
of a site. Each step is tested on small fixture applications.

| Step | What | Done when |
|---|---|---|
| D1. Sites | Every kind of site (decision 19), the conditions each depends on, each value followed back to the request | A fixture holding each kind of site gives each its rule |
| D2. Adapters | The five points (decision 20) for JAX-RS with Gson and Spring MVC with Jackson; exception handlers and mappers giving each failure's status | The trial application's loan endpoint and the small lending API each give their rules from their handlers |
| D3. Which endpoint adds to which table | From the entities or tables each endpoint's code saves (decision 4) | Each create of the small lending API is matched to its table before any request |
| D4. Reference data | Tables no endpoint adds to, and the starting records meeting the rules (decision 13) | A fixture endpoint needing a reference record finds one in the starting data |
| D5. Secrets | Where each secret's value has to come from (decision 22) | A fixture with each of the seven places gives each its rule |

**The core.** Each step is a thin slice, end to end on the small lending API, and passes before the next starts. Each
step adds the rule kinds it needs.

| Step | What | Done when |
|---|---|---|
| 1. One endpoint | An endpoint with no prerequisites: rules from the schema and the bytecode, values chosen, one request | It reaches the 2xx the current explorer reaches on the small lending API, and its `rules.json` lists each rule with where it was found |
| 2. Chains | Fields holding a stored record's id, with fresh prerequisites for each endpoint | Every endpoint of the small lending API with prerequisites reaches its 2xx, each chain replaying alone |
| 3. Selectors and cases | Cases from the bytecode's branches; one request for each case | A test endpoint with two selectors sends one request for each case, and each succeeds |
| 4. Records in a state | Command requests in the chain | An endpoint needing an active record reaches its 2xx through the commands |
| 5. Reference data | Starting records, else SQL kept in the baseline | An endpoint needing a record of a table no endpoint adds to reaches its 2xx |
| 6. Values code computes | Methods run in a separate JVM under the agent | An enum's lookup by name gives the field's allowed values |
| 7. Switch | The core becomes the default; the search is deleted in the same change | The small lending API reaches every 2xx it reached before; the trial application's loan endpoint is measured |

**The bar.** After step 6, the trial application's loan chain is sent on a fresh database, its login working: how much
of it succeeds with nothing learned from failures. Each failure is a reader defect, traced to its site.

## Open work

- **The spike's gaps** (decision 8): a check inside a lambda loses its link to the field; a field of a list's item
  loses the list; following every call doesn't end, so the walk is bounded by the methods a request entered; the
  column a field is written to by SQL the code builds itself needs data followed from the request into the statement.
- **Login on the trial application.** The last creates-only drive left every request with a 403 after the run's
  creates. The work on logging in before the first create is kept in a stash, to be redone for the new core.
