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

## Decisions, not paths

Agreed after path reading on the trial application's loan product kept 40,000 paths in one method and did not finish:
the core needs only the **decisions**, not the paths. A decision is a gate in the application's code that a request's
values, or the rows they point at, open one way or the other: one way on towards a 2xx, the other to a 4xx or a 5xx,
or on to a different successful behaviour.

- Each decision is read where it is, with what flows into it from the request, and never combined with the conditions
  on the way to it. Combining them is what multiplied the paths.
- Reading the code proposes; the running application decides. A proposal that is wrong costs one request, and the
  agent's record of the comparisons the request made shows which gate it met.
- Most of a create's behaviour is decided by the rows it points at, such as a loan's product, so a create's variations
  come first from its prerequisites' variations.

Also agreed: path reading records **only the gates the request can open and what flows into them**. On the loan
product create that is about 966 gates: 662 on the body and 304 on rows the request points at. It drops:

| Dropped | On the loan product create |
|---|---|
| The conditions on the ways to each gate, copied into each rule as its triggers | 19,214 conditions |
| Gates the code decides alone, such as a constant compared with a constant or a loop's counter, worked out and never kept | about 625 |
| Gates on the machine, such as the default locale | a few |

What flows into a gate (merged values, fields, calls' results, collections' contents) stays. Proposed, not yet
agreed: it stays as values only, a merged value keeping each value it may have but not the conditions for each, since
the gate that chose between them is recorded on its own.

Agreed since, from a spike on the loan product create:

- The core is a **graph of tests with outcomes at the edges**. A node is a test, a comparison or a switch in the
  application's code; an edge is one result of it, leading to the next test or to an outcome, the response the request
  ends in. Error sites, rules and triggers go. What can be worked out from the graph, such as whether an edge can only
  end in an error, is asked of it when needed, not stored.
- Each method's graph is built from its bytecode once, and the graphs are joined at calls. A call with one possible
  method is followed from the bytecode; one with several is decided by the methods the requests were recorded
  entering. On the loan product create that reads 1,105 methods in under a second, with a median of 2 chains of calls
  into a test.
- **The bytecode and the testing guide each other.** The graph chooses the next request: an edge no request has taken
  yet, with values from its test's operands. Each request's record (the comparisons it made with their values, the
  methods it entered, its SQL and its response) marks the edges it took, decides calls with several methods, ties a
  reader's call to the body field it reads, and shows exactly which node the graph has wrong where the two disagree.

What replaces the paths, and what of path reading stays, is being worked out from here; the sections below describe
the paths as they are built today.

## The graph of tests: how it is built

A draft, for review before any code. It builds only what is missing, and calls the code that already works.

### What it reuses

| Need | Working code it calls |
|---|---|
| Each method's control flow, and each instruction's successors | `Flow` |
| A test's operands, a call's arguments and what a method returns, with body reads as body fields | `MethodWalk`'s `Values`, run under `Summaries` as today, so a call into the JSON reader still reads as `body[minPrincipal]` |
| The comparison on each side of a test | `Reaching.cond` |
| A callee's operands in its caller's terms | `Substitution` |
| The methods a call may run | `Dispatch.targetsOf`: one from the bytecode; of several, those the requests entered |
| The status an exception escaping the handler gets | `ErrorMappers`, `ExceptionCodes` |
| A request's record: comparisons, methods entered | `ComparisonRecords`, `EnteredRecords`, `AgentReport` |
| The body field a comparison was of, and the values it shows the field takes | `FieldOfComparison`, `Taken`, `OrderedSides`, `FoundAmong` |
| Sending a request, with the login | the explorer's `Browser` and login |

### What is new

