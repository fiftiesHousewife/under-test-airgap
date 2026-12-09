# Chipping away: getting an old component to start, by hand and by a loop

*Draft. Claims marked **[evidence]** still need a source or a measurement.*

## Abstract

Before an old component can be tested, it has to start somewhere other than production. Developers get it there by
a loop they rarely write down. They start it, watch it fail, and read the error. They replace whatever it reached
with a stand-in, something local that behaves enough like the real system for the component to carry on. Then they
start it again, chipping away at the calls that stop it until it comes up. They know each step by instinct: a mock
here, a fake service there, just enough of the database's schema and reference data to let it start. Done by trial
and error, the loop takes one to two months per component **[evidence]**. The prize is large. A component that
starts on a developer's machine can start in CI, and once it starts in CI, tests can hold its behaviour still while
the team changes it.

This paper describes the loop as developers live it and the method they use without naming it. It argues that almost
every step is mechanical, and describes a tool that runs the loop. The tool is a Java agent that blocks and reports
every call to another machine, and a loop that chooses a stand-in for each system the component reached. The loop
infers the database schema the component needs from the SQL it sends, and starts it again, until it starts with every
real system replaced.

## 1. Getting a component under test

A component that has run in production for fifteen years often has tests that run only in a shared test
environment, or has no tests at all. To change it safely, a team first needs it to run on a developer's machine, or
in a build, with every system it talks to replaced by something the team controls. Then the team can write tests
that pin down what it does today.

This paper calls each replacement a **stand-in**: anything the component uses in place of a real system it would
reach in production. An in-memory database in place of the company's Oracle server is a stand-in. So is a small local
server that responds to the two web requests the component sends to a pricing service, or a mock object in place of
a client library. Most of the work below is replacing systems with stand-ins.

The obstacles are the systems the component reaches as it starts. They include a database whose schema exists only
in production, a directory service, a message queue, a licence server, a configuration service, files on a shared
drive, and a host name that resolves only inside the company's network. Each is a reason the component won't start,
and they are rarely listed in one place.

## 2. What a local start makes possible

Many teams that own an old component test it in one place: a shared user acceptance testing (UAT) environment, with
a long cycle of manual regression testing. The cycle often runs like this:

1. The team deploys a release candidate to UAT.
2. Testers work through the manual regression tests, which take days or weeks.
3. Meanwhile, the developers, and often several other teams, commit features for the next release.
4. The tested release goes to production, and UAT moves on to testing the new features.
5. The first deployment of the next release to UAT shows that the home page no longer renders.

CI built every one of those commits, and ran their unit tests, and every build passed. CI never started the
application, so no build could show the broken home page. The team finds out weeks after the commit that broke it,
with the cause buried among many other teams' changes.

A component that starts locally changes this. A build can then start it, under the same stand-ins, on every commit,
and run tests against it as a whole:

* **A software vise.** Feathers describes tests that hold a component's current behaviour still, like a vise holds
  a workpiece, so a change can't alter it unnoticed (Feathers, 2004). He calls them characterization tests. They
  record what the component does today, right or wrong.
* **Characterization tests written by the tool.** The tool's explorer sends each request the component accepts and
  keeps each successful one as a behaviour. The tool then writes a characterization test for each behaviour. In the
  trial on Apache Fineract (section 8), it wrote 676 tests, and all of them pass. Any later change that alters one
  of those responses fails the build on the commit that made it.
* **A start in every build.** The simplest test of all, "it starts, and its home page renders", runs on every
  commit, weeks before UAT would show the same failure.

UAT keeps its place, for what only people and the real systems can check. The regression testing that machines can
do moves to the build, onto each commit, where a failure has one author and one cause.

## 3. The loop developers actually run

Developers who have got an old component running locally describe nearly the same loop:

1. **Start it.** From the IDE, with whatever settings a colleague passed on.
2. **Watch it fail.** A stack trace, an hour of reading logs, or a start that hangs on a connection timeout.
3. **Read the error and find the call.** Which system did it try to reach, from which line, through which setting?
   The message names a symptom, such as `Connection refused`, `UnknownHostException` or `Table "ORDERS" not found`.
   The developer works back to the cause.
4. **Replace that one system with a stand-in.** Point a setting at an in-memory database. Write a mock or a fake for
   a client. Start a stub HTTP server that responds to the two requests the component sends. Comment out a scheduled
   job. Create a table, then another, then the rows of reference data the start reads.
5. **Start it again.** It gets further, and fails on the next system.

