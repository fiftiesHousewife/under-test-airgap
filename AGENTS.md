# Agent guide

Guidance for any AI coding assistant working in this repo, and for the people directing it.

**What this repo is:** the airgap agent, a Java agent that refuses and reports the risky calls old Java code makes, so
it can be run safely on a locked-down machine. Start with [the design](docs/design.md). How the repo works is settled
in [The code is held to strict quality checks run by the build, and pushes go through a script that syncs the issues](docs/decisions/0007-the-code-is-held-to-strict-quality-checks-run-by-the-build-and-pushes-go-through-a-script-that-syncs-the-issues.md).

**Keep it generic.** Nothing about any one organisation belongs here. Name a product only as an option or an example.

## Words and references
- Follow [GLOSSARY.md](GLOSSARY.md): plain English, no repurposed words, industry terms explained on first use.
- Follow the [write-plain-english](.github/skills/write-plain-english/SKILL.md) skill: short sentences, real subjects,
  guides as tables, lists and examples.
- Refer to anything by its **name, as a link**, never by a code or number.
- No dates in titles or text: source control records when things changed.
- Every YAML and JSON format has a JSON Schema in [`schema/`](schema/), referenced from each YAML file's first line.

## Where things are
| Path | What |
|---|---|
| [`docs/design.md`](docs/design.md) | How the agent works, why, and its limits |
| [`docs/what-airgap-has-to-cover.md`](docs/what-airgap-has-to-cover.md) | The dimensions an old application varies in (Java version, build tool, packaging, how it starts, web framework, endpoints, login, database, data access, schema, other systems, configuration, the machine), and what that means for the work |
| [`docs/how-it-works.md`](docs/how-it-works.md) | The explainer for users, with the diagrams in `docs/diagrams/` |
| [`docs/guides/`](docs/guides/) | Guides for users, one task each: allowing calls, the baseline, the test bench, running the agent yourself, keeping the guard on |
| [`docs/decisions/`](docs/decisions/README.md) | This repo's decisions, in MADR form |
| [`docs/database-stand-in-plan.md`](docs/database-stand-in-plan.md) | The draft plan for standing in for an application's database: the ladder of stand-ins, the check that chooses one, and the steps |
| [`docs/database-dialects.md`](docs/database-dialects.md) | What H2 does in each database's dialect on the test bench, rule by rule, and what it can't do yet |
| [`docs/conformance-layer-plan.md`](docs/conformance-layer-plan.md) | The draft plan for H2 standing in for Oracle, SQL Server and Sybase: the package layout and the bugs to fix first, recognising each connection, each dialect's rules, error translation per driver, the aspects as folders of cases, the claims of agreement with real databases in containers in CI and what each is keyed by, security, the steps from a de-risking week to the first real-database increment, and what review changed |
| [`docs/oracle-sql-server-and-sybase-research.md`](docs/oracle-sql-server-and-sybase-research.md) | Research behind that plan, by question: the facts review settled from source, what H2 already does, everyday SQL, frameworks' names and error codes, drivers, procedures, transactions, parsers, corpora and applications, ground truth, extension points |
| [`docs/stored-procedure-stubs-plan.md`](docs/stored-procedure-stubs-plan.md) | The draft plan for stubbing stored procedures, each call answered with what a person gives as data, on every dialect: call forms, frameworks, metadata, drafts and recorded answers, and checking the stub engine by recording a real procedure and replaying it |
| [`docs/plsql-without-oracle-plan.md`](docs/plsql-without-oracle-plan.md) | The agreed plan for running a project's own PL/SQL and its utPLSQL tests with no Oracle: an interpreter of our own over H2, counted first, proved against Oracle Free in CI. Its research is in [`docs/plsql-without-oracle-research.md`](docs/plsql-without-oracle-research.md) |
| [`docs/transaction-behaviour-plan.md`](docs/transaction-behaviour-plan.md) | The draft plan for each database's transaction rules on the stand-in: a model fed by the stand-in connection, each driver's JDBC calls as the SQL it sends, what it reports and what it makes H2 follow, and checking it against real databases |
| [`docs/discovering-an-applications-database.md`](docs/discovering-an-applications-database.md) | The design for finding the database an application needs when no schema is kept: the problem, static analysis and JVM instrumentation compared, and how they are combined |
| [`docs/test-data-state-research.md`](docs/test-data-state-research.md) | Research on the data a generated test needs: where its starting data comes from, keeping many versions of a table small, telling reference data from other tables, and what follows for the design |
| [`docs/prior-art-research.md`](docs/prior-art-research.md) | Research on the prior art for the approach: schema discovery from SQL, dialect emulation, database stand-ins, refusing calls in tests, and what looks new |
| [`docs/exploring-an-application-research.md`](docs/exploring-an-application-research.md) | Research on the tools that explore a whole application from outside, for the behaviour suite: what to try, what's missing, candidate applications |
| [`docs/explorer-evidence-sources-research.md`](docs/explorer-evidence-sources-research.md) | Research on the five sources the explorer reads a create's rules from (the schema, each request's SQL, the error messages, the exception's frame and the validators, and the project's own tests and examples), the tools that read each, what looks new and what to borrow |
| [`docs/websphere-and-weblogic-research.md`](docs/websphere-and-weblogic-research.md) | Research on what the test bench needs for an application written for WebSphere or WebLogic: getting the server, IBM's JDKs, OSGi, data sources in the server's configuration and how servers open connections, transactions, threads, routes, login, the deployment form; the order of work and two spikes |
| [`docs/schema-discovery-plan.md`](docs/schema-discovery-plan.md) | The draft plan for an application with no schema in source control (inferring it from the SQL it sends, SQL built at run time included) and for a project with only a dump of its database |
| [`docs/paper/chipping-away.md`](docs/paper/chipping-away.md) | A draft paper: the start-fail-fix loop developers go through to get an old component running, why it takes months by hand, the options for standing in for a database and why Docker and installs are hard in a company, and the tested doubles delivered through Maven |
| [`docs/end-to-end-automation-plan.md`](docs/end-to-end-automation-plan.md) | The draft plan for the test bench with no questions: choosing stand-ins, the login, pages that act, procedure drafts, accepting what the loop built, finding every way in, wrong answers, Playwright tests from the explorer's behaviours, the console as the loop goes; what it means for the code and how a team extends it. Its research, gap by gap, is in [`docs/end-to-end-automation-research.md`](docs/end-to-end-automation-research.md) |
| [`docs/explorer-plan.md`](docs/explorer-plan.md) | The plan for the explorer: what it does, making its creates give the same results from run to run (one maker of values with where each came from, a ledger of each create's guesses, a test for each POST endpoint, run in isolation from its stage's starting rows against the application kept running, learning tests against the trial application), why rules are still missed (seven flaws in the design, every failure of the last live run traced to them, and the interim fixes judged) and the design that removes them (outcomes recorded by the agent, evidence tied by place, one ruleset found before the first try and never changed, one model of a create's rows, rows made with SQL that keep the application's rules, fields changed together, each failure traced to its site), with each step's tests, success criteria, live check and expected fixes, how a field's value is chosen, server errors, the way of working, the steps, and the open work carried over |
| [`docs/explorer-core-plan.md`](docs/explorer-core-plan.md) | The plan for the explorer's new core, which replaces how it chooses a request's values: the rules found before the first request, values chosen from them, chains of prerequisites with fresh ids for each endpoint, selectors and their cases, a failure as a defect in the readers, the gaps in the graph and how each is closed, what stays and what goes, and the steps |
| [`docs/explorer-solving-prior-art-research.md`](docs/explorer-solving-prior-art-research.md) | Research on the prior art for the explorer's new core, which finds each path to an error site from the bytecode and chooses a body by checking those paths inside the running application: in-vivo testing, symbolic and concolic execution for web handlers, inputs chosen against a database's state, what looks new, and Soot, SootUp, WALA and the other frameworks compared with the core's own walk |
| [`docs/explorer-value-cases-research.md`](docs/explorer-value-cases-research.md) | Research on the cases a field's value can meet, as grids: Java types, shapes, JSON readers, annotations, exceptions, rules across fields and rows, and where values go, each with what the explorer does today; the general rules they suggest, and the ten cases most likely to matter elsewhere |
| [`docs/application-switches-plan.md`](docs/application-switches-plan.md) | The draft plan for the switches an application's code branches on (a business date, two-factor login, a feature flag): where they are read from, finding them from the bytecode and from the requests the explorer sends, setting them as a create's prerequisite, and the generated tests setting them |
| [`docs/code-only-validations-plan.md`](docs/code-only-validations-plan.md) | Superseded by the explorer's new core plan; kept for its research. The plan for rules a request's values must meet that only the application's code holds: the kinds and their forms in bytecode, one model of a rule, reading them before the first failure, and the generated test expected to fail for each rule the API document doesn't state |
| [`docs/up-front-rule-discovery-plan.md`](docs/up-front-rule-discovery-plan.md) | Superseded by the explorer's new core plan; kept for its research. The plan for finding a create's rules before its first try, from the bytecode, with no halving: the spike on a trial application's classes and what it found, the approaches compared, the model of a rule, error sites and the branches they depend on read from the methods each request entered, evaluating values only code can compute, the first body chosen from the rules, tracing a failure to its site, what replaces the halving, and the steps |
| [`docs/explorer-simplification-plan.md`](docs/explorer-simplification-plan.md) | Superseded by the explorer's new core plan; kept for its research. The draft plan for simplifying the explorer: what a survey of its code found (two engines choosing a create's values, the firmest evidence read only after a failure, each try's SQL read twice, decisions made in several places), one model for each create that every source adds rules to, what goes and what stays, and the steps |
| [`docs/explorer-rules-model-plan.md`](docs/explorer-rules-model-plan.md) | Superseded by the explorer's new core plan; kept for its research. The draft plan for one class for each kind of rule in a create's model: where each keyword's meaning is today, the interface and the registry of kinds, each create's rules written as a JSON Schema with a validator as a second opinion in tests, a Java builder for rules, and the steps one kind at a time |
| [`docs/review-findings-plan.md`](docs/review-findings-plan.md) | What the review of the API work found, in the order it is fixed, and the checks that stop each kind of finding coming back |
| [`docs/security-plan.md`](docs/security-plan.md) | What the security reviews found, for the maintainers and a company's security reviewer, and what is being done about each |
| [`plan/airgap-backlog.yaml`](plan/airgap-backlog.yaml) | The work, imported into this repo's issues and shown on `docs/BACKLOG.md` after each push |
| [`schema/`](schema/) | Schemas: the report, its summary, what a run was guarded with, the baseline, a project's settings, the SQL record, the test bench's settings and the systems it chose, the routes an application registers, the rules the explorer reads from each endpoint's bytecode, the exceptions each explorer request met, the comparisons its code made in each and the methods each entered, the settings of the application's JVM, the H2 servers its explorer reads and makes rows through, its stand-in servers' answers, its log of what they were sent and of the mail its mail stand-ins took, its verdict on whether each statement compiles in H2, the evidence for a schema it infers, a stored procedure's stub, its explorer's log of requests, where the values its creates sent came from, rows made with SQL among them, and how each create it ran first ended, the behaviours it keeps and its mapping of each endpoint to the SQL its requests caused, the class of each table its run met, the Java types its explorer types a body's fields by and the messages that show a field's type or list its values, the kinds of the database errors its explorer reads, the login by a mailed code it found for the generated tests to replay, how each POST endpoint ended when the explorer ran it alone and the requests it sent, the rework its value source needs, the backlog |
| `airgap-agent/`, `airgap-h2/rules/`, `airgap-h2/`, `airgap-junit/`, `airgap-gradle-plugin/`, `airgap-maven-extension/`, `airgap-maven-plugin/`, `airgap-agent-api/` | The agent, the dialect rules it carries, airgap's JDBC driver for H2 in a dialect (published with the dialect rules inside, for a component written for testing), the JUnit Platform listener and extension, the Gradle plugin, the Maven core extension, the Maven plugin with the `test-bench` goal, and what the plugins and the loop share (JSON, the baseline file, the agent's command line, where a settings file is, the report's file names), which each plugin builds into its jar too |
| [`airgap-test-bench/`](airgap-test-bench/README.md) | The test bench, which both plugins build into their jars, as modules each using only those before it: what they all share, reading the API document, inferring a schema, choosing and starting the stand-ins, what the code and data say a value must be, the explorer, the tests it writes, and the loop itself, as its README lists them |
| `airgap-h2/contracts/` | The dialect rules' contract tests on real migrations, never published: each corpus in `corpora/` and in Spring Batch's and Quartz's jars replayed through the dialect rules into H2, and into a real Postgres. `./gradlew check` fails if a ledger, or the differences from the schema recorded from a real Postgres, differ from the approved ones in `airgap-h2/contracts/approved/`; after reading what a run wrote in `airgap-h2/contracts/build/dialect-contracts/`, `-PapproveDialectContracts` approves it. Only `-PrecordRealSchemas`, which records each corpus's schema again when it changes, needs a real Postgres |
| `example-applications/` | Old services run end to end under the agent: a Spring Boot service built with Gradle and with Maven, a plain Java batch job, and Spring Petclinic kept with no schema, which the test bench starts, replaying its approved behaviours, and infers its schema for, as DDL and as a Liquibase changelog, then replays them on a real Postgres made by that changelog; and a small Oracle application of our own, modelled on Oracle's HR schema, which the loop starts on H2 in Oracle mode and replays its approved behaviours on. `./gradlew check` fails if a run's report summary, or Petclinic's inferred schema or changelog, differs, or Petclinic answers a behaviour otherwise than approved, on H2 or on Postgres from the approved one in `example-applications/<example>/approved/`; after reading what changed, `-PapproveExamples` approves it |
| `maintainer-tools/` | Repo checks (`./gradlew check`, `buildDecisionIndexes`, `fixDecisionLinks`), the operating-system trace check, the skill evals' script, and the release script |
| [`.github/evals/`](.github/evals/README.md) | The shipped skills' eval cases, run with `claude plugin eval` through `.claude-plugin/plugin.json` |
| [`.github/workflows/mutation-testing.yml`](.github/workflows/mutation-testing.yml) | Runs mutation testing, PIT on the agent and the dialects, each week and before a release |
| [`.github/workflows/real-databases.yml`](.github/workflows/real-databases.yml) | Runs Oracle's dialect cases on Oracle Database Free in a container, against the approved differences, on a push changing the dialects, each night and by hand |
| [`.github/workflows/sync-backlog.yml`](.github/workflows/sync-backlog.yml) | Brings the issues and `docs/BACKLOG.md` up to date after a push that changes the backlog, through the shared workflow |
| [`tools/try-it/airgap.init.gradle`](tools/try-it/airgap.init.gradle) | Runs any Gradle build's tests under the agent, from outside, without changing that build |
| [`tools/try-it/airgap-mvn.sh`](tools/try-it/airgap-mvn.sh) | The same for any Maven build, through the Maven extension |
| `build-logic/` | How the published parts are published, and the helper that runs a build's own tests under the agent |