| Piece | Holds or does | Tested by |
|---|---|---|
| The model | A test (place, operator, two operands), a call (targets, arguments), an outcome (a return, or an exception's type); an edge from each result of a test to the next node. Plain values | Unit tests of each type |
| A method's graph | Built in `MethodWalk.run` beside what it builds today, from `Flow`'s successors, skipping instructions that are no node; tests decided by constants alone are followed through, not kept | Fixtures: a validator that records its errors, a switch, a loop over a list, a test on a field set by an earlier call |
| The whole graph | Each method's graph once, joined at calls; read from the handler | The dispatch fixtures (`Commands`, `Overridden`) |
| Questions to the graph | Which outcomes an edge can reach; whether every way on from it ends in an error; a test's operands in the handler's terms along one chain of calls | Fixtures, each question once |
| Laying a request on the graph | Its comparisons matched to tests by place, giving the edges it took and where it ended; where they disagree, the node | Recorded comparisons of a fixture written as the agent writes them |
| The next request | An edge no request has taken, toward a 2xx; the body change from its test's operands and the values the comparisons show | Fixtures |
| The loop | Send, read the record, lay it on the graph, choose again, until a 2xx and each variation found | First on a small application under the agent, then on the trial application's loans |

### The steps

| Step | Done when |
|---|---|
| 1. The model and a method's graph | Each fixture's graph has the tests, edges and outcomes its source shows |
| 2. The whole graph and its questions | The trial's loan product create builds in seconds, and `principal < minPrincipal` reads in the handler's terms |
| 3. Laying a request on the graph | Each recorded loan product request lines up with the graph, or names the node that differs |
| 4. The next request and the loop | The small application reaches each of its 2xx variations |
| 5. Loans | The trial application's loan create reaches a 2xx, and its variations are listed |
| 6. Path reading's paths go | `Reaching`'s ways, `Lifting`'s pairing, `SitePaths`, the rules and triggers, and the limits that bounded them are removed |

### The solver reads the graph

Agreed: the solver inside the application reads the graph. The path solver is kept as an alternate approach, beside
it, but gets no more work for now. Its term evaluator is shared: the merges, locales, loops and calls it evaluates are
the gates' operands.

| Piece | Holds or does | Tested by |
|---|---|---|
| A run of the body over the graph | From the handler's first node: a gate's edge taken where its condition, in the handler's terms, holds on the body; a call followed into the method it runs, with its arguments; ended by the handler's return or a throw the handler doesn't catch. A gate it can't decide takes the edge that can still reach a return, and is kept as undecided | A fixture validator run on a body that passes, one that fails, and one with a value only the application can compute |
| The route | The gates it passed, each with the edge taken, and where it ended | The same fixtures |
| The repair | Where the run ends in a failure, the last gate on the route whose other edge can still reach a return and whose condition reads the body: the body changed so that edge's condition holds, with the edits the path solver already makes for a condition. Kept where the next run gets past that gate | A fixture with two rules in turn, solved in two repairs |
| An error recorded, not thrown | A validator adding an error to a list it throws on later: the add is the failure, and the gate before it is repaired | A fixture validator that collects its errors in a builder |

The recorded requests still guide it where a gate is undecided (step 3), and the chain finding its own prerequisites
comes after.

Agreed: the graph is fixed before the solver is built on it, and a test proves it agrees with path reading. Path
reading is the reference: for each fixture handler, each path it finds is run over the graph, each gate taking the edge
whose condition the path holds and either edge where the path says nothing, and the run must reach the path's site. A
site of a kind the graph doesn't hold yet (a null use, a saved row, an error added to a list) is reported, not
failed, until the graph holds it. The same check on the trial application's loan create lists where the graph
disagrees. Then the graph is fixed where they disagree: calls made inside lambdas first, then the implicit failures,
a null use, a parse of a body text and a broken constraint, as outcomes in the same graph, each with the condition it
fails under and the status its error mapper gives.

Agreed: the graph gets a walk of its own. It reads each method as path reading does (its control flow, its values,
each gate's condition, each call's arguments and the methods it may run, and what the method returns and stores), but
builds no paths: on the loan create, removing duplicate paths took 47% of path reading's 117 s and lifting paths into
callers most of the rest. A condition is put into the handler's terms only along the route a run takes. Path reading
stays, as the reference the agreement test checks the graph against and for the path solver; the test is built
first, on today's walk, then proves the graph-only walk gives the same graph.

Agreed: for the trial application, the expected graph is extracted once for each of the three creates, the loan
product, the client and the loan, from today's walk, and kept as text: a line for each node, with its condition, its
calls and its edges. A graph-only walk's graph is compared with it, line by line, so the check runs in seconds with no
path reading. Where a real request shows a path the graph lacks, the missing nodes and edges are added by hand to a
supplement beside it, read with it.

Agreed: the two approaches become two implementations with common files, both kept, so their timings and accuracy
can be compared on the same endpoints. Where the code is now, and where it goes:

| Part | Holds | Packages now | Goes to |
|---|---|---|---|
| Common | Reading the classes, dispatch and the call graph; terms and conditions; exceptions and their mappers; each method's values, what it returns and stores; the summaries | `walk.classes`, `walk.terms`, `walk.exceptions`, most of `walk` | Stays |
| Path based, with the path solver | The sites, the paths to them, lifting a callee's paths into its caller, lambdas deferred; the rules files; the path solver | `walk.found` (paths and sites), the path parts of `walk` (`Sites`, `CallSites`, `Lifting`, `LambdaUse`, `TypedReads`, error lists in `Contents`), `walk.rules`, `walk.solve` | A package of its own, reached from the common walk only through one interface |
| Graph based, with rules | Each method's graph of gates, calls and outcomes; a run over the handler's graph; the graph kept as text; the walk from the handler to a return, keeping each edge's condition on the body as a rule, and the body chosen to meet them | `walk.graph`, `walk.agree` | Its own packages, built on the common walk alone |

Agreed: the graph approach keeps no model of rules. A gate's condition is the rule, and a request is made straight
from a walk to a return: the conditions on that route, in the handler's terms, are what the body must meet, values
are chosen to meet them, and another route to a return is another variation of the request. The route's conditions
are written out only where a person or a later step reads them: the ledger of why each value was chosen, the
generated test's description, and the disagreements with the API document. The rules model in `walk.rules` stays
with the path approach.

The first step is done: the walk has a switch, the summaries' `readingPaths`, which leaves the path parts out.
Next, the path parts go behind one interface the common walk calls at each call, lambda and site, with one
implementation that builds paths and one that does nothing, and then into their own package. A command runs both on
an endpoint and reports each one's time for each stage, and what each finds, against the same expected graph and,
once the graph's solver exists, the same requests' outcomes:

| Stage | Path based | Graph based |
|---|---|---|
| Make | Walk and build the paths | Walk and build the graph |
| Analyse | None beyond the paths | Reachability across the graph, if it is added |
| Choose the body | The path solver inside the application | The walk to a return, which needs no solver: at each gate the edge that can still reach a return, its condition kept as a rule on the body |
| Send | Requests until a 2xx | Requests until a 2xx |

Measured so far, the make stage on the trial application: loan product 3.3 s against 0.7 s, client 2.3 s against
0.8 s, loan 120.4 s against 4.2 s.

The graph holds the server errors as throws, each with the status its error mapper gives, or 500 where none matches.
A throw goes on from the first catch block that takes it, in its method or a caller. Each way a call may fail is a
gate before it, its failing side a throw:

| Failure | The gate | Thrown |
|---|---|---|
| A call on a value that may be null: from the body, or a parameter below the handler | `value == null` | A null pointer exception |
| A body's member read as a JSON type it may not be | `not number`, `not object`, `not array` | A number format or an illegal state exception, as Gson's reads |
| A parse of a text the body may give, a number, a date or a UUID, by the JDK's parses or a `NumberFormat`, also in a helper given the text | `not number`, `not date`, `not uuid` | A number format, a parse, a date parse or an illegal argument exception |
| A saved row's column that takes no null, or a text longer than its column holds | `value == null`, `value.length() > n` | A data integrity violation |
| A value a unique column, or a set of columns unique together, may already hold, read from the entity's mapping | `value taken in table(columns)` | A data integrity violation |

Whether a unique value is taken depends on the table's rows, which the graph doesn't hold, so the walk to a return
takes the side where it is free and the body is given a fresh value. On the trial application these are the loan
product's name, short name and external id, and the client's account number, email, mobile number and external id.

Agreed: the graph approach runs outside the application, as an ordinary client. The walk to a return chooses a body
for each route; each condition on the route is judged offline where it can be, on the body alone or on the stand-in
database's rows by SQL, and left open where only the application's code can decide it. The body is sent as a real
request. Where it fails, the exception the agent records for that request, by its type and the frame it was thrown
from, names the throw in the graph, and the gate before it is the condition to edit the body for, before the body is
sent again. A gate on a row no table holds is a prerequisite, made through the API by the create of that table first.

Agreed: the run puts a called method's gate into the handler's terms with [term expansion](../GLOSSARY.md#term-expansion)
alone: the caller's arguments in place of the parameters, and what a constructor or setter stored in place of a read
of that field. It keeps every part of the term, with no size limit and nothing dropped or cut: path reading's limit on
a term's size, and its shrinking (`Compacted`, `Branches.withoutBranches`, `Pruning`), are for its rules files and
are not used by the run. A term keeps its repeated parts shared, so nothing on the run turns a term into text or copies
its shared parts out.

Agreed, replacing a stub tried first: the run answers each call on an application's repository in a gate's
condition with the rows the query a request ran there found, and leaves a call no recorded query is matched to
undecided, both sides kept. The stub that answered every such call "found nothing" left no route to the return on
the trial application, as some lookups must find a row for a create to pass; the first request shows what the
database holds, and the next run uses its rows. The body choice then varies the body along the route: it searches
again with each condition on the body ruled out in turn, so a gate on the body whose sides meet again gives a body
for each side.

Agreed: the database gates are decided from the SQL the agent records, not from SQL built from the repository's
method names and the entity mappings. Each request's record holds each statement it ran, the code that sent it, the
values bound and the rows found. A repository call in a gate is matched to the statement sent from its place in the
code; that statement becomes the gate's rule (a row in the table with these columns equal to these parts of the body
must exist, or must not), and the run decides the gate by running it on the stand-in H2 with the next body's values.
Reads of permissions and settings come the same way, as lazy loading sends SQL too. A repository call no request has
reached yet stays undecided. Built so far: the agent writes the code that ran each statement on its
ran line, the record's reader carries it to the statement's values and rows, and the run answers a repository call
in a gate that doesn't read the body with the rows its query found, the query matched to the call where the code
that ran it calls the repository's method on that line. Next: the explorer gives the run the rows each request's
queries found, and a gate that reads the body is decided by running its query on H2 with the next body's values.

Agreed, how: each repository gate is supplemented with the query recorded at its call, and the run decides the gate
by running that query on the stand-in H2, not by reusing the rows the request found, so it reads the database as it
is now. A lookup that doesn't depend on the body runs with the values recorded; one that does runs with the next
body's values in place of those the body gave, each bound value matched to the body field that held it. A field of
the row found, such as its status, is read from the query's column it was written from, linked exactly and with no framework named. Where the
application's own code calls the result's column getter, as plain JDBC or a row mapper does, the bytecode is traced
from the field to that getter. Through a mapping library no path exists in the bytecode (which column goes to which
field is data the library builds at start-up), so the link is found with marker values: the found row's columns in
the stand-in database are set to values no two of which can be equal (numbers above 127, distinct texts and dates;
not its keys), the request is sent again, the value the gate compared, in the comparisons record, names the column,
and the row is put back. A marker the application can't take before the gate, such as a number it turns into an
enum, leaves the field undecided; taint tracking through every class is the fallback if markers miss too many.
Neither JPA's annotations nor a library's aliases are read, and no value is matched to a column by chance.

Agreed, first: a gate whose condition doesn't read the body takes the side the last request took there, as the
agent's comparisons record holds its outcome; the side depends on the application's state, which the request has
just shown. Only where every outcome recorded at that place agrees; else, or where none is recorded, it stays
undecided. The markers are for gates that read the body together with a row's field. The comparisons record keeps
500 a request and 3 a place, so a helper run for each field, as a number's reader is, has outcomes only from its first
three calls. Agreed, after the review's findings are fixed: the record is restructured. Each place is written once a
run, in a table; each request's outcomes are one line, or a file of its own named by its id, each outcome the place's
number, the call site it was called from, and the side taken; the kind and relation, which the bytecode holds, are
left out, and the values compared are kept only where they read the request's own data. Keyed by call site, an
outcome is matched to the gate the graph holds for that call, and the cap per place goes. Agreed, how the agent knows the call
site: the rewrite of each of the application's methods also pushes the method on a chain of its own for the thread
as it starts and takes it off as it returns or throws, the body wrapped in a try and finally; each call the method
makes is numbered as its comparisons are, and an outcome is written with the calling method and which of its calls
led there. No stack is walked. Agreed, which values are kept: before it sends a request, the explorer writes the places
whose values it wants, those the graph shows reading the request, by the shared numbering, to a file beside the
report named by the request's id; the agent keeps the values only at those places for that request. A recorded comparison is matched to its gate by the place the agent
numbers it with, its count among its method's comparisons, not by its line alone, as one line can hold several gates
(each part of an `&&` is a gate of its own). The agent and the graph count with one shared rule of which instructions
are comparisons, so the numbers agree by construction. Whether a gate reads the request is told exactly: a call on an object the
application built, such as a getter on a command built with the body's text, is expanded into what it reads (term
expansion through the builder), so a gate reading only what a constant set reads no request, and one reading the
text does. A gate that reads the request is left to the judge; neither a gate touching the text anywhere nor only
one naming a body field is the test. A gate that reads the body together with the application's own JVM state,
such as its default locale, is judged with that state's value as the application has it, not the explorer's: the
agent records the JVM's settings a gate can read, each read in a term is put in its place, and a read whose value
isn't recorded leaves the gate undecided: a property the agent hid, as a secret's or for the credentials in it, any
property where no settings were recorded, an environment variable, and what changes as the application runs, the
clock and random values. A property recorded as not set is null, or the default the read gives.

