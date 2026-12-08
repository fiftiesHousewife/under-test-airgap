# Plan: an API application explored, stood in for and tested end to end

The draft plan for taking an application that is an API, with no web pages of its own, from a cold start to a suite of
tests a person can open in their IDE and review. Apache Fineract, an open-source banking API, is the trial: it is large
(971 operations), old enough to be hard, and its own Liquibase makes its schema. Nothing here is written for Fineract
alone: each fix is general, and Fineract is where it is proved.

The goal is a run with nothing left over:

- The application starts under local start with no refused call, on H2 in its database's dialect.
- The explorer calls every operation the application has, with values that the application accepts.
- Every behaviour is kept, with its whole response, and replays the same.
- The tests written from the behaviours compile, run under the plugin, and pass, one class per API tag, each test named
  as a sentence for what it does.
- The console shows only airgap's progress, and what it is doing now.

## Where it stands

| Step | State |
|---|---|
| Start on H2 in Postgres's dialect, with nothing refused | Done. 2555 of 2556 statements compile in H2; the other is Liquibase asking for its lock table before making it, now no longer counted |
| The component written for testing, compiled under `characterizationTest` | Done. `characterizationTest` passes with no tests before the explorer writes any |
| The shipped skills written into the project | Done |
| The explorer reads an OpenAPI or Swagger document and calls each operation | Built, tested on a small API; the first Fineract run found nothing to call (see below) |
| The console | A banner, a heading for each launch, a bar, a boxed ending. Not yet quiet enough, and nothing shows what is happening now |
| Tests written for an API's behaviours | Not built. Today's writer is for pages: it sends forms and splits classes by path |

### What the first explored run showed

The run passed, but the explorer reached nothing useful: 446 routes, 445 never answered with a 2xx, no new statements.

