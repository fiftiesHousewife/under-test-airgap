# Chipping away: getting an old component to start, by hand and by an automated, deterministic loop

*Draft.*

## Abstract

Many old components start only in managed environments: development, system integration testing (SIT), user acceptance
testing (UAT) and production, each environment kept running by a team of support or environment staff. While a
component starts only in those environments, a team can test the component only as often as the environments allow.
Developers get such a component to start on their own machines with a loop they rarely write down. They start the
[system under test](../../GLOSSARY.md#system-under-test), watch the startup fail, replace the system whose connection
failed the startup with a [stand-in](../../GLOSSARY.md#stand-in), and start the system under test again, chipping away
at each call that fails the startup. Done by trial and error, the loop can take weeks for one component. Once the
component starts in continuous integration (CI) and on the desktop, [characterization
tests](../../GLOSSARY.md#characterization-test) can clamp the behaviour of the component, so the team can change the
code safely.

This paper describes the loop and the [binary chop](#31-knowing-how-but-not-saying-how) behind much of the loop, and
argues that almost every step is mechanical. The paper presents **Airgap**, which runs the loop. Airgap is a [Java
agent](../../GLOSSARY.md#java-agent) that [blocks](../../GLOSSARY.md#block) and reports every attempted call to another
machine, an automated, deterministic startup loop that replaces each system with a stand-in and infers the database
schema from the SQL the component sends, an explorer, and generated characterization tests, delivered through Maven and
Gradle.

## 1. Why a test bench run

Environments that people manage by hand are a problem, because manual processes are unreliable. People make mistakes,
and a mistake in an environment is costly. While the UAT environment isn't working, several teams can be blocked at
once, unable to make progress. An environment for testing should be provisioned automatically, checked automatically,
and ephemeral, made for one run of the tests and removed after the run. The environment should run the tests on every
push, which is what CI means.

To test an old component on every push, the team first has to get the system under test to start outside the managed
environments, with each system the component connects to replaced by a **stand-in**. A stand-in is anything the
component uses in place of a real system that the component connects to in production. An in-memory database in place
of the company's Oracle server is a stand-in. So is a small local server that responds to the two web requests the
component sends to a pricing service, or a mock object in place of a client library.

The aim is to shift the startup left: out of the managed environments and into CI, the server that builds and tests
each push. Many old components are older than the idea of CI, so the startup of an old component has often stayed in a
managed environment for the whole life of the component. CI is not far enough. The startup has to move further left
again, onto the developer's desktop and into the environment where an AI coding assistant works. On the desktop, a
person or an assistant can test every code change in minutes, with no environment team involved.

Many teams that own an old component test the component in one place: a shared UAT environment, with a long cycle of
manual regression testing. The cycle often runs as follows:

1. The team deploys a release candidate to UAT.
2. Testers work through the manual regression tests, which take days or weeks.
3. Meanwhile, the developers, and often several other teams, commit features for the next release.
4. The tested release goes to production, and UAT moves on to testing the new features.
5. The first deployment of the next release to UAT shows that the home page no longer renders.

CI built every one of those commits, ran the unit tests of each commit, and passed each build. The CI server doesn't
start the application. The application connects to its databases and services at startup, as [What a component
connects to, and the risk](#2-what-a-component-connects-to-and-the-risk) describes, and teams keep CI away from those
shared systems for two reasons:

1. **Predictable state.** A test passes or fails predictably only if the starting data of the test is the same each
   time. A shared test database changes under everyone using the database. Developers who have worked on old systems
   will know a system whose tests relied on a table someone created by hand, holding values that person chose, until a
   clean-up removed the table and the tests failed for reasons unrelated to any code change. Tests against a shared
   system fail now and then, and a team learns to rerun the tests and ignore the failures. A stand-in starts from the
   same data on every run, so a failing test points at a code change.
2. **Speed.** A real database on a shared server, and the services behind the database, respond in tens or hundreds of
   milliseconds, and a test suite makes thousands of calls. An in-memory stand-in responds in microseconds. Tests that
   take minutes run on every build, and tests that take hours run overnight or not at all.

So no build could show the broken home page. The team finds out weeks after the commit that broke the home page, with
the cause buried among many other teams' changes.

### 1.1 A software vise, on every build

A woodworker clamps a piece of wood in a vise, so the wood can't move during the cut. Michael Feathers applies the idea
to code: a set of tests clamps the current behaviour of a component, so any change that alters that behaviour fails a
test, and the team can rework the code inside the clamp (Feathers, 2004). Feathers calls these tests characterization
tests, and the clamp a [software vise](../../GLOSSARY.md#software-vise). Each characterization test records the
behaviour of the component today, right or wrong, and fails when that behaviour changes. Characterization tests differ
from tests of the behaviour the component should have: characterization tests check that the behaviour hasn't changed.

![A bench vise: two jaws, labelled characterization tests, clamp a block labelled the component's behaviour today; the screw that tightens the vise is labelled run on every build](software-vise.svg)

*A software vise. The term and the idea are Michael Feathers's, from* Working Effectively with Legacy Code *(2004).*

A characterization test needs the component running, so a component that can't start has no vise. A component that
starts locally changes the cycle. A build can then start the component, under the same stand-ins, on every commit, and
run tests against the whole component:

* **The vise on every build.** Characterization tests run on every build, so a change that alters the component's
  behaviour fails the build on the commit that made the change. Airgap writes these tests ([The tests Airgap
  writes](#55-the-tests-airgap-writes)).
* **A startup in every build.** The simplest test of all, "the component starts, and the home page renders", runs on
  every commit, weeks before UAT would show the same failure.

UAT keeps its place, for the checks that only people and the real systems can make. The regression testing that machines
can do moves to the build, onto each commit, where a failure has one author and one cause.

## 2. What a component connects to, and the risk

Few components run in isolation. Unplug the network cable from a production server, and most of the services that run on
the server stop working. A component makes many connections, at startup and during its work: to databases, to the APIs
of other services, to message queues, to file systems and shared drives, to directory services, and to licence and
configuration servers. Many of the host names of those systems resolve only inside the company's network. The full list
of connections is rarely written down in one place. Most of the work below is replacing those systems with stand-ins.

The component makes most of these connections at startup. Any connection the system under test can't make fails the
startup: the component doesn't come up with a few features missing, the component exits. A Spring application shows why.
At startup, Spring builds the application context: Spring creates each of the objects that Spring manages, called beans,
and the beans each bean depends on, in order. Many beans connect to another system as Spring creates the beans:

* a connection pool, such as HikariCP, which keeps database connections open for reuse, opens its first connections;
* Hibernate, which maps Java classes to tables, reads the database's metadata, and may check every mapped table against
  the schema;
* Liquibase or Flyway runs the database's migrations, the scripts that build and change the database's schema in order;
* a message listener connects to the broker of its queue;
* a cache loads its reference data with a query;
* a configuration client fetches the application's settings from a configuration server, before most other beans exist.

If any bean fails, Spring stops building the context, closes the beans Spring has made, and the application exits with a
stack trace. One missing system fails the whole startup. An application on a Java EE (Enterprise Edition) application
server, such as WebSphere or WebLogic, fails the same way, at the data source lookup or at the connection factory of the
message queue. So the startup of the component needs every system the component connects to at startup, and a
developer's machine has none of those systems.

Often the team doesn't know the full list. Some connections come from libraries bundled in the component, libraries that
phone home: the libraries connect to the vendor's servers to check for a newer version or to send usage figures, though
the team's own code makes no call to the vendor. Ehcache 2 and the Quartz scheduler check for updates at startup.
Liquibase sends usage analytics each time Liquibase runs a changelog (the file of schema changes). In production a
firewall may block these calls, and the calls go unnoticed for years. Or the calls succeed. Either way, the team learns
of the calls only when a tool reports every attempted connection. The Airgap agent reports every attempted connection,
so the list from the agent is often longer than the list the team expected.

The connections differ in how hard each connection is to replace:

* **Small, well-defined interfaces.** A pricing service with two web requests, an email server, a file the component
  reads at startup. Each of these systems has a narrow interface and a known contract, so a
  [mock](http://xunitpatterns.com/Mock%20Object.html), a [fake](http://xunitpatterns.com/Fake%20Object.html) or a
  [stub](http://xunitpatterns.com/Test%20Stub.html) server that responds to the requests replaces the system in an
  afternoon.
* **Databases.** The component and its database work through hundreds of separate statements, each written against the
  schema: joins across tables, generated keys, transactions, locks, and SQL in the database's own
  [dialect](../../GLOSSARY.md#dialect). Frameworks such as Hibernate write many of those statements at run time, so the
  source holds only part of the list. The interface is the whole schema, at the finest grain, and the component is
  tightly coupled to the schema.

Databases are harder for a second reason: databases carry much of the business logic. Stored procedures, triggers,
constraints, defaults, views and reference data all decide how the application behaves. A team that mocks the database
has to write that logic again in the mock, and [How different the databases
are](#45-how-different-the-databases-are) shows why a stand-in that gets the logic wrong is worse than a failed startup.

There is a worse outcome than a failed startup: a startup that succeeds against a real system. A developer's machine, or
a test server, often has a network route to production systems, and the settings of an old component often hold the
addresses of those production systems. When the component runs on that machine, the component's connections go through:

* **Messages to real customers.** A component that sends email or text messages sends the messages to the addresses in
  the data the component reads. In June 2021, HBO Max sent an empty email titled "Integration Test Email #1" to a
  portion of its subscribers, from a test run against its real mailing list (NextTV, 2021).
* **Changes to production data.** A test that writes to a database writes to production if the test's settings hold the
  production database's address. In January 2017, a GitLab engineer rebuilding a replica ran a deletion on the primary
  production database by mistake, and the service lost about six hours of data (GitLab, 2017).
* **Real transactions.** Payments sent, orders placed, stock reserved, accounts locked after failed logins, licences and
  rate limits used up.
* **Production data on a developer's machine.** Records read from production land in logs and local files, outside the
  controls that protect the records.

So developers bringing up an old component work carefully, and care is slow. The Airgap agent removes the risk at its
source ([The Airgap agent and the startup loop](#51-the-airgap-agent-and-the-startup-loop)).

## 3. The loop by hand

Developers who have got an old component running locally describe nearly the same loop:

1. **Start the component.** From the IDE (integrated development environment), with the settings a colleague passed on.
2. **Watch the startup fail.** A stack trace, an hour of reading logs, or a startup that hangs on a connection timeout.
3. **Read the error and find the call.** Which system did the component try to connect to, from which line, through
   which setting? The message describes a symptom, such as `Connection refused`, `UnknownHostException` or
   `Table "ORDERS" not found`. The developer works back to the cause.
4. **Replace that system with a stand-in.** Point a setting at an in-memory database. Write a mock or a fake for
   a client. Start a stub HTTP server that responds to the two requests the component sends. Comment out a scheduled
   job. Create a table, then another table, then the rows of reference data the startup reads.
5. **Start the component again.** The startup gets further, and fails on the next system.

Developers know this loop well and are good at each step. The skill is real. A developer knows that a fake is enough for
one client, and that another needs recorded responses. They know that the startup needs the `COUNTRY` table filled
but not the `ORDERS` table, and that a profile switches off the job that would email customers.

Most of the time goes on the database. The schema is rarely in source control. When the schema is in source control, the
schema often no longer matches production. So the developer builds *just enough* of the schema: the tables the startup
touches, with the columns the startup's queries use, and the reference data the component reads before the component is
ready. Each missing table costs another failed startup.

### 3.1 Knowing how, but not saying how

Many developers find this loop hard to explain. Ask one how a component got running, and they may say "trial and
error", or "I commented things out until it started". Behind that reply there is often a method, binary chop, explained
below, which they have used often enough to do by instinct.

Polanyi called knowledge of this kind tacit knowledge: "we can know more than we can tell" (Polanyi, 1966). Dreyfus and
Dreyfus found the same in their study of skill. A novice follows rules the novice can state. An expert acts on the
situation, and often can't say which rule the expert used, because the expert has stopped using rules (Dreyfus and
Dreyfus, 1986). Schön called the same gap knowing-in-action: competent practitioners do more than practitioners can describe, and
the description of a practitioner often differs from the practice (Schön, 1983). Studies of debugging find the same gap.
Developers report one way of finding faults, and observers see the developers use another way, mostly print statements
and repeated runs (Beller et al., 2018).

The method under "trial and error" is often **[binary
chop](https://en.wikipedia.org/wiki/Bisection_(software_engineering))**, also called binary search or bisection: halve
the suspects, again and again, until one suspect is left.[^chop]

In the start loop, developers chop when the error message doesn't mention a system, such as a startup that hangs or an
exception from deep inside a framework. They switch off half the Spring configuration, or half the profiles, and start
the component again, then a quarter, then an eighth. They chop again at the end, on their own changes: of the twenty
edits that got the component started, which few were needed? Each try is a full startup, so eight tries take an
afternoon. The reasoning is rarely written down, because to them it feels like routine, not like a method.

Tacit knowledge is the reason the loop is hard to hand over. Knowledge that is hard to put into words often stays
unwritten, and unwritten work is hard to estimate, share or hand to a program. The first aim of this paper is to write
the loop down as steps. A list of steps can be checked, and a program can do most of the steps. The Airgap agent also
removes most of the chopping, because the agent reports the setting and the line of code behind each call, so the
developer reads the cause instead of searching for the cause.

### 3.2 Why the loop takes so long

Each step is easy. The loop is slow because of its shape:

* **One blocker per startup.** A startup fails at the first call to a missing system, so each run shows one problem. A
  component that connects to thirty systems and two hundred tables needs, at worst, hundreds of startups.
* **Startups are slow, and failures are late.** An old application server can take minutes to start, and a failure from
  a connection timeout comes only after the timeout.
* **The error is far from the cause.** The exception describes a symptom several layers away from the setting or line of
  code that made the call. Building a URL in code, or reading a host from a database table, hides the cause further.
* **The calls that matter come later.** A component sends much of its SQL only when a person uses the component: a
  screen opened, a job run. A component that starts is still some way from a component that can be tested.
* **The loop is risky.** On a machine with a network route to production, a missed call connects to production ([What
  a component connects to, and the risk](#2-what-a-component-connects-to-and-the-risk)).

How long the loop takes by hand hasn't been measured. [Measuring the loop](#10-measuring-the-loop) proposes a way to
measure the loop.

## 4. Stand-ins for a database: the options

### 4.1 Testcontainers, and why Testcontainers is the default advice

Testcontainers is a Java library that starts a real database, or another server, in a Docker container for the length of
a test run.

Testcontainers changed how Java teams test against databases. A test creates `new OracleContainer(...)` or `new
MSSQLServerContainer(...)`, and gets the real database, at a pinned version, started fresh in a container and thrown
away afterwards. Each developer gets a database of their own, the environment stays the same, and the database is the
real engine, with its real parser, optimiser, locking and error codes. Testcontainers' own guide advises teams to stop
testing against H2, an in-memory database written in Java, and use a real database in a container
([Testcontainers](https://testcontainers.com/guides/replace-h2-with-real-database-for-testing)). The advice is well
founded, because an emulation is always less faithful than the real engine.

### 4.2 When you can't run Docker

Testcontainers needs a container runtime the tests can connect to, and many corporate machines lack one:

* **The licence.** Docker Desktop needs a paid subscription in larger organisations
  ([Docker's terms](https://www.docker.com/pricing/faq/)), so Docker Desktop waits for a purchase before anyone installs
  Docker Desktop.
* **Administrator rights and virtualisation.** A container runtime on a laptop needs a virtual machine underneath,
  and so local administrator rights, and virtualisation the machine allows. A developer on a virtual desktop often
  has neither, where nested virtualisation is off.
* **The build agents.** A CI agent may have no Docker socket. Giving a build Docker gives the build, in effect, root on
  the agent, which a platform team may rightly turn down.
* **The images.** Images come from a registry the company's proxy may block, and Docker Hub limits pulls. Some
  vendor images are gigabytes in size, as Oracle's and SQL Server's are, slow to start, built for one processor
  architecture, and under licences that limit the use of the images.

Where a container runtime does run, the runtime brings its own machinery: a daemon, a socket the tests find through
environment settings, a clean-up container (Ryuk) that needs privileges of its own, registry credentials, image digests
to pin, and memory to spare. Each piece is a place a build fails for reasons unrelated to the code under test.

### 4.3 A new way of getting software in

The bigger obstacle is approval. A Java team in a large company already has an approved way of getting software, which
is Maven. Dependencies come through the company's artifact repository (Nexus or Artifactory), which already scans for
vulnerabilities and licences, proxies, and audits. Testcontainers itself is a Maven artifact, but Testcontainers pulls
binaries, as images, through a different channel, with different scanning, a different registry and a different
approval. Installing a database's free edition on a developer's machine needs more again: a software request, a security
review, a package built for the company's desktop management, and administrator rights to install the package.

So the most faithful option also needs the most permission, and teams that can't get the permission fall back to the
least faithful options.

### 4.4 The full range

JDBC is Java's standard interface to a database. The options run from mocks to real engines:

| Option | The stand-in | Works when a framework manages the SQL? | Fidelity | Delivered as | Needs |
|---|---|---|---|---|---|
| Mock the data-access class | Mockito returns a set value from each method | No. With JPA, Spring Data or MyBatis, the SQL has no single method to mock, and the SQL doesn't run | None. The SQL doesn't run | Maven | No extra software |
| Mock JDBC | A fake connection returns a set result for each statement (jOOQ's `MockConnection`, Mockrunner) | Partly. Every statement the framework writes needs a set result | Low. Each result is made up | Maven | No extra software |
| Recorded results | Service virtualisation replays the real database's results | Partly. The service virtualisation tool replays reads, and breaks once the application writes | Medium for reads | Commercial tool | The real database, to record |
| An in-memory Java database | H2, HSQLDB or Derby, some in a compatibility mode | Yes | Varies. Right for common SQL, wrong in each database's details ([How different the databases are](#45-how-different-the-databases-are)) | Maven | No extra software |
| A real engine shipped through Maven | Zonky's embedded Postgres, MariaDB4j: native binaries packed in Maven artifacts | Yes | High | Maven, but native code | An open-source database. Oracle, SQL Server and Sybase have no such build |
| A real database in a container | Testcontainers | Yes | Highest | Container images | A container runtime, a registry, approval for both |
| A local install of a free edition | Oracle Database Free, SQL Server Developer or Express | Yes | Highest | An installer | Administrator rights, a security review, packaging |
| A shared test database | The team's environment | Yes | High, but shared and drifting | A network connection | The network, and the schema kept in step |

The gap is in the middle. The Java databases come through Maven but run a different dialect of SQL. The real engines
run each statement as production does but arrive some other way. Airgap's stand-in for a database ([Just enough
database](#52-just-enough-database)) is built for that gap.

### 4.5 How different the databases are

The databases old applications run on differ in ways that decide whether an application works at all:

| | Oracle | SQL Server | Sybase ASE | Postgres | MySQL |
|---|---|---|---|---|---|
| Empty string | Is NULL | Empty string | Read as a single space | Empty string | Empty string |
| Unquoted names | Folded to upper case | Kept, and compared by the collation, usually ignoring case | Kept, and compared exactly by default | Folded to lower case | Tables follow the file system's case |
| Text comparison | Case matters | Usually ignores case | Case matters by default | Case matters | Usually ignores case |
| First N rows | `ROWNUM`, `FETCH FIRST` (12c on) | `TOP`, `OFFSET … FETCH` (2012 on) | `TOP`, `SET ROWCOUNT` | `LIMIT` | `LIMIT` |
| Generated keys | Sequences, identity columns from 12c | `IDENTITY`, sequences from 2012 | `IDENTITY` | Sequences, `serial`, identity | `AUTO_INCREMENT` |
| Joining text | `\|\|` | `+` | `+` | `\|\|` | `CONCAT` (`\|\|` means OR) |
| True and false | Boolean columns only from 23ai | `BIT` | `BIT` | `boolean` | `TINYINT(1)` |
| NULLs, sorted ascending | Last | First | First | Last | First |
| DDL in a transaction | Commits before and after | Part of the transaction | Blocked, unless the database allows DDL in a transaction | Part of the transaction | Commits |
| After a failed statement | The transaction goes on | Goes on, unless `XACT_ABORT` is on | Goes on | The whole transaction is aborted | Goes on |
| Default isolation | Read committed, from versions | Read committed, by locks unless snapshot is on | Read committed, by locks | Read committed, from versions | Repeatable read |
| Procedures | PL/SQL, packages | Transact-SQL, several result sets per call | Transact-SQL | PL/pgSQL functions | SQL/PSM |
| Old outer joins | `(+)` | `*=` (removed in 2005) | `*=` | Only `JOIN` | Only `JOIN` |
| Several statements in one call | One per call, or a PL/SQL block | Batches, split by `GO` in scripts | Batches, split by `go` | Allowed | Only when switched on |

The sources for each cell are in [the research on Oracle, SQL Server and
Sybase](../oracle-sql-server-and-sybase-research.md).

An emulator that gets the common SQL right and these details wrong lets the application start and then returns wrong
results, which is worse than a failed startup.

## 5. Airgap

Almost every step of the loop is mechanical, so Airgap runs the loop. Each part of Airgap does a step a developer does
by hand:

| Part of Airgap | The step by hand | What the part does |
|---|---|---|
| The Airgap agent | Read the stack trace, and work back to the cause | Blocks and reports every attempted call to another machine, with its setting and the line of code that made the call, and records the SQL each database connection sends |
| Airgap's startup loop ([the test bench](../../GLOSSARY.md#test-bench)) | Choose a stand-in case by case, and start again by hand | Starts the component, replaces each system the component connects to with a stand-in from a short list of kinds the person chooses from once, in a settings file, and starts the component again until the component is ready |
| Stand-in databases | Point a setting at H2, and build tables by hand | H2 in memory, in each database's dialect, connected to through Airgap's own JDBC driver however the code builds its URL, with a schema from the component's migrations or inferred from its SQL |
| [Stand-in servers](../../GLOSSARY.md#stand-in-server) | Write a mock, or start a stub server | Local servers in place of the HTTP services the component calls, each responding with recorded responses |
| Airgap's explorer | Click through screens to make the component send its SQL | Finds every [endpoint](../../GLOSSARY.md#endpoint) the component serves, from each web framework's own list of routes or from an OpenAPI description, sends requests to each endpoint, and keeps each successful request and its response as a behaviour |
| The [endpoint-to-SQL mapping](../../GLOSSARY.md#endpoint-to-sql-mapping) and the [prerequisite map](../../GLOSSARY.md#prerequisite-map) | Work out which rows a screen needs | For each endpoint, the tables its requests read and write, the column each parameter's value went to, and the rows to make first, so the explorer sends values the database holds |
| The [component written for testing](../../GLOSSARY.md#component-written-for-testing) | Keep the settings that worked in a local file | `<Application>ForTesting`, a class in the project's tests that starts the component on its own with every stand-in, with no agent attached |
| The tests Airgap writes: characterization tests | Test by hand in UAT | One test for each behaviour the explorer kept, sent again to the component written for testing |
| [Fixtures](../../GLOSSARY.md#fixture) | Keep the lessons in a local settings file | The files each stand-in needs, such as a database's schema as a Liquibase changelog and its starting rows, committed with the tests |

The person keeps the judgement: which stand-in for which system, whether an inferred column type is right, and which
behaviours are correct. Airgap records each choice in a settings file, so the person makes each choice once.

### 5.1 The Airgap agent and the startup loop

The Airgap agent runs inside the component's Java virtual machine (JVM) and blocks every attempted call that could
connect to another machine or change the machine the component runs on: network connections, host lookups, files
outside the project, other programs and directory lookups. The agent reports each blocked call with its target, the
setting the target came from and the component's line of code. The agent blocks the call before any connection is made,
so a run on a machine with a network route to production connects only to the stand-ins. At startup, the agent checks
that each of its [hooks](../../GLOSSARY.md#hook) is in place. In Airgap's CI, the operating system's own trace of the
agent's tests, recorded with strace, shows no connection the agent didn't report ([the design](../design.md)).

Airgap's startup loop starts the component under the Airgap agent and reads the list of systems the component tried to
connect to. For each system, the loop writes the setting that replaces the system with a stand-in, then starts the
component again. When the settings choose no stand-in for a system, the loop stops and asks the person, and shows the
call and the line that made the call. The loop finishes when a startup completes and the component stays ready with
every call allowed.

### 5.2 Just enough database

A team behind a corporate firewall wants a stand-in for each database that comes through Maven like any other library,
needs no container or install, and is *proved* to behave like the real database for the SQL the application sends.
An empty database is rarely enough. The system under test also needs the database's schema, and the rows of reference
data the code reads before a request can succeed.

#### The stand-in, tested against the real database

Airgap builds the stand-in in five parts:

1. **One Java engine, in each dialect.** H2 runs in memory, in its mode for the database. The JDBC connection to H2
   returns the product name, version and metadata of the real database. So Hibernate, Liquibase and the application's
   own checks write the SQL of the real database, as Hibernate, Liquibase and the checks do in production.
2. **Rules as data, for each difference.** Rules repair each behaviour where H2 differs. The rules add functions and
   views H2 lacks, and rewrite statements H2 reads otherwise, such as Oracle's `CONNECT BY`, SQL Server's `DATEPART`
   and Sybase's `CLUSTERED`. Each rule is a line in a text file, with a case that proves the rule, so a team adds its
   own rules the same way.
3. **Held to real SQL.** The build runs each dialect's rules over real migration scripts, such as Spring Batch's and
   Quartz's schemas for each database, and keeps every outcome in an approved ledger. A change that alters an
   outcome fails the build.
4. **Compared with the real database.** The project's CI runs each dialect's cases on the real database in a
   container, and keeps each difference from the stand-in, approved, in the repository. Oracle's cases run on
   Oracle Database Free. The containers run in the project's CI, so the teams who use the stand-in don't need Docker.
5. **A ladder of stand-ins.** The startup loop starts with the cheapest stand-in that works, H2 in memory. Where H2
   can't run a statement the application sends, the loop reports each statement and moves up: first to a real
   Postgres shipped through Maven, and only then to a container or a real server.

The stand-in is only as good as its proof, so the limits of the stand-in are published beside its features ([Limits
and open questions](#11-limits-and-open-questions)).

#### Where the schema comes from

The loop takes the schema from the best source the repository holds:

| Source in the repository | Action of the loop | How far to trust the source |
|---|---|---|
| Migrations: Flyway scripts or a Liquibase changelog | Runs the migrations on H2 at startup, as the system under test does in production | The most. The migrations are the schema the code was written against |
| A SQL dump of a database | Loads the dump into H2 | Little. A dump shows one database on one day, and is rarely the same as production |
| Nothing | Infers the schema from the SQL the system under test sends | Enough to start. A person reviews the result |

A dump is a sign of a database that people change by hand. A team that allows changes by hand loses track of the schema.
A developer adds a column to the acceptance-test database so that the home page renders, and doesn't commit the change.
The next release to production fails, because production lacks the column. Each environment drifts from the other
environments, and the team can't say which schema is the real schema.

Keep every schema change in the codebase, as a migration. Run the migrations in every build and every test run. A
migration that runs in each test run is tested as often as the code, and a release can't depend on a change that only
one database holds.

When the repository holds no trace of the schema, the SQL the system under test sends is the only source. The agent
records each statement, with the values bound to the statement, while the system under test runs on H2. The loop infers
each table and column the SQL mentions, and the column types from the values bound. The loop writes the result as DDL
(the `CREATE TABLE` statements that define the tables) and as a Liquibase changelog, for the team to correct and keep.

#### The schema the SQL shows, and the data the SQL leaves out

The recorded SQL shows how to make the schema: the tables, the columns of each table and the types of the values. The
recorded SQL doesn't show the reference data: the currencies, the product types, the codes and the settings rows that
the code reads and doesn't write. A query for a currency that finds no row shows that the table is empty. The query
doesn't show which currencies the business uses.

Without reference data, few requests succeed. A request to create a loan fails if the product table is empty. A
request to read a client fails if the office table is empty. So the reference data belongs in the
[starting data](../../GLOSSARY.md#starting-data): the rows every exploration and every generated test start from.

### 5.3 Airgap's explorer

A component that starts is still some way from a component that can be tested, because the component sends much of its
SQL only when a request arrives. The explorer sends those requests, and uses the SQL each request causes to make the
rows the next request needs.

#### Tying each request to its SQL

The explorer sends each request the system under test accepts, one at a time. The explorer sends each parameter a
[unique value marker](../../GLOSSARY.md#unique-value-marker): a value that is used nowhere else in the run, such as a
large prime number for an id. After each request, the loop reads the statements the request caused, and finds each
marker among the values bound. A marker can come from one parameter only, so each match is certain. The result is the
endpoint-to-SQL mapping: for each endpoint, the column each parameter reaches, the tables the requests write, and the
lookups that found no row.

#### The order of inserts, from the outside in

The mapping shows which rows a failing request needed. A request to read a loan looked up the loan table with the marker
sent as the loan's id, and found no row. The create for loans, `POST /loans`, looked up the product table with the
marker sent as `productId`, and found no row either. The loop follows these lookups from table to table, until a table
holds rows. The result is the prerequisite map: for each failing endpoint, the rows to make first, in order, and the
create that makes each row.

The schema adds the rest. H2 holds the foreign keys that the migrations or the inferred schema declared, the columns
that can't be null, and the unique columns. The loop makes rows from the outside in:

1. The outermost tables first: reference tables that other tables point at, and that point at no table themselves.
   The rows of the outermost tables go into the starting data, and a registry keeps each row's key by table.
2. Then each table further in, through the create the map lists, with each foreign key filled from the registry and
   each unique column given a fresh value.
3. Rows that no create makes go into the database directly, with the same rules.

A route under another, such as `/loans/{loanId}/charges/{chargeId}`, needs two ids that belong together, as the
application checks that the charge is the loan's. The explorer keeps the path values each create was sent with the id
it made, and sends a charge's id with the loan it was made under. A delete of the loan waits until each route on or
under its path has a 2xx or has used its tries, and the ids made under a deleted loan are no longer offered.

#### Why the SQL makes the explorer exact

The loop holds the database, so the loop can be exact. When a request fails, the recorded SQL shows the lookup that
found no row, the table, and the parameter whose value reached the lookup. The loop makes that row, through the
application if a create exists, and sends the request once more. A response that says only "not found" can't tell an
outside tool which of five ids was wrong. The SQL can. [Related work](#9-related-work) compares this with tools that
explore an API from outside.

#### Many optional fields at once

A create can list dozens of optional fields. Fineract's loan create lists 66 properties, and its description marks
none of them required. The explorer maps a field to a column only when a request sends the field, so a field the
explorer doesn't send leaves its column empty in every row. A request that looks a row up by that column then fails.
For example, a request to read a loan by its external id fails when every loan the explorer made has no external id.

Sending one optional field at a time takes 66 requests for one create. Sending them all at once fails when the code
rejects one of them. The explorer uses [coverage chop](../../GLOSSARY.md#coverage-chop), a form of delta debugging
(Zeller and Hildebrandt, 2002), which finds the part of an input that makes a request fail by halving the input:

1. After a create's first success, the explorer sends every optional field not yet sent, in one request.
2. A success maps every field in that request.
3. A 400 that names fields drops those fields, and the next request sends the rest.
4. A 400 that names no field halves the group. When one half succeeds, the other half holds the fault, and is halved
   in turn. A field that fails on its own is dropped.

Fields that the code accepts together take one request. Each field the code rejects costs a few requests more, about
one for each halving. Two fields that the code takes only apart end up in different halves, and each still reaches a
success.

### 5.4 Three sets of rules, and the values that pass all three

A test is worth keeping only if its request does what a real user's request does: it passes every check, reaches the
database, and writes rows a reader recognises. A request whose values fail the first check tests only that check. So
before the explorer can send a realistic request, it needs every rule the request must pass. Those rules are kept in
three places, written by different people at different times:

| Layer | Where its rules are kept | What it holds | Fineract's case |
|---|---|---|---|
| The API description | The OpenAPI document, often generated from the code | Each property's type, the required properties, the allowed values, minimum and maximum, lengths and patterns | Most of its request schemas have no `required` list, and few properties carry a limit |
| The Java code | Bean Validation's annotations on the request classes, and validators written as code | Required fields, lengths, ranges and sets of values; rules between fields; the state a row must be in | Most creates check their body with a validator builder: `parameter("criteriaName").value(name).notBlank().notExceedingLengthOf(200)` |
| The database | The schema | Each column's type and size, the columns that can't be null, unique keys, foreign keys and checks | A payment type's `code_name` is `VARCHAR(100)` |

#### When each layer can be read

The three can't all be read at once. Each needs something the one before it gives:

1. **Before any request,** the explorer reads the API description, the Bean Validation annotations on each request
   body's class, and the validator classes in the code. A body's class is found by the name the description gives
   its schema, which tools such as springdoc take from the class. A validator's checks are read from its bytecode: the
   comparison on the path to an error is the rule, whatever the check is called.
2. **The database's rules apply to the API's fields only once the explorer knows which column each field reaches.**
   The description doesn't show that, and nor does the code in any form the explorer can read cheaply. So the explorer
   sends exploratory requests, each field holding its [unique value marker](../../GLOSSARY.md#unique-value-marker),
   and finds each marker among the values bound in the SQL the request caused. From then on, each field has a column,
   and the column's type, size and keys are rules on the field.
3. **After each failure,** the Airgap agent's records add what neither description shows. The SQL record shows the
   lookup that found no row and the insert the database blocked. The record of each exception a request met shows the
   frames it was thrown through, and the bytecode at those frames shows the comparisons that led to the throw.

#### Where the layers disagree

The three layers often disagree, and each disagreement is a bug, in the code or in a description:

| Disagreement | What happens | Fineract's case |
|---|---|---|
| The description allows what the code blocks | A client following the description gets a 400 | A loan product's eight override flags are optional in the description; the code reads all eight and fails without them |
| The code declares a rule and doesn't check it | A value past the rule passes the code | A payment type's request class declares `@PositiveOrZero` on its position, and a position of -1 was accepted |
| The code allows what the database blocks | The insert fails, and the response is a 500 or a misleading message | The same class declares `@Size(max = 100)` on `codeName` and doesn't check it; 150 characters reached the `VARCHAR(100)` column and failed with a 500. A charge's seven-digit `feeInterval` broke its column, and the response blamed a duplicate name |
| The database allows what the code blocks | The schema is no guide to the order of the creates | 232 of the 583 foreign keys can be null, and the code requires a loan's product |

The truth about a field is what passes all three: the values the description allows, the code accepts and the database
stores. The explorer fits each value it sends to the narrowest of the rules it has read, so a value that passes one
layer isn't sent to fail at the next. Where no value passes all three, as a length the code requires above a column's
size would be, no request can succeed. The explorer reports the conflict as a [schema
mismatch](../../GLOSSARY.md#schema-mismatch) or a [document mismatch](../../GLOSSARY.md#document-mismatch), rather than
trying again.

#### Reference data first

A realistic request also refers to rows that exist: an office, a currency, a product, the codes a field's values come
from. These rows have to be in place before the request is sent, and before the test that replays it. The explorer makes
them through the application's own API where it has a request that makes them, so each row passes the same three
layers. Only rows no request makes go in with SQL. Either way, the rows become part of the [reference
data](../../GLOSSARY.md#reference-data) each generated test starts from.

#### What is built

| Step | State |
|---|---|
| The API description's rules, before the first request | Built |
| Bean Validation's annotations on a body's class, before the first request | Built, for the body's own properties |
| A validator's checks read from its bytecode | Built, and read on the classes in the frames of a Fineract run's validation failures: rules on 621 fields in 67 of 105 classes. Used after a failure, on the classes in its exception's frames |
| Each field mapped to its column by unique value markers | Built |
| The database's rules on a field before a request fails | Planned; today they apply after an insert fails |
| Reference data made through the API | Planned; rows are made with SQL today |

### 5.5 The tests Airgap writes

#### Tests that check the database too

Each request that succeeds becomes a characterization test. Each test is a round trip through the database:

1. **Before the request**, the test loads the rows the request read during exploration: the [data
   met](../../GLOSSARY.md#data-met).
2. **The request**: the test sends the same request to the system under test, and checks its status and the
   address it ended at.
3. **After the request**, the test checks each table the request wrote. Each table must hold the rows the table held after
   the explorer's request. Keys, dates and times that each run makes again are left out of the comparison.

Because each request's values pass all three layers of rules ([Three sets of
rules](#54-three-sets-of-rules-and-the-values-that-pass-all-three)), and the rows it refers to are in the reference data,
the test exercises the whole path a real request takes: the validation, the code and the database. A test that only
checks the response misses a request that responds correctly and writes the wrong rows. The check of
the tables after the request finds that fault. The loop writes tests only for requests that succeeded. A test of a
failure would record a fault of the stand-in, and not a behaviour of the system under test.

#### Schema mismatches and document mismatches

Old schemas often say less than the code requires. Fineract's schema declares 583 foreign keys, on 224 tables, and 232 of
the 583 can be null. A loan's product is one of the 232: the schema allows a loan with no product, and the code rejects a loan with
no product. Where the schema and the code disagree, the loop lists a [schema
mismatch](../../GLOSSARY.md#schema-mismatch):

* A parent the schema marks optional, and a create needed.
* A table a request's value reached, with no foreign key to link that table.
* A required parent that no insert set, because the database fills the value.

The loop orders the creates by the order the code needed, so a mismatch doesn't stop the work. The list of mismatches
shows a reviewer where the rules of the system under test are in the code, and not in the schema.

An API description can disagree with the code in the same way. These are [document
mismatches](../../GLOSSARY.md#document-mismatch):

| The description says | The code does | What the description could say |
|---|---|---|
| A field is optional | Requires it: a client's office | `required` |
| A field is in the request | Rejects it: "The parameter buyDownFeeCalculationType is not supported." | Leave it out |
| Two fields are optional | Rejects them together | `not` or `oneOf` |
| Two fields are optional | Requires one when the other is sent | `dependentRequired` |
| A field is optional | Requires one of several | `anyOf` |

Fineract's description uses none of `oneOf`, `anyOf`, `not` or `dependentRequired`, and most of its request schemas
have no `required` list. Each rule between fields is in the code only. For each mismatch the explorer confirms, the
loop writes a test marked as expected to fail. Once they agree, the request succeeds, so the test marked as expected
to fail fails, and says to remove the marker.

#### Requests that can't succeed

Some requests fail whatever the loop makes. A create can need a body that no response describes, such as a rule between
two fields that only the code knows. The loop stops trying the create, and the report lists the create with its last
response, and every request that waits for the create's rows. A person, or an AI assistant that reads the project's own
tests, then writes the create's body into the project's settings. The next run sends that body.

#### Adopting the tests

The team reviews the files Airgap wrote and [adopts](../../GLOSSARY.md#adopt) the files: the component written for
testing, its fixtures and its characterization tests move into the project's own source, and run in the project's build
from then on.

### 5.6 What the descriptions leave out, and five ways to find it

The explorer starts from three descriptions of the system under test: the database schema, the API description, and
the error messages the application sends back. People wrote all three, and all three fall behind the code. A create
that follows the API description to the letter can still fail, and the response can point at the wrong cause.

#### The kinds of disagreement

The trials on Fineract met each of these kinds. Each row is a place where the code holds a rule that no description
shows.

| Kind | The description shows | The code does | Fineract's case |
|---|---|---|---|
| A parent marked optional | A foreign key that can be null | Requires the parent | 232 of its 583 foreign keys can be null; a loan's product is one of them |
| A field marked optional | An optional property | Reads the field, and fails if it is missing | A loan product's `allowAttributeOverrides` lists eight flags, none required. The code reads all eight, and a missing one ends in a `NullPointerException` |
| A set of values left out | An integer | Accepts only a few codes | A charge's `chargeTimeType` and `chargePaymentMode` are integers with no allowed values listed |
| A size left out | A list | Requires an exact number of items | A working-capital loan product's `paymentAllocation` must hold six items; the description sets no `minItems` |
| A rule between fields | Two optional fields | Rejects them together, or requires one when the other is sent | See [Schema mismatches and document mismatches](#schema-mismatches-and-document-mismatches) |
| A rule about dates | A date | Requires a date after today | A holiday's dates |
| A type wider than its column | An integer with no maximum | Sends the value to a column that can't hold it | A charge's `feeInterval`: a seven-digit value broke its column's range in the insert |
| A message with the wrong cause | — | Reports one fault as another | The insert above failed, and the response was a 403: "Charge with name `Good Friday` already exists", because the handler reports any database error on a charge as a duplicate name |
| A message with no cause | — | Responds 500, with no field mentioned | The missing override flag above |

Only 476 of the 11,294 properties in Fineract's API description carry a description. Most of its request schemas have
no `required` list. So the description shows the shape of a request, and little of its rules.

The last two rows matter most. When the message is wrong, reading the message more carefully doesn't help. The
explorer needs a source that the people who wrote the code didn't have to keep up to date.

#### Five ways to find what the code does

Each way reads a different source. The explorer tries the cheap ones first, and each later one covers what the earlier
ones miss.

| Way | What it reads | What it finds | What it misses | State |
|---|---|---|---|---|
| 1. Read the database schema | The foreign keys, the columns that can't be null, and the unique columns H2 holds | The order of the creates, from the outside in, and the values each table must have | Every rule the schema leaves out, such as the 232 parents that can be null | Built |
| 2. Map each request to its SQL | The statements each request caused, with each [unique value marker](../../GLOSSARY.md#unique-value-marker) found among the values bound | The column each field reaches, the lookups that found no row, and the statements the database rejected, with the value and the column | A rule the code checks before any SQL runs | Built |
| 3. Read the error messages | The text of a 4xx or 5xx response | The fields a sentence mentions, the fields the application doesn't accept, the values it offers, and dates that must be later | A message that mentions no field, or the wrong one | Built |
| 4. Follow the exception into the code | The deepest application frame of each exception a request met, as the Airgap agent records it, and the bytecode of that method | The names the code read at that line. For a `NullPointerException`, these are the fields the request left out, with the type the code expected | Rules no exception's frame leads to | Built for a missing field, and for a validator's checks |
| 5. Gather SQL from the project's own tests and examples | The SQL the project's tests send when run under the agent; the inserts in its migrations, fixtures and sample data; and the application's own import templates | Rows and values that the application's own developers knew were valid | Behaviour the tests don't cover | Planned |

The fourth way handles the cases the first three can't. When a loan product create failed with a 500, the message
mentioned no field. The SQL record held nothing, as no statement ran. The agent's record of the exception showed the
class, method and line. Reading that method's bytecode showed which values the line read, and by which keys:
`allowAttributeOverrides` and the name of each flag. The next try sent those flags. The explorer reads the class files
without loading them, so this runs outside the application, as every other step does.

The fifth way uses the knowledge the project already holds. A project's tests set up the rows they need, and its
migrations and fixtures often hold sample rows. The SQL those tests send is SQL the application accepts. This is the
nearest source to what the developers meant, and the one that depends least on the descriptions.

Some applications also offer a way in that holds valid values by design: a bulk import. Fineract offers a spreadsheet
template for offices, staff, clients, loans, savings, GL accounts and other records. The application fills each
template's lookup sheets with the values it accepts, such as the offices and products that exist. An uploaded sheet
goes through the same create commands as the API. A template is a list of valid values that the application itself
keeps up to date.

Each fact the explorer learns is kept with its source. A rule that the schema or the API description leaves out, and
another way found, is listed as a [schema mismatch](../../GLOSSARY.md#schema-mismatch) or a [document
mismatch](../../GLOSSARY.md#document-mismatch), so a reviewer sees which description to correct.

#### How this compares with earlier tools

Earlier tools that explore an API also meet these gaps. They differ in what they read to get past them.

| Tool | Reads | How it gets past a gap |
|---|---|---|
| RESTler (Atlidakis, Godefroid and Polishchuk, 2019) | The API description, and the responses | Infers which request makes a value another needs, from the description. It searches by sending sequences of requests and keeping those that succeed |
| [Schemathesis](https://schemathesis.readthedocs.io/en/stable/guides/stateful-testing/) | The API description, and its links | Generates many values from each property's type, and chains requests by the links the description declares |
| [EvoMaster](https://github.com/WebFuzzing/EvoMaster), white-box (Arcuri and Galeotti, 2020; [Arcuri, Zhang and Galeotti, 2023](https://arxiv.org/abs/2309.08360)) | The API description, and the running code, through bytecode instrumented while the application runs | Measures how close each input came to each branch and each SQL condition, and searches for inputs that come closer. It records the fields the code reads that the description leaves out, and the strings an input is compared with. It inserts rows for queries that returned none |
| ARAT-RL ([Kim, Sinha and Orso, 2023](https://arxiv.org/abs/2309.04583)), LlamaRestTest ([Kim and others, 2025](https://arxiv.org/html/2501.08598v1)), AutoRestTest ([Stennett and others, 2024](https://arxiv.org/abs/2411.07098)) | The API description, and the text of each response | Read the 4xx responses, mostly through a language model, for values and rules between parameters. Leaving the server's responses out of LlamaRestTest cut its branch coverage by 15.5% |
| SAINT ([Pan and others, 2026](https://arxiv.org/html/2511.13305v1)) | The API description, each parameter's method body, read statically, and the responses | A language model reads the code for the rules a parameter must meet, and summarises each 4xx to plan the next change |
| Respector ([Huang, Motwani, Martinez and Orso, 2024](https://doi.org/10.1145/3597503.3639137)) | The bytecode, ahead of any request, with symbolic analysis | Works out each parameter's constraints as OpenAPI keywords. It found 31 of 111 constraints in all, and leaves out allowed values |
| MioHint ([Li and others, 2025](https://arxiv.org/html/2504.05738v2)) | For a branch EvoMaster fails to reach, the method, its callers and the path of the value from the request | A language model suggests a request that reaches the branch, inside EvoMaster's search |
| Airgap's explorer | The schema, the API description, the SQL each request caused, the messages, and the bytecode at the frame an exception was thrown | Reads the cause of each failure, and sends the change that cause calls for |

RESTler and Schemathesis see only what the API description shows, so they find the rule behind a gap only by chance.
A survey of ten such tools listed the reasons they miss code ([Kim, Xin, Sinha and Orso,
2022](https://ar5iv.labs.arxiv.org/html/2204.08348)). The newer tools read the text of a 4xx, as the explorer's third
way does, and gain from it. None of them treats the message as possibly wrong, as Fineract's "already exists" for a
number too large for its column was.

Reading the code for the rules is not new either. Respector reads the bytecode of every endpoint ahead of time, and
SAINT and MioHint give code to a language model. A study at Adyen found 53% of an API's constraints in its code, 23%
in its documentation, and 68% in both ([Grent, Akimov and Aniche, 2021](https://arxiv.org/abs/2102.00871)). Respector
found 31 of 111. So reading validators can be expected to find well under all the rules, and the other four ways
stay needed. What the fourth way adds is narrower: it reads only the method at the frame where the application
failed, as the agent recorded it, from outside the application's JVM, the same way each time, and with no language
model.

EvoMaster's white-box mode is the closest. It reads the code too, and it already watches the SQL a request causes.
Three differences remain:

* **A search, or a reading.** EvoMaster uses what it learns to guide a search, which runs for a time the user sets and
  sends many requests. Airgap's explorer reads one cause per failure, and makes the one change that cause calls for. A
  create takes a few tries, and the run ends when each create has succeeded or used its tries.
* **Field to column.** EvoMaster tracks input values into the comparisons the code makes. Airgap's explorer maps each
  field to the column its value was bound to, which gives the order of the creates and the rows each create needs.
* **Inside the application, or beside it.** EvoMaster's instrumentation runs inside the application while it serves
  requests. Airgap's explorer reads the class files after a failure, from outside, and the Airgap agent records only
  the frame an exception was thrown at.

No tool the research found links each request field to the column its value reaches, as the unique value markers
do, or runs a project's own tests to gather the SQL they send. EvoMaster can take seed requests from a Postman
collection, and DBGriller seeds from the database states a project's tests set up ([the
research](../explorer-evidence-sources-research.md)). Fineract is in none of the published benchmarks for these
tools, so there are no figures to compare with on it.

## 6. The dimensions a general loop must cover

An old Java application can be built in many ways, and a general loop has to find and start each kind of application.
Each dimension below multiplies the other dimensions:

| Dimension | Options |
|---|---|
| Java version | JDK (Java Development Kit) 8, 11, 17, 21 and 25, each with its own classes for network calls and files |
| Build tool | Gradle and its versions, Maven and its versions, Ant, a script |
| Packaging | A jar, Spring Boot's executable jar or war, a deployable war, an ear, a folder of classes |
| How the application starts | A main class, Spring Boot, a servlet container, an application server, a batch job |
| Web framework | Spring MVC, JAX-RS (Jersey, RESTEasy), Struts 1 and 2, plain servlets, JSF, none |
| Endpoints | An API described by OpenAPI, an API with no description, server-rendered pages and forms, SOAP |
| Login | Spring Security, the container's security, a custom filter, OAuth2, none |
| Database | Postgres, Oracle, SQL Server, Sybase, MySQL, DB2, and their versions |
| Data access | JDBC, JdbcTemplate, JPA and Hibernate, MyBatis and iBatis, jOOQ, JDBI, stored procedures |
| Schema | Liquibase, Flyway, Hibernate's generated schema, a `schema.sql`, a dump, none kept |
| Other systems | HTTP and SOAP services, message queues (JMS, Kafka, TIBCO), mail, LDAP, file shares, caches |
| Configuration | Properties, YAML, profiles, environment variables, JNDI, a configuration server |
| The machine | A developer's laptop, a CI runner, a locked-down company machine with no Docker |

Counting only the options in this table, the dimensions combine into more than three billion cells. A Spring Boot 2 war
built with Maven on JDK 8, calling Oracle through MyBatis and a SOAP service through Axis, is one cell. Fineract, a
Spring Boot war built with Gradle on JDK 21, calling Postgres through JPA and JdbcTemplate, is another cell. Most cells
hold no real application, and a team can't know in advance which cells the team's application needs.

The loop stays manageable because each dimension has a seam, a place where one new option is added without changing the
other options:

* **Databases:** a dialect is a folder of rules and the cases for the rules.
* **Web frameworks:** each framework's routes have one reader, which reads the framework's own registry once the
  framework has started.
* **Other systems:** each kind of stand-in is one kind of local server or library.
* **JDKs:** each hook lists the JDK classes and methods the hook applies to, for each range of versions.

A new cell is added at its seam, with a test, and the trials on real applications show which cells are still
missing. The full list, with where Airgap meets each dimension, is in
[what airgap has to cover](../what-airgap-has-to-cover.md).

### 6.1 Too much to hold in mind, and quick to write down

A developer who opens an old codebase meets all of this at once. There is a build file with plugins nobody remembers
adding, and a schema with foreign keys that can be null and are always set. There is an API description that marks
most fields optional, and error messages that point at the wrong field. There is a stack trace forty frames deep, and
a test folder that half works. Each of these is a hint about how the application behaves. Together they read as one
thing: a system too large to understand.

That reading is a reasonable response. Working memory holds only a few items at once (Miller, 1956), and a task whose
parts all have to be held together at once overloads it (Sweller, 1988). An old codebase is a task of that kind. The
build depends on the JDK, the start depends on the configuration, the configuration depends on the database, and the
database depends on rules that are in the code. A person looks for a place to start, finds none that stands on its
own, and steps back. The usual words for the result are "legacy", "spaghetti" and "nobody understands it any more".
These words describe the reader's load, not the code.

The work behind this paper suggests a different reading. The hints are not one tangle. Each is a probe of one kind,
with a question it answers and a way to read the answer:

| The hint | The question it answers | How to read it |
|---|---|---|
| A foreign key | Which rows must exist first | From the schema, once |
| The SQL a request caused | Which column each field reaches, and which lookup found nothing | From the record of the SQL, by the unique value markers |
| An error message | Which field the application wanted, or did not take | By its sentences, with the field names it quotes |
| A stack trace's deepest frame | Which value the code read and found missing | From the bytecode at that line |
| A project's own tests and templates | Which values the developers knew were valid | By running them, or reading them |

None of these probes is hard, and each is small in code. The reader that follows a
`NullPointerException` back to the field a request left out is two classes, each under 150 lines, with its tests. The
difficulty a person feels is the number of probes, and the way they arrive all mixed up, one per failed start or failed
request. It is not the depth of any one of them. Once the kinds are listed, each new hint is a case of a known kind,
and is read the same way every time. Writing each kind down as a rule, with a test, is fast. Most rules in Airgap's
explorer were written from one failing request, with a test that makes the same failure on a small application.

The same list explains a risk in handing the work to an AI assistant without such tools. An assistant reads quickly,
and does not feel the load a person does. But an assistant that has only the code and the error messages has only two
of the five sources. When a message mentions no field, or the wrong one, the assistant has nothing to check it
against. It fills the gap with the most likely answer, and carries on. A person who steps back from the complexity at
least knows they have stepped back. An assistant without the probes can pass over large parts of the behaviour
without any sign that it has done so: a create it reports as working, made with a value the schema allows and the
code rejects. The probes give the assistant, or the person, evidence to work from, and the record of each probe shows
afterwards what was checked and what was guessed. [How AI built Airgap](#7-how-ai-built-airgap) takes this further:
AI writes the probes, and the probes then run with no AI.

## 7. How AI built Airgap

An AI coding assistant can run the start loop the way a developer does: read a stack trace, find the setting behind the
stack trace, write a mock, create a table, and start the component again. The results of the assistant vary from run to
run and from component to component. Each run costs time and money, with a person checking the assistant's work. On a
machine with a network route to production, an assistant that guesses wrong is as risky as a developer who guesses
wrong.

AI is better used to build Airgap. Each cell of [the dimensions](#6-the-dimensions-a-general-loop-must-cover) needs its
own small piece of knowledge: how one framework registers its routes, how one database rounds a date, which JDK class a
network call passes through. Written by hand, that matrix of features is too large for a small team to reason about,
let alone build. With an AI assistant directed by maintainers, each piece of knowledge is a short, well-defined task at
one seam: a dialect rule and the case that proves the rule, a hook and its test on every supported JDK, a reader for one
framework's routes. Automated checks test each piece, and the build fails when any rule, hook, migration or application
changes ([Just enough database](#52-just-enough-database)).

The result is a loop with no AI in the loop. The loop runs the same steps the same way on every startup, costs nothing
per run beyond the machine, and records every choice in files a team reviews and commits. The AI's work is done once, in
Airgap, and checked by Airgap's tests. Each team then runs the loop as often as the team likes.

## 8. The results of the trials so far

*To be filled in from the trial notes, with each project's version and JDK.*

* **Spring Petclinic, kept with no schema:** the startup loop starts Petclinic, explores Petclinic, infers the
  schema as DDL and a changelog, and [replays](../../GLOSSARY.md#replay) the approved behaviours on H2 and on a real
  Postgres made from that changelog. **[numbers: startups, requests, tables, time]**
* **Apache Fineract:** Fineract builds the database URL of each tenant in code from a host and port, so the Airgap agent
  redirects each JDBC connection however the code builds the URL. In one run, the explorer sent requests to Fineract's
  968 API routes, and 351 of the routes returned a successful response. A run of the whole API description sent 9,650
  requests to 956 routes: 462 routes had a success and 494 didn't. Of the 494, 349 mostly got a 404, 67 a 400, 44 a
  500 and 33 a 403. Each of the 494 routes is a case for the method in [How the explorer is
  tested](#81-how-the-explorer-is-tested). **[numbers: the run after the fixes]** Airgap wrote 676 characterization
  tests from the behaviours, and all 676 tests pass. **[numbers: startups, time]**
* **A small Oracle application:** the application starts on H2 in Oracle mode and replays its approved behaviours.
* **Openfire:** an XMPP chat server written by others, with hand-written JDBC SQL for Oracle, SQL Server and Sybase,
  which builds its own schema on first startup. Openfire starts on all three stand-ins. The explorer covered the admin
  console (about 280 requests over 147 pages), and an XMPP client ran against Openfire: accounts, logins, contact
  lists, offline messages, profile cards, a chat room and a feed. On Oracle the trial found three differences, each
  fixed by one rule:
  * a `DEFERRABLE` constraint that stopped the schema script;
  * `INTEGER`, which Oracle reads as `NUMBER(38)` and H2 made 32 bits, so the security audit log's times in
    milliseconds were rejected;
  * `LONG`, Oracle's old long text type, which H2 read as a number, so every offline message and profile card failed
    to store.

  SQL Server worked first time. Sybase needed the stand-in to read a script with no statement endings. **The two
  type differences failed quietly.** The application logged an error, sent its client an ordinary response, and
  started cleanly. A client found the two differences by using the features and checking the responses. The two
  differences are the case for exercising an application as well as starting the application, and for a stand-in that
  reports every statement the stand-in can't run.

### 8.1 How the explorer is tested

The explorer is a program with faults of its own. A route with no success, although the creates its rows
need have succeeded, points to a fault in the explorer. Each such route is examined in four steps:

1. Keep the system under test running on its stand-ins, with the explorer's settings.
2. Send again, by hand, the requests the explorer's log shows for the failing route, and read the SQL each request
   caused.
3. Make the same failure happen in a small application written for the explorer's tests, of three tables and six
   routes.
4. Fix the explorer, show the small application passes, and then run the explorer again on the failing routes
   alone. A run on a few routes, with the creates the prerequisite map lists for them, takes minutes, where a whole
   run of Fineract takes about 15.

## 9. Related work

Each of these approaches covers one part of the loop:

* **Blocking calls from tests.** [Hermetic servers](https://testing.googleblog.com/2012/10/hermetic-servers.html)
  (Google) run a whole server in one box with no network, and [Bazel's sandbox](https://bazel.build/docs/sandboxing)
  gives build and test actions only the loopback network. Both block calls, but leave the person to work out which
  systems need a stand-in, and to build each stand-in. [BlockHound](https://github.com/reactor/BlockHound), a Java
  agent that rewrites JDK methods to detect blocking calls, is the nearest in technique to the Airgap agent.
  [junit-airgap](https://github.com/garry-jeromson/junit-airgap), unrelated to Airgap despite the similar name, blocks
  network calls in JUnit tests from a native JVMTI agent, on some platforms only.
* **Stand-ins for a database.** Service virtualisation (Broadcom DevTest, Parasoft Virtualize, SmartBear ReadyAPI)
  replays recorded results, and needs the real database to record the results. Testcontainers runs real databases in
  containers, and needs the schema and a container runtime ([Stand-ins for a database: the
  options](#4-stand-ins-for-a-database-the-options)).
* **Inferring a schema from SQL.** [Cleve, Noughi and
  others](https://api.crossref.org/works/10.1007%2F978-3-642-35992-7_8) recover the keys and references a schema
  leaves out from SQL execution traces, to reverse engineer a database that exists. Airgap builds a schema the
  repository lacks, so the component can start.
* **Exploring an API.** Most tools that explore an API from outside find their data by trial and error. RESTler
  (Atlidakis, Godefroid and Polishchuk, 2019) learns which request produces a value that another request needs, and
  sends sequences of requests until responses succeed. [EvoMaster](https://github.com/WebFuzzing/EvoMaster) searches
  for inputs that reach more code, and adds rows of its own (Arcuri and Galeotti, 2020).
  [Schemathesis](https://schemathesis.readthedocs.io/en/stable/guides/stateful-testing/) chains requests from the
  links an OpenAPI description declares. Each approach is close to fuzzing: send many requests, and keep the requests
  that succeed. Airgap's explorer reads the SQL behind each failure ([Why the SQL makes the explorer
  exact](#why-the-sql-makes-the-explorer-exact)).
* **Characterization tests** (Feathers, 2004) and **approval testing** describe the next steps once the component runs.

[The prior-art research](../prior-art-research.md) found no tool that runs the whole loop, or that builds a missing
schema from the SQL a component sends so that the component can start. Airgap runs the whole loop.

## 10. Measuring the loop

A fair comparison takes the same component, brought up by hand by a developer who knows the codebase, and by Airgap's
startup loop, and records for each way:

* elapsed time and person-hours;
* the number of startups;
* the number of systems replaced with a stand-in, and the kind of each stand-in;
* the tables and columns in the schema, and how many tables and columns the person corrected;
* whether the component, once up, sends the SQL the screens of the component send.

## 11. Limits and open questions

* A component that needs a system's *behaviour*, beyond the system's responses, needs more than a stand-in.
* Inferred schemas are guesses where the SQL is silent about types, keys and constraints.
* Stored procedures are answered by a stub, whose results a person fills in. The model of each database's transaction
  rules is incomplete.
* The explorer finds the pages linked from other pages and the operations the API describes. Entry points other than
  web requests, such as queues and schedules, need their own triggers.

## References

* Agans, D. J. (2002). *Debugging: The 9 Indispensable Rules for Finding Even the Most Elusive Software and Hardware
  Problems*. AMACOM.
* Arcuri, A. and Galeotti, J. P. (2020). [Handling SQL Databases in Automated System Test
  Generation](https://doi.org/10.1145/3391533). *ACM Transactions on Software Engineering and Methodology*, 29(4), 22.
* Atlidakis, V., Godefroid, P. and Polishchuk, M. (2019). RESTler: Stateful REST API Fuzzing. *Proceedings of the
  41st International Conference on Software Engineering (ICSE)*, 748–758.
* Beller, M., Spruit, N., Spinellis, D. and Zaidman, A. (2018). On the dichotomy of debugging behavior among
  programmers. *Proceedings of the 40th International Conference on Software Engineering (ICSE)*, 572–583.
* Dreyfus, H. L. and Dreyfus, S. E. (1986). *Mind over Machine: The Power of Human Intuition and Expertise in the Era of
  the Computer*. Free Press.
* Feathers, M. C. (2004). *Working Effectively with Legacy Code*. Prentice Hall.
* Gauss, E. J. (1982). The "Wolf Fence" algorithm for debugging. *Communications of the ACM*, 25(11), 780.
* GitLab (2017). [Postmortem of database outage of January
  31](https://about.gitlab.com/blog/postmortem-of-database-outage-of-january-31/). GitLab blog.
* NextTV (2021). [HBO Max Sends Test Email to Some Subs, Blames
  Intern](https://www.nexttv.com/news/hbo-max-sends-test-email-to-some-subs-blames-intern).
* Kernighan, B. W. and Pike, R. (1999). *The Practice of Programming*. Addison-Wesley. Chapter 5, Debugging.
* Miller, G. A. (1956). The magical number seven, plus or minus two: some limits on our capacity for processing
  information. *Psychological Review*, 63(2), 81–97.
* Polanyi, M. (1966). *The Tacit Dimension*. University of Chicago Press.
* Schön, D. A. (1983). *The Reflective Practitioner: How Professionals Think in Action*. Basic Books.
* Sweller, J. (1988). Cognitive load during problem solving: effects on learning. *Cognitive Science*, 12(2),
  257–285.
* Zeller, A. (2009). *Why Programs Fail: A Guide to Systematic Debugging* (2nd ed.). Morgan Kaufmann.
* Zeller, A. and Hildebrandt, R. (2002). Simplifying and isolating failure-inducing input. *IEEE Transactions on
  Software Engineering*, 28(2), 183–200.

## Further reading

The works cited in the text, and the tools [Related work](#9-related-work) links to, are not listed again here.

### Getting legacy code under test

* [ApprovalTests.Java](https://github.com/approvals/ApprovalTests.Java). Approval testing for Java: a test compares
  its output with an approved file, with scrubbers for values that change between runs.
* [Diffy](https://github.com/opendiffy/diffy). Sends the same requests to two copies of the old version and to the
  new one, and reports only the differences beyond the noise between the two old copies. The idea suits comparing a
  stand-in with the real database.

### Stand-ins for services

* [Parasoft Virtualize: JDBC](https://docs.parasoft.com/x/3VZdB). Parasoft. A JDBC driver that records the real
  database's results and replays them, switchable per connection.
* [Record and playback](https://wiremock.org/docs/record-playback/). WireMock. Records an HTTP service's responses
  and serves them again as stubs.
* [How Keploy works](https://keploy.io/docs/keploy-explained/how-keploy-works/). Keploy. Records an application's
  traffic, then replays it with every dependency replaced by a recorded stand-in.
* [Dev Services for databases](https://quarkus.io/guides/databases-dev-services). Quarkus. Starts a database in a
  container when the application has a database driver and no address for it.

### Database stand-ins and dialect emulation

* [h2-database group thread on compatibility modes](https://groups.google.com/g/h2-database/c/W0Gr8n3Toj0). An H2
  maintainer describes H2's modes as very limited, and not an emulator of other databases.
* [Compatibility with other databases](https://hsqldb.org/doc/guide/compatibility-chapt.html). HSQLDB. HSQLDB's
  syntax modes for other databases' SQL.
* [Parsing connection](https://www.jooq.org/doc/dev/manual/sql-execution/parsing-connection). jOOQ. A JDBC
  connection that parses SQL in one dialect and runs it in another.
* [pglite4j](https://github.com/roastedroot/pglite4j). PostgreSQL compiled to WebAssembly and run inside the JVM,
  with no native code and no Docker. Experimental.
* [Babelfish for PostgreSQL](https://github.com/babelfish-for-postgresql/babelfish-for-postgresql/wiki/). PostgreSQL
  that accepts SQL Server's SQL and protocol. Its Compass tool reports how much of an application's SQL it supports.
* [SQLancer](https://github.com/sqlancer/sqlancer). Finds wrong results in database engines without a second
  database to compare with.
* [Procedural Extensions of SQL: Understanding their usage in the wild](https://www.vldb.org/pvldb/vol14/p1378-ramachandra.pdf).
  Gupta and Ramachandra, Proceedings of the VLDB Endowment. A study of thousands of stored procedures, functions and
  triggers from real workloads.

### Inferring schemas from SQL

* [Automatically Inferring Database Schemas](https://ijcai.org/proceedings/1985/126). IJCAI, 1985. Builds a schema
  one query at a time, merging each into a partial schema.
* [Dynamic analysis of SQL statements in data-intensive programs](https://researchportal.unamur.be/en/publications/dynamic-analysis-of-sql-statements-in-data-intensive-programs/).
  Cleve and Hainaut, WCRE, 2008. Captures the SQL a program sends as it runs, to reverse engineer its database.
* [Meurice, Bermúdez Ruiz and Weber](https://loupmeurice.github.io/publications/ICSME2014.pdf). ICSME, 2014. Finds
  that no single trace technique recovers every implicit reference between tables.
* [SQLInspect](https://csnagy.github.io/research/pdfs/2018/Nagy-ICSE2018.pdf). Nagy and Cleve, ICSE, 2018. Static
  analysis that links JDBC, Hibernate and JPA code to the tables and columns it uses.

### Exploring an application and generating tests

* [Advanced White-Box Heuristics for Search-Based Fuzzing of REST APIs](https://arxiv.org/abs/2309.08360). Arcuri,
  Zhang and Galeotti, 2023. How EvoMaster uses the SQL a request causes to guide its search.
* [Automated Test Generation for REST APIs: No Time to Rest Yet](https://ar5iv.labs.arxiv.org/html/2204.08348).
  Kim, Xin, Sinha and Orso, ISSTA, 2022. Compares ten REST test tools and the reasons they miss code.
* [OWASP ZAP](https://www.zaproxy.org/). Crawls links and forms to find the pages of a server-rendered application
  that has no API description.
* [Enemy of the State](https://www.usenix.org/conference/usenixsecurity12/technical-sessions/presentation/doupe).
  USENIX Security, 2012. A crawler that works out the server's states from the same request getting different
  responses.

### Test data

* [Efficient Regression Tests for Database Applications](https://www.cidrdb.org/cidr2005/papers/P08.pdf). Haftmann,
  Kossmann and Kreutz, CIDR, 2005. Recorded sessions replayed against a database application, with each response
  compared with the recorded one.
* [DOMINO: Fast and Effective Test Data Generation for Relational Database Schemas](https://aalshrif90.github.io/publications/files/domino.pdf).
  Alsharif, Kapfhammer and McMinn, ICST, 2018. Builds rows for parent tables first, copying key values across.
* [Search-Based Test Data Generation for SQL Queries](https://repository.tudelft.nl/record/uuid:90a6431f-f78f-4ac3-bf87-c052cd9cd5d4).
  Castelein, Aniche, Soltani, Panichella and van Deursen, ICSE, 2018. EvoSQL: generates rows from the queries
  themselves.
* [Jailer](https://github.com/Wisser/Jailer). Ralf Wisser. Extracts a consistent subset of a database by following
  its foreign keys.

[^chop]: Brute force would try each suspect in turn. Binary chop finds one cause among many by halving:

    1. List the suspects: the configuration classes, the beans, the lines of a properties file, or the commits since
       the component last worked.
    2. Switch off half of the suspects, and try again.
    3. If the failure goes, the cause is in the half switched off. If it stays, the cause is in the half still on.
    4. Keep the half that holds the cause, and halve it again, until one suspect is left.

    Each try halves the remaining suspects, so the number of tries grows with the number of halvings. 200 suspects need
    at most 8 tries, since 2 to the power 8 is 256. Brute force could take 200. The idea is old. In debugging it was named the
    "wolf fence" algorithm: to find the one wolf in Alaska, build a fence down the middle, wait for the wolf to howl, and
    fence the half the wolf is in (Gauss, 1982). Kernighan and Pike teach binary chop for narrowing a failing input (Kernighan and
    Pike, 1999). Agans makes "divide and conquer" one of his nine rules (Agans, 2002). Git's `bisect` command runs binary
    chop over a project's history. Zeller and Hildebrandt extended binary chop to delta debugging, which also finds a cause made of
    several suspects together (Zeller and Hildebrandt, 2002; Zeller, 2009).