Developers know this loop well and are good at each step. The skill is real. A developer knows that a fake is enough
for one client and that another needs recorded responses. They know the start needs the `COUNTRY` table filled but
not the `ORDERS` table, and that a profile switches off the job that would email customers.

Most of the time goes on the database. The schema is rarely in source control, and when it is, it no longer matches
production. So the developer builds *just enough* of it: the tables the start touches, with the columns its queries
name, and the reference data it reads before it is ready. Each missing table costs another failed start.

## 4. Knowing how, but not saying how

Developers are good at this loop, and most would struggle to explain how they do it. Ask how they got a component
running, and the usual reply is "trial and error", or "I commented things out until it started" **[evidence:
interviews, section 10]**. There is a method behind the reply, known so well that it needs no name.

Polanyi called this tacit knowledge: "we can know more than we can tell" (Polanyi, 1966). Dreyfus and Dreyfus found
the same in their study of skill. A novice follows rules they can state. An expert acts on what they see, and often
can't say which rule they used, because they have stopped using rules (Dreyfus and Dreyfus, 1986). Schön called it
knowing-in-action: competent practitioners do more than they can describe, and what they describe often differs from
what they do (Schön, 1983). Studies of debugging find the same gap. Developers report one way of finding faults, and
observers see them use another, mostly print statements and repeated runs (Beller et al., 2018).

The method under "trial and error" is usually **binary chop**, also called binary search or bisection. Brute force
would try each suspect in turn. Binary chop finds one cause among many by halving:

1. List the suspects: the configuration classes, the beans, the lines of a properties file, or the commits since the
   component last worked.
2. Switch off half of them, and try again.
3. If the failure goes, the cause is in the half switched off. If it stays, the cause is in the half still on.
4. Keep the half that holds the cause, and halve it again, until one suspect is left.

Each try halves what is left, so the number of tries grows with the number of halvings. 200 suspects need at most 8
tries, since 2 to the power 8 is 256. Brute force could take 200. The idea is old. In debugging it was named the
"wolf fence" algorithm: to find the one wolf in Alaska, build a fence down the middle, wait for it to howl, and fence
the half it is in (Gauss, 1982). Kernighan and Pike teach it for narrowing a failing input (Kernighan and Pike, 1999).
Agans makes "divide and conquer" one of his nine rules (Agans, 2002). Git's `bisect` command runs it over a project's
history. Zeller and Hildebrandt extended it to delta debugging, which also finds a cause made of several suspects
together (Zeller and Hildebrandt, 2002; Zeller, 2009).

In the start loop, developers chop when the error names no system, such as a start that hangs or an exception from
deep inside a framework. They switch off half the Spring configuration, or half the profiles, and start again, then a
quarter, then an eighth. They chop again at the end, on their own changes: of the twenty edits that got the component
started, which few were needed? Each try is a full start, so eight tries take an afternoon. The developer writes none
of this down, because to them it doesn't feel like reasoning.

This is why the loop is hard to hand over. Knowledge that a developer can't put into words stays unwritten, and
unwritten work can't be estimated, shared or handed to a program. The first aim of this paper is to write the loop
down as steps. A list of steps can be checked, and a program can do most of them. The tool described below also
removes most of the chopping. It blocks each call to another machine and reports the setting and the line of code
that made it, so the developer reads the cause instead of searching for it.

## 5. Why it takes one to two months

Each step is easy. The loop is slow because of its shape:

* **One blocker per start.** A start fails at the first call to a missing system, so each run shows one problem. A
  component that reaches thirty systems and two hundred tables needs, at worst, hundreds of starts.
* **Starts are slow, and failures are late.** An old application server can take minutes to start, and a failure
  from a connection timeout comes only after the timeout.
* **The error is far from the cause.** The exception names a symptom several layers away from the setting or line
  of code that made the call. Building a URL in code, or reading a host from a database table, hides the cause
  further.
* **The calls that matter come later.** A component sends much of its SQL only when a person uses it: a screen
  opened, a job run. A component that starts is still some way from one that can be tested.
* **It is risky.** On a machine that can reach production, a missed call reaches production. Developers learn to be
  careful, and care is slow.

**[evidence]** The estimate of one to two months per component comes from practitioners' experience. Section 10
proposes how to measure it.

## 6. The loop is mechanical, so a tool can run it

Almost every step is mechanical:

| Step | By hand | By the tool |
|---|---|---|
| Find what it reached | Read the stack trace, work back to the cause | A Java agent blocks every call to another machine before it is made, and reports it with its setting and the line of code that made it |
| Choose a stand-in | Judgement, case by case | A short list of kinds of stand-in for each kind of system. The person chooses once, in a settings file |
| Replace a database with a stand-in | Point a setting at H2, build tables by hand | H2 in the database's own dialect, reached however the code builds its URL. The tool infers the schema from the SQL the component sends |
| Reach the SQL sent only on use | Click through screens | An explorer sends every request the application accepts, and keeps each successful one as a behaviour to replay |
| Start again | By hand | The loop starts it again until it is ready, with every call allowed |
| Keep what was learned | A local settings file | The settings, the inferred schema, the stand-ins' recorded responses, the approved behaviours and the tests written from them, committed with the component |

The person keeps the judgement: which stand-in for which system, whether an inferred column type is right, and which
behaviours are correct. The tool records each choice in a settings file, so the person makes it once.

### 6.1 Blocking and reporting every call

The tool rests on a Java agent. It runs inside the component's JVM and blocks every call that could reach another
machine or change the machine it runs on: network connections, host lookups, files outside the project, other
programs and directory lookups. The agent reports each blocked call with its target, the setting it came from and the
component's line of code. It blocks the call before any connection is made, so a run on a machine that can reach
production reaches no other machine. **[evidence: the agent's self-checks and OS-trace cross-check]**

### 6.2 The start loop

The loop starts the component under the agent and reads what it reached. For each system, it writes the setting that
replaces the system with a stand-in, then starts the component again. When the settings choose no stand-in for a
system, the loop stops and asks the person, naming the call and the line that made it. It finishes when a start
becomes ready and stays ready with every call allowed.

### 6.3 Just enough database

For a database, the loop starts with the cheapest stand-in that works: H2 in memory, in the dialect of the database
the component expects, so frameworks write that database's SQL. The schema comes from the component itself. The
agent records the SQL it sends at start and during exploration, and the loop infers the tables and columns the SQL
names. It writes them as DDL and as a Liquibase changelog for the team to correct and keep. When a statement the
component sends won't run in H2, the loop moves up the ladder of stand-ins in section 7.6.

## 7. Stand-ins for a database: the options

### 7.1 Testcontainers, and why it is the default advice

Testcontainers changed how Java teams test against databases. A test creates `new OracleContainer(...)` or
`new MSSQLServerContainer(...)`, and gets the real database, at a pinned version, started fresh in a container and
thrown away afterwards. Each developer gets a database of their own, the environment stays the same, and the
database is the real engine, with its real parser, optimiser, locking and error codes. Testcontainers' own guide
advises teams to stop testing against H2 and use a real database in a container
([Testcontainers](https://testcontainers.com/guides/replace-h2-with-real-database-for-testing)). The advice is well
founded, because an emulation is always less faithful than the real engine.

### 7.2 When you can't run Docker

Testcontainers needs a container runtime the tests can reach, and many corporate machines lack one:

* **The licence.** Docker Desktop needs a paid subscription in larger organisations
  ([Docker's terms](https://www.docker.com/pricing/faq/)), so it waits for a purchase before anyone installs it.
* **Administrator rights and virtualisation.** A container runtime on a laptop needs a virtual machine underneath,
  and so local administrator rights, and virtualisation the machine allows. A developer on a virtual desktop often
  has neither, because nested virtualisation is usually off. **[evidence]**
* **The build agents.** A CI agent may have no Docker socket. Giving a build Docker gives it, in effect, root on the
  agent, which a platform team may rightly turn down.
* **The images.** Images come from a registry the company's proxy may block, and Docker Hub limits pulls. Some
  vendor images are gigabytes in size, as Oracle's and SQL Server's are, slow to start, built for one processor
  architecture, and under licences that limit their use.

Where it does run, it brings its own machinery: a daemon, a socket the tests find through environment settings, a
clean-up container (Ryuk) that needs privileges of its own, registry credentials, image digests to pin, and memory to
spare. Each piece is a place a build fails for reasons unrelated to the code under test.

### 7.3 A new way of getting software in

The bigger obstacle is approval. A Java team in a large company already has an approved way of getting software,
which is Maven. Dependencies come through the company's artifact repository (Nexus or Artifactory), which already
scans for vulnerabilities and licences, proxies, and audits. Testcontainers itself is a Maven artifact, but it pulls
binaries, as images, through a different channel, with different scanning, a different registry and a different
approval. Installing a database's free edition on a developer's machine needs more again: a software request, a
security review, a package built for the company's desktop management, and administrator rights to install it.
**[evidence: examples of typical lead times]**

So the most faithful option also needs the most permission, and teams that can't get it fall back to the least
faithful ones.

### 7.4 The full range

| Option | What the stand-in is | Works when a framework manages the SQL? | Fidelity | Delivered as | Needs |
|---|---|---|---|---|---|
| Mock the data-access class | Mockito returns a set value from each method | No. With JPA, Spring Data or MyBatis, the SQL has no single method to mock, and it never runs | None. The SQL never runs | Maven | No extra software |
| Mock JDBC | A fake connection returns a set result for each statement (jOOQ's `MockConnection`, Mockrunner) | Partly. Every statement the framework writes needs a set result | Low. Each result is made up | Maven | No extra software |
| Recorded results | Service virtualisation replays the real database's results | Partly. It replays reads, and breaks once the application writes | Medium for reads | Commercial tool | The real database, to record |
| An in-memory Java database | H2, HSQLDB or Derby, some in a compatibility mode | Yes | Varies. Right for common SQL, wrong in each database's details (section 7.5) | Maven | No extra software |
| A real engine shipped through Maven | Zonky's embedded Postgres, MariaDB4j: native binaries packed in Maven artifacts | Yes | High | Maven, but native code | An open-source database. Oracle, SQL Server and Sybase have no such build |
| A real database in a container | Testcontainers | Yes | Highest | Container images | A container runtime, a registry, approval for both |
| A local install of a free edition | Oracle Database Free, SQL Server Developer or Express | Yes | Highest | An installer | Administrator rights, a security review, packaging |
| A shared test database | The team's environment | Yes | High, but shared and drifting | A network connection | The network, and its schema kept in step |

The gap is in the middle. The Java databases come through Maven but run a different dialect of SQL. The real engines
run each statement as production does but arrive some other way.

### 7.5 How different the databases are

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
| DDL in a transaction | Commits before and after | Part of the transaction | Blocked, unless the database allows it | Part of the transaction | Commits |
| After a failed statement | The transaction goes on | Goes on, unless `XACT_ABORT` is on | Goes on | The whole transaction is aborted | Goes on |
| Default isolation | Read committed, from versions | Read committed, by locks unless snapshot is on | Read committed, by locks | Read committed, from versions | Repeatable read |
| Procedures | PL/SQL, packages | Transact-SQL, several result sets per call | Transact-SQL | PL/pgSQL functions | SQL/PSM |
| Old outer joins | `(+)` | `*=` (removed in 2005) | `*=` | Only `JOIN` | Only `JOIN` |
| Several statements in one call | One per call, or a PL/SQL block | Batches, split by `GO` in scripts | Batches, split by `go` | Allowed | Only when switched on |

**[evidence: link each cell to the vendor's manual. The conformance research has most]**

An emulator that gets the common SQL right and these details wrong lets the application start and then returns
wrong results, which is worse than a failed start.

### 7.6 Tested doubles, delivered through Maven

A team behind a corporate firewall wants a stand-in for each database that comes through Maven like any other
library, needs no container or install, and is *proved* to behave like the real database for the SQL the
application sends. This tool builds that stand-in in five parts:

1. **One Java engine, in each dialect.** H2 runs in memory, in its mode for the database. Its JDBC connection
   returns that database's product name, version and metadata. So Hibernate, Liquibase and the application's own
   checks write that database's SQL, as they would in production.
2. **Rules as data, for each difference.** Rules repair what H2 does differently. They add functions and views H2
   lacks, and rewrite statements it reads otherwise, such as Oracle's `CONNECT BY`, SQL Server's `DATEPART` and
   Sybase's `CLUSTERED`. Each rule is a line in a text file, with a case that proves it, so a team adds its own the
   same way.
3. **Held to real SQL.** The build runs each dialect's rules over real migration scripts, such as Spring Batch's and
   Quartz's schemas for each database, and keeps every outcome in an approved ledger. A change that alters an
   outcome fails the build.
4. **Compared with the real database.** The project's CI runs each dialect's cases on the real database in a
   container, and keeps each difference from the stand-in, approved, in the repository. Oracle's cases run on
   Oracle Database Free. The containers run in the project's CI, so the teams who use the stand-in never need
   Docker.
5. **A ladder of stand-ins.** Where H2 can't run what the application sends, the loop reports each statement and
   moves up: first to a real Postgres shipped through Maven, and only then to a container or a real server.

The double is only as good as its proof, so its limits are published beside what it does. A stub returns each
stored procedure's results, filled in by a person. The model of each database's transaction rules is incomplete.
The stand-in reports each statement it can't run.

## 8. What the trials show so far

*To be filled in from the trial notes, with each project's version and JDK.*

* **Spring Petclinic, kept with no schema:** the loop starts it, explores it, infers its schema as DDL and a
  changelog, and replays its approved behaviours on H2 and on a real Postgres made from that changelog.
  **[numbers: starts, requests, tables, time]**
* **Apache Fineract:** it builds its tenants' database URL in code from a host and port, so the agent redirects
  each JDBC connection however its URL is built. The explorer sent requests to its 968 API routes, and 351 of them
  returned a successful response. The tool wrote 676 characterization tests from those behaviours, and all of them
  pass. **[numbers: starts, time]**
* **A small Oracle application:** starts on H2 in Oracle mode and replays its approved behaviours.
* **Openfire:** an XMPP chat server written by others, with hand-written JDBC SQL for Oracle, SQL Server and
  Sybase, which builds its own schema on first start. It starts on all three stand-ins. The explorer covered its
  admin console (about 280 requests over 147 pages), and an XMPP client ran against it: accounts, logins, contact
  lists, offline messages, profile cards, a chat room and a feed. On Oracle the trial found four differences, each
  fixed by one rule:
  * a `DEFERRABLE` constraint that stopped its schema script;
  * `INTEGER`, which Oracle reads as `NUMBER(38)` and H2 made 32 bits, so the security audit log's times in
    milliseconds were rejected;
  * `LONG`, Oracle's old long text type, which H2 read as a number, so every offline message and profile card failed
    to store.

  SQL Server worked first time. Sybase needed the stand-in to read a script with no statement endings. **The two
  type differences failed quietly.** The application logged an error, sent its client an ordinary response, and
  started cleanly. A client found them by using the features and checking the responses. That is the case for
  exercising an application as well as starting it, and for the stand-in reporting every statement it can't run.

## 9. Related work

* **Service virtualisation** (Broadcom DevTest, Parasoft Virtualize, SmartBear ReadyAPI) replaces a database with
  recorded results, and needs the real database to record them.
* **Testcontainers** runs real databases in containers, and needs the schema and a container runtime.
* **Hermetic servers** (Google) and **network-blocked sandboxes** (Bazel) block calls, but leave the person to
  work out which systems need a stand-in, and to build each one.
* **Characterization tests** (Feathers, 2004) and **approval testing** describe what to do once the component runs.

Each covers one part of the loop. The prior-art research found no tool that runs the whole loop, or builds a
missing schema from the SQL a component sends. **[evidence: cite the prior-art research]**

## 10. Measuring it

A fair comparison takes the same component, brought up by hand by a developer who knows the codebase, and by the
loop, and records for each:

* elapsed time and person-hours;
* the number of starts;
* the number of systems replaced with a stand-in, and which kind;
* the tables and columns in the schema, and how many the person corrected;
* whether the component, once up, sends the SQL its screens send.

## 11. Limits and open questions

* A component that needs a system's *behaviour*, beyond its responses, needs more than a stand-in.
* Inferred schemas are guesses where the SQL is silent about types, keys and constraints.
* Stored procedures and each database's transaction rules are only partly covered.
* The explorer reaches what its pages link to and what the API describes. Entry points other than web requests,
  such as queues and schedules, need their own triggers.

## References

* Agans, D. J. (2002). *Debugging: The 9 Indispensable Rules for Finding Even the Most Elusive Software and Hardware
  Problems*. AMACOM.
* Beller, M., Spruit, N., Spinellis, D. and Zaidman, A. (2018). On the dichotomy of debugging behavior among
  programmers. *Proceedings of the 40th International Conference on Software Engineering (ICSE)*, 572–583.
* Dreyfus, H. L. and Dreyfus, S. E. (1986). *Mind over Machine: The Power of Human Intuition and Expertise in the Era
  of the Computer*. Free Press.
* Feathers, M. C. (2004). *Working Effectively with Legacy Code*. Prentice Hall.
* Gauss, E. J. (1982). The "Wolf Fence" algorithm for debugging. *Communications of the ACM*, 25(11), 780.
* Kernighan, B. W. and Pike, R. (1999). *The Practice of Programming*. Addison-Wesley. Chapter 5, Debugging.
* Polanyi, M. (1966). *The Tacit Dimension*. University of Chicago Press.
* Schön, D. A. (1983). *The Reflective Practitioner: How Professionals Think in Action*. Basic Books.
* Zeller, A. (2009). *Why Programs Fail: A Guide to Systematic Debugging* (2nd ed.). Morgan Kaufmann.
* Zeller, A. and Hildebrandt, R. (2002). Simplifying and isolating failure-inducing input. *IEEE Transactions on
  Software Engineering*, 28(2), 183–200.
