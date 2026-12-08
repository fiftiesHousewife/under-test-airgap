# Glossary and word list

Propose changes by editing this file in a pull request. Check new documents against it.

## Rules for words

1. **Use common English in its everyday sense.** Don't give an ordinary word a special meaning.
2. **Industry-standard technique and tool names are allowed** (Java agent, mutation testing, JNDI), but each is
   explained in plain words the first time it appears in a document.
3. **The technology's own words where it has them.** Request and response for HTTP; query, result set and row
   for a database; connection and host lookup for the network. Not answer or reply.
4. **No letter or number codes.** Write the thing's name, never a short code for it.
5. **Spell out abbreviations** the first time.
6. **One word per idea.** If two things share a word, rename one.
7. **Names say what something is or does.** A file, decision or task name should make sense to a newcomer.
8. **Refer to things by name, with a link.** Never by a code or number.
9. **Nothing about any one organisation.** Name a product only as an option or an example.

## Words we use

| Word or phrase | Meaning | Don't use |
|---|---|---|
| **airgap agent** | This repo's Java agent: a jar named on the JVM's command line (`-javaagent:`) that blocks risky calls and reports every call. An air gap usually means a machine with no network at all; here it means the JVM behaves as if it had none, for ordinary code. | proxy (keep that word for a web proxy), sandbox, firewall |
| **Java agent** | A jar the JVM loads before the program, allowed to rewrite classes as they load. Standard Java; needs no administrator rights. | |
| **risky call** | A call that could reach outside the machine or change it: a host lookup, a network connection, a JNDI or LDAP lookup, starting a program, loading native code, ending the JVM, writing a file outside the project, reading a file a fresh checkout wouldn't have, a Unix socket, a TIBCO Rendezvous transport. | dangerous call, side effect |
| **hook** | The place in the JDK where the agent catches one kind of risky call, and the code it adds there. Hooks are specific to a range of JDK versions. | interceptor, probe |
| **block** | Stop a risky call from happening, by throwing the exception an unplugged machine would throw. The agent's code and files keep the older word: the mode `refuse`, the approach `keep-refused`, the report's `"outcome": "refused"` and the exception's `refused by the airgap agent`. | refuse (in prose), deny |
| **reject** | What H2, a migration tool or the application does when it turns down a statement or a request it was sent. Not what the agent does to a call. | block, refuse (for these) |
| **allowlist** | The calls that may go ahead: the JVM itself, other programs on the machine (reported), the stand-ins in the project's settings and a test's own allowance, and the calls the project's baseline lists (reported). | whitelist |
| **component written for testing** | `<Application>ForTesting` in `src/test`, which local start writes when it finishes: the application started with a stand-in for each system it reaches, for tests to start. See [the local-start guide](docs/guides/local-start.md#the-component-written-for-testing) | test harness, test application, fake app |
| **characterization test** | Michael Feathers' term, from *Working Effectively with Legacy Code*: a test that pins what code does now, right or wrong, so a change that alters it shows. The tests local start writes from the explorer's behaviours are characterization tests, in the source set `characterizationTests`, run by `characterizationTest`. Spelt the American way, as the term is known. | contract test (Pact's and Spring Cloud Contract's word, for tests agreed between a service and its callers), behaviour test |
| **adopt** (the characterization tests) | Make the component written for testing and its tests the project's own: with Gradle, `airgapAdoptCharacterizationTests` copies them from `build/generated/airgap/characterization-tests/` into `src/characterization-tests/`, to commit, and local start stops generating them. In its everyday sense, as in adopting the agent. | keep, accept (for this) |
| **fixture** | A file a system's stand-in needs, kept with the component written for testing under `airgap/<system>/` in its test resources: the schema's changelog, its seed rows, stored procedures' stubs, a stand-in server's answers. Generated and adopted with the tests; the loop reads the same files. | test data (for these files), setup |
| **reference data** (of a generated test) | The rows the application's databases hold once it has started: from its migrations, its own start and the seed rows. Each generated test class starts from them, and puts the changed tables back to them after. | baseline (that is the calls file), fixtures (for the rows) |
| **table class** | What the explorer's run did to a table: **reference**, rows at the start and written by no request; **configuration**, rows at the start and written by some; **transactional**, none at the start and written; **empty**, neither. In `calls-tables.json`. | lookup table, master data (for reference) |
| **starting data** (of a generated test run) | Every table's rows as the explorer started. The first generated test class checks the tables against them, and `StartingDataTest` reports each. | reference data (that is what the tests start from) |
| **setup** (of a generated test class) | The request a generated test class sends before its tests: the sign-in, as the explorer sent it. | given (that is the settings' values), replay |
| **data met** (by a request) | The rows of each table a request the explorer sent read, as they were when it read them, kept as the numbers of the versions of its rows it held, each version once, in a CSV file for each table. A generated test loads them before it sends that request. | snapshot, fixture (for the rows) |
| **changeset** | Liquibase's word: one change to a database's schema or rows, with an author and an id, run once and never edited. Each table or column the loop finds is a changeset appended to the system's changelog. | migration (for one change), delta |
| **stand-in** | Something a test uses in place of a real system: a local WireMock server, an in-memory fake, a local database. | mock (for a whole system), double |
| **stand-in server** | A server local start starts on the machine itself for a system whose stand-in approach is `recorded-responses`, answering from the answers recorded for it, or built by the loop from the type the application reads each answer into, and with an empty JSON object otherwise. | stub server |
| **database server** (of local start) | A real database local start starts on the machine itself for a system whose stand-in approach is `local-postgres-server`: a Postgres from Zonky's embedded Postgres, with the databases the system names, stopped when the loop ends. | embedded database, test container |
| **shape** (of a SQL statement) | A statement with every value in it removed: each string, number and typed literal a `?`, comments dropped, lists of values made one long, spaces made one way. What the agent records of the SQL an application sends, in `calls-sql.jsonl`. | fingerprint, normalised query (in prose) |
| **connection list** | The list of everything a project's code connects to; the agent's report is its first draft. | dependency map |
| **report** | `calls.jsonl`, in `build/airgap/<task name>/` (`target/airgap/<plugin>-<execution>/` with Maven): one line per call, blocked or allowed, with who made it. Beside it the agent writes the **summary** (each kind and target once, with counts) and the run's **baseline**. | log (for the report itself) |
| **mode** | How the agent behaves in a run: `refuse` (the default), `report` (record only), `log` (record everything, calls inside the JVM included, in detail; never against production) or `off`. | |
| **baseline** | `testing/airgap-baseline.json`: the calls a project is already known to make, committed after a person has looked at them. Calls it lists go ahead and are reported; any other call is blocked. Built in rounds, since a run stops at its first refusal. | exceptions list, suppressions (for the baseline) |
| **local start** | The Gradle plugin's `airgapLocalStart`, or the Maven plugin's `local-start` goal. It launches the application under the agent, writes a stand-in for each system a launch reaches, and launches it again, until the application launches with no call blocked, or a person is needed. It works as a loop: the same steps, again and again, until done. | the loop (as the name of the thing that acts) |
| **dialect** (of a database stand-in) | The SQL of one database, such as Postgres's or Oracle's. H2 stands in for a database in its dialect: in H2's mode for that database, with the dialect's rules adding the functions and views H2 lacks and rewriting what it writes otherwise. The rules are the `dialects` module. | flipper, flip |
| **launch** (in local start) | One launch of the application under the agent, from its start command until it is ready, fails or runs out of time; then it is stopped. Local start launches it again and again until it is done. | start (as a noun), run (keep for test runs), round |
| **statement check** | Local start's check of the SQL record against a schema it infers: a separate H2, made just for the check, in the database's dialect, prepares each statement the application sent (and runs each that makes or changes a table) and says whether H2 compiles it. Run after each launch, since an inferred schema changes between launches. | replay |
| **judged by the run** | The verdicts for a database whose schema is kept or made by the application's own migrations: each statement the application sent to H2 during the launch, with its real values, against the schema it really had, is rejected if H2 rejected it then, and compiled otherwise. No second H2 is made. | |
| **verdict** (of a statement) | What `h2-compatibility.json` says of each statement: compiled, rejected (with H2's error), skipped by a dialect rule, or stubbed (a call a procedure's stub answers). | |
| **replay** (of approved behaviours) | A launch sending each approved behaviour's request again, in order, instead of exploring, and comparing each response with the approved one. Also a corpus of migrations replayed through the dialect rules in `dialect-contracts`. | for the statement check, or for judging by the run |
| **approved response** | The response a behaviour's test expects, kept as a file named for the test beside its class: the response the explorer recorded and a person approved, with its masked values. | expected output, snapshot, golden file |
| **masked value** | A value in an approved response that a test doesn't compare: `{any}` for one that differed when the explorer sent the behaviour twice, or a name such as `{clientId}` for an id an earlier test made, which is checked to be that id. | wildcard, ignored field |
| **round** | One run made to grow a baseline: its new calls are looked at and added, so the next run gets further. | iteration (in prose) |
| **another program on the machine** | A program listening on loopback or a Unix socket that isn't this JVM, such as a database in a container, an SSH tunnel or a local proxy. Allowed, but reported as `allowed_by: this-machine`, since it may pass the call on. | localhost (for this idea), relay (in prose) |
| **fresh checkout** | The project cloned on a new machine: files git tracks and what the build makes, nothing else. A file a fresh checkout wouldn't have is blocked as missing when read. | clean clone |
| **scenario** | One Cucumber scenario, named in the report as `file:line name` (`features/orders.feature:12 Placing an order`). | test case (for a scenario) |
| **skill** | Instructions an AI assistant (Claude Code, GitHub Copilot) loads for one task, as a `SKILL.md` file. This repo ships three to the agent's users, through **APM** (Agent Package Manager, which installs skills from a repo named in a project's `apm.yml`), and tests each with an **eval**: a case run several times, with and without the skill, against known answers. | prompt, plugin (for one skill) |
| **tag** | A label on a test: JUnit's `@Tag`, a JUnit 4 category, or a Cucumber tag, written without its `@`. | label, category (for a JUnit 5 tag) |
| **JNDI** | Java Naming and Directory Interface: the JDK's way of looking things up by name, including on LDAP and RMI servers. | |
