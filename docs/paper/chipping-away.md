# Chipping away: getting an old component to start, by hand and by a loop

*Draft. Claims marked **[evidence]** still need a source or a measurement.*

## Abstract

Before an old component can be tested, it has to start somewhere other than production. Developers get it there by
a loop they rarely write down: start it, watch it fail, read the error, stand in for whatever it reached, and start
it again, chipping away at the external calls that stop it until it comes up. They know how to do each step by
instinct: a mock here, a fake service there, just enough of the database's schema and reference data to let it
boot. But done by trial and error the loop takes one to two months per component **[evidence]**, and what it learns
is left in one developer's head and a branch nobody merges. This paper describes the loop as developers live it,
argues that almost every step of it is mechanical, and describes a tool that runs it: a Java agent that refuses and
reports every call to another machine, and a loop that chooses a stand-in for each system the component reached,
infers the database schema it needs from the SQL it sends, and starts it again, until it starts with nothing real.

## 1. Getting a component under test

A component that has run in production for fifteen years usually has no tests that run anywhere but a shared test
environment, if it has any at all. To change it safely, a team first needs it to run on a developer's machine, or in
a build, with every system it talks to replaced by something the team controls. Only then can tests be written that
pin down what it does today.

The obstacle is rarely the code under test. It is everything the component reaches as it starts: a database whose
schema exists only in production, a directory service, a message queue, a licence server, a configuration service,
files on a shared drive, a host name that only resolves inside the company's network. Each is a reason the
component won't start, and none is written down in one place.

## 2. The loop developers actually run

Ask a developer how they got an old component running locally and the answer is nearly always the same loop:

1. **Start it.** From the IDE, with whatever settings a colleague passed on.
2. **Watch it fail.** A stack trace, an hour into reading logs, or worse, a start that hangs on a connection timeout.
3. **Read the error and find the call.** Which system did it try to reach, from which line, through which setting?
   The message names a symptom (`Connection refused`, `UnknownHostException`, `Table "ORDERS" not found`); the
   developer works back to the cause.
4. **Stand in for that one thing.** Point a setting at an in-memory database; write a mock or a fake for a client;
   start a stub HTTP server answering the two requests it makes; comment out a scheduled job; create a table, then
   another, then the rows of reference data the start reads.
5. **Start it again.** It gets further, and fails on the next thing.

Developers know this loop well and are good at each step. The skill is real: knowing that a fake is enough for one
client and a recorded answer is needed for another, that the start needs the `COUNTRY` table populated but not the
`ORDERS` table, that a profile switches off the job that would email customers.

The database is where most of the time goes. The schema is rarely in source control; when it is, it no longer
matches production. So the developer builds *just enough* of it: the tables the start touches, with the columns its
queries name, and the reference data it reads before it is ready. Every table missed is another failed start.

## 3. Why it takes one to two months

Each step is easy. The loop is slow because of how it is shaped:

* **One blocker per start.** A start fails at the first call that can't be answered, so each run shows one
  problem. A component that reaches thirty systems and two hundred tables needs, at worst, hundreds of starts.
* **Starts are slow, and failures are late.** An old application server can take minutes to start, and a failure
  from a connection timeout comes only after the timeout.
* **The error is far from the cause.** The exception names a symptom several layers away from the setting or line
  of code that made the call. Building a URL in code, or reading a host from a database table, hides it further.
* **The calls that matter come later.** Much of the SQL a component sends, it sends only when used: a screen
  opened, a job run. A component that starts is not yet a component that can be tested.
* **It is risky.** On a machine that can reach production, a missed call reaches production. Developers learn to be
  careful, and care is slow.
* **What is learned isn't kept.** The list of systems, the stand-ins and the schema end up in a developer's local
  settings, not in a form the next developer, or the next component, can use.

**[evidence]** The estimate of one to two months per component comes from practitioners' experience. Section 8
proposes how to measure it.

## 4. The loop is mechanical, so a tool can run it

Looked at closely, almost every step is mechanical:

| Step | By hand | By the tool |
|---|---|---|
| Find what it reached | Read the stack trace, work back to the cause | A Java agent refuses every call to another machine before it is made, and reports it with its setting and the line of code that made it |
| Decide how to stand in | Judgement, case by case | A short list of approaches by kind of system; the person decides once, in a settings file |
| Stand in for a database | Point a setting at H2, build tables by hand | H2 in the database's own dialect, reached however the code builds its URL; the schema inferred from the SQL the component sends |
| Reach the SQL sent only on use | Click through screens | An explorer that tries every form and link, keeping each request as a behaviour to replay |
| Start again | By hand | The loop starts it again until it is ready, with nothing refused |
| Keep what was learned | A local settings file | The settings, the inferred schema, the stand-ins' answers and the approved behaviours, committed with the component |

What stays with the person is judgement: which approach for which system, whether an inferred column type is right,
which behaviours are correct. The tool asks for it once and keeps the answer.

### 4.1 Refusing and reporting every call

The tool's base is a Java agent that runs inside the component's JVM and refuses every call that could reach
another machine or change the machine it runs on: network connections, host lookups, files outside the project,
other programs, directory lookups. Each refusal is reported with the call, its target, the setting it came from and
the component's line of code. Because the call is refused before any connection is made, a run on a machine that
can reach production reaches nothing. **[evidence: the agent's self-checks and OS-trace cross-check]**

### 4.2 The start loop

The loop starts the component under the agent, reads what it reached, and for each system writes the setting that
stands in for it, then starts it again. A system with no approach chosen stops the loop with a question for the
person, naming the call and the line that made it. It finishes when a start becomes ready and stays ready with
nothing refused.

### 4.3 Just enough database

For a database, the loop starts with the cheapest stand-in that works: H2 in memory, flipped to the dialect of the
database the component expects, so that frameworks write that database's SQL. The schema comes from the component
itself: the SQL it sends at start and during exploration is recorded, and the tables and columns it names are
inferred, written as DDL and as a Liquibase changelog for the team to correct and keep. Only if a statement the
component sends will not run in H2 does the loop move up to a real database server on the same machine.

## 5. Standing in for a database: the options

### 5.1 Testcontainers, and why it is the default advice

Testcontainers changed how Java teams test against databases. A test asks for `new OracleContainer(...)` or
`new MSSQLServerContainer(...)`, and gets the real database, at a pinned version, started fresh in a container and
thrown away afterwards. Nothing is shared between developers, no environment drifts, and the database is the real
engine, with its real parser, optimiser, locking and error codes. The industry's advice to stop testing against H2
and use a real database in a container ([Testcontainers](https://testcontainers.com/guides/replace-h2-with-real-database-for-testing))
is well founded: no emulation is as faithful as the thing itself.

### 5.2 When you can't run Docker

Testcontainers needs a container runtime the tests can reach, and on many corporate machines there isn't one:

* **The licence.** Docker Desktop needs a paid subscription in larger organisations
  ([Docker's terms](https://www.docker.com/pricing/faq/)), so it isn't simply installed; it waits for a purchase.
* **Admin rights and virtualisation.** A container runtime on a laptop needs a virtual machine underneath, and so
  local administrator rights, and virtualisation the machine allows. A developer on a virtual desktop often has
  neither: nested virtualisation is usually off. **[evidence]**
* **The build agents.** A CI agent may have no Docker socket, and giving a build Docker means giving it, in effect,
  root on the agent, which a platform team may rightly refuse.
* **The images.** Images come from a registry the company's proxy may block. Docker Hub has pull limits. Some
  vendor images are large (gigabytes for Oracle and SQL Server), slow to start, built for one processor
  architecture, and under licences that limit what may be done with them.

And where it does run, it brings its own machinery: a daemon, a socket the tests find through environment settings,
a clean-up container (Ryuk) that needs privileges of its own, registry credentials, image digests to pin, and
memory to spare. Each piece is a place a build fails for reasons that have nothing to do with the code under test.

### 5.3 A new way of getting software in

The bigger step is not technical. A Java team in a large company already has an approved way of getting software:
Maven. Dependencies come through the company's artifact repository (Nexus or Artifactory), which is already scanned
for vulnerabilities and licences, already proxied, already audited. Testcontainers itself is a Maven artifact, but
what it fetches is not: it pulls binaries, as images, through a different channel, with different scanning, a
different registry, a different approval. Installing a database's free edition on the developer's machine is
further still: a software request, a security review, a package built for the company's desktop management, and
admin rights to install it. **[evidence: examples of typical lead times]**

So the most faithful option is also the one that needs the most permission. Teams that can't get it fall back to
the least faithful ones.

### 5.4 The full range

| Option | How it stands in | Works when a framework manages the SQL? | Fidelity | Delivered as | Needs |
|---|---|---|---|---|---|
| Mock the data-access class | Mockito answers each method | No: with JPA, Spring Data or MyBatis there is no single method to mock, and the SQL is never run | None: no SQL is checked | Maven | Nothing |
| Mock JDBC | A fake connection answers each statement (jOOQ's `MockConnection`, Mockrunner) | Partly: every statement the framework writes must be answered | Low: answers are made up per statement | Maven | Nothing |
| Recorded answers | Service virtualisation replays what the real database answered | Partly: replays reads; breaks once the application writes | Medium for reads | Commercial tool | The real database, to record |
| An in-memory Java database | H2, HSQLDB or Derby, some in a compatibility mode | Yes | Varies: right for common SQL, wrong in each database's details (section 5.5) | Maven | Nothing |
| A real engine shipped through Maven | Zonky's embedded Postgres, MariaDB4j: native binaries packed in Maven artifacts | Yes | High | Maven, but native code | Open-source databases only: none exists for Oracle, SQL Server or Sybase |
| A real database in a container | Testcontainers | Yes | Highest | Container images | A container runtime, a registry, approval for both |
| A local install of a free edition | Oracle Database Free, SQL Server Developer or Express | Yes | Highest | An installer | Admin rights, a security review, packaging |
| A shared test database | The team's environment | Yes | High, but shared and drifting | Nothing local | The network, and its schema kept in step |

The gap is in the middle: between the Java databases, which come through Maven but answer a different dialect, and
the real engines, which answer correctly but come some other way.

### 5.5 How different the databases are

The databases old applications run on differ in ways that decide whether an application works at all:

| | Oracle | SQL Server | Sybase ASE | Postgres | MySQL |
|---|---|---|---|---|---|
| Empty string | Is NULL | Empty string | Read as a single space | Empty string | Empty string |
| Unquoted names | Folded to upper case | Kept; compared by the collation, usually ignoring case | Kept; compared exactly by default | Folded to lower case | Tables follow the file system's case |
| Text comparison | Case matters | Usually ignores case | Case matters by default | Case matters | Usually ignores case |
| First N rows | `ROWNUM`, `FETCH FIRST` (12c on) | `TOP`, `OFFSET … FETCH` (2012 on) | `TOP`, `SET ROWCOUNT` | `LIMIT` | `LIMIT` |
| Generated keys | Sequences; identity columns from 12c | `IDENTITY`; sequences from 2012 | `IDENTITY` | Sequences, `serial`, identity | `AUTO_INCREMENT` |
| Joining text | `\|\|` | `+` | `+` | `\|\|` | `CONCAT` (`\|\|` means OR) |
| True and false | No boolean column before 23ai | `BIT` | `BIT` | `boolean` | `TINYINT(1)` |
| NULLs, sorted ascending | Last | First | First | Last | First |
| DDL in a transaction | Commits before and after | Part of the transaction | Refused, unless the database allows it | Part of the transaction | Commits |
| After a failed statement | The transaction goes on | Goes on, unless `XACT_ABORT` is on | Goes on | The whole transaction is aborted | Goes on |
| Default isolation | Read committed, from versions | Read committed, by locks unless snapshot is on | Read committed, by locks | Read committed, from versions | Repeatable read |
| Procedures | PL/SQL, packages | Transact-SQL, several result sets per call | Transact-SQL | PL/pgSQL functions | SQL/PSM |
| Old outer joins | `(+)` | `*=` (gone since 2005) | `*=` | None | None |
| Several statements in one call | One per call; PL/SQL blocks | Batches, split by `GO` in scripts | Batches, split by `go` | Allowed | Only when switched on |

**[evidence: link each cell to the vendor's manual; the conformance research has most]**

An emulator that gets the common SQL right and these wrong lets the application start and then answers wrongly,
which is worse than not starting.

### 5.6 Tested doubles, delivered through Maven

What a team behind a corporate firewall would want is a stand-in for each database that comes through Maven like
any other library, needs no container or install, and is *proved* to behave like the real database for what the
application sends. That is the approach this tool takes:

1. **One Java engine, flipped to each dialect.** H2 runs in memory, in its mode for the database, and the JDBC
   connection says it *is* that database: its product name, version and metadata. So Hibernate, Liquibase and the
   application's own checks write that database's SQL, as they would in production.
2. **Rules as data, for each difference.** What H2 does differently is repaired by rules: functions and views H2
   lacks, rewrites of statements it reads otherwise (Oracle's `DEFERRABLE`, SQL Server's `DATEPART`, Sybase's
   `CLUSTERED`). Each rule is a line in a text file with a case that proves it, so a team adds its own the same way.
3. **Held to real SQL.** Each dialect's rules are run over real migration scripts (Spring Batch's, Quartz's and
   others' schemas for each database), and every outcome is kept in an approved ledger; a change that alters one
   fails the build.
4. **Proved against the real database, once, by the maintainers.** Each behaviour the stand-in claims is compared
   with the real database in a container, in the project's own CI: one claim per area (strings, dates, nulls,
   transactions), each tied to the database's version, its settings, the driver and H2's version. The containers
   run where Docker is available, once; the teams who use the stand-in never need it.
5. **A ladder, not a single answer.** Where the stand-in can't do what the application sends, the loop says so,
   statement by statement, and moves up: to a real Postgres shipped through Maven, and only then to a container or
   a real server.

The double is only as good as its proof, so what it can't do is published beside what it can: stored procedures are
answered by stubs a person fills in, each database's transaction rules are still being modelled, and a statement
the stand-in can't run is named, never silently passed.

## 6. What the trials show so far

*To be filled in from the trial notes, with each project's version and JDK.*

* **Spring Petclinic, kept with no schema:** the loop starts it, explores it, infers its schema as DDL and a
  changelog, and replays its approved behaviours on H2 and on a real Postgres made from that changelog.
  **[numbers: starts, requests, tables, time]**
* **Apache Fineract:** its tenants' database is built in code from a host and port, which is what led to the agent
  redirecting JDBC connections however the URL is built. **[numbers]**
* **A small Oracle application:** starts on H2 in Oracle mode and replays its approved behaviours.
* **Openfire:** an XMPP chat server nobody wrote for this project, with hand-written JDBC SQL for Oracle, SQL
  Server and Sybase, which builds its own schema on first start. It now starts on all three stand-ins, its admin
  console explored (about 280 requests over 147 pages) and an XMPP client run against it (accounts, logins, contact
  lists, offline messages, profile cards, a chat room, a feed). On Oracle the trial found four differences, each
  fixed by one rule: a `DEFERRABLE` constraint that stopped its schema script; `INTEGER`, which Oracle reads as
  `NUMBER(38)` and H2 made 32 bits, so the security audit log's millisecond times were refused; and `LONG`, Oracle's
  old long text, which H2 read as a number, so no offline message or profile card could be stored. SQL Server worked
  first time. Sybase needed the stand-in to read a script with no statement endings. **The two type differences
  failed quietly**: the application logged an error, told its client nothing, and started cleanly. They were found
  only because a client used the features and checked the answers, which is the case for exercising an application,
  not just starting it, and for the stand-in reporting every statement it couldn't run.

## 7. Related work

* **Service virtualisation** (Broadcom DevTest, Parasoft Virtualize, SmartBear ReadyAPI) stands in for a database
  by replaying recorded answers, and needs the real database to record.
* **Testcontainers** runs real databases in containers, and needs the schema and a container runtime.
* **Hermetic servers** (Google) and **network-blocked sandboxes** (Bazel) stop calls, but don't say what to stand
  in for or build the stand-ins.
* **Characterisation tests** (Feathers) and **approval testing** describe what to do once the component runs.

None found runs the loop itself, or builds a missing schema from the SQL a component sends. **[evidence: cite the
prior-art research]**

## 8. Measuring it

A fair comparison: the same component, brought up by hand by a developer who knows the codebase, and by the loop,
recording for each:

* elapsed time and person-hours;
* number of starts;
* number of systems stood in for, and how;
* tables and columns in the schema, and how many the person corrected;
* whether the component, once up, sends the SQL its screens send.

## 9. Limits and open questions

* A component that needs a system's *behaviour*, not its answers, needs more than a stand-in.
* Inferred schemas are guesses where the SQL is silent: types, keys, constraints.
* Stored procedures and each database's transaction rules are only partly covered.
* The explorer finds what its pages link to; entry points that aren't web requests (queues, schedules) need their
  own triggers.