## Skills
| Skill | Use it to |
|---|---|
| [work-on-an-item](.github/skills/work-on-an-item/SKILL.md) | Pick up a work item and finish it |
| [write-a-decision-record](.github/skills/write-a-decision-record/SKILL.md) | Record a decision settled in conversation |
| [write-plain-english](.github/skills/write-plain-english/SKILL.md) | Write docs, comments, commit messages and replies that read like a careful person wrote them |
| [try-on-a-real-project](.github/skills/try-on-a-real-project/SKILL.md) | Run a real project's tests with and without the agent, compare, and record what was found |
| [test-the-explorer-interactively](.github/skills/test-the-explorer-interactively/SKILL.md) | Find why the explorer gets no 2xx from a route: replay its tries against the application kept running, recreate the failure on the small lending API in the tests, and fix it there first |
| [adopt-airgap](.github/skills/adopt-airgap/SKILL.md) (shipped) | Add the agent to a project's Gradle or Maven build, with its `testing/airgap.yaml` |
| [triage-airgap-refusals](.github/skills/triage-airgap-refusals/SKILL.md) (shipped) | Decide what to do about each call in a run's reports: stand in, allow, keep refused, or fix the test |
| [run-the-test-bench](.github/skills/run-the-test-bench/SKILL.md) (shipped) | Write the test bench's settings from a start's report, run it, and act on why it stopped |
| [add-a-dialect-rule](.github/skills/add-a-dialect-rule/SKILL.md) (shipped) | Turn a statement H2 rejected during a test bench run into a dialect rule kept in the project's own testing folder |
| [fix-a-dialect-gap](.github/skills/fix-a-dialect-gap/SKILL.md) | Make H2 take a statement the real database takes, with a rule or a pack function, a case, and the census kept in step |
| [update-a-database-version](.github/skills/update-a-database-version/SKILL.md) | Raise the version of a real database the dialect rules are checked against, record it again, and act on what changed |
| grilling (installed by APM) | Interview a person about a decision. In Claude Code, ask one question at a time with the AskUserQuestion tool |
| grill-with-docs, domain-modeling (installed by APM) | Grill a plan and record what it settles: each decision as a record in `docs/decisions/`, in MADR form from [the template](docs/decisions/template.md) (not `docs/adr/`), and each term in [GLOSSARY.md](GLOSSARY.md) |
| architecture-decision-records (installed by APM) | The mechanics of writing a MADR record |