Agreed: a loop is not worked out when the graph is read; the graph marks it and the run goes round it. Each loop
over a list's items is marked at its test (a branch on an iterator's `hasNext`, one side going straight to the same
iterator's `next`) with its item, the side into the loop and the instructions inside it. The run goes round once
for each item, in order: the test is decided by whether the list has an item at the run's pass, and each gate in
the pass is judged with that item. Calls, throws and catch blocks inside the loop are followed as anywhere else, so
a pass that throws, breaks or returns ends the loop where the application's would. Once the run steps outside the
loop, the loop's last pass is kept, by its item and the passes of the loops around it. A value the loop sets, such as
`found`, is the one the last pass that set it set, else the one set before the loop; inside the loop, a value set in
an earlier pass is taken only where this pass's would agree, as path reading doesn't say whether this pass sets it
before or after it is read. A branch is taken only where no later branch may also be: a later branch left undecided
leaves the value undecided. Loops one inside another are judged the outermost first, each holding an item of its
own, so two loops over one list never share one, and an iterator made inside the loop gives its first item each
time round. Judged with no run, as path reading's paths are, a loop's item and a value it sets are undecided. A list
the judge can't count, and a loop over an array by its index, are gone round once and left undecided as before. A
loop is gone round only where each pass takes the list's next item as its term holds them: the iterator is the
list's own, made fresh, and the method takes no other item from it and doesn't change the list or pass it on. A value
set where no pass's item decides it, inside the loop on another condition, or on conditions of its own that may hold,
as after the loop, is undecided. A throw a caller's catch block takes, round the loop or anywhere on the way out, is
followed into that block, not taken as where the handler ends.
`LoopRunsTest` checks each case against what the real handler does with the same body.

#### Parked: reachability across the graph

Agreed: reachability across the graph, as an IFDS problem (interprocedural, finite, distributive, subset), is parked.
It would answer for the whole graph at once which body fields and which tables' rows each gate reads, and which gates
a prerequisite row reaches. It creates no requests: the walk to a return does, and the conditions on its route, put in
the handler's terms, already show the fields and rows each of its gates reads. It is taken up only if the walk needs
it: if walking route by route is too slow on a large endpoint, or the walk keeps taking routes a later gate makes
impossible. `Exits`, which finds the returns each node can still reach, is the smallest such problem and stays.

### Where it stands

| Step | State |
|---|---|
| 1. The model and a method's graph | Done: `walk.graph`'s `GraphReading`, run in `MethodWalk.run`, tested on a fixture validator |
| 2. The whole graph and its questions | Done: `HandlerGraph`, `Exits` and `Translating`. On the trial's loan product create, 958 methods and 1,336 tests, the graph and its ways out read in 0.1 s after path reading's 3.9 s; 842 tests read on the body in the handler's terms |
| 3. Laying a request on the graph | Built, tried outside the explorer only. The agent and the graph number each comparison with one shared rule, and a gate that reads no request takes the side the recorded request took; the judge computes with the application's JVM settings and judges a loop's items one at a time. All of it is so far run only by a program kept outside the repo |
| 4. The output files restructured | Built for the comparisons record: each place and method written once a run to a table, each request's outcomes in a file of its own named by its id, each outcome by its place and the call that led to it, values only where the explorer lists them, no cap per place; recorded sides matched by call. The other output files are still to look over |
| 5. The explorer running what step 3 built | Built as a command, `GraphCreate`, run against the application a drive kept running: the body chosen from the graph, then each request's recorded sides, the rows its queries found and the JVM settings laid on the graph, and the edits at the gates nearest its throw sent one a request. Each request lists no place whose values it wants kept. Prerequisites are given by hand as values; the explorer's own drive doesn't run it yet |

What was learnt on the way, on the trial application kept running:

- **A validator that records its errors in a builder.** The error is added inside the builder's method, so the
  builder's test has two sides that both return. Which side fails shows only in the list's contents, which path
  reading holds as a collection of each error with its conditions. A graph of tests needs the same: an edge that adds
  to a list a later test throws on is a failure, and that is found in the caller, not in the builder.
- **The solver inside the application works again on full paths.** With the dispatch of step 3 and the lifting of
  step 4 removed, it chose bodies the trial application created a loan product, a client and a loan from, each sent
  once as an ordinary request. Its path reading takes about 4 s for the loan product and 60 s for the loan outside the
  application, 140 s inside it.
- **Paths cut to their conditions on the body do worse.** Solving the loan product from its paths with every
  condition not on the body dropped left 219 rules firing, against none on full paths: the dropped conditions keep
  rules that can't hold together apart.
- **A chain that creates a loan.** A loan product, an active client and a loan on both, each body chosen by the
  solver inside the application and sent once, now create a loan with its principal and 12 repayments. Five defects
  in the solver stood in the way, each fixed with a test:

  | What went wrong | Why | Fixed by |
  |---|---|---|
  | A client sent inactive to clear a date check the application passes | A locale set before its branches was taken while a later branch might replace it, so the date was parsed in no locale | A value set before a gate's branches is undecided while a later branch is |
  | The same check, judged again | A builder's chain was remembered, and another term's calls changed the object | A call on a new object is run again for each term |
  | A loan switched to semi-monthly repayments, which then failed a rule tying the two frequency types | An edit was scored by the paths still firing, and turning off a whole mode cuts paths | An edit is scored by the sites still failing, each once |
  | A loan's principal left out, taken as 0 | A running sum's merge took its value before the loop, and the sum then threw | A merge holding a value carried round a loop is undecided |
  | A field given as null still read as present | The given value replaced the field with JSON null, which the application tells from a field not sent | A field given as null is left out |

- **What the chain still gives by hand.** The client is given as active, the loan product is given no start or close
  date, and the loan no first repayment date. Each is a state the loan's prerequisites need (the loan's report lists
  "closeDate is null" and the client's "isNotActive() is false") or a date the solver moves alone where several
  dates must move together. The solver changes one field at a time, so a body whose dates are all before a
  product's start date can't be repaired, and a first repayment date 30 days after disbursal is a rule it doesn't
  read: it is checked while the schedule is built.
- **A false failure left.** The solver judges the loan's `loanType` range check to fail on every body the application
  accepts: it reads the range's bound as the first enum constant's value through an array it can't evaluate.

### The graph's gaps

On the trial application, `GraphCreate` takes a loan product to a 2xx in 181 requests, a client in 6, and a loan
past its lookups and validation errors in 600 without a 2xx. Each request past the first is a gate the graph left
undecided before the first request. Agreed: each gap is closed by making the graph complete, not by a workaround in
the search, and the search is the fallback only for what the graph can't decide.

The first two to close, in this order:

| Gap | What happens now | The complete graph |
|---|---|---|
| The rows a create needs | A repository's find on a body field is answered only from the queries a request ran, so each lookup costs a request | Each find on a body field is a prerequisite in the graph, seen before the first request. It is decided as "Agreed, how" above says, with no framework named: by the query recorded at its call, run on the stand-in H2 with the body's values bound in place of those the request sent, so a query is learnt from the first request that reaches the find and every later body is judged before it is sent. Where no row fits, the row is made by the endpoint that makes it, through the API, and by SQL only where none does |
| Static initializers | A static field is read as itself, so a check against a static set the application fills, such as the keys it supports, waits for a request | A static field's value is read from its class's static initializer in the bytecode, as an enum constant's fields are (`ConstantFields`): a collection built from constants becomes a constant collection, and nothing of the application is run |

The others, to close after them:

| Gap | What happens now | The complete graph |
|---|---|---|
| Library calls on a route | A value read or converted through a library, such as a member of a parsed JSON object or a number parsed from text, is opaque, so a rule on the body is found by a failed request | A library method a route calls is read into the graph as the application's are, on demand |
| Lambda bodies | The agent doesn't rewrite a synthetic method, so a comparison in a method a lambda calls is kept with the call that ran the lambda, and `RecordedSides` matches it there | The agent rewrites lambda bodies, and `RecordedSides` matches each comparison by its own call |
| Fields of a row a find returned | A setting stored in a row, such as a product's options or the tables a create must fill, is opaque | Each field is linked to the query column it was read from, as "Agreed, how" above says: traced in the bytecode to the column getter where the application calls it, else found with marker values; then read from the row the query finds, as a prerequisite's state |
| Values worked out across many methods | A number an assembler works out from the body, such as a count of repayments, isn't followed back to the body | Term expansion carries the value back through each method to the body fields it reads |
| Gates the request never reached | The route search explores branches the request's records show it didn't take, and can't cross a large method | A gate with no recorded comparison, in a call the request returned from, is a branch the request didn't take |
| Seen states keyed by call-chain text | 2,000,000 steps run out of memory | Each call chain is a shared value, compared by identity |
| Calls deeper than 40 | A call past that depth is passed over | No depth bound beyond the graph's own cycles |
| Loops over a body's keys | Done: a key loop is a loop over a collection like any other, its items the map's keys, gone round once per key with the key bound, each gate judged on that key at run time; nothing about loops is worked out in the graph. The map the application parses from the request's text is the body itself, so a loop over its keys goes round the keys of the body sent, whatever parser the application uses, and the parser is not run. The body choice and the edits near a throw judge each gate in the passes it was passed in, and a gate on a key offers leaving that key out. Still to do: a second loop over the same keys in a method shares the first's key; a key removed by the iterator isn't seen | The two still to do: name a key loop by the place it takes its key, as an item loop is named |
| A check on each key inside another call | Not recognised as a check on each key | The check is read wherever the key is |
| A gate deciding whether a field is checked, reading no body field | The body gate before it is offered instead | Agreed: this moves into the graph. The deciding gate is the one the field's check is control dependent on, found from the post-dominators the walk already works out, whatever it reads; `NearGates`' choice of the gate just before goes |
| Values tried as a range | Each candidate, such as -1 to 4, is a request | The value is chosen from the gate's condition, once |
| Fixed locale, date format and date | `EditValues` holds them | Agreed: this moves into the graph. Each is the argument the date parse reads it from: the body's own locale and format fields, and the business date where the code reads one; the fixed values in `EditValues` go |
| A server error after an edit | May be counted as progress where the edit broke a field's shape | The shape is a rule in the graph, judged before sending |

### Next, as agreed

| Order | What | Done when |
|---|---|---|
| 1. Push what is built | The key loops, the static initializer values and the fixes the review of them found, committed; mutation testing, then the full check, then a push | The weekly mutation testing workflow's thresholds pass on the agent and the dialects, `./gradlew check` passes, and main is pushed |
| 2. Remove the old explorer and path reading | The graph core is the only core, in this agreed order: first, delete what the graph doesn't use (the agreement test of the graph against path reading, the rules file and its trial, the solve hook and its programs, the earlier engine outside `paths.walk`, the path solver's `Solving`, `Round`, `Judging` and `Tries`, and the old explorer's halving, ledgers, tries and offers); then the loop's drive runs each create through the graph: the explorer's [harness](../GLOSSARY.md#harness) stays (the login, the order of creates, the GETs, updates and deletes, the behaviours, `explore.jsonl` and `explore-results.jsonl`), and `CreatesFirst`'s one place that builds a create's run builds a run on the graph's solve and edits instead, sending through the explorer's own sender so each request is a behaviour and a line of the log; prerequisites come only from the graph (agreed): a repository gate reading a body or path field names a row the create needs and the table its query reads, the create whose recorded insert goes into that table is its maker, and before a body is chosen the run makes each such row through its maker's API, its own prerequisites first, putting the new id in the field and recording the chain for the generated test; the order of creates by path depth (`CreatesByDepth`) and the newest row's id (`ParentRows`) go, the frame running a maker when a create's graph asks for its row; then everything behind how a create chose its values goes (the halving, ledgers, tries and their states, offers, value sources, and the earlier engine outside `paths.walk`); last, the building of paths to error sites is cut out of the walk the graph is read in. Whatever the graph still uses is moved to its packages first, and tests, fixtures, schemas and docs go with what they cover | No class of the old explorer or of path reading is left; each module's tests pass; the loop's drive sends each create through the graph and its acceptance step and generated tests run on what it writes |
| 3. The static gaps left | Each in the graph, as the table above says: the deciding gate from the post-dominators, the date parse's arguments, library calls on a route, values across methods, calls past 40 deep, values chosen from a gate's condition once, a field's shape as a rule, seen states by shared call chains, a check on each key inside another call, and key loops named by their place | Each has a fixture test, and the trial's three creates still reach their 2xx |
| 4. The dynamic gaps | Discussed separately before any is built: rows, settings held in rows, lambda bodies, gates a request never reached | Agreed in that discussion |

Where step 2 stands:

- What the graph doesn't use is deleted.
- Prerequisites from the graph are built, and the hand tool `GraphCreate` runs through them. A table's maker is the
  create whose code saves rows in it (`Makers`), so no request is needed to know it. A row is found needed in two
  places: on the route chosen before the first request, and on the route to the throw a request met, where the last
  gate is a lookup that found no row. The chain logic is `GraphCreates`, and its real implementation is
  `GraphThrough`.
- On the trial application's loan, the loan threw at its product's lookup, and the run went on to make the loan product
  through its own create. The loan product got no 2xx in the time limit: its checks are the static gaps of step 3.
- `GraphRun` runs creates through the graph over a wire its caller gives. The hand tool uses it, and `CreatesFirst` can
  send through the explorer's own sender, so each request is still logged and kept as a behaviour. The switch of
  `CreatesFirst` to it is built but waits for the new small API below. Switched, six of the explorer's
  end-to-end tests on the old small lending API fail, as the graph can't read that API. `StagedCreates`, which runs a failed create again from a
  stage's starting rows, goes with the switch: each create makes its own rows.
- Agreed: the graph run is tested on a new small API built for the graph, not on the small lending API. Its handlers
  are methods that read a JSON body, as a real application's do; its SQL runs on H2, and its routes are written as the
  agent writes them. The small lending cases that matter are carried over one by one. The small lending API, built for
  the old engine (its creates take a map, its comparisons are written by hand, and it registers no routes), goes with
  `CreatesRun` in step 2(c).
- The new small API is built, in the explorer's tests as `lendingapi`: an office, a client in an office, a loan product,
  and a loan to a client on a product. Its rows are entities with their tables named, read and saved through
  repositories over H2, and it records its SQL, exceptions and routes as the agent does. Its ids start at 100, so an
  example in the document can't pass for a key by chance. Through `GraphRun`, a loan succeeds with its client, the
  client's office and its product made first through their creates, and its principal's rule (above nothing) is read
  from the code where the document's example breaks it. A loan product's short name has a fixed length, and the
  document's example has it, as the graph doesn't read a check of a text's length yet: that is the trial's
  fixed-length gap of step 3, and the example is to break it once the graph reads it. Its handlers' comparisons aren't recorded, as the agent's rewriting of classes isn't run in a test.
- `CreatesFirst` runs its creates through `GraphRun`, and `StagedCreates` is deleted. The explorer's end-to-end tests the switch broke
  moved to the new API, which gained a loan's read and delete and a charge created under a loan's id: every route
  gets a 2xx, a charge is made on a loan made for it before any loan is read, a delete removes a loan made for it and
  is sent no more after its 2xx, a creates-only run sends only creates, each with an id of its own, and a targeted run
  sends only its target after the creates. The small lending tests they replace are deleted.
- A create under a row's id gets its row from the graph, as a body field does: a handler's parameter bound to a path's
  variable (`PathSlots`, by `@PathVariable` or `@PathParam`) passed to a repository's find needs a row of that
  repository's table, made through its create, its key put in the path.
- A field of the document's own example is reported as one the code doesn't take only where the graph shows it:
  sent beside the body that succeeded, with its value undecided, it leaves the handler no route to its return, where
  the body without it has one (`GraphSolve.isNotTaken`). An undecided value is kept out of the body's text, so code
  that parses the text, as a reader of the body into a class, sees the field absent. Being left out of the body is no evidence, as the graph tries leaving a field out first,
  and a field whose example fails a check may take another value.
- The graph's classes are read once for the explorer's run: `GraphRun.open` gives a session that runs creates as often
  as asked, for each fresh row too, and the explorer closes it at its end.