| Found | Cause | Fix |
|---|---|---|
| No operations read from the API document | The loop reads class path files only up to a megabyte; Fineract's `fineract.json` is 1.6 MB, so it was passed over without a word | Read up to 16 MB. Done, with a test |
| Every request went to `/actuator`, `/about.html`, never `/fineract-provider/...` | Routes the agent recorded and pages read from the class path were joined to the host's root, losing the context path | They go below `base`'s path; `base` holds the context path, `http://localhost:8080/fineract-provider`. Done, with tests |
| No routes for Fineract's API at all | Its API is JAX-RS (Jersey). The agent reads Spring MVC, servlets and Struts registries, not Jersey's. The servlet mapping shows only `/api/*` | The OpenAPI document covers it for Fineract. The general fix is in [Finding endpoints](#finding-endpoints-without-a-document) |
| 2,172 lines of `Running Changeset` | Fineract's own `querydslCodegen` task, before ours runs | Not ours. It runs only when its inputs change |
| 477 lines of `[+] wrote ...Test.java` | One row per generated file | One row for all of them, with how many were already as written. Done, with a test |
| Compiler warnings and task headers | Gradle's own output | See [The console](#the-console) |

## The steps

### 1. The console

What a person sees should be airgap's progress, and nothing else.

| Part | What | How |
|---|---|---|
| Only airgap's lines | `./gradlew -q airgapLocalStart` hides task headers and compiler warnings | The loop logs at Gradle's quiet level, so its lines survive `-q` |
| What is happening now | A status line at the foot of the console, updated as the loop goes: starting the application, waiting for its ready line, starting a stand-in, exploring with requests counted and the request being sent, writing the tests | Gradle's own progress area, through its `ProgressLoggerFactory`. It is internal to Gradle but has been stable from Gradle 1 to 9. Maven has no such area: there the lines alone |
| The lines kept | `build/airgap/local-start/console.txt` | Written by the loop, so no `tee` is needed. A pipe makes Gradle drop its rich console, and the status line with it |
| The banner first | Before any other line, such as the schema line before launch 1 | `Steps` prints it on its first line of any kind |
| One row for many files | Generated tests summed | Done |

The banner's wording is to be settled with the person.

### 2. Postgres in the tests

The tests that start a real Postgres failed on the maintainer's machine with only "initdb failed". Two things are wrong.

- **Shared memory leaks.** macOS allows 32 System V shared memory segments in all. A Postgres that doesn't stop
  cleanly keeps its segment, and all 32 were held by dead servers. Four were made during one full check in which
  nothing was killed, so some test leaks one every run. The loop's own servers already remove what a killed server
  left in their folder, but `SchemaChangelogTest` and the dialect contracts' `RealPostgres` start Postgres in a new
  temporary folder each time, where nothing finds the leftover again.
- **initdb still failed with every segment freed.** Its own reason is hidden: Zonky reports it through SLF4J, and the
  tests have no binding. Running it by hand shows the reason; then it is fixed.

The fix:

1. Count the segments before and after each test class that starts Postgres, to find the one that leaks. The guess is
   `CancelledRunTest`, which kills its server's JVM on purpose.
2. One way for tests to start Postgres: in a fixed folder under the build folder, removing the last run's segment
   first, checking that a segment is free, and sending `initdb`'s and the server's output to the test's output, so a
   failure says why.
3. A check that fails if a test run leaves a segment behind.

Until then, `ipcs -m -a` lists the segments, and `ipcrm -m <id>` frees each one no process is attached to (NATTCH 0).

### 3. The Fineract run, again

With the 16 MB limit and the context path fixed, the trial's settings are:

```json
"arguments": ["--spring.profiles.active=local", "--server.port=8080", "--server.ssl.enabled=false"],
"explore": {"base": "http://localhost:8080/fineract-provider", "start": ["/actuator/health"],
            "headers": {"Authorization": "Basic <the stand-in user's>", "Fineract-Platform-TenantId": "default"},
            "requests": 3000, "patience": 600}
```

What to read in the run:

- the console's line naming the operations in the document: 971 expected;
- `explore.jsonl`'s summary: routes tried, those never answered with a 2xx, server errors and why;
- the new statements found, against the 2556 the start sends;
- which operations failed for want of a value, and which for a statement H2 refused.

Each failure is either a dialect rule to add, a value the explorer should have had, or Fineract's own behaviour, and
goes into the item's notes with its fix.

### 4. Values the explorer can't guess

Fineract's 93 operations that take `?command=` (approve, disburse, reject a loan and the rest) work only with the right
command. The document names the commands only in each operation's description, not in its schema. Without them the
explorer can create a loan but never approve or disburse it, and much of Fineract's SQL is behind those steps.

| Option | What | Cost |
|---|---|---|
| Read the values from the description | Each word in backquotes, or after "command=", in an operation's description, tried as the parameter's value | Small. Works for documents written as Fineract's are; a guess elsewhere |
| A made-up value, and record what it is compared with | The general fix: see [the research](#finding-endpoints-without-a-document) | Larger: rewrites call sites in the application's own packages |
| The person gives them | `values` in the explore settings, by name | None, but not automatic |

To be discussed after the run shows how much is missed.

### 5. Tests written for an API's behaviours

From [Generated tests are named as sentences for what each behaviour does, grouped by API tag, with the exact request as display name](decisions/0070-generated-tests-are-named-as-sentences-for-what-each-behaviour-does-grouped-by-api-tag-with-the-exact-request-as-display-name.md)
and [Generated tests send each behaviour with RestAssured, check the whole approved response, and start the application once a run](decisions/0071-generated-tests-send-each-behaviour-with-restassured-check-the-whole-approved-response-and-start-the-application-once-a-run.md).
All of it is written with JavaPoet, never as strings ([The repo is Java only, and code that writes another language builds it with a DSL](decisions/0073-the-repo-is-java-only-and-code-that-writes-another-language-builds-it-with-a-dsl-javapoet-for-java-jooq-for-sql.md)).

| Part | Pages today | An API's behaviours |
|---|---|---|
| Class | By the path's first two words | By the operation's tag: `ClientsBehavioursTest`, split as today when a file passes 150 lines |
| Method name | Method and path: `getsOwnersNew` | From the operation's summary: `retrievesAClient`, told apart as today when two match |
| Display name | The request and its status | The same |
| Request | A form | The JSON body as sent, or the form, with the explore settings' headers read from the run's settings, never written into the test |
| Check | Status and where it ended | Status, and the whole approved response, with values that change each run (ids made by the database, dates, times) masked |
| Order and state | Each test re-sends what the explorer sent before it | The same |
| A server error | `@Disabled` with why | The same |

What the behaviours must hold for this, which they don't yet:

- the operation's tag and summary;
- the body as sent;
- the response's body, kept beside the behaviours, and a rule for which of its values change each run.

Then `airgapAdoptCharacterizationTests` moves the suite into `src/characterization-tests`, where IntelliJ shows it as a
test folder and each class runs from the gutter.

### 6. Done

- The full check passes; pushed; CI passes.
- The Fineract run repeated from a clean clone, recorded with Fineract's commit, Gradle and the JDK, in the notes of
  [the explorer calls each operation an application's OpenAPI document describes](../plan/airgap-backlog.yaml).
- The person has reviewed the suite in the IDE.

## Finding endpoints without a document

Fineract works only because it ships an OpenAPI document. An application without one, or whose document is out of
date, needs another way. The research is in
[Finding endpoints from the HTTP handling itself](exploring-an-application-research.md#finding-endpoints-from-the-http-handling-itself).
The choice is recorded in [The explorer finds routes from each framework's registry, with annotations as the fallback, and the fields each route reads from hooks while its requests run](decisions/0090-the-explorer-finds-routes-from-each-frameworks-registry-with-annotations-as-the-fallback-and-the-fields-each-route-reads-from-hooks-while-its-requests-run-not-from-static-analysis.md),
accepted, and [The explorer finds the values a field accepts by sending a made-up value](decisions/0082-the-explorer-finds-the-values-a-field-accepts-by-sending-a-made-up-value-and-recording-what-the-application-compares-it-with.md),
proposed. In short:

| Approach | What it finds | Verdict |
|---|---|---|
| Each framework's registry, read at run time, as now | Every route registered, including those built in code | Keep it, and add Jersey next (its resource model once the application has initialised), then RESTEasy and CXF. Where none matches, the JAX-RS and Spring annotations on loaded classes |
| Hooks that run while the explorer's requests run | The fields each handler really reads: `getParameter`, `getHeader`, the class Jackson, Gson or JAXB builds the body into, each name read from a JSON tree | The general part. Works on any framework built on servlets. EvoMaster's white-box mode works this way |
| A made-up value, and the constants it is compared with | The values a parameter accepts, and the keys a body accepts | Later. Rewrites `equals` and `contains` call sites in the application's own packages only, never the JDK's |
| Static call-graph analysis | Fields, attached to too many routes | Left out: costly, and less precise than the hooks |

What Fineract's source shows:

- it registers its resources in code, `getBeansWithAnnotation(Path.class)`, and turns off Jersey's own list of them
  (WADL), so only the registry or the annotations list them;
- 78 handlers take the body as a raw `String` and read its fields by name through Gson;
- one check, `supportedParams.contains(key)`, runs on every request, so one request with a made-up key shows every key
  that resource accepts.

## Code from the other repos

A survey of `under-test-external-calls` and `under-test-tools`, for the agreement that all stand-in tooling comes into
airgap:

| What | What it does | Verdict |
|---|---|---|
| `repair-orders` (under-test-tools) | A work order per system: which tests reach it, through which seam, and which client type to replace | Bring in first, into `local-start`. 15 files, 20 tests, 97% of instructions covered. Ported to Java 8 and airgap's own JSON code |
| `under-test-external-calls`, all of it | Reads the source with JavaParser and walks back from each connection point to the tests that reach it; traces each address to its setting; reads properties, YAML and Spring XML; writes `external-calls.json` | Bring in next, as a module of its own on Java 17, run by the plugins in a process of their own. 80 files, 179 tests, 96% of instructions covered |
| `meaningless-and-unreliable` | Tests that check nothing, or give different results from run to run | Not airgap's: it goes to under-test |
| Release scripts, the command line, a Python comparison script | Repo upkeep | Left |

None of it is needed for the Fineract run.

## Backlog items

| Item | For the Fineract run? |
|---|---|
| `the-explorer-calls-each-operation-an-applications-openapi-document-describes` | Yes: steps 3 to 6 |
| `tests-that-start-postgres-leave-no-shared-memory-and-say-why-they-fail`, step 2 | Yes, for the checks to pass |
| `the-agent-records-the-routes-jax-rs-registers` | No, while Fineract ships its document. To discuss first |
| `the-agent-records-the-fields-each-request-reads` | No. To discuss first |
| `the-explorer-finds-the-values-a-field-accepts-by-sending-a-made-up-value` | Perhaps, for the commands in step 4. To discuss first |
| `the-explorer-explores-fineracts-api-with-no-document` | No. To discuss first |
| `repair-orders-is-part-of-local-start`, `external-calls-is-a-module-of-airgap`, `repair-orders-reads-the-agents-report`, `the-external-systems-skill-ships-with-airgap`, `for-testing-reads-spring-xml-settings` | No. To discuss first |

## Open questions

- The banner's wording.
- Whether the commands in step 4 are read from the descriptions first, or left to the made-up value.
- Which values in a response change each run, and so are masked, and whether that is decided per field by a rule or
  by comparing two replays.
- Whether the status line through Gradle's internal progress API is acceptable, against no status line at all.
