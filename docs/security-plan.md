# Security plan

For the airgap agent's maintainers, and for a company's security reviewer deciding whether to approve it. It lists
what two security reviews found, what is being fixed, what is planned and what must be done before version 1.0, and
the guide for adopters still to write. The work is tracked in [the backlog](../plan/airgap-backlog.yaml), under the
item the-agent-has-a-security-plan.

## What the agent is, and isn't

The airgap agent guards against **accidental** calls from old code, not against hostile code: see
[The airgap agent guards against accidental calls from old code, not against hostile code](decisions/0002-the-airgap-agent-guards-against-accidental-calls-from-old-code-not-against-hostile-code.md)
and [the design: what it guards against, and what it doesn't](design.md#what-it-guards-against-and-what-it-doesnt).
Code in a test JVM that wants to get round it can. Most findings below are about keeping that promise honest: making
the guard hard to switch off by mistake, making an unguarded run impossible to mistake for a guarded one, and making
sure the agent, its plugins and the local-start loop add no risk of their own to the machine and the build.

## What the reviews looked at

* **The provider's side:** the agent, the Gradle plugin, the Maven extension and plugin, the local-start loop and its
  stand-ins (the stand-in servers and the Postgres database server), the try-it scripts and the shipped skills: what
  each can be made to do by a project's settings, its code, another user on the same machine, or a tampered download.
* **The adopter's side:** what a company takes on when its builds run the agent: privileges, downloads, what the
  reports hold, which committed files can weaken the guard, and which runs go unguarded without failing.

Each finding below gives what and where, the risk, and the fix. Status is one of **being fixed** (in the working copy,
not yet released), **planned** (a backlog item), or **planned, before 1.0** (must be done before version 1.0).
Every finding marked as needed before 1.0 is done. The planned ones that remain don't hold up version 1.0.

## Being fixed: the local-start loop's Postgres stand-in

The local-start loop's `local-postgres-server` approach starts a real Postgres for a system, from Zonky's embedded
Postgres (see [Making the application start on its own](guides/local-start.md) and the backlog item
the-local-start-loop-stands-in-with-a-real-postgres). Postgres is a native process, so nothing it does passes the
agent. These six fixes are in the working copy, not yet released.

| Finding | Where | Risk | Fix |
|---|---|---|---|
| The application was given a trusted superuser | [`PostgresServer.java`](../airgap-test-bench/stand-in-servers/src/main/java/io/github/fiftieshousewife/airgap/localstart/databases/PostgresServer.java), [`PostgresProcess.java`](../airgap-test-bench/stand-in-servers/src/main/java/io/github/fiftieshousewife/airgap/localstart/databases/PostgresProcess.java) | As `postgres`, the application could run `COPY ... TO PROGRAM` or write files, out of the agent's sight; and any local user could connect | A login role `airgap`, not a superuser, with a random password, owns the databases; `scram-sha-256` only; listens on localhost only, with no Unix socket. The loop writes the user and password beside each address setting, and hides passwords in its logs |
| Native binaries were fetched with no check of the plugin's own | [`PostgresLibraries.java`](../airgap-test-bench/stand-in-servers/src/main/java/io/github/fiftieshousewife/airgap/localstart/databases/PostgresLibraries.java), [`ServerLibraries.java`](../airgap-test-bench/stand-in-servers/src/main/java/io/github/fiftieshousewife/airgap/localstart/databases/ServerLibraries.java), [`airgap-postgres.properties`](../airgap-test-bench/stand-in-servers/src/main/resources/io/github/fiftieshousewife/airgap/localstart/databases/airgap-postgres.properties) | A tampered or substituted jar in the build's repositories would be run as a native program | The SHA-256 of every jar, for every platform, is recorded when the plugin is built and checked before launch; the plugin's own code comes first on the class path |
| Zonky unpacked into the shared temporary folder | [`ServerLaunch.java`](../airgap-test-bench/stand-in-servers/src/main/java/io/github/fiftieshousewife/airgap/localstart/databases/ServerLaunch.java) | On Linux, another user could plant binaries there before the loop ran them | Binaries and data go under the loop's build folder |
| A host setting moved to localhost could keep production's port | [`StandInValues.java`](../airgap-test-bench/stand-in-servers/src/main/java/io/github/fiftieshousewife/airgap/localstart/StandInValues.java) | `localhost` with production's port can reach a tunnel to production | Host and port settings are required as a pair; setting names are matched as whole words |
| System ids went unchecked into file names and H2 URLs | [`ExternalSystem.java`](../airgap-test-bench/base/src/main/java/io/github/fiftieshousewife/airgap/localstart/settings/ExternalSystem.java) | An id could reach outside the build folder, or add settings to an H2 URL | Ids are limited to letters, digits, `.`, `_` and `-` |
| A start could connect to a port on this machine the loop didn't open | [`LoopRun.java`](../airgap-test-bench/loop/src/main/java/io/github/fiftieshousewife/airgap/localstart/LoopRun.java) | Tunnels and port-forwards on a developer's machine lead to production | The loop stops when a start connects to a port on this machine it didn't open, unless a new `local_ports` setting lists that port |

## Planned: for adopters

From the review of the adopter's side, ranked. Each is a backlog item under the-agent-has-a-security-plan.

| Finding | Where | Risk | Fix | Status | Backlog item |
|---|---|---|---|---|---|
| Code in a test JVM can switch the agent off | [`Gate.java`](../airgap-agent/src/main/java/io/github/fiftieshousewife/airgap/agent/Gate.java), [`AgentArguments.java`](../airgap-gradle-plugin/src/main/java/io/github/fiftieshousewife/airgap/gradle/AgentArguments.java) | `Gate.decidingStarts()` and `Gate.allowForThread()` are public and static on the bootstrap class path; test JVMs get `-Djdk.attach.allowAttachSelf=true`, so test code can attach an agent and undo the agent's changes; native code is never seen. A reviewer reading "refuses" may take it for a security boundary | The entry points that would let a call through refuse a caller outside airgap's packages, and marking the agent's own work is no longer public ([`GateCallers.java`](../airgap-agent/src/main/java/io/github/fiftieshousewife/airgap/agent/GateCallers.java)); the README and [the design](design.md) say it is an accident guard and name the ways round. Test JVMs still let agents attach to themselves: attaching one is deliberate, and Mockito and other libraries need it | Done | the-agent-cant-be-switched-off-from-test-code |
| A tampered jar compromises the build | The plugins and the agent | Plugins run with the build's privileges (the Gradle daemon or Maven's JVM, holding repository and publishing credentials), and the agent is first on the bootstrap class path of every test JVM | Publish the SHA-256 of every released jar in the release notes; guidance on pinning, Gradle's dependency verification, Maven's checksum policy `fail`, and checking PGP signatures | Planned | adopters-can-check-every-airgap-jar-they-run |
| The try-it scripts can run a planted jar, or bypass a company's repository | [`airgap-mvn.sh`](../tools/try-it/airgap-mvn.sh), [`airgap.init.gradle`](../tools/try-it/airgap.init.gradle) | The Maven script falls back to `/tmp/airgap-maven-<version>`, skips the download when files are there, and puts whichever `airgap-*` jar `ls` lists first on Maven's core class path: another user on a shared machine can plant one. The Gradle script defaults to Maven Central | The Maven script fetches into a folder made for the run, names each jar exactly, prints each one's SHA-256 sum and, given a file of sums, runs no jar that isn't listed; the Gradle script fetches through the build's own repositories, and from Maven Central only when asked | Done | the-try-it-scripts-run-only-the-jars-they-meant-to |
| Reports can hold secrets and a map of production | [`JndiUrls.java`](../airgap-agent/src/main/java/io/github/fiftieshousewife/airgap/agent/addresses/JndiUrls.java), [`ClientRequests.java`](../airgap-agent/src/main/java/io/github/fiftieshousewife/airgap/agent/spring/ClientRequests.java), [`Exchanges.java`](../airgap-test-bench/stand-in-servers/src/main/java/io/github/fiftieshousewife/airgap/localstart/servers/Exchanges.java) | Passwords are removed only from JNDI URLs; HTTP lines keep query strings; log mode records whole command lines; the loop's `stand-in-exchanges.jsonl` keeps request bodies. Reports are uploaded as CI artifacts and pasted into issues | Remove credentials (user information in URLs, password-like query parameters, secret-looking arguments) from every kind of line and from the exchanges log; guidance to treat reports as confidential and keep CI artifacts briefly | Done: credentials are replaced in every report line and in the exchanges log, by name and by shape ([`Secrets.java`](../shared/src/main/java/io/github/fiftieshousewife/airgap/shared/text/Secrets.java)); [the design](design.md) says to treat reports as confidential. The agent can't recognise every secret | reports-hold-no-credentials |
| Committed settings can weaken the guard | [`testing/airgap.yaml`'s schema](../schema/airgap-settings.schema.json), [`AgentArguments.java`](../airgap-gradle-plugin/src/main/java/io/github/fiftieshousewife/airgap/gradle/AgentArguments.java) | `mode: off`, `report` or `log`, wide `allow` entries, empty `production_profiles`, a nearer settings file in a subfolder, `-Dairgap.mode` in CI, and a folder named `x;mode=off` (backlog item the-agents-settings-cant-be-split-by-a-path) all weaken it quietly | Every run prints its mode, its settings file and what its settings allow, from the `calls-run.json` the agent writes beside each report; [Keeping the guard on](guides/keeping-the-guard-on.md) has a CI step that fails on any mode but `refuse` and a sample `CODEOWNERS` | Done | weakening-the-guard-is-seen-in-review-and-in-every-run |
| Unguarded runs look like guarded ones | The Maven extension, the Gradle plugin | Maven's `forkCount=0` and `exec:java` only warn; `guardJavaExec=false`; JVMs a test starts itself; the build's own JVM; and connections to this machine (tunnels) are only reported | A strict switch that fails the build on any unguarded run and on any `allowed_by: this-machine` line (the loop's own version is the `local_ports` fix above) | Planned | a-strict-switch-fails-any-unguarded-run |
| The local-start loop passes the developer's whole environment on | [`RunLocalStart.java`](../airgap-gradle-plugin/src/main/java/io/github/fiftieshousewife/airgap/gradle/RunLocalStart.java), [`ProcessStarter.java`](../airgap-test-bench/loop/src/main/java/io/github/fiftieshousewife/airgap/localstart/starting/ProcessStarter.java) | Cloud credentials in environment variables reach the application, which may use them through a route the agent doesn't see | Pass only the variables listed; say the loop is for developers' machines, never for CI that holds secrets | Planned | the-local-start-loop-passes-on-only-listed-variables |
| The skills read text the application controls | [the shipped skills](../.github/skills/), [`apm.yml`](../apm.yml) | Host and setting names in `calls.jsonl` can carry instructions to an AI assistant (prompt injection); the triage skill tells production only by name parts (`prod`, `prd`, `production`, `live`); APM installs by a release tag, which can be moved | Skills treat every report field as untrusted data and ask a person before any new allow entry; guidance to pin the APM dependency to a commit | Planned | the-skills-treat-reports-as-untrusted |
| Smaller gaps | The release, the loop | The software bill of materials must list Byte Buddy, shaded inside the agent jar; endpoint protection may block Postgres binaries unpacked under `build/`; Postgres needs shared memory; the try-it scripts' default version lags the release. If the Postgres child is killed outright its server may keep running; two loops for the same system share file names | The build fails if the agent's bill of materials doesn't list Byte Buddy; the guides cover endpoint protection and shared memory; the release script refuses a version the try-it scripts don't default to; a start stops the Postgres a killed loop left in its folder, only if it is a Postgres on that folder's data; each server holds its folder with a file lock, and a second loop uses another | Done | smaller-security-gaps-are-closed |
| The local-start loop's statement check runs H2 without the agent | [`CheckCommand.java`](../airgap-test-bench/schema-inference/src/main/java/io/github/fiftieshousewife/airgap/localstart/schemas/check/CheckCommand.java) | The check runs the pack, the schema file, rules' output and the application's recorded statements as H2's administrator in a JVM of its own, not under the agent, so a statement that links a table to another database (`CREATE LINKED TABLE`), compiles Java or reads and writes files would do so unseen | Refuse those routes by token before the check runs any statement, and in packs and rules wherever read; running the check under the agent is the recorded alternative ([the conformance plan's security section](conformance-layer-plan.md#security)) | Planned, step 2 of the conformance plan | an-oracle-application-starts-on-the-h2-stand-in |

## Planned: safeguards the JDBC redirect needs

[Under the local-start loop, a JDBC connection to a system's host goes to its stand-in, however the URL was built](decisions/0032-under-the-local-start-loop-a-jdbc-connection-to-a-systems-host-goes-to-its-stand-in-however-the-url-was-built.md)
makes the agent change where the application connects, for the first time, rather than only refusing.
[H2 stands in for a database only if every SQL statement the application is known to send compiles in H2](decisions/0033-h2-stands-in-for-a-database-only-if-every-sql-statement-the-application-is-known-to-send-compiles-in-h2.md)
records the application's SQL. Both are built under the backlog items
the-local-start-loop-redirects-jdbc-urls-built-in-code and h2-is-chosen-only-when-the-applications-sql-compiles-in-it,
and need these safeguards before they ship. Both records now state each one, so the code is held to them.

| Safeguard | Where the records say it |
|---|---|
| The agent checks every redirect's target is loopback and a port the loop opened, whatever the file of changes says | The first, "the agent checks every target itself" |
| A connection that matches no system stays refused: the hook fails closed | The first, "it fails closed" |
| Redirects only under the loop, and only in mode `refuse`; never in test runs | The first, "only under the loop, in refuse mode" |
| A process the application starts gets redirects only under the same loop | The first, "only under the loop, in refuse mode" |
| The `;` split in the agent's settings is fixed before the redirect ships, since the file of changes is named there | The first, "the agent's arguments can't be split by a path first" |
| Passwords removed from every URL form (`user:pass@`, `?password=`, `;password=`, Oracle's `user/pass@`) and from the driver's `Properties` | The first, "no password is written" |
| Literals in recorded SQL removed by a real lexer for each dialect; a statement that can't be lexed is dropped, not recorded | The second, under recording SQL |
| `sql.jsonl` is kept under `build/` and never committed | The second, under recording SQL |
| The migrations run in H2 under the agent, since H2 can run Java code (`CREATE ALIAS`) and read URLs (`RUNSCRIPT FROM`) | The second, "the migrations run in H2 under the agent" |

## To write: security notes for adopters

A guide for a company's security reviewer and for each adopting team, backlog item
the-agents-adopters-have-security-notes. Its outline:

1. **What the airgap agent is and isn't:** an accident guard, not a sandbox; what code in a test JVM can still do.
2. **What runs where:** the agent in each test JVM, first on the bootstrap class path; the plugins in the Gradle daemon
   or Maven's JVM; the local-start loop and its stand-ins, Postgres as a native process; the skills in an AI assistant.
3. **Every artifact fetched:** coordinates, licences (Zonky's embedded Postgres: Apache-2.0; the Postgres binaries: the
   PostgreSQL licence; SLF4J: MIT; Byte Buddy, inside the agent jar: Apache-2.0), how to check SHA-256 checksums and
   PGP signatures, and how to mirror them for a machine with no internet.
4. **Pinning:** exact versions, Gradle's dependency verification, Maven's checksum policy `fail`, APM at a commit.
5. **Network use:** only the artifact repository, at build time.
6. **Files to protect in review,** with a sample `CODEOWNERS`: `testing/**`, `.mvn/extensions.xml`, the plugin
   blocks in build files, the baseline.
7. **Known gaps, and how to make CI fail on each:** modes other than `refuse`, unguarded runs, connections to this
   machine, native code.
8. **Handling reports:** what they can hold, treating them as confidential, short CI artifact retention.
9. **The local-start loop's limits:** for developers' machines only; what its stand-ins can and can't do.
10. **The skills:** what they read, what they never do without a person.
11. **Reporting a vulnerability,** and which versions get fixes.
