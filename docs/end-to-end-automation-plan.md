# Plan: the local start, end to end, with no questions

A draft plan, not built. Today [the local-start loop](guides/local-start.md) gets an old application started with
nothing real behind it, but a person answers it along the way: which stand-in each system gets, a login, the words to
avoid, the stored procedures' answers, whether the inferred schema and the recorded behaviours are right. This plan
removes those questions, so one command takes an application from nothing to a committed, repeatable local start, and
says what a person must still decide when nothing else can. It also turns what the explorer did into Playwright tests,
and shows the loop's progress on the console as it goes.

The research behind it: what other tools do, gap by gap, with licences and Maven Central coordinates checked
([prior art](#prior-art), and [the research](end-to-end-automation-research.md) in full); and how the repo is built today, its extension points and its limits
([what it means for the code](#what-it-means-for-the-code)).

## Principles

1. **Default everything; ask only to override.** The tools that ask no questions (Keploy, Speedscale, Quarkus Dev
   Services) all start from a rule that covers everything, and a file that overrides it. The loop never stops to ask
   which stand-in a system gets: it chooses, says what it chose and why, and a person changes it in a file.
2. **Use the view from inside the JVM.** Tools outside the application fall back on lists a person writes: ZAP and Burp
   can't tell a page that logs out or sends mail from any other, and EvoMaster can't reverse a password hash. The agent
   sees the session end, the mail refused, the login's SQL and the hashing library called. That removes the "words to
   avoid" and "login" questions for most applications.
3. **Measure acceptance; don't review it.** A run is accepted when it is stable (two replays agree once what changes on
   its own is set aside), new (it adds a route, a statement or a table), and clean (no stand-in fault). Only a change
   to something already accepted waits for a person, as insta's `unseen` policy does.
4. **Every automatic decision is visible and reversible.** It is written where a person would have written it, under
   `testing/`, marked as the loop's, and logged with its evidence. A person takes it over by removing the mark; the
   loop never changes an entry without one. Nothing automatic happens in CI unless asked.
5. **The agent stays small.** It refuses, reports and stands in, and reads only text. Choosing, accepting, drafting and
   any code a team adds run in the loop, in the build, and user code only in a child JVM under the agent.
6. **What a person once decided travels through Maven.** A team's answers (stand-ins, schema, kept rows, stubs, a login
   seed) can be published as a classified artifact on its own repository, as Spring Cloud Contract publishes stubs, so
   the next machine needs none of the questions.

## The journey, then and now

| Step | Today, a person | With this plan |
|---|---|---|
| A system is called | names its stand-in in the settings | the loop chooses by protocol, writes the choice, marked |
| The application needs a login | gives a user and password | the loop seeds a user from the login's own SQL, and verifies it is logged in |
| A page restarts the server, logs out or sends mail | adds a word to avoid | the agent sees the effect; the explorer avoids the route, and the stand-in database is restored |
| A stored procedure is called | writes its stub | the loop drafts it from the call and the procedure's source, with empty answers marked, or real ones recorded from a database the team may read |
| The schema is inferred | reviews and copies it | accepted when two runs infer the same and every guess has evidence; marks left for review |
| Ways in that aren't pages | writes an exercise script | the agent lists them as they register; built-in drivers call the common kinds; a team adds its own |
| The run ends | reads the messages | a short list of what only a person can do, and the rest accepted |

What stays a person's: a licence file, a key, a captcha a stand-in can't answer, real answers for procedures when no
database may be read, and approving a change to something already accepted.

## Prior art

Reuse means a dependency of the loop, never the agent. Borrow means taking a tool's idea or format into our own code.

| What | Verdict | For |
|---|---|---|
| Quarkus Dev Services' rule (a stand-in whenever a client is present and no address is set); a recogniser per protocol, as Spring Boot's `ConnectionDetailsFactory` and Keploy's reading of a socket's first bytes | Borrow | choosing stand-ins |
| Spring Cloud Contract's stubs published as Maven artifacts with a classifier, used offline | Borrow | stand-in bundles |
| Seeding a login user from the login's recorded SQL; Spring Security's `{noop}` password, or `spring-security-crypto` (Apache 2.0, Java 8) to write the hash; Burp's self-registration | Borrow; reuse `spring-security-crypto` | the login |
| ZAP's check that a login worked (a page showing the user's name) and its logged-in and logged-out signs; Burp's pages told apart by content | Borrow | staying logged in |
| Telling a dangerous page by its effect, from inside the JVM, with the stand-in database restored | Build: nothing does it | words to avoid |
| Keploy's sending a request twice to find what changes on its own, and dropping recordings that add nothing; insta's `unseen` policy | Borrow | acceptance |
| Microcks' inferring which inputs decide an answer; WireMock's scenarios; Mockito's empty defaults | Borrow | procedure drafts |
| The grammars-v4 PL/SQL (Apache 2.0) and T-SQL (MIT) grammars, with `antlr4-runtime` | Reuse | procedure signatures from source |
| Jandex (Java 8) for a static index; OpenTelemetry's instrumentation modules as the list of where each framework's entry points are | Reuse; borrow the list | finding ways in |
| HtmlUnit (Java 8) for pages built by script | Reuse, later | exploring |
| WireMock's near-miss reports | Borrow | wrong answers |
| Playwright for Java (Apache 2.0, on Maven Central), its request API needing no browser | Reuse, in generated tests | the tests |
| Liquibase, pinned at its last Apache release (5.x is under FSL) | Reuse, pinned | schemas |
| EvoMaster (LGPL-3), SchemaCrawler (EPL, LGPL or GPL), Hoverfly's Java library (native binaries run from the temporary folder), MockServer 9 (Java 17), LocalStack (now behind an account), the commercial service virtualisers | Learn only | |

The full notes, gap by gap, with every link, licence and coordinate, are in
[the research for this plan](end-to-end-automation-research.md); the open items they left are under
[open questions](#open-questions).

## The design

### Choosing each system's stand-in

When a start reaches a system no setting names, the loop chooses instead of stopping. A **recogniser** for each
protocol looks at the refused call: a JDBC address's scheme gives the database, and so `h2-in-dialect` in its dialect;
an HTTP address, or a setting named like one, with an answer type the agent noted, gives `recorded-responses`; a known
update check, blog or telemetry host gives `keep-refused`; a socket opened by a known client library (a message
broker, a cache) gives that library's stand-in, once there is one. The choice is written into the settings' `systems`
with `"chosen_by"` naming the rule, and logged. Rules are data a team can add to.

Servers the loop runs (a Postgres, a stand-in HTTP server) are started when a system first needs one, not only before
the first start, so a system chosen in the middle of the loop works.

### The login, and things only a person has

The loop reads the SQL the login sent and the tables the schema has, and seeds a user in the stand-in database's kept
rows: a known name, and a password written as the application stores it (`{noop}` where Spring Security reads it, a
hash made with `spring-security-crypto` where the agent saw that library called). The explorer is given that user, and
checks the login worked by a page that shows the user's name, as ZAP does. Where a captcha is answered by a service
(reCAPTCHA's `siteverify`), its stand-in says yes; where the answer is kept in the session, the agent reads it.

Settings named for a password, a secret or a token get placeholder values when their system is stood in for. A licence
file or a key read from outside the project is named in the list of what only a person can do, with the setting or the
file it needs.

### Pages that act, and the stand-in database restored

The explorer avoids a route by what it does, not its name. The agent already sees the effects; it adds a line for each
to its report as the request that caused it is answered: the session ended, the JVM asked to exit, mail refused, a
statement that drops or empties a table. The explorer marks that route as one that acts, tries it once more at the
end only if it found new SQL, and the stand-in database is restored from a snapshot H2 takes before the explorer starts.
Words to avoid stay, for what no effect shows.

### Stored procedures: drafts and recorded answers

Steps 7 and 9 of [the stored-procedure plan](stored-procedure-stubs-plan.md). The agent hooks `registerOutParameter`,
so the SQL record has each call's in values, out types and the columns read; after a start, a **stub draft** is written
for each procedure called with no stub, its signature read from the project's source with the grammars-v4 grammars where
it is kept, one case with empty answers, marked as a draft, so the application starts. Where a team may read a test
database, the recording proxy records real answers into drafts instead; those are never accepted automatically.

### Accepting what the loop built

At the end of a run, an **acceptance** step decides, for each thing the loop built (an inferred schema, the answers of a
stand-in server, stub drafts, the explorer's behaviours):

* **New, stable and clean:** accepted into `testing/`, marked `"accepted_by"` (a comment in a schema), and logged. Stable
  means two runs, or two replays of a behaviour, agree once what changes on its own (dates, ids, tokens) is set aside;
  clean means no stand-in fault in the run.
* **Changed from what is accepted:** written beside it in the loop's folder, and named for a person.
* **Unstable, or built on a fault:** kept in the loop's folder, and named with why.

A setting decides how far the loop goes: `"automatic": "off"` (today), `"propose"` (everything written to the loop's
folder, nothing to `testing/`), or `"apply"`. CI never applies unless the build says so.

### Finding every way in, and driving it

The agent notes each entry point as the application registers it, in hooks on framework classes in the same way it
hooks application classes today, reading the framework's objects by reflection: the port a server bound, servlets and
their addresses, Spring MVC's and JAX-RS's mappings with their parameters, message listeners and their destinations,
scheduled jobs. It writes them, in local-start runs only, to a file beside its report. The loop's **drivers** call them:
mappings become the explorer's routes, so a JSON API is explored as pages are; listeners get a message on a stand-in
broker; scheduled jobs are run. The port a server bound gives the explorer its address, so an application on a random
port needs no setting.

### Wrong answers, not only stops

Besides statements refused or failed and pages that fail, which the loop names today, it names a request that answered
well although a statement failed in it, a stand-in server's request that matched nothing, with the nearest it had (as
WireMock's near-misses do), and a stub's case never used.

### Playwright tests from the explorer's behaviours

The approved behaviours become JUnit 6 tests with Playwright for Java's request API: one test a behaviour, sending the
same request with its values (dates made relative, a token taken from the page as the explorer took it) and checking
the status, the page it ended at and that it answered. They need no browser: Playwright's driver comes in its Maven
Central jar, and the tests run with `PLAYWRIGHT_SKIP_BROWSER_DOWNLOAD=1`, so nothing is downloaded. A team runs them
against the application the local start runs, in its own build, as ordinary tests; under the agent with
`sql: record`, each can also check the SQL its behaviour sent. The loop writes them to its folder; with `apply`, to
the project's test sources, marked as generated, and written again only while the mark is there.

### The console, as the loop goes

The loop prints its progress in plain ASCII, so it reads the same in any terminal and in a CI log, a line as each thing
happens and a summary box at the end. Nothing is drawn that a log can't hold: no cursor movement, no colour unless the
terminal asks for it.

```
airgap local start -- orders-service -- Oracle at db.example.invalid:1521
+- start 1 ---------------------------------------------------------------+
| [x] db.example.invalid:1521    refused -> chose h2-in-dialect (oracle)  |
| [x] rates.example.invalid:443  refused -> chose recorded-responses      |
| [x] updates.example.invalid    refused -> chose keep-refused            |
+------------------------------------------------------------ 3 chosen ---+
+- start 2 ---------------------------------------------------------------+
| [ok] ready in 14s                                                       |
| schema   [###########....]  11 tables, 2 columns to check               |
| stubs    [##.............]  1 drafted: billing.invoice_lines            |
| explore  [########.......]  96/180 routes, 140 statements, 0 faults     |
+-------------------------------------------------------------------------+
+- finished --------------------------------------------------------------+
| ready, stable over 2 runs                                               |
| accepted: schema orders, 2 stubs, 212 behaviours -> testing/            |
| for a person: billing.invoice_lines returns made-up rows                |
+-------------------------------------------------------------------------+
```

Where the build asks for plain lines, the same is printed as one line an event, with no boxes.

## What it means for the code

### New and changed parts

| Part | Where | What |
|---|---|---|
| Structured decisions and outcome | `localstart`: `Decision`, `Outcome` | A decision may choose a stand-in, not only write settings or stop; the outcome carries what was chosen, what was accepted, and what a person must still do, as data, with the message built from them |
| The loop's ending | `localstart`: a new `Endings` beside `LocalStart` | `LocalStart` is at its file limit; how a start ends moves out before anything is added |
| Choosing | new `localstart.choosing` | the recognisers, the rules a team adds, the written choice and its log |
| Accepting | new `localstart.accepting` | the stability and novelty checks, copying into `testing/` with a mark, the log |
| Driving | new `localstart.driving` | reading the entry points the agent noted; drivers for mappings, listeners and schedules; the `Exerciser` that runs them |
| Checking | new `localstart.checking` | requests that answered over a failed statement, near-misses, unused stub cases |
| Tests | new `localstart.tests` | Playwright test classes written from behaviours |
| Console | new `localstart.console` | a listener the loop, its rounds and the explorer tell as things happen; boxes or plain lines |
| Stub drafts | `localstart.databases` | a draft round after the schema round |
| Servers when needed | `localstart.servers`, `databases` | started when a system first needs one |
| The explorer | `localstart.explore` split | the package is at its 20 classes: values, tokens and field names move to `explore.values` first |
| Shared reading | `shared.json` | one reader of JSON lines for the loop's many readers of the agent's files, and the files' names in one place |
| Entry points | new `agent.entrypoints`; advice in `advice.application` | noting registrations by reflection, written beside the report in local-start runs only |
| Effects of a request | `agent` | a line for the session ended, exit refused, mail refused, a destructive statement, tied to the request |
| `registerOutParameter` | `advice.application`, `agent.jdbc` | the hook, and a new writer, since the SQL record's file is at its limit |
| A stub's call in the record | `dialects`, `agent.jdbc` | the case that answered each stubbed call, through the statement listener |

Each agent hook needs a test on every supported JDK, compiles to Java 8 with no framework on its class path, and does
its work inside the gate the agent's own work passes through. New formats each get a schema in `schema/`, and new
words go into [the word list](../GLOSSARY.md).

### How a team extends it

| What | Runs on | Form |
|---|---|---|
| Rules for choosing a stand-in (an address, a driver class or a setting name, to an approach and value) | the loop | a file under `testing/`, with a schema |
| What counts as stable, what changes on its own | the loop | keys under `automatic` in the settings |
| A recogniser, a driver for its own kind of entry point, a login seeder | the loop, in a child JVM on the application's class path, under the agent | a Java interface found by `ServiceLoader` in a dependency the build names, as the generated answers already run |
| Simple drivers (send this message, run this job) | the loop | declarative entries in the settings, besides `exercise` commands |
| Dialect rules, schemas, stubs, recorded answers | the agent reads them as text | files under `testing/`, as today |
| A team's whole set of answers | the loop | a stand-in bundle, a Maven artifact with a classifier the settings name |

The agent loads no team's code: it runs first in every JVM, and its safety depends on reading only text from places it
checks ([the security plan](security-plan.md)).

## Steps

Each step ends with a trial on an application already tried (Openfire, Petclinic, BOS, the Books system) and one new
one, and leaves the loop working as before when `automatic` is off.

1. **The ground.** Structured decisions and outcome; `Endings`; the shared JSON lines reader; servers started when
   needed; `explore.values`. **Built:** a stop at a system no setting names is its own kind of decision, and the
   outcome carries those calls; settings take the systems the loop chose, each marked `chosen_by`; the loop starts
   again, set up afresh, with them, which stands in for starting servers when needed. Still to do: the shared reader
   and `explore.values`.
2. **The console. Built:** the listener (`localstart.console.Progress`), told as each start begins and ends, as a call
   is stood in for, as a round builds, as the explorer goes and as the loop ends; boxes drawn as the loop goes, the
   default, or `"console": "lines"` for the lines the loop printed before, when it ends. Later: a nicer console, with
   a picture of a robot, and a shorter closing box with the details in a file.
3. **Choosing.** Recognisers for databases, HTTP and known hosts; the written choice and its log; `automatic`'s modes.
   **Built, for databases:** `localstart.choosing` chooses `h2-in-dialect` for a connection to a database's usual
   port, or a host lookup a database's driver made, read from the call's stack; `automatic` is off, propose (written to
   `chosen-systems.proposed.json` in the loop's folder) or apply (added to `testing/airgap-chosen-systems.json`, then
   the loop starts again, at most five more times). Still to do: HTTP and known hosts, and rules as data.
4. **Accepting.** Stability by replaying twice, novelty, cleanliness; marks and the log; for schemas and stand-in
   answers first, then behaviours.
5. **The login.** Seeding a user from the login's SQL, verifying it, the captcha stand-in; placeholder secrets.
6. **Pages that act.** The agent's effect lines; the explorer avoiding by effect; the database snapshot.
7. **Playwright tests.** Writing them from behaviours; a test that runs them against an example.
8. **Ways in.** The agent's entry-point hooks, starting with the bound port, servlets and Spring MVC; mappings as
   routes; then listeners and schedules, with a stand-in broker.
9. **Procedure drafts.** The `registerOutParameter` hook, drafts, signatures from source.
10. **Wrong answers.** The checks, and near-misses for the stand-in servers.
11. **Bundles.** Publishing and using a team's answers as a Maven artifact.

## Open questions

* Whether a team wants `apply` to commit, or only to write files for its own commit.
* How long a snapshot of the stand-in database may take on a large inferred schema, and whether to restore after every
  route that acts or only at the end.
* Which message broker stand-in to use, from Maven Central, for the listeners' drivers.
* ZAP's exact rules for telling a logged-out page, Keploy's current way of finding what changes on its own, and the
  session key a common captcha library keeps its answer under, which the research left unconfirmed.
* Whether generated Playwright tests should check SQL through the agent, or stay plain HTTP tests a team can run
  anywhere.
