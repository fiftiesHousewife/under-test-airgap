# The airgap agent: design

How the airgap agent works, why it works that way, and where it stops. Words follow [GLOSSARY.md](../GLOSSARY.md);
the decisions behind this design are in [docs/decisions/](decisions/README.md).

## The problem

Old code has to be run before it can be tested, and the first time anyone runs an old service, nobody knows what it
will reach: production databases, live payment services, mail servers, file shares, scripts. Those first runs must not
reach production.

The machines the work happens on make that hard:

- **Windows laptops**, and engineers **never have administrator rights**.
- **No container runtime**.
- **Nothing installed from the internet**; every new tool needs a security review and a place in the company's package
  repository.
- **Old JDKs and old builds:** projects build on JDK 8, 11, 17 and later, with Gradle or Maven, and JUnit 4 or 5.

Pulling the network cable isn't possible, and the usual software equivalents all need something these machines don't
allow: containers, operating-system sandboxes, firewall rules or packet capture.

## What the airgap agent does

It refuses risky calls from inside the JVM, and reports each one. Added to the command line as
`-javaagent:airgap-agent.jar`, it rewrites the JDK's own risky methods as their classes load (with
[Byte Buddy](https://bytebuddy.net), the library Mockito is built on). From then on, every caller, whichever library
it goes through, reaches the agent's check first. The rewritten JDK methods call the agent's classes, so the jar must
be on the bootstrap class path: the plugin names it there with `-Xbootclasspath/a:` as well, since a jar the agent adds
there itself makes HotSpot 17 and later print a class-data sharing warning in every JVM.

- **Allowed** (on the allowlist): the call goes ahead, and is recorded.
- **Otherwise:** the call is refused with the exception an unplugged machine would give, and recorded with the test
  that was running and the code that made the call. For Spring applications, it names the setting that supplied the
  address (see [Spring applications](#spring-applications)).

This document marks what isn't built yet as **planned**; everything else is in the agent today.

The report is the point as much as the refusal. A project's first run under the agent lists everything its code tries
to reach: the start of a list of everything it depends on.

## What it guards against, and what it doesn't

**It guards against accidental calls from old business code:** a test that opens the production database because
that's what `application.yml` says, a start-up that fetches its configuration from a live server, a batch job that
sends email. That code isn't trying to get past anything; it calls the JDK's ordinary APIs.

**It doesn't guard against hostile code.** Anything running inside a JVM can, with enough effort, get past code in the
same JVM: native code, deliberate tricks with the JDK's internals. So the agent is an accident guard, not a security
boundary. What code written to get round it can still do:

| Way round | Why it works |
|---|---|
| Call native code | The agent sees Java calls only. It reports or refuses the loading of a native library, not what the library does |
| Attach an agent of its own | Test JVMs may attach agents to themselves, so Mockito starts no `java` program. An attached agent can rewrite the JDK's classes and take the hooks out |
| Call the agent's own entry points | The gate's methods are public, since the hooks are copied into the JDK's classes. Those that would let a call through refuse a caller outside airgap's packages, so no test switches the agent off by accident. Code that names its own class as one of airgap's still can |

Where code can't be trusted that far, it needs real
network separation, such as CI runners that can't reach production, and its secrets scanned before it runs at all. See
[The airgap agent guards against accidental calls from old code, not against hostile code](decisions/0002-the-airgap-agent-guards-against-accidental-calls-from-old-code-not-against-hostile-code.md).

## Options considered

Every way found of running code with no route out, and of recording what it tries, judged against the machines
described in [The problem](#the-problem): Windows, no administrator rights, no containers, nothing installed without
review, JDK 8 and later. The decision is in
[The airgap agent is built rather than adopted, because no maintained tool does the job](decisions/0001-the-airgap-agent-is-built-rather-than-adopted-because-no-maintained-tool-does-the-job.md).
Numbers in square brackets point to [References](#references).

### Separating the machine from the network

| Option | What it does | In a corporate environment |
|---|---|---|
| Pulling the network cable | Real separation | **Rejected:** laptops have no cable to pull, and Wi-Fi and VPN are managed centrally |
| A container with no network (`docker` or `podman run --network none`), or an internal network whose only route is a logging proxy and DNS server | Real separation for one process tree; the proxy and DNS logs show every name tried [1] | **Rejected on laptops:** no container runtime. A good pattern where containers exist |
| CI runners whose outbound traffic is blocked except to the package repository | Real separation, run by the platform team | **Used, but only in CI:** the right home for a project's very first run; doesn't help an engineer's own machine |
| Kubernetes network policies that refuse all outbound traffic, with audit logging (on OpenShift, OVN-Kubernetes ACL logging) | Real separation, with a log line for every dropped connection and the policy that dropped it [2] | **Used, but only in CI**, where CI runs on Kubernetes; no help locally |
| An outbound proxy that refuses and logs everything not on an allowlist, with the process's own network namespace (the design of Anthropic's sandbox-runtime) | Separation by namespace, and a log of every refused name [3] | **Rejected:** needs bubblewrap on Linux or `sandbox-exec` on macOS; nothing equivalent for a plain Windows user. The tool itself is a research preview with a past enforcement bug [4] |
| Pointing the JVM's proxy settings (`http.proxyHost`, `https.proxyHost`) at nothing | Breaks calls made through `URLConnection` and clients that honour those settings | **Rejected:** raw sockets, JDBC drivers, NIO clients and anything that ignores the settings go straight past [5] |

### Sandboxing the process with the operating system

| Option | What it does | In a corporate environment |
|---|---|---|
| macOS `sandbox-exec` with a profile that refuses outbound network | Refuses the process and its children; denials appear in the system log [6] | **Rejected as the answer:** macOS only, and deprecated by Apple, though it still works. Most corporate laptops run Windows |
| Linux Landlock (network rules from kernel 6.7), for example through landrun | Unprivileged refusal of TCP connections for a process and its children [7] [8] | **Rejected as the answer:** Linux only, TCP only, and needs a recent kernel |
| Linux bubblewrap with its own network namespace | Unprivileged separation, where user namespaces are allowed | **Rejected as the answer:** Linux only; user namespaces are often switched off on managed machines |
| Windows AppContainer, through tools such as landstrip or rappct | Runs a process with no network capability [9] [10] | **Rejected:** young tools, each needing its own security review; behaviour with loopback and name lookups is awkward |
| Windows Sandbox | A throwaway virtual machine with networking switched off [11] | **Rejected:** a Windows feature that needs enabling by an administrator, and a whole virtual machine per run |
| Windows Defender Firewall rules per program | Refuses a program's outbound traffic | **Rejected:** needs administrator rights |

### Watching the traffic

| Option | What it does | In a corporate environment |
|---|---|---|
| Packet capture (Wireshark, tcpdump) | Records every packet on the machine | **Rejected:** needs elevated rights and a capture driver, sees other people's and other programs' traffic, and records rather than refuses |
| eBPF monitors (Falco, Tetragon) | Watch and refuse system calls in the kernel | **Rejected:** need root on a Linux host; nothing for a Windows laptop |
| Recording proxies (WireMock's record mode, Hoverfly's capture mode) | Record HTTP traffic and replay it later | **Not for safety:** they only see traffic sent to them, and only HTTP. Useful later, to turn the calls the agent finds into recorded responses [12] |

### Refusing inside the JVM

| Option | What it does | In a corporate environment |
|---|---|---|
| The JDK's Security Manager with a policy refusing socket permissions | Refused network, file and process access by policy, across the whole JVM [13] | **Rejected:** deprecated from JDK 17 and disabled from JDK 24; OpenJDK provides no replacement and points to operating-system sandboxing [14] [15] |
| A custom socket factory (`Socket.setSocketImplFactory`) | Replaces how plain sockets are made | **Rejected:** plain sockets only, not NIO channels, which Netty, newer HTTP clients and several JDBC drivers use; deprecated [5] |
| The JDK's address-resolution hook (JEP 418) | Lets a provider answer, log or refuse every host lookup [16] | **Rejected as the answer:** JDK 18 and later only, and connections straight to an IP address skip lookups. Kept as a possible extra |
| The JDK's own connection events in JDK Flight Recorder | Records socket connects, with host, port and stack trace | **Rejected as the answer:** records but doesn't refuse; only on recent JDKs; very fast connects can fall under its recording threshold [17] |
| A JUnit extension on its own (JUnit 5 or 6) | Knows which test is running; can install the hooks above | **Rejected as the answer:** sees only tests, not the application or the build; limited to the weak hooks above; JUnit 6 needs Java 17. Kept as the part that reports and allows |
| The JUnit extension loading an agent itself when tests start, as Mockito does | No command-line change | **Rejected:** JDK 21 and later warn about agents loaded this way, and plan to refuse them by default [18] |
| [junit-airgap](https://klibs.io/project/garry-jeromson/junit-airgap) | Fails JUnit 4 and 5 tests that use the network, through a native agent [19] | **Rejected:** a single-author beta; a native library to approve for each operating system; tests only |
| [Sniffy](https://github.com/sniffy/sniffy) | Refuses new socket connections in tests | **Rejected:** a JUnit 4 rule; no recent work found [20] |
| Byteman scripts | Rewrite methods by rule, for example to trace every `Socket.connect` [21] | **Rejected as the answer:** a general tool needing its own rules for every JDK range; the airgap agent's hooks are the same idea, built in |
| BlockHound | An agent that refuses blocking calls in reactive code [22] | **Not for this job,** but the same technique, and a model for allowing named exceptions |
| [Jazzer](https://github.com/CodeIntelligenceTesting/jazzer)'s sanitizers | Hooks risky JVM calls (network, command execution, JNDI, SQL) to find bugs while fuzzing [23] | **Rejected:** a fuzzing tool, not a way to run code offline. Its list of hooks informs ours |
| [OpenRASP](https://github.com/baidu/openrasp) | A runtime protection agent that hooks process starts, outbound URLs and file access, with log and block modes [24] | **Rejected:** built to stop attacks on live servers; heavy; no release since 2022. Its list of hooks informs ours |
| A Byte Buddy agent in place of the Security Manager | Applies the same rules by rewriting bytecode with Byte Buddy's `AgentBuilder` and `Advice` [25] [26] | **The approach chosen.** Kestra's agent is part of Kestra, not a library, so the airgap agent builds the same approach for this job |

### In other languages

Ruby's WebMock (`disable_net_connect!`), Python's pytest-socket and Node's nock (`disableNetConnect`) give "no network
in tests" in one line. The JVM has nothing maintained that does the same [5].

### References

1. Docker documentation: none network driver. <https://docs.docker.com/engine/network/drivers/none/>
2. Red Hat OpenShift documentation: audit logging for network security. <https://docs.redhat.com/en/documentation/openshift_container_platform/4.21/observability/network_security/logging-network-security>
3. Anthropic sandbox-runtime. <https://github.com/anthropic-experimental/sandbox-runtime>
4. GitLab advisory: sandbox-runtime network sandboxing. <https://advisories.gitlab.com/pkg/npm/@anthropic-ai/sandbox-runtime/>
5. "Is there a way to block all external network access from a Java JUnit test?" (Stack Overflow). <https://stackoverflow.com/questions/67099279>
6. Running code in a macOS sandbox. <https://lucaswiman.github.io/2023/06/04/macos-sandbox.html>
7. Linux kernel documentation: Landlock (6.7). <https://docs.kernel.org/6.7/userspace-api/landlock.html>
8. landrun. <https://github.com/Zouuup/landrun>
9. landstrip (Windows AppContainer). <https://docs.rs/crate/landstrip/0.9.0/source/src/windows.rs>
10. rappct (Windows AppContainer toolkit). <https://docs.rs/crate/rappct/latest/source/examples/network_demo.rs>
11. Microsoft: Windows Sandbox configuration. <https://learn.microsoft.com/en-us/windows/security/application-security/application-isolation/windows-sandbox/windows-sandbox-configure-using-wsb-file>
12. WireMock: record and playback. <https://wiremock.org/docs/record-playback/>
13. Oracle: Java SE platform security architecture (JDK 17). <https://docs.oracle.com/en/java/javase/17/security/java-se-platform-security-architecture.html>
14. JEP 411: Deprecate the Security Manager for Removal. <https://openjdk.org/jeps/411>
15. JEP 486: Permanently Disable the Security Manager. <https://openjdk.org/jeps/486>
16. JEP 418: Internet-Address Resolution SPI. <https://openjdk.org/jeps/418>
17. OpenJDK review: add JFR event for connect operations. <https://mail.openjdk.org/archives/list/hotspot-jfr-dev@openjdk.org/thread/T7FYH5RBQYFK4WNGCDEKYUJ5AVKAQI3R>
18. JEP 451: Prepare to Disallow the Dynamic Loading of Agents. <https://openjdk.org/jeps/451>
19. junit-airgap. <https://klibs.io/project/garry-jeromson/junit-airgap>
20. Sniffy. <https://github.com/sniffy/sniffy>
21. Byteman sample script: SocketMonitor. <https://sources.debian.org/src/byteman/4.0.20-1/sample/scripts/SocketMonitor.btm>
22. BlockHound. <https://github.com/reactor/BlockHound>
23. Jazzer. <https://github.com/CodeIntelligenceTesting/jazzer>
24. OpenRASP JavaScript plugin development. <https://github.com/baidu/openrasp/wiki/JavaScript-plugin-development>
25. Kestra: replacing Java's SecurityManager with a Byte Buddy agent. <https://medium.com/kestra-engineering/replacing-javas-securitymanager-with-a-byte-buddy-agent-539f218c3eb5>
26. Loïc Mathieu: replacing Java's SecurityManager with an agent using Byte Buddy. <https://www.loicmathieu.fr/wordpress/informatique/replacing-javas-securitymanager-with-an-agent-using-byte-buddy/>

Two of these weren't checked directly. The Docker and WireMock pages are cited from their projects' documentation, not
from this search. The JDK Flight Recorder connection events are known only from OpenJDK review threads; whether they
ship in a given JDK still needs confirming, with that JDK's `jfr metadata`.

## Where it runs

The same agent jar is added to every JVM that runs the project's code:

| JVM | Why | How it's added |
|---|---|---|
| Test runs | Tests are where old code first runs | Gradle: every `Test` task. Maven: Surefire's and Failsafe's `argLine`, after the module's own (JaCoCo's, say), with the JUnit listener on the tests' class path, added in memory by a Maven core extension without editing the pom (see [Maven builds get the agent through a Maven core extension, without editing the pom](decisions/0020-maven-builds-get-the-agent-through-a-maven-core-extension-without-editing-the-pom.md)) |
| Application starts | Starting the application on its own is the next thing anyone tries | Gradle: every `JavaExec` task, and Spring Boot's `bootRun`. Maven: `spring-boot:run`'s `jvmArguments` and `exec:exec`'s arguments when it starts `java`, by the same extension; `exec:java` and `forkCount=0` run in Maven's own JVM, and the extension warns about each |
| The build itself | An old project's build scripts are its code too, and run first | Gradle: `org.gradle.jvmargs` in the engineer's own `gradle.properties` (in the Gradle user home, which wins over the project's). Maven: `MAVEN_OPTS` or `.mvn/jvm.config` |
| Forked JVMs | PIT and some test set-ups start more JVMs | PIT's `jvmArgs`, set by hand. A JVM started with `java` from a guarded JVM is refused unless `process:java` is allowed, and then runs unguarded unless it is named the agent too; adding the agent to it automatically is planned |

In the build JVM, the `allow` setting names the company's package repository, so dependencies can download, and
`process:java`, so Gradle can start its workers; nothing else.

For Gradle, the plugin `io.github.fiftieshousewife.airgap` does the first two rows in one line, on Gradle 5.6 and later
(see [The Gradle wiring supports Gradle 5.6 and later, proved on each major version](decisions/0010-the-gradle-wiring-supports-gradle-5-6-and-later-proved-on-each-major-version.md)).
Each task writes its own report, `build/airgap/<task name>/calls.jsonl`, cleared when the task starts. Each project's
`airgapReports` task runs after its guarded tasks, even those whose tests failed, and names each report with calls in
it and the calls the build's baseline doesn't list. The root project's `airgapBaseline` task adds every run's new
calls to the baseline, and runs after each guarded task with `-Pairgap.baseline=update`. Each project's
`airgapTestBench` makes the application start on its own: it runs the start task's command, with the agent
refusing, writes a stand-in setting into the `local` profile for each system a start reaches, and starts again,
until a start is ready with nothing refused or the loop stops for a person. A system whose stand-in approach is
`recorded-responses` gets a server, started by the loop on the loopback address for the loop's starts, answering what
`testing/airgap-stand-ins/<system>.json` records and an empty JSON object to anything else, which the loop names when a
start fails; the application reaches it as another program on the machine. Configuration fetched as Spring starts
(Spring Cloud Config, Vault, Consul, Eureka) is switched off by its own `enabled` setting rather than stood in for. In a start by the loop, the agent notes,
for each request Spring's `RestTemplate` sends, the type its message converters read the answer into, from the
request's own extractor, in `calls-parsed.jsonl` beside the report; after a start that fails with nothing refused, the
loop builds an answer for each request its servers had none for, from that type, in a JVM of its own (stopped after
two minutes, its output in `answers.log` beside the profile) on the
application's class path under the agent, with the application's own Jackson 2: each property Jackson would set, by
its JSON name, kept only if it reads back. It serves those answers from the next start on, and writes them for a
person to review. A database whose approach is
`in-process-server` gets an in-memory H2 one in the same mode, with H2's driver and a schema made from the entities;
one whose approach is `local-postgres-server` gets a real Postgres on the machine for the loop's length, from Zonky's
embedded Postgres in a JVM of its own, which the build tool fetches through the project's repositories only when a
system needs it, with the binaries for that machine alone, so neither plugin carries Postgres. Each fetched jar
must have the SHA-256 recorded when the plugin was built, or it isn't run. Postgres isn't under the agent, so the
application gets a user of its own, not a superuser, with a random password the loop writes beside each address
setting and hides in the build's log; the server takes connections only from the machine, with that password. A host
setting and a port setting must be listed as a pair. A start that connects to a port on the machine the loop didn't
open, and that `local_ports` doesn't list, stops the loop, since it may be a tunnel to production. A system whose
approach is `keep-refused`, such as a library's update check, is never stood in for: its calls stay refused, and the
loop goes on past them, naming each when it ends. In a start by the loop, the agent also keeps each route the
application registers, in `<report>-routes.jsonl`. It reads them by reflection once each framework's list is complete,
and the explorer tries each one, so it reaches pages no link names:

| Framework | When the list is complete | What else is read |
|---|---|---|
| Spring MVC | `DispatcherServlet.onRefresh` ends | Each handler's fields and the parameters that choose it |
| Servlets, 3.0 and later | `GenericServlet.init(ServletConfig)` ends: a container adds no servlet after the first starts | Mappings from `web.xml`, `@WebServlet` and code alike |
| Struts 2 | `DefaultConfiguration.rebuildRuntimeConfiguration` ends | A wildcard name such as `userAction_*` expanded into its class's methods, a Spring bean's id resolved by Struts' own object factory |
| Struts 1 | `ActionServlet.init()` ends | Every module, and a `DispatchAction` once for each method |

The agent also reads the id the explorer sends with each request, in an `X-Airgap-Request` header, where the request
enters the servlet container, and keeps each exception the request meets in `<report>-requests.jsonl`, so the explorer
can show why a request got a server error (see [the explorer's plan](explorer-plan.md#server-errors)).

In a test bench run whose settings list the application's packages, the agent also rewrites the application's own
classes as they load, so each comparison they make (`equals`, `contains`, `Enum.valueOf`, two whole numbers, one
whole number against zero, a null check, a branch on a boolean a getter returned, an array read at a place) calls a
probe. Each comparison and each method in those classes is written once, as its class is rewritten, to a table,
`<report>-comparison-places.jsonl`: for a comparison, where it is, what it compares and the relation a jump tests; for
a method, its name and the line of each call it makes. A class with no class file, as a proxy a framework makes while
the application runs, is left as it is, and so is a bridge method. In a request the explorer sent, the probe keeps the
comparison as a line of the request's own file, `<report>-comparisons/<id>.jsonl`, which appears whole once the
request ends: the comparison's number in the table, the method and the call in it that led to the comparison's
method, and the outcome: whether the jump was taken,
or what a comparing call returned, probed after the call; a call that threw is kept as such once the call around it
returns or the request ends. Each rewritten method takes a place on its thread's call chain as it starts and gives it
up as it returns or throws, and marks each call it makes, so a helper called from several places has the outcomes of
each call apart; the chain is emptied as each request ends. The values compared are kept only at the places the explorer lists for the request in
`<id>.wanted` beside its file, or at every place where it lists none. Every comparison of a request is kept, up to
200,000. So the explorer reads
the values the code wanted for each field, and which way each check went, from what the code did, not from its
messages (see
[the code-only plan](code-only-validations-plan.md#the-approach-record-the-comparisons-as-the-code-makes-them)). The
rewriting uses a builder of its own with no retransformation, so a class it can't rewrite loads as it is. Values are
shown only for the JDK's own types, so no code of the application's runs while a comparison is kept.

The same rewriting makes each of those methods first mark itself entered. As a request the explorer sent ends, the
methods it entered are one line in `<report>-entered.jsonl`, the 5,000 entered most recently, in the order last
entered, so the explorer reads a create's rules from the bytecode of the code that served it, even where a framework's
command bus or a lambda hides that code from a reading of the classes alone (see [the up-front rule discovery
plan](up-front-rule-discovery-plan.md)).

In a test bench run, the agent also starts an H2 TCP server for each database standing in, when the application first
connects to the database, so the explorer can read the stand-in's rows and make rows from its own JVM (see
[the explorer's plan](explorer-plan.md)). The server accepts connections only
from this machine, and serves the database only under a key made for the run, which `<report>-h2-servers.jsonl`
holds with the server's port. Its threads are daemons, so the server ends with the application.

A container before Servlet 3.0 takes servlets only from `web.xml`, which the explorer reads already (see
[The agent reads an application's routes from each framework's registry at run time](decisions/0067-the-agent-reads-an-applications-routes-from-each-frameworks-registry-at-run-time-once-it-is-complete-not-from-source-or-configuration-files.md)).

An API is described by its OpenAPI or Swagger document, which the explorer reads instead: the one the explore
settings name, else one on the class path, else one served at a usual address. Each operation is a route, sent as
the document says: its path's values filled from what earlier responses held, so an operation waits until it has one;
its body as JSON or a form, built from the schema, a property sent every time if the schema requires it or gives an
example. Headers the settings give, such as an API's login, go on every request and are never written down. The
SQL a request causes corrects what the explorer sends next before any response's wording does: after a 404, or a 400
or 403 naming no field, a value whose lookup found no row isn't sent for that field again, and an id made is the key the insert generated (see [The explorer
learns from the SQL a request caused before a response's wording](decisions/0110-the-explorer-learns-from-the-sql-a-request-caused-before-a-responses-wording-and-each-wording-rule-is-tested-on-two-response-formats.md)).
A rejection corrects it too: a 400 naming a missing field has it sent every time; one naming a value it can't read,
or a 404 saying an id names no row when the SQL shows none, stops the explorer sending that value for that field; one listing or
bounding the values a field takes has those tried first; and a 415 to an operation the document gives no body, or a 400 or 5xx to one whose
body it gives as a single value such as a string, has it sent a JSON object of the fields a 400 named. A correction holds only for the operation whose response made it; on a try that changed one
field on purpose, only that field is blamed; and a value the explore settings give is never struck off.

The explorer is moving from guessing values to taking them from the SQL its requests cause: see [the explorer's
plan](explorer-plan.md) and the decisions from
[The explorer maps each endpoint to the SQL its request causes](decisions/0097-the-explorer-maps-each-endpoint-to-the-sql-its-request-causes-and-maps-each-parameter-to-a-column-by-a-unique-value-it-sent.md)
to [The explorer's harness counts what it reached](decisions/0104-the-explorers-harness-counts-what-it-reached-from-one-baseline-snapshot-and-approves-the-counts-per-application.md).

The explorer may change a user's password, and a later request, or a generated test, would then be locked out. With
`"passwords": "any"` in the explore settings, the loop starts the application with the agent told `passwords=any`, and
only then does the agent hook Spring Security's `DaoAuthenticationProvider.additionalAuthenticationChecks`, the method
that compares the password sent with the one the application keeps, so that check is skipped. The user must still
exist, and their roles and whether their account is locked or disabled are still the application's to check. The
agent accepts `passwords=any` only in a run named test or test-bench (`run=test` or `run=test-bench`), never in an
application's own run nor one that names no run, and the loop adds
it only to airgap's own `-javaagent:` argument.

When the loop finishes on a Spring Boot application, it writes the
component written for testing: `<Application>ForTesting`, which starts the application once a run with each
database's stand-in as a command-line argument, from `airgap-for-testing.properties`, with each database's schema
made first by Liquibase from a changelog beside the tests, `airgap/<system>/changelog.sql`, appended to as the loop
finds more and never changed; once the tests are adopted, the loop reads each system's kept files from those
fixtures, and moves a project's `testing/airgap-schemas/`, `airgap-procedures/` and `airgap-stand-ins/` into them,
never into the generated folder, which a clean deletes (see
[Each system's fixtures are generated with the tests and adopted with them](decisions/0072-each-systems-fixtures-are-generated-with-the-tests-and-adopted-with-them-the-schema-as-liquibase-changesets-the-tests-run-and-the-loop-reads-the-same-files.md)); and the explorer's behaviours as
RestAssured tests of it, a class for each operation in a package for its group, a test for each outcome, continued in
a second class where one would pass this repo's limit on a file's lines, which the generated code is held to (see
[Generated tests are named for their operation and outcome](decisions/0089-generated-tests-are-named-for-their-operation-and-outcome-and-each-sends-the-request-the-explorer-kept-exactly.md)).
A package of them may hold more than twenty classes, the one limit the generated code is excused (see
[A package of generated tests may hold more than twenty classes](decisions/0093-a-package-of-generated-tests-may-hold-more-than-twenty-classes.md)).
Each test class starts from the application's reference data, the rows it has once started, and signs in, if the
explorer signed in by a request that set a cookie. Each test
loads the rows of each table its request read, as the explorer's request met them: the stand-in kept each version of
a row once, as CSV, while the explorer ran, and a state as the versions a table held, the first time a statement
named it after a write. It then sends the explorer's own
ids. After the class, the tables that changed are put back to the reference data (see
[Each generated test class loads the data its tests read, as the explorer met it](decisions/0092-each-generated-test-class-loads-the-data-its-tests-read-as-the-explorer-met-it-and-reverts-to-the-reference-data-after.md)).
Before the first class, every table is checked against its rows as the explorer started, and `StartingDataTest` runs a
test for each, so a test failing from the data shows apart from one failing from the application; each table is classed
by what the explorer's run did to it, as reference, configuration, transactional or empty (see
[Each table is classed by what the explorer's run did to it](decisions/0094-each-table-is-classed-by-what-the-explorers-run-did-to-it-and-the-generated-tests-check-they-start-from-the-data-the-explorer-started-from.md)).
After the explorer, the application starts once more, alone, and the check leaves out each column that differs between
the two starts. A test also loads the tables a foreign key ties to one its request wrote, keeps a table written in a
transaction as other connections saw it, and replays the changes to the schema its request met (see
[A generated test loads every table its request made the database check](decisions/0096-a-generated-test-loads-every-table-its-request-made-the-database-check-replays-the-schema-changes-it-met-and-its-start-check-leaves-out-what-a-second-start-sets-afresh.md)). With Gradle it is generated into
`build/generated/airgap/characterization-tests`, which the plugin runs as the source set `characterizationTests`
under the agent, with the application's console output in `build/airgap/application-output.log` so no test's results
hold it, until a person adopts it into `src/characterization-tests`; with Maven it goes into `src/test` (see
[Generated tests send each behaviour with RestAssured](decisions/0071-generated-tests-send-each-behaviour-with-restassured-check-the-whole-approved-response-and-start-the-application-once-a-run.md)). A database on H2 in its dialect gets airgap's JDBC driver from `airgap-stand-ins`, so
the component needs no agent (see
[When the test bench finishes it writes an airgapped version of the component into src/test](decisions/0042-when-local-start-finishes-it-writes-an-airgapped-version-of-the-component-into-src-test-replacing-each-system-through-the-components-own-seams-first.md)).
It writes into the project only with `automatic: apply`, and never over a file the project has. For Maven, the airgap
Maven plugin's `test-bench` goal runs the same loop around the module's main class on its runtime class path (see
[The Gradle plugin makes an application start on its own, by a loop that stands in for each system a start reaches](decisions/0031-the-gradle-plugin-makes-an-application-start-on-its-own-by-a-loop-that-stands-in-for-each-system-a-start-reaches.md)). A `JavaExec` task can be left
unguarded with `airgap { guardJavaExec = false }`. Applied to the root project of a build of several, the plugin applies
itself to every project, and each project's `airgap { }` block starts from the root project's. The build JVM
is set up by hand, as the README describes, because a plugin is applied too late to guard the build that applies it.

For Maven, the core extension `io.github.fiftieshousewife.airgap:airgap-maven-extension` does the same, on Maven 3.6
and later, without editing any pom (see [Maven builds get the agent through a Maven core extension, without editing
the pom](decisions/0020-maven-builds-get-the-agent-through-a-maven-core-extension-without-editing-the-pom.md)). It is
named in `.mvn/extensions.xml`, or for one run in `-Dmaven.ext.class.path`. Each run writes its own report,
`target/airgap/<plugin>-<execution>/calls.jsonl`, cleared as the build starts, and Maven names each report with calls
in it as the build ends, with the calls the build's baseline doesn't list; `-Dairgap.baseline=update` adds them to it. Sample builds prove it on the latest Maven 3.6, 3.8, 3.9 and 4.

## What counts as a risky call, and where it's caught

The agent catches each call at the lowest point in the JDK that every route goes through, not at the public APIs, so
no library is missed. Those low points differ between JDK versions: each hook names the methods it rewrites by what
they are (the private `getAllByName0` with the most parameters, say) rather than by one JDK's exact signature, and a
hook for a class only some JDKs have (`SocketChannel`'s handed-out socket from JDK 13, the foreign function API from
JDK 22) applies only where that class is. Each is proved by tests on every supported JDK (see
[Testing it](#testing-it)).

| Kind | Caught at (JDK internals vary by version) | Refused with |
|---|---|---|
| Host lookup | The JDK's own forward lookup above its cache (the private `getAllByName0`), which every public lookup and the JDK's own name checks (in `SocketPermission`, security policies and RMI) reach; the machine looking up its own name (`getLocalHost`) goes ahead. Also reverse lookups (`getHostName`, `getCanonicalHostName`). A name counts as written as an address only if it is a real one, and as the machine itself only if it is a real loopback address or `localhost` | `UnknownHostException`; a refused reverse lookup gives the address back as its name, as offline |
| TCP connection | `Socket`'s connect, `SocketChannel` connects, and from JDK 13 the socket a `SocketChannel` hands out, whose connect goes round both; a socket's connection to the SOCKS proxy it goes through, given to it or picked by the system's proxy selector, decided by the proxy's address, since `Socket`'s connect sees only the destination behind it; `InetAddress.isReachable`, which sends echo requests; SCTP connects and multi-association sends, where the JDK supports SCTP | `ConnectException`; a refused `isReachable` answers `false` |
| Unix domain socket | `SocketChannel` connects to a Unix socket's path, from JDK 16. A container engine's socket (`docker.sock`, `podman.sock`) is refused unless a `unix:` entry allows it; any other is another program on the machine, allowed and reported (see [Connections to other programs on the machine are allowed and reported, and container engines' sockets are refused unless allowed](decisions/0027-connections-to-other-programs-on-the-machine-are-allowed-and-reported-and-container-engines-sockets-are-refused-unless-allowed.md)) | `ConnectException` |
| UDP | `DatagramSocket` and `DatagramChannel` send and connect, and `MulticastSocket`'s send with a time-to-live (also covers DNS done by JNDI). The socket a `DatagramChannel` hands out connects past both public connects from JDK 15, so the channel's inner connect is hooked; a connected channel writes only where its connect was decided. From JDK 15 a `DatagramSocket` passes its calls to a channel, which doesn't decide them again, so each is decided and reported once | `PortUnreachableException`; wrapped in `UncheckedIOException` by `DatagramSocket.connect(InetAddress, int)`, which declares no checked exception, as the JDK does from 14; `SocketException` for an address nobody looked up, as the JDK refuses one |
| Asynchronous channels | `AsynchronousSocketChannel` connects | a failed future, or the handler's `failed` called, with `ConnectException` |
| JNDI and LDAP | `InitialContext`'s names: URLs with the `ldap:`, `ldaps:`, `rmi:`, `dns:` and CORBA schemes, and the directory a context's settings name as its provider URL. Names inside the JVM (`java:comp/env`) are left alone; the connections JNDI providers make are caught by the network hooks too | `CommunicationException`, the `NamingException` an unreachable directory gives |
| Starting a process | `ProcessBuilder.start` (which `Runtime.exec` uses), and from JDK 9 `ProcessBuilder.startPipeline`. A start with an empty command starts nothing, and is left for the JDK to fail, unreported | `IOException` ("cannot run program") |
| Loading native code | `System.loadLibrary`, `System.load` and their `Runtime` versions, called directly or through reflection, and JDK 22's `SymbolLookup.libraryLookup` (which fails with `IllegalArgumentException`), except the JDK's own libraries and the build tool's own (see [Native libraries are refused unless allowed, except the JDK's and the build tool's own](decisions/0012-native-libraries-are-refused-unless-allowed-except-the-jdks-and-the-build-tools-own.md)). A library is the JDK's only when a JDK class loader can see the class asking for it, so a class path library in a JDK-like package, such as JNA's `com.sun.jna`, is not (see [A native library is the JDK's own only when a JDK class loader can see the class asking for it](decisions/0013-a-native-library-is-the-jdks-own-only-when-a-jdk-class-loader-can-see-the-class-asking-for-it.md)). A `native:` entry matches the library's name exactly, or with `*` wildcards (see [A native allow entry matches a library's name exactly, or by wildcards](decisions/0015-a-native-allow-entry-matches-a-librarys-name-exactly-or-by-wildcards.md)) | Reported only, unless the settings say `native_libraries: refuse` and the mode is `refuse` (see [Native libraries are reported, and refused only when the settings say so](decisions/0029-native-libraries-are-reported-and-refused-only-when-the-settings-say-so.md)); then `UnsatisfiedLinkError` |
| Ending the JVM | `System.exit` (through `Runtime.exit`) and `Runtime.halt`, only while a test or a test class's set-up is running on the thread, so test runners end their JVMs as usual (see [An exit is refused only while a test is running](decisions/0011-an-exit-is-refused-only-while-a-test-is-running.md)) | `SecurityException` naming the airgap agent |
| Writing files outside the project | Opening a file to write, create or append: `FileOutputStream`'s and `RandomAccessFile`'s private `open`, and the default file system's channels, which `Files`' streams, writers and `FileChannel.open` reach. Deleting, renaming, moving, copying to and linking files, and making folders: `File`'s `delete`, `mkdir`, `renameTo`, `createNewFile` and `createTempFile`, the default file system's own methods for each, and the secure directory stream Unix JDKs hand out, whose paths are relative to its folder. Reading, and changing a file's times, owner or permissions, aren't writes. Inside the project means the build's root folder, the temporary folder, the report's folder and folders the settings list in `write_folders`; the build tool's and the agent's own writes go ahead, and the null device and standard streams are no files (see [Writes outside the project are reported, and refused only when the settings say so](decisions/0019-writes-outside-the-project-are-reported-and-refused-only-when-the-settings-say-so.md)) | Reported only, unless the settings say `file_writes: refuse` and the mode is `refuse`; then as an unwritable folder: `FileNotFoundException` from `java.io`, `AccessDeniedException` from `java.nio.file`, `IOException` from `createNewFile`, and `false` from `File`'s methods that answer with one |
| Reading a file a fresh checkout wouldn't have | `FileInputStream`'s private `open`, `RandomAccessFile` and the default file system's channels opened to read, or to read and write (which `Files`' readers and streams reach), and on JDK 8 `ZipFile`, which reads with its own native code. Copying, moving or renaming a file, and linking to one, read it too, since the new path reads the same contents; a symbolic link's target is read where the link would lead. A read goes ahead if git tracks the file (read from `.git/index`, so no program is started), or it's under a `build`, `target`, `out`, `bin`, `.gradle` or `node_modules` folder, in `.git`, in the temporary or report folder or `write_folders`, made or written over whole by this JVM (counted once that write has succeeded: a refused or failed write, or an append, leaves the file as it was), in the JDK, in the build tool's downloads (`~/.gradle/caches`, `~/.m2/repository` and their wrappers), on the class path, code (classes, jars, native libraries), or the operating system's own (`/dev`, `/proc`, `/sys`, `/usr/share`, `/usr/lib`, time zones, fonts, and `/etc/hosts` and a few like it); the build tool's own reads go ahead too. A `file:` entry allows a file by name or path (see [A read of a file a fresh checkout wouldn't have is refused as missing, and reported](decisions/0028-a-read-of-a-file-a-fresh-checkout-wouldnt-have-is-refused-as-missing-and-reported.md)) | `FileNotFoundException` from `java.io`, `NoSuchFileException` from `java.nio.file`, as a missing file; reported only in `report` and `log` |

| TIBCO Rendezvous | Rendezvous's own classes, if and when the application loads them: `TibrvRvdTransport`'s constructors, decided by service (7500 by default); each `send`, `sendReply` and `sendRequest` on a transport, and each `TibrvListener`, decided by its transport's service and reported with its subject. Rendezvous sends through a daemon, usually on the machine itself, so the network hooks see only loopback (see [TIBCO Rendezvous is decided at its own transports, sends and listeners, since its daemon on the machine itself carries its traffic](decisions/0026-tibco-rendezvous-is-decided-at-its-own-transports-sends-and-listeners-since-its-daemon-on-the-machine-itself-carries-its-traffic.md)). A `tibrv:` entry allows a service | `TibrvException` with the status `DAEMON_NOT_FOUND`, as a machine with no daemon gives |

**Planned:** higher-level calls recognised too, only to describe them better in the report: a refused JDBC connection saying
`kind: database` with its URL (today only a connection sent to a stand-in does), an HTTP client call `kind: http` with its address, a mail transport `kind: mail`.

Calls inside the JVM are always allowed, and reported only in the `log` mode: connections and packets on loopback or
the machine's own network addresses (which RMI and JMX hand out for objects in the same JVM) to a port one of the
JVM's own sockets is bound to, such as a test's embedded web server, and looking up `localhost` or the machine's own
name. Every server socket, server channel and UDP socket's bind notes its port, through hooks that refuse nothing.
Looking up the name of one of the machine's own addresses is local too, as `getLocalHost().getCanonicalHostName()`
does in JGroups, GemFire and many logging libraries: the name may come from DNS, but asking it reaches nothing a fresh
machine wouldn't.

A connection on the machine to any other port, or to a Unix socket, reaches another program, which may carry it on to
other machines: an SSH tunnel or `kubectl port-forward` to a production database, a local proxy, a metrics agent. It
is allowed, since a database in a container is a common stand-in, but always reported, with `allowed_by:
this-machine`, so the report shows it. The build tool's own connections to its own processes, such as a Gradle test
worker's to the Gradle daemon, aren't reported. A container engine's socket is refused unless allowed, since its daemon
pulls images and starts containers that reach any network. Rendezvous's daemon is caught by hooking Rendezvous itself
(see [Connections to other programs on the machine are allowed and reported, and container engines' sockets are refused unless allowed](decisions/0027-connections-to-other-programs-on-the-machine-are-allowed-and-reported-and-container-engines-sockets-are-refused-unless-allowed.md)).

## How a call is refused

As an unplugged machine would refuse it: the same exception type, thrown at once, with a message that names the
airgap agent. The code under test then takes the path it would take offline, and its tests fail or pass as they would
without a network. A refused call never returns made-up success: a pretend answer would let invented behaviour into
tests that record what the code does today. See
[Refused calls fail as an unplugged machine would, never with made-up success](decisions/0003-refused-calls-fail-as-an-unplugged-machine-would-never-with-made-up-success.md).

Four modes, chosen per run:

| Mode | Refuses | Reports | Used for |
|---|---|---|---|
| `refuse` (the default) | Everything not allowed | Every call | Every run on an engineer's machine |
| `report` | Nothing | Every call | CI runs on runners whose network is already blocked, to name what was tried |
| `log` | Nothing | Every call, calls inside the JVM included, in detail: the time, the thread, the whole stack, and a program's whole command or a Rendezvous transport's network and daemon | Runs against stand-ins on the machine itself, never production, to see everything the code does (see [A log mode refuses nothing and reports every call in detail, calls to the machine itself included](decisions/0025-a-log-mode-refuses-nothing-and-reports-every-call-in-detail-calls-to-the-machine-itself-included.md)) |
| `off` | Nothing | Nothing | Once a project is known to be safe, if its owners choose |

## The allowlist

What may go ahead, from four places:

1. **Always:** the JVM itself, and other programs on the machine (reported), but not a container engine's socket.
2. **The project's settings,** in `testing/airgap.yaml` ([schema](../schema/airgap-settings.schema.json)): the
   stand-ins its tests use, for example a WireMock server, each with the reason it's allowed. The run's `allow`
   setting, on the agent's command line or in the Gradle plugin's `allow` list, adds to them: in the build JVM, for
   example, the company's package repository.
3. **A test's own allowance:** `@AllowCalls("wiremock.test:8089")` on a test class or method.
4. **The project's baseline,** `testing/airgap-baseline.json` beside the settings file, or at the build's root: the
   calls the project is already known to make, each kind and target once, with the root as `$ROOT` and the home
   folder as `~`. Calls it lists go ahead, reported with `allowed_by: baseline`; only new calls are refused, so a
   project with calls it can't yet stand in for still can't gain new ones. Ending the JVM and writing outside the
   project are never listed, so a baseline can't let them through. A run in `refuse` mode stops at the first
   call it refuses, so the baseline is built in rounds: every run writes `calls-baseline.json` beside its report, the
   build tools add each round's new calls to the committed one for a person to look through, and the next run gets
   further, until a round adds nothing. One `report` run would see everything at once, but would let every call
   reach its target; it is the way only where the network is already closed (see
   [A committed baseline lets known calls go ahead, reported, so only new calls are refused](decisions/0030-a-committed-baseline-lets-known-calls-go-ahead-reported-so-only-new-calls-are-refused.md)).

An entry is a host, a host and port, `process:` and a program's file name or full path, `native:` and a library's
name, `tibrv:` and a Rendezvous service, `unix:` and a Unix socket's file name or full path, or `file:` and a file's
name, its path from the build's root, or its full path, to read; each exactly, or with `*` wildcards. A host takes `*` only at its start, before at least
two names: `*.stand-ins.example.com` matches every name below that domain, but not the domain itself; `*` alone, or
`*.com`, would match nearly anything, and stops the JVM. Programs unpacked to a new, randomly named folder each run,
as embedded-redis's are, are listed once in the summary, with `*` for the random part. An allowed call is still
reported, so the report always shows everything the code touched.

The settings file's `never` list names what must never be reached, in the same forms (`*.prod.example.com`,
`ledger.example.com:5432`, `process:kubectl`): a call to one is refused in every mode, `report` and `log` included,
whatever the settings, a test's allowance or the baseline allow, and reported as refused. It is a safety net for the
systems that matter most: production can stay unreachable even in a run whose mode lets everything else through.

Some libraries unpack a native library of their own to a temporary file and load it: SQLite's JDBC driver, Conscrypt
(which WireMock's web server uses for TLS) and Netty's native transports and DNS resolver. Refused, some fail
(SQLite; WireMock with "No Server ALPNProcessors") and some carry on without it (Netty). A `native:` entry with `*`
allows one, whatever its unpacked file is called.

### The settings file

The Gradle plugin names the project's `testing/airgap.yaml` to the agent, and makes it an input of each task it
guards, so changing it runs the tests again. In a build of several projects or modules, a project without its own
file gets the nearest one above it, up to the build's root, so one file at the root serves every module; the Gradle
plugin, the Maven extension and the agent itself all look the same way. Started any other way, the agent reads
`testing/airgap.yaml` in the folder the JVM starts in or the nearest folder above it up to its `root`, if there's one,
or the file its `settings` setting names. Its `mode` counts unless the run
gives one; its `allow` entries and the run's are all allowed.

The agent can't depend on a YAML library, so it reads the small part of YAML a settings file needs: keys with text,
lists in square brackets, and lists of `- ` items, each text or keys with text. Anything else, such as anchors, tags
or text over several lines, stops the run with the line it's on, rather than being read as something it isn't. It
checks the file by the schema's rules itself, and its tests hold those checks to agree with the schema, file by file.
A file that's named but missing, isn't YAML it can read, or breaks the schema's rules stops the JVM at start, saying
what's wrong. `production_hosts`, by default `.*p`, is the pattern of production machines' short host names: on one,
the agent stops the JVM before anything else (see [the decision](decisions/0085-the-agent-doesnt-start-on-a-machine-whose-host-name-matches-production-hosts-and-the-jvm-stops-saying-why.md)).
`production_profiles` names the Spring profiles that fail start-up (see
[Spring applications](#spring-applications)). `sql: record` has test runs record the SQL the application sends (see
[The SQL an application sends](#the-sql-an-application-sends)); a start by the test bench always does.

`packages` lists the project's own package prefixes, so the report names the project's line that made each call
however the agent is started; the run's `project` setting, and the Gradle plugin's `packages`, add to them. Without
them, the caller is the first frame outside the JDK, the agent, the test runner and the build tool, which may be a
library's.

`write_folders` lists folders outside the build's root that the tests may write in, each with its reason: absolute,
relative to the root, or under the home folder with `~/`. The plugin and the try-it script name the build's root
folder to the agent (its `root` setting); started any other way, the root is the folder the JVM starts in.

## The report

`build/airgap/<task name>/calls.jsonl` for each task (`build/airgap/calls.jsonl` when the agent is named by hand): one
JSON object per line, per call, checked against
[schema/airgap-report.schema.json](../schema/airgap-report.schema.json). Each line says:

- **what:** its kind (`host-lookup`, `tcp`, `udp`, `jndi`, `process`, `native-library`, `file-write`, `file-read`,
  `unix-socket`, `exit`, `tibco-rv`, and `database` for a JDBC connection that the test bench sent to a stand-in; `http`
  and `mail` are planned) and its target (host and port, URL, command, library or file);
- **what happened:** `refused`, `allowed` or `reported`. A `database` line says `redirected`, with the stand-in's URL
  in `redirected_to`. Its target is the database the connection was headed for, as
  `jdbc:<driver>://host:port/database`, so it holds no user name or password;
- **who:** the test that was running, and the first frame of the project's own code that made the call, with a
  trimmed stack;
- **where the address came from,** for Spring applications: the setting's name and the file and line it
  was read from;
- **which JVM:** the kind of run (test, application start, build, or a start by the test bench, for which the
  baseline doesn't count) and its Java version;
- **in the `log` mode:** the time, the thread, the whole stack, and the target's detail (a program's whole command,
  arguments included, or a Rendezvous transport's network and daemon).

**A report holds no credentials the agent can recognise.** Before a line is written, the agent replaces with `***`:

| What | Example |
|---|---|
| A URL's user name and password | `ldap://admin:hunter2@ldap.example.com` becomes `ldap://ldap.example.com` |
| A value whose name says it is a secret, in a query, a property or an argument | `?access_token=***`, `-Ddb.password=***`, `--password ***` |
| A value with the shape of a secret | A JSON Web Token, an AWS access key id, a GitHub or Slack token, a private key |

The test bench does the same to each request's query and body in `stand-in-exchanges.jsonl`. The agent can't
recognise every secret, and a report still lists the systems a project reaches. Treat reports as confidential, and
keep the CI artifacts that hold them only briefly.

No report must mean no risky calls, so the agent won't start if it can't write the report's folder, and a call whose
line can't be written is refused, whatever the mode or allowlist, with a message saying the report failed. A line is
written even from a thread that has been interrupted.

### The summary

Beside each report, `calls-summary.json` (`<name>-summary.json` for a report named otherwise,
[schema](../schema/airgap-summary.schema.json)) lists each distinct kind and target once, in order, with how many
calls there were, how many ended each way, and the tests and lines of the project's code that made them: the list of
everything the project depends on, for a person to confirm and give stand-ins. See
[The report is one line of JSON per call, with a schema, and feeds the connection list](decisions/0006-the-report-is-one-line-of-json-per-call-with-a-schema-and-feeds-the-connection-list.md).

### What a run was guarded with

Beside each report, `calls-run.json` (`<name>-run.json` for a report named otherwise,
[schema](../schema/airgap-run.schema.json)) holds the mode in force, the settings file read and every entry the
settings allow. The agent writes it as each JVM starts, in every mode, `off` too. The agent itself prints nothing, so
each plugin prints the file's contents after the run: a mode other than `refuse`, a wide allow entry or a nearer
settings file is then seen in every build's output, and a CI step can fail on it. See
[Keeping the guard on](guides/keeping-the-guard-on.md).

Several JVMs may write one report, and none knows which will end last, so each rebuilds the summary from the whole
report as it ends, from a shutdown hook, under the report's lock: the last to end leaves the summary of all of them.
A JVM that is killed writes no summary, but loses nothing, since the next to end rebuilds it from the report. The
agent reads its own lines with a small reader of its own, as it can't depend on a JSON library, and skips a line cut
short. A summary never disagrees with its report: with no report there were no calls, and an old summary is removed;
a summary that can't be written is removed too, since a wrong summary is worse than none.

Some libraries, sqlite-jdbc and Netty among them, unpack their native code to a new file each run, named with a random
id. In the summary, each such id in a native library's file name (a UUID, or eight or more digits) becomes `*`, so one
library is one target, and its name is the `native:` entry that would allow it. The report keeps each file's path.

### The SQL an application sends

Beside the report, `calls-sql.jsonl` (`<name>-sql.jsonl`, [schema](../schema/airgap-sql.schema.json)) records each
distinct SQL statement the application sends: in a start by the test bench always, and in a test run when
`testing/airgap.yaml` says `sql: record`. It is what the database stand-ins are checked against, and what a schema is
inferred from where none is kept ([the design](discovering-an-applications-database.md)). Where the project keeps
the schema, or the application's own migrations make it, the run itself is the check: each statement was sent to H2
with its real values against the real schema, and the record notes each one H2 rejected. Running the record again
can't do as well, since it holds each statement once, its values replaced.

A hook on every JDBC connection's and statement's methods that are sent SQL, and the stand-ins' own listener, see
each statement. Only the outermost on a thread is recorded, so one sent through a connection pool's wrapper, or the
stand-in's rewritten statement in H2 beneath it, is recorded once, as the application sent it. Each is recorded as its
**shape**: every string, number and typed literal a `?`, comments dropped, lists of values made one long, by a lexer
for its dialect. A statement it can't read to its end, one over 64 KiB, and one that may hold a credential without
quotes marking it (`IDENTIFIED BY`) are dropped, and only why is kept. Outside a test bench run, values bound to
statements are never read. Each
shape is written once, with the library it went through and the project's code that sent it; a statement the
database rejected adds a line with the error. Each prepared statement and result set is noted against the shape of
the statement it came from, so each column the application reads from results by its name (`getString("author")`) is
recorded against that statement, with the getter, which says something of its type; the value is never read. An
application that reads with `SELECT *` names few columns in its statements, and nearly all in its getters. After 20,000 shapes, recording stops and a line says so.

In a test bench run only, the stand-in's driver also writes to the record each run of a statement, with the values bound
to it by position and type. Each literal its shape made a `?`, such as `'ACTIVE'` or `300`, is written with its
value, by its place in the shape. The record also holds the rows it changed, and each result read, with the rows the
application moved to, whether it read to the end, and the first 200 values it read, each by its table and column. A
lookup read to its end with no row is a lookup that found nothing, and a result from `getGeneratedKeys` holds the
keys the database made. It holds every value, a password's too, since a test bench run's stand-ins hold only test data.
No other run records a value (see [The stand-in's driver records bound values, generated keys and
row counts only in test-bench
runs](decisions/0098-the-stand-ins-driver-records-bound-values-generated-keys-and-row-counts-only-in-local-start-runs-and-no-value-is-ever-committed.md)).
A statement seen before is known from its text at once, with no lexing and no stack, so recording costs little once
an application has sent its statements once.

## Knowing which test made a call

The JUnit Platform listener, registered automatically through Java's service loader, tells the agent when each test
class and each test starts and ends. A test class's set-up and tear-down (`@BeforeAll`, its constructor, Spring's
start-up, `@AfterAll`) are named by the class, and each test runs inside its class: it starts with what the class's
`@AllowCalls` allows, with those of its base classes and the classes it is nested in, and adds its own method's. The agent keeps the current test per thread, passed on to threads the test starts, which see it, and what it
allows, only while the test runs: a pool that outlives its test is neither allowed what the test was nor blamed for
its calls. Work handed to a shared thread pool loses that link, so every line also names the first frame of the
project's own code, which is enough to find the caller. The JDK's HTTP client (JDK 11 and later) is the exception:
it runs every request on its own threads, so the agent hooks where a request is handed to them (its private
`sendAsync` and its executor) and hands each task the sender's test, allowances and calling line. These two hooks
refuse nothing themselves, so the JDK route check doesn't count them as guarding a route.

Every line names the thread that made the call. A line with a test names the thread the test started on, and every
tag the test has: its own, and those of its class, feature or other containers (JUnit's `@Tag`, JUnit 4's categories,
Cucumber's tags). Threads a library starts during a test or a test class's set-up, as JGroups, Infinispan, GemFire's
peer discovery or a virtual thread do, outlive the test and so have none of their own; their calls name the test the
thread was started during and the thread it ran on (`thread_started_during`), and the tests running anywhere in the
JVM at the time (`tests_running`), so a call with no project code on its stack can still be traced to the test, or the
Spring start-up, behind it.

Cucumber scenarios are named by feature file, line and name (`features/orders.feature:12 Placing an order`), with
their tags: by the JUnit Platform listener when Cucumber runs on the JUnit Platform, whose tests carry their file and
line; and by a hook on Cucumber's own runner (`Runner.runPickle`, in Cucumber 4 and later) otherwise, as under
Cucumber's JUnit 4 runner. The hook covers the scenario's object factory starting too, where cucumber-spring starts
Spring.

JUnit 3 and 4 tests run by JUnit 4 itself (Surefire's JUnit 4 provider, Gradle's JUnit 4 runner, an IDE) are named
by the agent: it hooks JUnit 4's `RunNotifier`, which every JUnit 4 runner reports each test through, when the
application loads it (see [The agent names JUnit 4 tests itself, through a hook in JUnit 4's run notifier](decisions/0022-the-agent-names-junit-4-tests-itself-through-a-hook-in-junit-4s-run-notifier.md)).
`@AllowCalls` on those tests comes from `AirgapRunListener`, a JUnit 4 listener in `airgap-junit`, which the Maven
extension names in Surefire's `listener` property, after any the module names (not on TestNG, where that property
names TestNG's listeners; and Surefire 2.19 runs no custom listener). There is no class-level scope: calls in a
class's `@BeforeClass` and `@AfterClass` name no test.
JUnit 6 needs Java 17, so projects on JDK 8 to 16 use JUnit 5. The listener and extension are built against the JUnit 5
API, which JUnit 6 also runs.

## Spring applications

In old Spring applications, the dangerous addresses usually come from configuration, and the default profile is often
production: real hosts and passwords in a plain `application.properties`, with no profile at all. So the agent hooks
Spring's own classes, as it hooks JUnit 4's, reading them by reflection (see
[In Spring applications, the report names the setting and profiles behind each call, and a production profile fails start-up](decisions/0024-in-spring-applications-the-report-names-the-setting-and-profiles-behind-each-call-and-a-production-profile-fails-start-up.md)):

- **The setting behind each call.** The agent keeps each Spring `Environment` as it's made. At a call, it searches
  their property sources, in Spring's own order, for the property whose value holds the call's address, and records
  its name and, where Spring Boot knows it, where it was read (`class path resource [application.properties] - 3:21`)
  as the line's `setting`. A value that two properties share names the first.
- **The profiles,** as the line's `profiles`: those active in the environment that held the setting, or in the
  context refreshed last.
- **A stop on production profiles.** A context refreshed with an active profile named `prod`, `production` or `live`
  fails to start, with a message naming the profile, before it can reach anything. A project names its own list in
  `testing/airgap.yaml` (`production_profiles`); an empty list turns the stop off.
- **Configuration fetched at start-up** (Spring Cloud Config, Vault, a JNDI data source): a call made while
  `SpringApplication.run` or a context's refresh is running is marked `spring_start_up`, and the summary marks each
  system so reached, since the code itself may never name it.

Together these let an engineer write a test profile, one override per refused address with a stand-in or a dummy
secret, until a run's report is clean. Spring without Spring Boot gets the setting's name and the profiles, without
where the setting was read. The hooks are in Spring's classes, rewritten if and when the application loads them, so
the check at start can't prove them; the agent's own tests start Spring Boot 2.7 on every supported JDK instead.

## Living alongside other agents

The JVMs it joins often carry other agents: JaCoCo (coverage), PIT (mutation testing) and Mockito's inline mock maker.
The agent:

- **keeps its own copy of Byte Buddy** under its own package name, so it never clashes with the copy Mockito brings;
- **keeps its hooks when another agent rewrites a JDK class:** Mockito's inline mock maker rewrites `Socket` to mock
  it, and the hook is still there after;
- **lets Mockito attach itself on JDK 8,** where the attach API's library is loaded by JDK code that no JDK class
  loader loads: a library whose file is in the JDK's own library folder is the JDK's own, whoever asks for it
  ([decision](decisions/0017-a-native-library-whose-file-is-in-the-jdks-own-library-folder-is-the-jdks-own-whoever-asks-for-it.md));
- **lets test JVMs attach agents to themselves** (`-Djdk.attach.allowAttachSelf=true`, added by the plugin and the
  try-it script), so on JDK 9 and later Mockito attaches from inside the JVM instead of starting a second `java`
  program, which the agent would refuse
  ([decision](decisions/0018-test-jvms-let-agents-attach-to-themselves-so-mockito-starts-no-java-program.md)).

Each is proved in this repo's build, on every supported JDK: JaCoCo and Mockito's inline mock maker in a JVM whose
agent allows nothing, as a project's does (`OtherAgentsTest`, run by `otherAgentsOnJdk<version>`), and PIT, on JDK 11 and later as PIT needs, running a sample's tests in JVMs
it starts with its own agent and the airgap agent (`pitestUnderAgentOnJdk<version>`). Every bug PIT plants must be
caught, and the sample's call must be refused and reported in PIT's JVMs.

## Approval inside a company

One jar, Apache-2.0, built from source in this repo; its only dependency, Byte Buddy (Apache-2.0), is inside it. No
native code, no network access of its own, and it writes only to the build folder. Each release publishes a software
bill of materials, so a security review has everything in one place.

The Gradle plugin and the Maven extension write one thing outside the build folder: the AI assistant skills airgap
ships, into `.claude/skills/` and `.github/skills/` in the build's root, on each run. They replace only a skill they
wrote that nobody has changed, leave a folder they didn't write, and write nothing with `skills: false` in
`testing/airgap.yaml`, so a company that vets each skill first turns it off in one line (see
[The Gradle plugin and the Maven extension write the shipped skills into the project on each run](decisions/0081-the-gradle-plugin-and-the-maven-extension-write-the-shipped-skills-into-the-project-on-each-run-updating-only-their-own.md)).

## Testing it

The agent's value is a promise that no ordinary call gets past it, and its hooks reach into JDK internals that change
between versions. The most dangerous failure is a hook that silently stops matching, so the tests are built to make
that impossible to miss (see
[Every hook is proved on every supported JDK, and the agent checks its own hooks at start](decisions/0008-every-hook-is-proved-on-every-supported-jdk-and-the-agent-checks-its-own-hooks-at-start.md)):

- **Every hook, on every JDK it supports:** the build runs the agent's tests on JDK 8, 11, 17, 21 and 25, through
  Gradle's toolchains. Each hook has a test that makes the call and checks it was refused with the right exception, at
  once, and reported correctly.
- **Every route through the JDK, found by reading it:** on every supported JDK, a test reads all the JDK's own classes,
  builds who calls whom (through overriding methods, lambdas and callbacks too), and walks back from the JDK's last
  steps before each kind of call: its native connects, sends, lookups, process starts, library loads, exits, and file
  opens, deletes, renames, links and new folders. Every
  public JDK method it reaches without passing a hook must be on a reviewed list saying why it is safe. A new JDK that
  opens a new route fails the build instead of going unnoticed. It found the socket a `SocketChannel` hands out,
  `isReachable`, the JDK's own name checks and the foreign function API, all now hooked.
- **What the operating system saw:** in CI, on Linux, the agent's own tests run again under strace, which records
  every connection and packet, every program started and every library opened, by the test JVMs and every process
  they start. Anything to another machine, a program or a library that the agent didn't report as allowed fails the
  build: a way round the hooks shows up there, whatever route it took, even one nobody thought of. File writes aren't
  compared with it yet.
- **Every route to each kind of call:** plain sockets, NIO channels, asynchronous channels, `HttpURLConnection`, the
  JDK's HTTP client and JNDI; and the libraries old code most often uses, Apache HttpClient 4 and 5, OkHttp, Netty,
  and the PostgreSQL and MySQL JDBC drivers. Each library's call must be refused by the agent, fail as it would
  offline, and be reported with the right kind, on every supported JDK.
- **That nothing leaves the machine:** each test aims at an address reserved for documentation (`192.0.2.1`) or a name
  that can't resolve, and has a timeout well short of a network timeout, so a refusal that didn't happen shows as a
  failure.
- **The agent checks itself at start:** for every hook that applies to the running JDK, it makes a harmless call the
  hook must stop, or, where no call is harmless or none can be made on every system (ending the JVM, SCTP, the foreign
  function API, a SOCKS proxy's connection, the secure directory stream, and the hooks that refuse nothing), checks
  the methods are there to rewrite. If any hook isn't in place it refuses to start, naming the gap: a JDK it can't fully guard
  stops the run rather than being guarded partly.
- **With the other agents** in the same JVM: JaCoCo, Mockito's inline mock maker and PIT.
- **On real projects:** before a release, real open-source projects' tests run under the agent through the try-it
  script, on the JDKs they were written for: Spring PetClinic, the RealWorld example app, Halo and older Spring guides.
  Each must give the same results as without the agent, or fail only on a call the agent should refuse. These runs
  found that Mockito needs test JVMs to attach to themselves, and that unpacked native libraries need grouping and
  `*` entries.
- **On old code:** example old services in `example-applications/` (Spring with Gradle, Spring with Maven, plain Java), run end
  to end, whose report summaries must match saved, approved ones.
- **Mutation testing at a high bar:** PIT must kill at least 90% of the bugs it plants in the code that decides,
  refuses and reports calls, since a bug there means a call gets through.

## Its limits

- **Behind an allowed SOCKS proxy,** a client that speaks SOCKS itself, such as Netty's proxy handler, is seen only
  as the proxy, so every destination it reaches through it goes ahead. A JDK socket given a SOCKS proxy is judged by
  its destination as well as the proxy; a SOCKS proxy on another machine is refused, as any connection to one is.
- **Behind an allowed HTTP proxy,** the JDK's own clients, `HttpURLConnection` and the JDK 11 HTTP client, are
  judged by their real destination as well, and the report names both (see
  [Behind an HTTP proxy, the JDK's own HTTP clients are judged by their real destination as well as the proxy](decisions/0014-behind-an-http-proxy-the-jdks-own-http-clients-are-judged-by-their-real-destination-as-well-as-the-proxy.md)).
  Other clients, such as Apache HttpClient, OkHttp and Netty, connect to the proxy themselves and send it the
  destination as text, so only the proxy is seen: every destination behind an allowed proxy goes ahead for them.
- **Native code** loaded before the agent, or allowed with `native:`, or code that uses the JDK's internals to go
  round it, isn't caught.
- **An exit outside a test** isn't refused: with no `airgap-junit` on the tests' class path, or from a shared thread
  pool, the agent can't tell the project's exit from the test runner's.
- **Other programs on the machine that pass calls on** are reported, not refused: a connection to another program on the machine goes
  ahead, so a tunnel to a production database still reaches it, with a report line. A port is the JVM's own once any
  of its sockets has been bound to it, even after that socket closes, so a program later listening on that same port
  isn't reported. Unix sockets reached through native code (junixsocket, JNA, Netty's native transports) aren't seen
  by the hooks, though loading that native code is reported, and refused with `native_libraries: refuse`.
- **Programs other than Java** are refused at the point of starting, but if a start is allowed, the program runs
  unguarded.
- **Reads** are judged when a file is opened, not when it's looked at: `File.exists` and its kind still answer
  truthfully, so code that checks first gets a refused read rather than finding nothing. A file not yet added to git
  is refused until it is. Without git, or with an index the agent can't read, every file inside the build's root
  counts as in source control. Files read by native code aren't seen.
- **Shared drives** (`\\server\share` paths and mapped network drives) are opened by the operating system, not
  through the JVM's sockets, so the network hooks don't see them. Writing to one is reported, as any write outside
  the project is; reading isn't seen. A planned hook will refuse and report opening any file on a `\\server\share`
  path, and on drive letters the settings name as network drives (the JVM can't tell a mapped drive from a local one
  without native code).
- **On Windows,** the build's tests don't run: CI runs on Linux. The file hooks there go on Windows' own file system
  class, with the same methods; the check at start proves each is in place before anything runs.
- **File writes through native code,** or through a file system other than the JDK's default one (a library's own
  zip file system writes through the default one, so it is seen), aren't seen.
- **Gradle daemons are reused** between builds: the agent goes into the daemon's own settings, so a daemon started
  before it was added has to be stopped first.
- **It's no substitute for a secrets scan, or for network separation** where code can't be trusted; it's the safety net
  for runs on an engineer's own machine.

## Open questions

- **Non-Java projects** (Node, shell scripts) aren't covered.