- A path's variable is found on the handler or on a method it implements, as a controller implementing an interface
  made from an API document keeps its annotations there; boxed for a find, as a `long` is; and named by the names the
  compiler kept, else by the local variables. The body's parameter is found the same way.
- The isolated runs from a stage's starting rows are deleted with the depth order (`CreatesByDepth`): nothing ran them
  once `StagedCreates` went. Their schema goes too. The glossary's stage, isolated run, starting rows and write
  sequence stay while [the explorer plan](explorer-plan.md) uses them, and go when it is marked superseded.
- Lost with the switch, each still to be built in the graph:
  - a rejection of a field beside another, as a fixed length beside a percentage, which only the old engine found;
  - a command a create sends to put a row in the state another create needs, as a savings account activated;
  - a fresh row's create run again from the same values may break a unique key, as a name already taken, which the
    old engine's salt avoided;
  - a fresh row's create makes its whole chain again, each maker's row too, where a row made earlier would do.
- Next: step 2's remainder: `ParentRows` and `FreshRowsByCreates`' guesses go, and the chains are recorded for the
  generated tests.

## Words

| Word | Meaning |
|---|---|
| [body](../GLOSSARY.md#body) | The JSON a request sends |
| [request's values](../GLOSSARY.md#request-s-values) | Every value a request sends: in its path, its query and its body |
| [error site](../GLOSSARY.md#error-site) | An instruction that ends a request in an error |
| path | The conditions under which one error site runs, from the method handling the request: a conjunction of conditions, each a comparison of two values in terms of the request |
| path reading | Reading every path to an error site from the bytecode, outside the application and before the first request, |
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
| A use of a value read from the body that throws when the field is absent: a method called on it, a field read from it, unboxing it, or reading its length. The site's condition is the field being absent, and the request ends in a 500 | `principal.multiply(rate)`, where `principal` is null when the body leaves it out |
| A call on a value read from the body that throws an unchecked exception on some values, the request ending in a 500: a number's parse, an enum's `valueOf`, an index into a list | `Long.parseLong(body[id])` on text that isn't a number |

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
| A value past a size bound becomes an opaque value: its formula is dropped, and the body fields and rows it reads, its recipe, and the cause and place are kept ("Opaque values"); a merged value past it keeps its values but not their conditions | Memory, on the largest endpoints, with nothing a rule needs lost |
| 16 calls deep, a bound on paths for each site, each bound logged when it is reached | A bound reached is a reason a rule may be missed, not a silent loss |

### Opaque values

Each value is written in terms of the request, up to a size bound. A value holds two things, kept apart:

| Part | Size | Past the bound |
|---|---|---|
| The body fields and rows the value reads | At most the body's fields | Always kept |
| The value's formula | Grows with every call and merge | Replaced by a recipe: the call and the recipes of its arguments, not expanded |

A value whose formula is replaced is an **opaque value**. It holds the fields it reads, its recipe, and why its formula
was dropped and where. A field read on an object a static factory makes is the argument the factory stored in that
field, as for a constructor, and a made object is a set of fields, each with its own room. So reading one field of a
large object doesn't depend on the rest of the object.

A condition on an opaque value is decided inside the application by running its recipe: its arguments are evaluated,
and its method is run. A loan's schedule, and so the number of its installments, comes from running the application's
schedule code on the chosen body. While the solve runs, the airgap agent blocks every statement on its thread that
could change rows (see "The solve's safety" below), so a recipe that tries to save a row is stopped before the
statement reaches the database, and its condition is left undecided, with that as the cause.

### The rules file

Path reading turns each endpoint's paths into rules and writes them as one JSON file per endpoint, beside the paths
file, with its JSON Schema in `schema/`. The paths file is a binary cache, stamped with a hash of the application's
classes and of path reading's version, and written again when either changes. The rules file is the record people
read, the one the solve chooses the body from, and the one each step's "done when" checks.

Path reading writes the same file from the same classes, whatever order they are found in. Classes are read in the
order of their names, so each class's subtypes, and the implementations a call may run, come in that order. Where
path reading stops depends on the two methods of a call alone, never on the way it was reached: before the walk, the
handler's call graph is read (each call's methods from the same dispatch the walk uses, and each lambda's), with each
method's fewest calls from the handler and the groups of methods that call each other. A call is cut where its method
is more than 16 calls from the handler, or within a group to a method no further from the handler than the caller, so
a recursion is followed down and stops where it comes back. So each method's summary is walked once and kept by its
method. Code outside a handler's walk that asks for a summary (the rows' columns, a constructor's stores) starts a
call graph of its own. A field's value is kept only where no bound was reached while it was followed. A bound that
leaves something out of the rules, such as the most paths a method's walk keeps (40,000), is listed in the rules
file's `bounds`, by the method in full and where it stopped, so the rules never look whole when they are not. Agreed: a rule is decided "by running the application's code" only where nothing else can decide it. Most that
were so decided are not: a small static method or an enum's lookup on other body fields (a locale read from its text,
an enum from its number or name, a check of which constant it is) is followed into the term it returns, and an enum's
lookup read as a closed table from its bytecode; a body read reached through a bean looked up by name is read as a
body read; and a rule waiting on a row the body names (a product found by its id) needs that row as a prerequisite,
which is not running the code. Each rule is decided one of four ways: from the bytecode; needing a row, a
prerequisite; needing a switch, such as the business date; or undecided, with its cause. A method's returned term is
put in place of the call wherever it holds nothing unknown, no call into the application and no merge whose conditions
were lost; an enum's methods inherited from the JDK (`name`, `equals`) and its lookup tables filled from `values()` are
read from the bytecode; making a value object is no call to run. "By running the application's code" is left only for
what none of these decides. A
method keeps its paths to each way a site ends (its instruction, kind, code, arguments and exceptions), whatever calls
reached it: a path another of them covers is dropped, and two that differ only in one condition holding or not are
merged into one without it. A branch that doesn't decide whether a site is reached, such as which of two calls
reaches the same check, then doesn't double the paths, and the loan's create keeps about 20,000 paths, under the
bound, where it reached 40,000 before. A test walks
the fixtures with their classes listed in reverse and compares the files, and the trial of a real application's rules
runs path reading twice and compares them.

There is one rule for each check: an error site's instruction, with the code it reports and the fields it checks
there once lifted to the handler. A check in a method many callers share, such as a validator's "not null" called once
for each field, is a rule for each field; the same check on the same field reached by many calls is one; two sites on
one line are two. Paths that
differ only in conditions off the body (the user's rights, the tenant, a setting of a row the chain made) are merged,
and each distinct condition on the body that reaches the site is a case. Each rule holds:

| Part | Example |
|---|---|
| The site, and the status it ends the request with | `LoanApplicationValidator:1678`, 400; a null use in the schedule code, 500 |
| Its kind, the kind of its cases, complex where they differ | required, conditionally required, simple, complex, prerequisite, not on the body |
| The fields it checks | `fixedEmiAmount`, `principal`, `numberOfRepayments`, `productId` |
| Its triggers: the ways the check is reached, as alternatives, each the conditions on other body fields one path holds before the check, which hold together; the same set written once. A field is left out by meeting no alternative, and required by meeting one | `[["fixedEmiAmount is sent"], ["charges are sent", "a charge has an id"]]` |
| Its cases, each as text | the number of installments is at least the product's minimum |
| How it is decided | from the bytecode; by running the application's code, with the recipe; or undecided, with the cause: cut at a bound and where, the method tried to change rows, too deep |

A loan rule decided by running:

```json
{"site": "LoanApplicationValidator:1678", "status": 400, "kind": "complex",
 "fields": ["fixedEmiAmount", "principal", "numberOfRepayments", "productId"],
 "trigger": "fixedEmiAmount is sent",
 "cases": ["installments of the schedule >= the product's minimum"],
 "decided": "by running the application's code",
 "recipe": "LoanScheduleGenerator.generate(...) on the chosen body"}
```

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

The body is chosen from the rules file, in this order:

1. Start from the API document's example body, with the ids the chain gives.
2. Check each field of the example against all its simple rules together: its type (from the typed read), a set of
   values, ranges, a date's format and range, a length, a pattern, a row's id. Keep the field where it meets them all.
   Otherwise build one value from the rules' kinds, as the table below sets out, and leave the field out where no
   value meets them and no rule requires it.
3. Add each required field the example lacks, with its value built as in step 2.
4. For each trigger the body meets, add the field the trigger requires, or check the field the body already sends, as
   in step 2. Repeat until no more fields join. Where the field can't be given a value that meets its rules, and the
   trigger's own field is optional, leave the trigger's field out.
5. For each complex rule and each prerequisite, choose only the fields it reads, from candidates in the same fixed
   order, judged in the application.
6. Judge every path once on the body. A path that fires is a defect in the readers: the endpoint stops and the path is
   reported with its rule, as decision 5 sets out, and the solve doesn't change the body. A path left undecided is reported, and the
   field it reads stays in the body.
7. Send once. The log holds, for each field, the rule that chose its value, and for each field left out, the rule
   that left it out.

A value is built from the kinds of the field's simple rules, each source tried in this order:

| Rules on the field | Value | Source |
|---|---|---|
| Any | The example's value, where it meets every rule | `EXAMPLE` |
| A set of values (an enum, constants compared with `equals`) | Its first member, in the order the code holds them | `SET_MEMBER` |
| Ranges | The lowest value inside all of them; a date in the body's format and locale | `IN_RANGE` |
| A length | The example's text padded or cut to fit, else a filler of the least length | `FITTED_LENGTH` |
| A pattern | A text built to match the regex, the example's text kept whole where it can be: the shortest text of the pattern's automaton, intersected with the example's text as a prefix and with the length's limits, with brics automaton (BSD, Java 8, no dependencies); today's trying of fillers where brics can't read the pattern | `MATCHING` |
| A row's id | The id the chain made, or the one given | `ROW`, `GIVEN` |
| A unique column | A value no stored row holds | `FRESH` |
| Only a type | A plain value of the type the typed read shows: a number for `getAsInt`, text for `getAsString` | `OF_TYPE` |

The locale and the date format are the run's settings (R5), not guesses from a field's name. Each value is a
`SentValue` holding its source, and the log shows each field's source and the rules it was built from. Fitting to
bounds, lengths and a pattern reuses `AllowedValues` and `PatternValues`, moved from the explorer into path reading's
module with `SentValue` and `ValueSource`, whose members become the sources above.

The choice is the same from run to run: candidates are ordered by their source, not by a field's name or by hash
order; the time limit can stop a solve but doesn't change the body it returns; and a test runs each fixture's solve
twice and compares the bodies.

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

The fixes to the repair loop the spike chose the body with (an edit's cost, pairs of edits, leaving out the fields of undecided paths, the example's fields staying unless a path fires) go with that loop, replaced by the body chosen from the rules. Each failure stays as a fixture the new choice must pass.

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
| 6 | The model is the paths to error sites, each a conjunction of conditions over values in terms of the request, evaluated three ways. Each condition is classified once, when it is read: a field present, a field against a constant or a set, a field against another field, a row that exists, a row's column in a state, a value the code computes, a switch, the user and tenant. Path reading turns the paths into rules, one for each site, and writes them in the rules file; the body is chosen from the rules, and the paths are judged to check it ("Choosing the body"). The rules file is also the record for people, for comparing with the API document and for the generated tests' names. This replaces one class for each kind of rule ([The explorer's core chooses a POST endpoint's body from the paths to its error sites, and a rule is a view written beside them, not the model](decisions/0130-the-explorers-core-chooses-a-post-endpoints-body-from-the-paths-to-its-error-sites-and-a-rule-is-a-view-written-beside-them-not-the-model.md)) |
| 7 | The body starts from the API document's example. Each field of the example stays where it meets its rules, and gets a value from the rules otherwise, by the steps in "Choosing the body". A column with a unique index gets a value no stored record holds, from a counter fixed for the run. The same body every run |
| 8 | No marker strings. Fields are tied to checks by the name the code reads, followed through every call. The request's recorded comparisons and SQL, and the methods it entered, confirm the ties; a tie found by neither is a gap in the analysis |
| 9 | An undecided rule doesn't take a field out: the request sends each field of the example that meets every rule decided for it, and each undecided rule is reported. A failure the request then meets is traced to its site (decision 5). Each field left out is logged with the rule that left it out. This replaces the groups of optional fields and halving |
| 10 | A selector's cases are read from the conditions on its paths: each value a condition compares the field with is a case |
| 11 | One request for each case of each selector, with the other selectors at their first case, each with fresh prerequisites and each its own generated test. The number of requests grows by addition, not multiplication |
| 14 | Values only the application's code computes come from running that method on known values, inside the running application (decision 27). Outside it, as for a fixture, they come from a separate JVM on the application's class path, under the airgap agent, and only methods whose bytecode shows no database, file or network use. A method that throws with no argument from the body is unknown |
| 27 | The body is chosen inside the running application: the agent hooks each handler, and a request carrying a marker runs the core with the handler's real arguments, user, tenant and database. The paths are read outside it, once, and written to a file, so the application's memory holds only one endpoint's paths at a time. Each solve has a time limit, and what is undecided at it is logged as such |
| 25 | A condition on nothing from the request holds: the generated test runs as the same user and tenant |
| 26 | Every bound the analysis has (calls deep, paths for each site, a value's size, ways for each value, field hops, ways to reach a site) is recorded on the rule it affects when an endpoint reaches it, as the cause of that rule being undecided |
| 37 | The body is chosen from the rules in a fixed order. The solve doesn't use a repair loop, weights, rounds, costs for edits or pairs of edits. A path that fires on the chosen body is a defect in the readers, fixed in path reading with a fixture test, not worked round in the solve |
| 38 | A value past the size bound keeps the body fields and rows it reads, its recipe, and the cause and place; only its formula is dropped. A condition on it is decided by running the recipe in the application, with its writes blocked |

### Failures

| # | Decision |
|---|---|
| 5 | A failure the paths didn't predict is a gap in the analysis. The endpoint stops, the failure is traced to its site, and the fix goes in the analysis, in general, with a fixture test. The core doesn't change values in the run |
| 16 | A 5xx is a failure like any other: the endpoint stops, the exception's frames are traced to the site, and it is reported as a gap in the analysis (a site the paths missed, such as a typed read) or an application error (no value from the request reaches the site). No retries |

### Sites and frameworks

| # | Decision |
|---|---|
| 19 | A site is anything that makes a request fail, all read before the first request: a throw not caught in its own method; a response returned with a status of 400 or more (`ResponseEntity.badRequest()`, a JAX-RS `Response`, `ResponseStatusException`); a status set on the servlet response (`sendError`, `setStatus`); an error added to a list the framework or the application reports (`BindingResult.rejectValue`, Struts `ActionErrors` and `addFieldError`, JSF `FacesMessage`, an application's own list); a typed read of the body; a use of a value read from the body that throws a `NullPointerException` when the field is absent, or a call on such a value that throws an unchecked exception on some values (a number's parse, an enum's `valueOf`, an index), each ending the request in a 500; and a framework check read from declarations. Exception handlers and mappers show each throw's status |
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
| 18 | Path reading writes, for each endpoint before the first request, the paths, as a binary cache stamped with a hash of the classes and of path reading's version, and the rules file, as JSON with a schema ("The rules file"). For each request, each value with how it was chosen (the document's example, the rule that chose it, a unique counter, or the id an earlier named request in the chain returned) and each field left out with its rule. For each stopped endpoint, the failure traced to its site, as a gap in the analysis or an application error. `SentValue` (its source and fit) is reshaped to this; it replaces the states on the log's `try` line |

## What stays and what goes

| Stays | Goes when the core is switched on |
|---|---|
| The evidence readers: the comparisons and methods entered recorded by the agent, the exceptions each request met, the SQL record, the endpoints' SQL, tables and foreign keys, routes, login, prerequisites, rows made with SQL | The search: `creates/tries`, `creates/states`, `creates/faults`, `binarychop`, `struck`, `offers`, `mismatches`, and the parts of `creates/text` nothing else uses |
| The general flow code (control flow, post-dominators), rebuilt on the new model of a value | `FrameRules` and the readers that read a rule from the nearest check, once the analysis replaces them |
| Fitting a value to a type, bounds, lengths and a pattern (`AllowedValues`, `PatternValues`), moved into path reading's module: how a field's value is built from its simple rules | Marker strings and `HeldMarkers` |
| `SentValue` and `ValueSource`, moved into path reading's module, `ValueSource`'s members made the sources a value is built from (decision 18) | The 13 field states and the bound of once per state |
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
| The solve's safety | The airgap agent blocks each statement that could change rows (anything but a query) on the thread a solve runs on, before it reaches the database, so solving changes no rows. The mark is on that thread alone and only while the solve runs: the explorer's real requests, and everything else the application sends, run as ever. The block is a feature of its own in the agent, its own advice and class, not part of the SQL record. Reading the bytecode for writes was tried first and dropped: it was a guess, blocking reads it couldn't prove safe and missing writes it couldn't see |
| Results on the trial application | The chain runs from the stand-in database with nothing changed by hand. The loan product is solved in about 13 seconds and created on its first request, its unique values made fresh. The client is solved in about 6 seconds and created on its first request. The loan, given the new product's and client's ids, is solved in about 47 seconds. One choice is still wrong: the solve leaves out the principal, which the validators allow, and the schedule the application then computes has no installments. With the principal sent, the loan is created |
| What the loan still needs | The repair loop leaves out the principal to clear a check that runs only while `disbursementData` is sent, then leaves out `disbursementData` for another check, and keeps the principal out. The loan create has no check that the principal is present: the code computes the schedule from it. Path reading lists no site for the principal: the schedule's arithmetic on a null principal throws a `NullPointerException`, a site path reading doesn't read yet. With null uses as sites, the principal is a required field, and choosing the body from the rules (R2 to R4) sends it |
| The explorer | Still wired to the earlier engine (`explore.paths.calls`, `bytecode`, `evaluate`, `choose`, `run`, `expressions`) through `ChosenBodies`. |

## The bugs the rules review found

A review of the trial application's three rules files found these. Path reading's come first: each is fixed from a
fixture test that fails before the fix, in the order below, as each needs the one before.

### In path reading

| Bug | Where | What goes wrong | The fix |
|---|---|---|---|
| A term's size limit drops conditions | `Substitution.smaller`: compaction, then `Branches.withoutBranches`, then `Pruning` | A substituted term over 150 nodes loses every merge's conditions and is cut, and nothing says so. Then a merge reads as "any of these values", so a wrong value looks right | Keep terms small by sharing their repeated parts, not by dropping them; a cut that remains is listed in the rules file |
| A call's returned value is put in place only where judged worth it | `CallSites.returnedBy`, `Receivers.worthLifting` | A method returning a merge of constants chosen by its arguments stays a call, so the caller's constants never choose the value | Put every known returned value in place, once terms stay small without dropping |
| Merges inside conditions keep no conditions | `Values.gated`, two levels deep | A value set on branches whose own conditions read another merge becomes "any of these" | Keep them, with the same sharing |
| Constants are worked out through the JDK only | `Evaluation` | A library call on constants, such as a blank-text check, is not worked out, so a path it rules out stays | Work library methods out from their bytecode, as the application's are |
| A flag set in a loop keeps no conditions | A loop that sets `found` when an item matches | The flag is `anyOf[0, 1]`, so a rule that each listed id names a row reads as "not on the body" | Keep the conditions of a value set in a loop, as of one set on branches |

Fixed, with its test waiting on the second bug: a value set on many branches kept only its first four values and,
past four ways or eight conditions, no conditions. It now keeps every value with its conditions, and where it is put
into a caller, each value the caller's arguments rule out is dropped; a field read on such a value keeps them too.
Built earlier: a condition on constants is worked out where each path is kept, through the application's methods
and the JDK's value classes.

Fixed so that change is sound: past the ways to an instruction listed (the limit `ways`, a setting), one more way
stands for the rest, a condition nothing decides, so a check on the ways listed never rules a site out; the limit
reached is listed in the rules file. A condition on a value nothing knows, such as a cut term, never contradicts
another. A collection's elements keep their conditions when one is left, as each is added only under them.

Fixed: limits reached without saying so. Each of path reading's limits is a setting in `Limits`, given by name
(`ways=32 termSize=300`), and each one reached is listed in the rules file's bounds by its setting and value, so a
person sees what to raise; `exceptionHops` shows instead in the code it leaves unknown. They are of two kinds:

| Kind | Settings | Past them |
|---|---|---|
| Paths may be missing | `paths`, `callDepth`, `deferredCalls`, `deferredWays` | A method's remaining instructions, a call's remaining paths, the calls of a method too deep, or a lambda's call are not read |
| A value is less exact | `ways`, `termSize`, `gatingDepth`, `valueDepth`, `fieldHops`, `factoriesFollowed`, `elementsHeld`, `exceptionHops`, `evaluationDepth` | One way stands for the rest, a value loses its conditions or becomes unknown, or a condition is left undecided; no path is lost |

A fixture reaches each, with the setting at its least, in `LimitsTest`. The trial's cases file gives them as
`limits`. The solve's limits, which bound how long it runs rather than what is read, are not among them.

Fixed: the methods a call may run. A call on an object reads the method its class declares or inherits and each
override in a subclass; a static call, or a call of a constructor, a private method or a superclass's method, reads
only the one declared. Of several, those the requests were recorded entering are read. Reading every one where the
requests entered any was tried and dropped: on the loan product create a call of `toString` then ran 2,365 methods.
Where no record holds any of them, the earlier choice stands: all of a few, and of many those whose annotations' text
the handler loads.

### Outside path reading

| Bug | What goes wrong | The fix |
|---|---|---|
| A column's constraint is put on every body field its value mentions | A not-null column whose value is the body's field or, where that is blank, a generated one, makes the field required | The constraint becomes a condition on the column's value, read as any site's condition is |
| Identical trigger alternatives are kept | One rule lists the same alternative 62 times | Merge equal alternatives |
| The agreed cleanups | The rule's own check worked out in several places, two builders of triggers, two tables of opposite operators, choices where the first wins without saying so, the `finally` fix, entity naming, the artefact rules | As agreed |
| Settings that decide a request are not a kind of rule | Maker-checker, the business date and permissions show only as "not on the body" | Switches, as the application switches plan says |
| The status comes from the exception mappers | A database refusal shows as 403, from one mapper | The status the servlet response is given (R8) |
| The trial reads no library jars | Library classes are partly unknown, such as a type token's parent | List the trial application's libraries in its class folders |
| The fallback choice of a call's targets reads annotation text | It leans on how one framework names its handlers | Replaced by the record of what ran (R8) |

### Why there were so many

- Path reading keeps itself fast with limits that drop information, and says nothing when one is reached. A merge
  that lost its conditions still reads as a valid term, so the error shows only far away, in a rule.
- The fixtures are small and never reach the limits. Only the trial application does, and its rules files were
  approved by what changed between runs, not checked whole against its source.
- Several choices were made for what one run showed, such as which returns are worth putting in place, rather than
  as general rules.

From here, each limit is listed in the rules file where it is reached, each has a fixture that reaches it, and a
trial's rules file is checked whole against the application's source before it is approved.

## The order from here

Each step is tested offline on fixture classes first, and measured on the trial application only after its tests
pass. Timings are taken on mains power with nothing else running. Every run on the trial application has a time limit and is recorded with JFR, the recording written to a file 2 minutes after the run starts, so a slow run shows where its time goes before it ends:

| Run | Time limit | Recorded by |
|---|---|---|
| Path reading for one endpoint | 2 minutes | `-XX:StartFlightRecording=duration=120s` on its JVM |
| One solve in the application | 90 seconds, the solve's `seconds` | The solve itself, through `jdk.jfr.Recording`, written at 2 minutes or when the solve ends |
| The chain of three endpoints | 6 minutes | Each solve's recording |

A run that reaches its limit fails and is not run again until its recording shows why.

| Step | What | Done when |
|---|---|---|
| R1. Finish what is open | Path reading's speed: the loan's takes 56 seconds, against 58 before the review's fixes and 151 after them. Since then each shared term is substituted once for the same arguments, which takes the loan's to 8 to 10 seconds, loan products' from 33 to 4 and clients' from 9 to 3, with the same paths and rules. A constant holds only values hashed by their content, so a term read from a file equals the one the solve builds. The solve's writes blocked by the agent at JDBC, on the solve's thread alone, and the bytecode write check (`Makers.writes`) deleted. The paths file stamped (decision 18). The old census (`PathsCensus`, `PathsCensusProgram`) deleted | Done. The loan's path reading takes as long as before R1, back to back on the same machine with `maintainer-tools/trials/compare-path-reading.sh` (57.5 and 59.7 seconds, against 61.3 and 58.2), the stamp being worked out while the paths are read; and an agent test shows a solve's insert, update and procedure call blocked while its query runs and another thread's insert goes through |
| R2. Paths turned into rules | Path reading writes the rules file ("The rules file"), with its schema: one rule for each site, the paths to it merged where they differ only off the body, each with its kind, status, fields, trigger, cases, and how it is decided. A fixture endpoint gives a conditionally required rule holding its trigger | Built, for review together: the loan product, the client and the loan each get a rules file (`schema/airgap-explorer-rules.schema.json`), with 201, 132 and 255 rules, written with their paths in 33, 9 and 62 seconds. A rule is decided only by its conditions on the body, so a query parameter on every path doesn't make every rule one to run; a term longer than 300 characters is cut in the file, saying how much, as the paths file holds it whole. The loan's 255 rules: 75 decided from the bytecode, 145 by running, 35 undecided, 32 of those cut at the size bound, which R3 removes. Agreed in review: the file stays compact JSON, read with `jq`; a prerequisite lists no key field, which its arguments show; triggers are written as alternatives, simplified by hand: an alternative holding a smaller one is dropped, and a rule reached by a condition alone and by its opposite alone has no triggers, which took the loan's 1,800 alternatives to 1,209. LogicNG was tried: its minimising, merging two alternatives that differ only in a condition and its opposite, removed 1% of the conditions for 6 more seconds, and the dropping alone is a few lines of plain Java, so it was not added; `CategoryCounts` is deleted, as the rules file holds each site's kind |
| R3. A more complete inference | Each fix in path reading, in general, with a fixture test on the small lending API first, and shown in the loan's rules file: a null use and an unchecked throw on a body value as sites (built: a call on a member the body may lack is a site where it is null, with status 500, but not where every way to it checked the member present, used it before, or called a method that fails without it; a throw mapped to 500 is kept where the body leads to it; the repair loop leaves null uses out until the body is chosen from the rules. a call on a parameter inside a method is a null use too, carried up to the caller's value and dropped where that can't be absent, so a member passed down two methods is found. Still open: a lambda resolved later not seeing the checks before it); opaque values keeping their fields, recipe and cause (decision 38); a field read through a static factory, and made objects as sets of fields; the database's constraints rolled into the rules file as rules like any other (agreed): each unique key, not-null column, column size and foreign key of a table the create makes rows in is a rule, its fields the body fields whose values path reading follows into the entity's field and so into the column (the JPA mapping read from the bytecode; the constraint from the stand-in database's catalog when path reading is given its H2 server's address, as the agent records it, and from the entity's JPA annotations otherwise, each rule saying which; where both are read, each disagreement is reported), its status the one the application's mapper gives the database's exception, decided "from the database" (built: each repository save is a site whose arguments are the row's columns and values, followed to the handler; a column's body fields are those its value flows from, not those of another object made inside it, such as an event or the row being made; the catalog is read for the saved rows' tables only, from the stand-in with the most tables, its rules marked "from the database's catalog", else "from the entity's annotations"; the annotations still map each field to its column; the rules file lists each disagreement between the two, as `disagreements`; a field of what a static factory returns is followed into the constructor that made it. its status is what the innermost catch block around the save, or around a call that leads to it, throws in place of the refusal, followed along the block's branches and into the methods it calls, leaving out what they throw only for an exception type the refusal isn't, and kept only where everything it may throw has one status; else the mapper's for the repository's own exception); this replaces UniqueValues' match of a column to a field by name and equal value, which goes once the body is chosen from the rules, and a request the database refused is then checked against these rules as the others are; recipes run in the application for the values a condition reads; date checks read from the bytecode (agreed): a date parse is a call returning a date type that reads a body text field, and the field keeps the pattern and locale fields the parse reads; the application's comparison helpers are followed down to the JDK's isBefore, isAfter, isEqual and compareTo; today's date is the business date, a switch; so a date rule is an ordering decided from the bytecode, against another date field, a constant, the business date, or a row's date as a prerequisite, rather than decided by running. Path reading still finds every site before the first request; the agent checks them after: when a request ends in a 500 (or a 400), the exception the agent recorded for it (its `requests` package) is matched by its frame to a rule's site in the rules file, and a site no rule holds is reported as a defect in path reading, with the frame | In the loan's rules file, the principal has a required rule with status 500, from its null use; the installments rule lists `fixedEmiAmount` and `principal` and is decided by running; no rule is undecided because of a cut at the size bound; and a fixture's 500 from a site path reading missed is reported with its frame |
| R4. The body chosen from the rules | The steps in "Choosing the body": the example's fields checked against their rules, required fields added, triggers followed, complex rules and prerequisites chosen from their own fields, and every path judged once to check the body. The repair loop, its weights and its rounds go (decision 37). A field's value built from all its simple rules together, by the table in "Choosing the body": length and pattern read as kinds of simple rule of their own, `SentValue`, `ValueSource`, `AllowedValues` and `PatternValues` moved into path reading's module, and `ValueSource`'s members made the sources in that table. One fixture for each row of the table, each starting from an example that breaks the rule. The solver's own JSON reader and writer (`walk/body/Json`, `JsonReader`) folded into the shared `agentapi.json`, which escapes control characters and quotes every text; `JsonText` given a way to keep a whole number as a `Long`. `PatternValues` builds a matching text with brics automaton | The three endpoints reach their 2xx on their first request, each solve within 90 seconds; two runs send identical bodies; and each fixture from the spike's failures passes |
| R5. Prerequisites found and made | The run's settings, made once before any endpoint: the login (two-factor included), the tenant, the locale and the date format (N2). Then the chains by foreign key (C2 and step 1): each POST endpoint's makers, the maker with fewest prerequisites chosen, each new row's id kept from the insert the agent saw | On a fresh database, the loan create reaches its 2xx on its first request, its loan product and active client made by the chain |
| R6. Calls by reflection and the term rework | Where a rules file shows the need. Calls by reflection: `Method.invoke`, `Class.forName` with `newInstance`, a bean found by name, each call's targets read from the constants it is given, else from the methods the first request entered. The agent records the class each call through an interface or a superclass actually ran in a request, and the next path reading takes those targets in place of its guess, so the cap of three implementations goes where a record exists. The term rework: `Term` gets `parts()` and `withParts(...)`, and one helper maps a term over its parts, so substitution, renaming, sizes and pruning become short uses of it | A fixture calling a validator by reflection gives the validator's rules; a fixture with four implementations behind a call reads only the one the agent recorded; and every fixture's rules file is unchanged by the term rework |
| R7. The explorer on path reading | `ChosenBodies` reads the rules file and the paths from `explore.paths.walk`. The earlier engine's packages (`explore.paths.calls`, `bytecode`, `evaluate`, `choose`, `run`, `expressions` and the rest) and the old `discovery` package are deleted | The explorer's tests run on the new engine, and the deleted packages have no users |
| R8. The hook where requests enter | Step C3: the hook in the agent, on a servlet's `service`, the filter chain and the JDK's `HttpHandler.handle`, so no framework's handlers are named in it. The handler found from the routes the agent reads. Then the fixture applications (C4). Agreed: the explorer moves away from instrumenting JAX-RS, or any one framework, to intercepting servlets, which every framework here is built on; the status a request ends with follows, read from what the servlet response is given rather than from each framework's exception mappers. Agreed: where the code chooses at run time what to call (an interface with several implementations, a bean found by name, a map of commands, reflection), path reading follows only the methods the agent recorded the endpoint's first request entering, recorded at the servlet so no framework is named; with none recorded, as where the request failed before the choice, it merges every target as today and the rules file says so. This part is built before R4. Agreed: the servlet is also the source of truth for which method handles a URL, the first of the application's methods a request enters; the API document, the routes a framework registered, recorded requests and the annotations read from the bytecode only propose the URLs to try | The trial application's loan chain gives the same result through the new hook, and each fixture application's endpoints reach their 2xx from an empty database |
| R9. Variations recorded, and a test for each | Selectors and their cases (step 2), states (step 3), and each maker a prerequisite could use (decision 34). The generated tests get one test for each significant variation, with its body and chain | A test endpoint with two selectors and two states gives a generated test for each case, and each passes on replay |
| R10. Document mismatches as tests | Decision 35, with a failing example narrowed to its cause: where the document's example is refused, the parts of the example are put back one at a time into a body that succeeds until the smallest part that is refused is found. Each mismatch becomes a generated test expected to fail, holding only that part | The loan product's example gives a test holding only the part the code refuses, and the test fails as expected |
| R11. Reference data, switches and switch over | Steps 4, 5 and 6 | As those steps say |

Why this order:

- R1 finishes what the review left open and still applies once the repair loop goes.
- R2 comes before the inference fixes: the rules file shows what path reading decides and loses, so each fix in R3
  shows as a change in it.
- R4 needs the rules R2 and R3 give. It reaches the plan's goal on the trial application's chain, and makes the
  solve the same from run to run before the hook moves (R8), so the new hook is measured against a stable result.
- R5 and R6 widen what R4 handles: chains in general, and calls the bytecode reaches only by reflection.
- R9 and R10 write tests, which need the variations and mismatches to stay the same from run to run.
