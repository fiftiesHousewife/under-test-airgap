# Plan: the paper's revision, and the work it reports

*Draft.* Every change agreed for [Chipping away](chipping-away.md), and for the code whose results the paper reports.
Each item says what changes, where, and how to check it.

## 1. Wording rules for the whole paper

These rules are in the [write-plain-english](../../.github/skills/write-plain-english/SKILL.md) skill, in its section
"Rules from Simplified Technical English", taken from [ASD-STE100](https://www.asd-ste100.org/). The paper follows
each one, everywhere.

| Rule | What to do | Before -> after, from the paper |
|---|---|---|
| Restate the noun | A word that stands in for a noun makes the reader look back or build the noun. Restate the noun in place of "it", "they", "them", "this", "that", "one", "ones", "such", "these", "the former", "the latter" | "One it can't make fails the startup" -> "Any connection the system under test can't make fails the startup"; "opens its first ones" -> "opens its first connections" |
| The system under test | The application being tested is "the system under test", in place of "it". [The glossary](../../GLOSSARY.md#system-under-test) defines the term | "Before an old component can be tested, it has to start" -> "A team can test such a component well only once the system under test starts outside those environments" |
| No "what" as a noun | Write the noun "what" stands for | "most of what runs on it" -> "most of the services that run on it"; "records what the component does" -> "records the behaviour of the component" |
| The same words for the startup | "The startup fails", "fails the startup", "a failed startup", every time | "a call that stops the start" -> "a call that fails the startup" |
| One word, one meaning | A glossary word keeps the glossary's meaning | |
| Keep the articles | "the", "a" and "an" before each noun | |
| Short noun clusters | Three nouns in a row at most | |
| Simple tenses, active voice | Present, simple past, future | |
| No phrasal verbs | One verb where one exists, except a named idea such as the title's "chipping away" | "set up" -> "prepare" |
| Sentence length | 20 words in a procedure step, 25 in a description | |
| Paragraphs | One topic, at most six sentences | |
| No semicolons | A full stop, or a list | |
| Definitions as links | A term the paper borrows links to an outside definition, in place of a definition in brackets | mock, fake and stub link to Meszaros's [xUnit Patterns](http://xunitpatterns.com/) pages |
| The repo's word rules | "Doesn't" in place of a word the check bans, "blocked" for the agent, "responds" for HTTP | |

**Check:** `./gradlew :maintainer-tools:repo-checks:checkRepoFiles` passes, and a read of the whole paper finds no
pronoun whose noun the reader has to look for.

**Status:** the abstract, section 1's opening, the startup wording, the "what" phrases and the mock, fake and stub
links are done. A review of the whole paper for the rest is under way.

## 2. Naming Airgap

The paper says "the tool" 20 times and doesn't name the tool. The tool is **Airgap**, written as a proper noun.

1. **The abstract** presents Airgap as the paper's contribution: "This paper presents Airgap, ..." Airgap is a Java
   agent, an automated and deterministic startup loop, an explorer, and the characterization tests Airgap writes,
   delivered through Maven and Gradle.
2. **Section 6**, "The parts of the tool", becomes a section on Airgap. Each part has Airgap's name:

   | Part | Name in the paper | Glossary term kept |
   |---|---|---|
   | The Java agent | the Airgap agent | [Java agent](../../GLOSSARY.md#java-agent) |
   | The start loop | Airgap's startup loop | local start |
   | The explorer | Airgap's explorer | explorer |
   | The endpoint-to-SQL mapping and the prerequisite map | Airgap's maps | [endpoint-to-SQL mapping](../../GLOSSARY.md#endpoint-to-sql-mapping), [prerequisite map](../../GLOSSARY.md#prerequisite-map) |
   | The generated tests | the tests Airgap writes | [characterization test](../../GLOSSARY.md#characterization-test) |

3. **Every other "the tool"** becomes "Airgap", or the part of Airgap meant.
4. **Related work** places Airgap against the other approaches in one sentence, and notes that junit-airgap, in
   Further reading, is an unrelated project with a similar name.

## 3. Where old systems start, and shifting the startup left

The abstract and section 1 say this. Other sections follow:

* Old systems start only in **managed environments**: development, system integration testing (SIT), user acceptance
  testing (UAT) and production, each kept running by a team of support or environment staff. Production isn't the
  only place such a system starts. The paper doesn't say "only in production".
* The aim is to **shift the startup left**: out of the managed environments, into continuous integration (CI), and
  further, onto the developer's desktop and into the environment where an AI coding assistant works.
* Many of these systems are **older than the idea of CI**, so their startup has always stayed in a managed
  environment.
* On the desktop, a person or an assistant tests each code change in minutes, with no environment team involved.

**Check:** a search of the paper for "production" finds each use about production itself, and none implying that
production is the only place the system starts.

## 4. Section 6.3, the schema and the data

The new section 6.3, "Just enough database", holds these parts, in order. The text is written. The work left is
the review against the wording rules and the facts below.

| Part | What it says |
|---|---|
| Where the schema comes from | A table of sources: migrations (Flyway or Liquibase), trusted most; a SQL dump, trusted little; nothing, so inferred from the SQL |
| Databases changed by hand | A dump is a sign of a database changed by hand. A developer adds a column to UAT so the home page renders and doesn't commit the change, and the release to production fails. Keep every schema change in the codebase as a migration, and run the migrations in every build and test run, so automated schema changes are tested as often as the code |
| Inferring the schema | With no trace of the schema in the repository, the agent records each statement with its bound values on H2, and the loop infers tables, columns and types, written as DDL and a Liquibase changelog |
| The schema the SQL shows, and the data the SQL leaves out | The SQL shows how to make the schema. The SQL doesn't show the reference data. Without reference data few requests succeed, so reference data belongs in the [starting data](../../GLOSSARY.md#starting-data) |
| Tying each request to its SQL | The [unique value marker](../../GLOSSARY.md#unique-value-marker) in each parameter, matched among the bound values: the endpoint-to-SQL mapping |
| The order of inserts, from the outside in | The prerequisite map follows lookups that found no row from table to table. The schema adds foreign keys, columns that can't be null and unique columns. Rows are made outermost first, into the starting data with a registry of keys, then through each create, then directly where no create exists |
| Why holding the database matters | RESTler, EvoMaster and Schemathesis find data by trial and error, close to fuzzing. Airgap holds the database, so the SQL shows the lookup, the table and the parameter behind each failure |
| Tests that check the database too | Each generated test loads the [data met](../../GLOSSARY.md#data-met), sends the request, checks the response, then checks each table the request wrote, leaving out keys and times each run makes again |
| Schema mismatches | Old schemas say less than the code requires: 232 of Fineract's 583 foreign keys can be null, a loan's product among them. The three kinds of [schema mismatch](../../GLOSSARY.md#schema-mismatch). A document mismatch in an API description gets a test marked expected to fail |
| Requests that can't succeed | A create that needs a body no response describes: the report lists the create, its last response and every request waiting for it; a person or an assistant writes the body into the settings |

**Facts to check before the paper is final:**

* The citations: Atlidakis, Godefroid and Polishchuk, ICSE 2019, pages 748–758; Arcuri and Galeotti, TOSEM 29(4),
  article 22. Both were written from memory.
* Fineract's foreign key counts: 583 keys on 224 tables, 232 nullable, from `calls-foreign-keys.jsonl` of the
  foundation run, which reads H2's catalog once Fineract's migrations have run. Done.
* "Fineract's description marks fields such as a client's office optional" against the API document kept by the run.

## 5. The foundation run

The **foundation run** is run zero: a short run that gathers the SQL the prerequisite map is made from, before a full
exploration.

| Part | Done | Where |
|---|---|---|
| The setting `explore.foundation` | Yes | `ExploreSettings`, the schema, the local-start guide |
| Only `POST`, `PUT`, and `GET` with an id in the path | Yes | `Foundation.sends` |
| At most three tries for each route | Yes | `Budget`, `Foundation.MOST_TRIES` |
| `prerequisite-map.json` after every run, and the ten tables most waited on in the console | Yes | `Prerequisites.written` |
| Each foreign key column written at the start, as `<report>-foreign-keys.jsonl`, and each text column's size, as `<report>-columns.jsonl` | Yes | `SchemaColumns`, from `TableData` |
| Try it on Fineract | Running | `~/evaluation/airgap-trials`, results in `results/fineract/` |
| Compare the Java prerequisite map with the spike's numbers | No | |
| Run 1 starts from the foundation run's map: reference rows into the starting data, then creates in the map's order | No | |
| The schema mismatch report, from the prerequisite map and the foreign keys | No | [Explorer data from SQL](../explorer-data-from-sql-plan.md) |
| A glossary entry for "foundation run" | No | `GLOSSARY.md` |

Why `GET`s with an id are in the foundation run: a failed create inserts nothing, so the table a create needs is
paired with its create through the `GET` on the same path. Why three tries: Fineract checks the body before any
lookup, so one try with the required fields alone rarely reaches the lookup that shows the missing row.

**Check:** the foundation run on Fineract finishes in minutes, against more than an hour for a full run, and its
prerequisite map matches the spike's first rows.

## 6. Speed, measured with JFR

The question: is any of the slowness Airgap's own?

1. Record each JVM with JFR (`-XX:StartFlightRecording=filename=<folder>/,settings=profile,dumponexit=true` in
   `JAVA_TOOL_OPTIONS`): Gradle's JVM, where the explorer runs, and the application's JVM, where the agent, the
   stand-in driver and H2 run. The foundation run on Fineract is recorded now.
2. Compare the time spent in Airgap's packages (`io.github.fiftieshousewife.airgap`, the H2 stand-in) with the
   application's own code: hot methods, allocation, lock waits, and file writes of the SQL record and the data
   folder.
3. Fix the largest cost of Airgap's own, measure again, and record both numbers in the backlog item's notes.
4. If the explorer waits on the application most of the time, the next step is fewer requests, which the foundation
   run already gives.

## 7. Server errors

The plan is [a feedback loop for server errors](../server-errors-plan.md). In short:

1. Read the application's log between each request's start and end, as a first step that works today.
2. An id on each request (`X-Airgap-Request`), read by the agent at `HttpServlet.service`, and written on each line of
   the SQL record and the agent's report.
3. The exceptions created on the request's thread, recorded through advice on `Throwable`'s constructor, into
   `<report>-requests.jsonl`.
4. Rules, kept as data, that sort each server error into a cause: a blocked call, a stored procedure with no stub, a
   statement H2 rejects, a missing row, a value the application doesn't validate, a constraint violation, or the
   application's own fault.
5. The loop's action for each cause, reusing its existing parts: a stand-in, a stub draft, a dialect rule, a row from
   the prerequisite map, another value, a fresh value, or a report.

The paper gains a short part in section 6.3 or 13 on server errors once step 1 has run on the trial applications.
The prison-api server errors are stored procedure calls. The causes of Fineract's 45 server error routes are unknown
until step 1 runs.

## 8. Other fixes found by the failure analysis

| Fix | Applications it helps |
|---|---|
| Allowed values taken from a 400 response that lists them, such as Fineract's `command` query parameter | Fineract: 48 routes |
| Honour `pattern` and `maxLength` from the API description | prison-api: 31 routes |
| Update bodies built from a `GET` of the same row | All |
| The gaps in the database checks of the generated tests | All |
| Document mismatch tests reading the served API document | All |

## 9. Before the push

1. Run `:dialects:mutationTests`, since `TableCheck` changed.
2. Publish `0.5.0-trial` and run JHipster, prison-api and Fineract again.
3. Run the full `./gradlew check`.
4. Run three independent reviews: the code, the docs, and the generated output.
5. Push to `main`.

## Open questions

* The glossary links in the paper point at anchors that exist. Which viewer the reader uses decides whether an
  `<a id>` in a table row works. If the viewer doesn't follow such anchors, the glossary needs another form of anchor.