The skills marked shipped are for the agent's users: [`apm.yml`](apm.yml) makes this repo an APM package, and a
repo naming it gets the skills linked from `.apm/skills/`. Each links to the guides and schemas on GitHub, so it works
outside this repo, and has an eval case in [`.github/evals/`](.github/evals/README.md), run with
`maintainer-tools/skill-evals/run.sh`; a change to a shipped skill is tried on its case. External skills for
maintaining this repo are its `devDependencies`, pinned, and installed with `apm install`. For Claude Code, this
repo's own skills are linked into `.claude/skills/`.

## How the repo is built and tested
The repo builds with Gradle on JDK 25, through toolchains, and tests on JDK 8, 11, 17, 21 and 25. The agent jar to
attach is built by `:airgap-agent:shadowJar`, with Byte Buddy inside it; `:airgap-agent:jar` builds only the `-plain` jar. Its JUnit parts
support JUnit 5 and 6 on the JUnit Platform. Decisions are recorded in MADR form. The work, and what the agent
catches today and next, is in [the backlog](plan/airgap-backlog.yaml).

Testing is the centre of this project, because a hook that stops matching fails silently. Beyond what the README
promises users (the self-check at start, every hook on every JDK, every common route, refusal before any connection):

- example old services are run end to end, and their reports must match saved, approved ones;
- mutation testing must show the tests catch nearly every bug planted in the refusal and reporting code;
- before each release, and before releasing any new hook, real open-source projects' tests are run under the agent
  with the try-it script, on the JDKs they were written for, and compared with a run without it. A failure is either
  a call the agent should refuse, or a bug to fix.

