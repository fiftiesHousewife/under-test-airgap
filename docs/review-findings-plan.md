# What the review of the API work found, and how to stop it happening again

The work that took the local-start loop through [the explorer's plan](explorer-plan.md) on a large API was reviewed
by three reviewers, one for each area: the agent, the loop with its plugins, and the dialects with the docs. This
plan lists what they found, in the order it is being fixed, and then the checks that would have caught each kind of
finding before review.

## The generated tests come first

The tests written from the explorer's behaviours must start and run before anything else is changed.

| Finding | Fix |
|---|---|
| Every generated test failed: the application's context had no web server | A server a war leaves to its container, in `providedRuntime` or `providedCompile`, is put on the tests' class path whoever declares those configurations, the `war` plugin or the build itself |
| Test classes were numbered, `…Behaviours237Test`, and methods listed every query field | Named as [the decision on naming generated tests](decisions/) settles: a package `behaviours.<tag>`, a class per operation named from its summary, methods named for the outcome |
| Thousands of near-identical tests | One test for each operation, status and reason |
| The generated tests don't send the explore's `headers` | The tests send them, as the explorer does |

## Bugs

| Where | Finding | Fix |
|---|---|---|
| Gradle task and Maven goal | A stopped loop doesn't fail the task or the goal when the console box is drawn, the default, so CI can't see a failed start | Throw after the box is drawn |
| `AgentPasswords` | `;passwords=any` is added to every `-javaagent:` argument, breaking JaCoCo's or any other agent's | Change only airgap's argument |
| The agent's settings | `passwords=any` works in an application's run too | Accept it only in test and local-start runs |
| `ProductionHost` | An empty `HOSTNAME` stops the fallback to the other sources; the check runs in mode `off` without saying so | Treat empty as missing; say in the guide that the check runs in every mode |
| The explorer | `PATCH` is in the methods sent, but the JDK's `HttpURLConnection` can't send it | Leave `PATCH` out, as the guide says |
| The explore bar | A request with no response counts as `0xx` | Count it as no response |
| The console box | A word longer than the box overflows its edge | Break long words |
| `AIRGAP_JSON_TEXT` | A nested value is cut at its first comma; escapes are decoded wrongly | Use H2's own JSON parser |
| Postgres's timestamps | `STATEMENT_TIMESTAMP` and `TRANSACTION_TIMESTAMP` give a new time on each call | Rewrite both to `CURRENT_TIMESTAMP` |
| Ungated dialect rules | MySQL's `MID(` and `POW(`, SQL Server's and Sybase's `IIF(` and `COUNT_BIG(`, and Sybase's `HOLDLOCK` can rewrite a table or column of that name | Run each only on H2's error for an unknown function |
| The `LATERAL` rule | Written twice to catch two joins; tried from every word of every statement | Gate it on H2's error, and apply it until it no longer matches |
| Library pages | The time-zone pages from a library jar were still requested | Find what adds them, and drop the folder list that names countries |
| Explorer limits | Fixed numbers suit one size of application | `requests_per_route` and `patience_per_route`, as [the decision on per-route limits](decisions/0087-the-explorers-limits-are-set-per-route-so-they-grow-with-the-number-of-endpoints-and-pages.md) settles |

## Code specific to one application

Comments in about ten classes, a test, two dialect cases' table names, a skill's template line and a backlog key
name the application tried. Each becomes a generic example; the trial is named only in backlog notes and commit
messages.

## Simpler code

| Where | Fix |
|---|---|
| The password hook | Installed only when `passwords=any`, so the advice skips without asking, and `AnyPassword` goes |
| `Endings`, `Afterwards` | `Path.relativize` instead of walking folders and replacing text |
| Form encoding | One helper instead of three: `Requests`, `Shapes` and `Operation` |
| `ApiDocument.IS_ONE` | Parse the document and check its top-level key, instead of a regular expression on its start |
| `SchemaSources`, `OwnSchemaChecks` | Keep the parts apart instead of splitting display text back up |
| `WrittenFiles` | A map, not a list of string pairs |
| `Settings`, `SettingsFile` | Restore the wording squeezed to fit 150 lines; move a setting's detail to its getter |
| Pack functions | Copied between dialects (`REVERSE` in four); written inline in SQL, outside Checkstyle, coverage and PIT. Moved into Java classes the dialects share: a backlog item |

## Docs

- The decision index lacks the last five records, and two records share a number.
- The local-start schema and guide still describe `requests` and `patience`.
- [The dialects page](database-dialects.md) says MySQL has no rules yet.
- The `update-a-database-version` skill describes recording the function census from a real database, which no code
  does yet; it says so until the backlog item is done.
- The new skills aren't in the agent guide's table.
- Wording in changed lines: "answer" for an HTTP response, "tell" and "give", and "refused" in text people read.
- The design doesn't describe the password hook.

## How to stop it happening again

Each kind of finding gets a check that runs in `./gradlew check`, so the next piece of work can't pass with it.

| Kind of finding | Check |
|---|---|
| An application's name in code or docs | A repo check that fails on the names of the projects tried, read from the backlog's trial notes, in any file outside the backlog and the trial notes |
| Words the [word list](../GLOSSARY.md) rules out | A repo check on docs, comments and console text for "answer" about HTTP, "refused" in text people read, and the metaphor verbs, with a list of the code names allowed |
| A settings key missing from the schema or the guide | A test that every key a settings reader accepts is in its schema and named in its guide, and the reverse |
| The decision index out of date, or two records with one number | `buildDecisionIndexes` checks instead of writes in `check`, and fails on a repeated number |
| A dialect rule with no case | The case runner records which rules fired; a rule no case fires fails the check |
| A rule that can rewrite a name | A rule with no `[on <code>]` gate fails unless it is on a reviewed list, with why |
| A loop that stops but exits 0 | A plugin test that a loop stopping fails the task and the goal |
| Generated tests that don't run | The examples' check compiles and runs the tests the loop writes for each example, so a test that can't start its application fails `check` |
| A class named in full where an import would do, often to dodge a clash of names such as JUnit's `Test` and Gradle's | A repo check that fails on a full class name outside an import or a string, in this repo and in the generated tests |
| Generated test names | A test that the writer's names follow the naming decision: no number in a class or method name, a package for each group |
| A skill describing what doesn't exist | Each shipped skill's eval case runs the steps it describes |

Beyond the checks:

- Before a push of a large batch, the same three reviews run, each on its area, and their findings go into the
  batch before it's pushed, not after.
- [The rules agents break most](../AGENTS.md#rules-agents-break-most) gain a row for each finding above that a check
  can't catch.
- A trial on a real application fixes what it finds in generic code, with the application named only in the commit
  message and the backlog item's notes.