The Gradle plugin's integration tests run a sample build on the latest Gradle 5, 6, 7, 8 and 9, each on a JDK it
supports. Where Gradle can't download distributions, pass `-Pairgap.gradleDistributions=<folder of gradle-<version>-bin.zip>`.
They run without this repo's agent attached, since TestKit starts Gradle processes and downloads Gradle; the sample
builds themselves run under the agent, through the plugin.

In an AI assistant's sandbox, Gradle may fail to download from Maven Central or the Gradle Plugin Portal although
both are reachable: the sandbox's proxy needs a user and password, which Java sends only when given them as system
properties. Run the build through [`maintainer-tools/sandbox/gradle-through-proxy.sh`](maintainer-tools/sandbox/gradle-through-proxy.sh)
`<project folder> <gradle arguments>`: it reads the proxy from `HTTPS_PROXY`, passes it to Gradle's Java, and never
prints the password. Writes outside the sandbox's folders, such as a build plugin's build-scan data under `~/.gradle`,
still fail: a person runs those builds.

The Maven extension's integration tests run sample builds on the latest Maven 3.6, 3.8, 3.9 and 4, on JDK 17. Each
Maven comes from Maven Central as an ordinary artifact; the samples' plugins download into
`airgap-maven-extension/build/maven-it-repo`. Each build's log is in `airgap-maven-extension/build/maven-it-work/<version>/<sample>/`.

The README, [how it works](docs/how-it-works.md) and [the guides](docs/guides/) are written for people using the agent:
the README is the overview and the quick start, each guide one task in depth. Keep build, quality and contribution
details here, and keep version numbers out of them.

## The agent's packages

The agent's code is split by the kind of call each part handles, so a new hook touches one package. No two packages
import each other, directly or round a cycle (`checkPackageCycles`): the hook packages use the core, and only `start`
reaches every hook package.

| Package (under `io.github.fiftieshousewife.airgap.agent`) | What |
|---|---|
| the main package | The core every hook shares: `Gate` (where each hook's call is decided; its `isDeciding` and the `OwnWork` it hands only to airgap's own code keep the agent's own work unchecked; `GateCallers` refuses other callers the entry points that would let a call through), `Decider`, `Target`, `Kind`, the report and summary, settings, the baseline, the running test, and `AirgapAgent`, the entry point, which hands over to `start` by name. It uses only `addresses`, `settings`, `text` and `junit4` |
| `start` | Starting the agent: `AgentStart`, which installs every hook (`Hooks`, `ApplicationHooks`, `SqlHooks`), and the self-check |
| `network`, `network.advice` | Host lookups, TCP, UDP, SCTP, SOCKS and HTTP proxies, JNDI: their gates, and the advice copied into the JDK |
| `addresses` | The host names, JNDI URLs, ports and Unix sockets a call's target is judged by, and whether this machine's host name is a production host's |
| `files`, `files.advice` | File writes and reads: the gates, the files this JVM wrote, and source control |
| `system`, `system.advice` | Starting programs, loading native libraries, ending the JVM |
| `routes` | On the test bench: the routes an application registers, read by reflection from Spring MVC, the servlet container, Struts 2 and Struts 1 once each has started, for the explorer |
| `requests` | On the test bench: each exception a request the explorer sent meets, kept by the request's id |
| `comparisons` | On the test bench: the application's own classes rewritten so each comparison they make in a request the explorer sent is kept, by the request's id |
| `jdbc` | On the test bench: each JDBC connection to a stand-in's address sent to H2 in its dialect, and the record of the SQL sent |
| `readonly` | On the test bench: the threads that may only read the database, the explorer's solve's, each statement that could change rows blocked there |
| `hooks`, `probes` | `Hook`, every hook, and each one's JDK class and methods, by kind; and the self-check's probe for each |
| `advice.application`, `spring`, `tibco`, `cucumber`, `junit4` | Hooks in application classes, loaded if the application loads them |
| `settings`, `text` | The settings file's reader and the agent's mode, and ASCII text |

Unit tests sit in the package of the class they test; those that open the gate use the test sources' `TestGate`. The
classes that only run with the agent attached (the gates of `network`, `system` and SCTP, the advice, the self-check)
are left out of coverage and mutation testing by name in `airgap-agent/build.gradle.kts`: moving one means updating
`attachedOnly` and `excludedClasses` there.

## Diagrams

The diagrams in `docs/diagrams/` are test maps, as in
[under-test-lessons](https://github.com/fiftiesHousewife/under-test-lessons): each `.map` file is the source, and an SVG
for each of its views is drawn from it by the lessons' renderer. To redraw them, build that repo's video tools
(`./gradlew :lessons:video-tools:jar` there) and run `maintainer-tools/diagrams/RenderMaps.java` with its jar on the class path:

```
java --class-path <under-test-lessons>/lessons/_shared/video-tools/build/libs/video-tools.jar \
    maintainer-tools/diagrams/RenderMaps.java docs/diagrams/*.map
```

Commit the `.map` file and the SVGs together.

A process flow, which a test map can't draw, is kept as an Excalidraw file beside its SVG, such as
`test-bench-loop.excalidraw`: open it at excalidraw.com, edit it, export it as SVG over the old one, and commit both.

## For reviewers

Reviews here are often done by an AI. Each claim the docs make should be checkable from the repo alone:

- **What proves a behaviour.** Every hook and decision has tests; the agent's own run under the agent is in
  `airgap-agent/src/agentTest/java/example/airgap/`, one class per behaviour, named for it (`FileReadsTest`,
  `OtherProgramsTest`, `TestContextTest`). Unit tests sit beside the code they test. A claim with no test is a finding.
- **What real projects showed.** Trials on real projects (see the try-on-a-real-project skill) are recorded in the
  `notes:` of the backlog item they were for, and in the commit message that fixed what they found, with the project,
  version and JDK, so they can be repeated.
- **Decisions not yet accepted.** Records with `status: proposed` describe behaviour the code already has but the
  maintainers haven't approved; the [index](docs/decisions/README.md) lists them by status. Review the record with
  the code.
- **What a diff must keep.** The standards below are enforced by `./gradlew check`, and the README and the guides are
  for users: a user-visible change updates the README or the guide it belongs in, [the design](docs/design.md), any
  schema it touches, [the word list](GLOSSARY.md), and a diagram it changes, in the same commit.

## Code standards
Enforced by `./gradlew check`. The general rules come from the shared
[java-conventions](https://github.com/fiftiesHousewife/under-test-java-conventions) plugin, pinned in
`settings.gradle.kts`; why each is what it is is in that repo's decisions, and why this repo uses it is in
[The code-quality rules come from the shared java-conventions plugin, pinned to a version](docs/decisions/0023-the-code-quality-rules-come-from-the-shared-java-conventions-plugin-pinned-to-a-version.md). The rest are this repo's own.

| Standard | Enforced by |
|---|---|
| Line coverage at least 80% per project; and in the agent and the dialects, PIT must catch at least 90% of the bugs it plants in the code that decides, refuses and reports calls, and decides what reaches a database's stand-in (`min-mutation-score` in the version catalog), in `./gradlew :airgap-agent:mutationTests :airgap-h2:rules:mutationTests`, which takes over an hour, so it runs on its own: in [the mutation testing workflow](.github/workflows/mutation-testing.yml) each week and before a release, and by hand after a change to that code. `check` doesn't run it | JaCoCo; PIT |
| No more than **three parameters** for any method or constructor. Use a Lombok `@Builder` instead | Checkstyle, PMD |
| No record with more than three components | Checkstyle |
| Exactly one assertion statement per test: several go in one `assertAll(...)` | PMD |
| No comment on a field or an enum entry: name it so it needs none, or say it on the class; Javadoc only on public API, `//` comments elsewhere | Checkstyle |
| No package of more than 25 classes (the agent's main package and its advice packages: 40); a package that reaches it is split by moving a group of 5 to 10 classes out, and a package holds at least 5 unless it must stand alone, as the agent's hook packages do | java-conventions, set in `build-logic` |
| Logging through SLF4J; no `System.out`, no `java.util.logging`. **In the agent itself**, no logging library at all: it writes only its report, so it can't clash with the application's own logging | forbidden-APIs check; review |
| Time from an injected `java.time.Clock` | forbidden-APIs check |
| No unsafe, deprecated, internal or non-portable JDK APIs, except the uses marked `@SuppressForbidden`, each with why: the JDK's own HTTP server (`com.sun.net.httpserver`) behind the test bench's stand-in servers and two test servers, the agent's `setAccessible` reading a client the application made, the `java.util.logging.Logger` that `java.sql.Driver` makes the stand-in driver declare, a probe's message on standard error, and a test program's output. The JDK internals the hooks rewrite are named only as text, in the tables in `airgap-agent/.../airgap-agent/hooks/`, each with the JDKs it applies to, so no compiled code uses them | forbidden-APIs bundled signatures, on every source set; the self-check and `jdkRoutesOnJdk<version>` |
| Methods short and simple: cyclomatic complexity 5 or less, cognitive complexity 6 or less, 20 lines or fewer; files of 150 lines or fewer | Checkstyle, PMD |
| No copy-pasted code (50 tokens or more) | PMD's copy-paste detector |
| No bug patterns or security bugs | SpotBugs with FindSecBugs |
| Dependencies kept current | Ben Manes versions plugin |
| **The agent and the JUnit parts compile to Java 8** (`--release 8`) and are tested on JDK 8, 11, 17, 21 and 25 | The build's toolchains |
| **Every hook has a test on every supported JDK**, and the agent checks its hooks at start | [Every hook is proved on every supported JDK](docs/decisions/0008-every-hook-is-proved-on-every-supported-jdk-and-the-agent-checks-its-own-hooks-at-start.md) |
| **Every public route in the JDK to a risky call passes a hook,** or is on the reviewed list with why it's safe | `jdkRoutesOnJdk<version>`, reading each JDK's own classes; `airgap-agent/src/jdkRoutes/resources/example/airgap/routes/reviewed-routes.txt` |
| **The operating system sees nothing the agent didn't report** | `checkOsTrace`, run in CI on the agent's tests under strace |
| Versions only in [`gradle/libs.versions.toml`](gradle/libs.versions.toml); ids under `io.github.fiftieshousewife` | Review |

### Rules agents break most

AI assistants writing code here break these rules more than any others. Check each before running the build.

| Rule | Wrong | Right |
|---|---|---|
| Declarations in order: public, package, then private fields; constructors after fields | `private static final Pattern RECORD` above `public static final String MARKER` | Public constant first; the private constructor below every field |
| Import a type rather than naming it in full | `new java.util.ArrayList<>()` | `import java.util.ArrayList;` then `new ArrayList<>()` |
| A `@param` tag or comment must say more than the name or the code | `@param port the port on it` | Drop the tag when the first sentence covers it |
| Javadoc only on a public type and its public members | `/** ... */` above a package-private class | A `//` comment, or none |
| Cyclomatic complexity 5 or less | Three `&&`, a `?:` and an `if` in one method | Move one condition or the parsing into its own method |
| The repo is Java only: another language is built with a DSL, never as strings | `"    @Test\n    void " + name + "() {"`, a `.java.template`, HTML or SQL joined from text | JavaPoet's `MethodSpec.methodBuilder(name).addAnnotation(Test.class)`; jOOQ's DSL for SQL, and in the code that runs in the application's JVM, the dialects' `Sql`: `Sql.of("DELETE FROM {}", Sql.name(schema, table))` |
| One file, one language: fixed text in another language goes in a file of its own | A catalog query of ten lines joined with `+` in a Java constant | `queries/made-columns.sql` beside `SqlFile`, read with `SqlFile.of("made-columns")`; `SqlFileTest` prepares each file on H2. SQL built from parts uses `Sql.of`, and generated code JavaPoet |
| Text made of parts is formatted, not joined with `+` | `"airgap: the data " + state + " names the database " + name` | `String.format(Locale.ROOT, "airgap: the data %s names the database %s", state, name)`; a constant split only to fit a line may still use `+`. The agent's hooks, gates and advice, and the dialects' work on each statement, keep `+`: `String.format` there is slower and loads `Formatter` and locale data while a call is being decided |
| A resource is found by a name relative to the class that reads it | `getResourceAsStream("/io/github/fiftieshousewife/airgap/dialects/queries/x.sql")` | `SqlFile.class.getResourceAsStream("queries/x.sql")`, with a test that fails if the file and the class part |
| A rule or hook that changes another tool's settings changes only airgap's own | `;passwords=any` added to every `-javaagent:` argument, JaCoCo's too | Match airgap's argument, and test with another agent beside it |
| A setting that loosens a check works only in the runs it is for | `passwords=any` honoured in an application's own run | Accept it only in test and test bench runs, with a test for the others |
| A stop is a failure, however it is shown | A loop that stops returns quietly once it has drawn its console box | Fail the task or the goal on any stop, and log the lines only when no box was drawn |
| A text the code makes is kept as parts, not joined and split again | Splitting `"Liquibase's changelog x"` on `'s ` to find the tool | A small value class holding the tool and the text |
| A build file is short, with no comments; logic goes in a plugin in `build-logic/`, its why in the plugin's Javadoc | A `subprojects {}` block of conditions and a class, explained in `//` comments in `build.gradle.kts` | A plugin in `build-logic/`, applied by id, listed in `build-logic/README.md` |
| An application tried is named only in the commit and the backlog's notes | `// as Acme Ledger writes its dates`, Acme Ledger being an application tried | `// as an application that writes its dates as text does`; add the name to `maintainer-tools/repo-checks/trial-applications.txt` |

For a finding in a minute, run Checkstyle and PMD on the module you changed before the full build:
`./gradlew :<module>:checkstyleMain :<module>:pmdMain` (and `checkstyleTest pmdTest` for tests).

## Safety
This repo's tests make risky calls on purpose, always to addresses reserved for documentation (`192.0.2.1`) or names
that can't resolve, and always with the agent refusing them. Never point a test at a real host.

The repo runs its own builds under its own agent: the JUnit part's tests, the repo checks' tests and the repo checks
themselves run with it attached, and fail on any risky call (see
[This repo runs its own builds under its own agent, and fails on any risky call](docs/decisions/0009-this-repo-runs-its-own-builds-under-its-own-agent-and-fails-on-any-risky-call.md)).

## Releasing
A release is published when a change users can see is on main and passes `check`, CI and the real-project trial, and
at once for a fix to a hook that let a call through ([the decision](docs/decisions/0062-a-release-is-published-when-a-change-users-can-see-is-on-main-and-passes-the-checks-ci-and-the-real-project-trial-and-at-once-for-a-hook-that-let-a-call-through.md)).
A release publishes `airgap-agent`, `airgap-junit`, `airgap-h2`, `airgap-mail-stand-in`, `airgap-maven-extension`, `airgap-maven-plugin` and `airgap-gradle-plugin` to Maven
Central, the plugin to the
Gradle Plugin Portal, and a GitHub release. Each jar goes with its sources, Javadoc, a CycloneDX software bill of
materials, and PGP signatures. The shared settings are in
[`build-logic/src/main/kotlin/io.github.fiftieshousewife.airgap-publishing.gradle.kts`](build-logic/src/main/kotlin/io.github.fiftieshousewife.airgap-publishing.gradle.kts).

1. Set `version=` in [`gradle.properties`](gradle.properties) and the defaults in
   [`tools/try-it/airgap.init.gradle`](tools/try-it/airgap.init.gradle) and
   [`tools/try-it/airgap-mvn.sh`](tools/try-it/airgap-mvn.sh), write what's new for users in
   `docs/releases/<version>.md` (see [the release notes](docs/releases/)), and push.
2. Run `maintainer-tools/release/release.sh <version>`. It tags `main` and pushes the tag.
3. [The release workflow](.github/workflows/release.yml) runs the whole build (every JDK, every Gradle) and mutation
   testing first, and publishes only if both pass.

The workflow needs the repository secrets it lists at its top: a Central Portal user token, a signing key and its
passphrase, and a Gradle Plugin Portal API key. To check a release without publishing it, run
`./gradlew nmcpZipAggregation` (the Maven Central bundle, in `build/nmcp/zip/`) and
`./gradlew :airgap-gradle-plugin:publishPlugins --validate-only`.

## Before you finish
Before a push of a large batch, run three independent reviews, each on its area (the code, the docs and the
generated output), and fix what they find in the batch before it is pushed, not after. Fix what a trial on a real
application finds in the generic code, with the application named only in the commit message and the backlog item's
notes.

In an AI assistant's sandbox, add `-Psandbox`: it leaves out the test classes tagged `no-sandbox`, which serve on this
machine's own addresses and can't pass there. CI and a bare `./gradlew` outside the sandbox run them.

In a sandbox, Gradle's toolchains find only the JDKs Gradle downloaded and the one it runs on. Every build here needs
JDK 25, 21, 17 and 11 (and the agent's tests need 8), so name each JDK's home on every command, even for one module's
tests: some tasks, such as the dialects' probes, ask for JDK 11 while Gradle configures the build.

```
./gradlew <tasks> -Psandbox -Dorg.gradle.java.installations.paths=<jdk25 home>,<jdk21 home>,<jdk17 home>,<jdk11 home>
```

- It must be `-D`, not `-P`: a user's `gradle.properties` may set the same property, and a `-P` with another value is
  an error.
- A command that names too few fails at once with `Cannot find a Java installation on your machine ... matching:
  {languageVersion=11 ...}`. Run it again with all four.
- Where the JDKs are on a machine belongs in the person's own instructions for their assistant, not in this repo.

While working, run `./gradlew check -Pquick`: everything but the examples, the dialect contracts, the integration
tests and the test classes tagged `slow` (one that starts a whole application or build), with the
agent on JDK 25, in a few minutes. Before a push, run the full `./gradlew check`, as CI does. It must pass. Its
slowest task is `:example-applications:test`, which starts each example's application on the test bench, then the Gradle
plugin's integration tests, 20 builds on five Gradle versions; CI runs each as a job of its own, beside the rest of
`check`. Neither runs mutation testing: run `./gradlew :airgap-agent:mutationTests` or `:airgap-h2:rules:mutationTests` after
changing the code it covers, and read the weekly run's result. After the push, start the next piece of work by acting
on the advice that check reported, which never fails the build: `pmdAdvice` (a for-each loop that would read better
as a stream, and the like) and, from java-conventions 0.8.0, `packagePrivacyAdvice` (public code nothing outside its
own package uses, which should be package-private). Fix what the push changed, and what lies near it; the fixes go
through the next push's check, so no check runs twice. Then commit and `git push`. After a push that changes the backlog,
[the backlog sync workflow](.github/workflows/sync-backlog.yml) brings the issues up to date and commits
`docs/BACKLOG.md`, so pull before the next change. Backlog keys never change: the issues are matched by them (see
[The backlog syncs to the issues in GitHub Actions after each push, and pushes are plain git pushes after the checks](docs/decisions/0021-the-backlog-syncs-to-the-issues-in-github-actions-after-each-push-and-pushes-are-plain-git-pushes-after-the-checks.md)).
