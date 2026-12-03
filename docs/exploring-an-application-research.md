# Research: tools that explore a whole application from outside

For the maintainers. What exists for discovering every route into a running Java application (UI, HTTP APIs,
messaging, schedulers, files) and exercising its variants, for the behaviour suite in
[the cycle](discovering-an-applications-database.md#the-end-state-migrations-and-the-real-database). Gathered by an
agent from public sources; repository activity as of the research. Where a claim couldn't be confirmed, it says so.

## Summary

No open-source tool discovers every route into an old Java application without a description of its interface and
then exercises all its variants. The pieces exist. The strongest is Java-native: **EvoMaster's white-box mode**, which
instruments the JVM, tracks SQL, writes JUnit, and calls nothing outside. Its gap is the one that matters most here:
for REST it needs an OpenAPI description, which old applications rarely have. The airgap agent can fill that gap,
since it can see route mappings from inside the JVM.

## Ranking for this use

| Rank | Tool | Why | Try on |
|---|---|---|---|
| 1 | [EvoMaster](https://github.com/WebFuzzing/EvoMaster), white-box | JVM-based; writes JUnit; tracks SQL and inserts its own rows; mocks external HTTP services on loopback; no telemetry; experimental AsyncAPI and web-front-end modes. LGPL-3.0. Needs a hand-written driver that starts, resets and stops the application ([whitebox.md](https://github.com/WebFuzzing/EvoMaster/blob/master/docs/whitebox.md)) | REST, with an OpenAPI description made by the agent or from a crawl; then AsyncAPI |
| 2 | [OWASP ZAP](https://www.zaproxy.org/blog/2026-07-06-client-spider-now-recommended/), Client Spider and traditional spider, headless | Finds pages and forms in server-rendered UIs without a description; its traffic can be turned into one. Apache-2.0. ZAP calls home; `-silent` is meant to stop it, but has missed a case ([FAQ](https://www.zaproxy.org/faq/what-calls-home-does-zap-make), [blog](https://www.zaproxy.org/blog/2025-10-21-zap-was-not-so-silent/)) | UI |
| 3 | [Schemathesis](https://github.com/schemathesis/schemathesis) | Property-based, stateful (create → read → delete), writes replayable cassettes. MIT, Python. Telemetry not confirmed either way | REST, as a second generator |
| 4 | [Jazzer](https://github.com/CodeIntelligenceTesting/jazzer) or [JQF](https://github.com/rohanpadhye/JQF) | Coverage-guided fuzzing in the JVM, with a deterministic regression mode in JUnit; reaches file and message entry points HTTP tools can't | Batch files, message handlers called directly |
| 5 | [ApprovalTests.Java](https://github.com/approvals/ApprovalTests.Java) | Holds approved answers, with scrubbers for what varies. Apache-2.0 | Everywhere |
| 6 | Diffy's idea ([opendiffy](https://github.com/opendiffy/diffy), [Twitter's, archived](https://github.com/twitter-archive/diffy)) | Two primaries measure noise; the candidate's differences beyond it are real. The right oracle for stand-in against real database; neither version can be adopted (non-commercial licence; archived), so copy the idea | The flush-out run |
| 7 | [CATS](https://github.com/Endava/cats) | Broad negative testing; can fuzz raw request templates without a description. Apache-2.0; its jar needs Java 25 | REST |
| 8 | [Tcases for OpenAPI](https://github.com/Cornutum/tcases/blob/master/tcases-openapi/README.md) | Deterministic JUnit and REST Assured from OpenAPI; no state chains | REST |
| 9 | [Microcks](https://github.com/microcks/microcks), [Specmatic](https://github.com/specmatic/specmatic) | AsyncAPI-driven, but need brokers in containers; Specmatic's Kafka and JMS support is paid | Messaging, if EvoMaster's falls short |
| 10 | [RESTler](https://github.com/microsoft/restler-fuzzer) | Stateful REST fuzzing; telemetry on by default; .NET and Python; needs a description | — |

Not suitable: Keploy (needs Linux eBPF, or an account on Windows, and records real traffic, so data); GoReplay (records
data); GraphWalker, Dredd and Twitter's Diffy (archived); Crawljax (stale); Diffblue Cover and Burp Suite
(commercial).

Finding routes where there is no description: [springdoc-openapi](https://github.com/springdoc/springdoc-openapi) and
[Springwolf](https://springwolf.github.io/docs/introduction/supported-protocols) build OpenAPI and AsyncAPI from Spring
Boot's mappings and listeners; [mitmproxy2swagger](https://github.com/alufers/mitmproxy2swagger) turns captured
traffic into OpenAPI, the only route for applications not on Spring Boot.

## Static route finders, tried

Two tools list an application's routes from its source without running it.
[OWASP Noir](https://owasp-noir.github.io/noir/usage/supported/language_and_frameworks/) is a Crystal program, not on
Maven Central; its docs disagree on whether it reads Struts 2. It wasn't tried.
[OWASP Attack Surface Detector](https://owasp.org/projects/attack-surface-detector)'s engine is on Maven Central as
`com.github.secdec.astam-correlator:threadfix-ham` (last released in 2022), and reads JSP, Spring MVC and Struts for
Java. It was run on two trial applications:

| Application | Routes found | What it missed |
|---|---|---|
| [Books-Management-System](https://github.com/withstars/Books-Management-System), Spring MVC | 34 paths from the controllers' annotations | Every parameter: none was found for any route |
| [BOS logistics](https://github.com/RayXBuilds/BOS), Struts 2 with Spring | 17 to 19: its JSP files only | Every Struts action. Its actions are Spring beans with wildcard names (`userAction_*`), which it doesn't follow; the local-start loop's explorer found 82 routes |

It also fetches the DTD each `struts.xml` names from `struts.apache.org` as it reads the file: a call to the internet
from a tool meant to read local source, which a locked-down machine refuses, and which made it read no Struts
configuration at all until the `DOCTYPE` was removed. It brings Hibernate and log4j with it. So it is no source of
routes for the loop: what old applications register at run time, read from inside the JVM, is.

## What doesn't exist, and would be built

1. **Routes discovered from inside an application not on Spring Boot**: servlet and Struts mappings, JAX-RS resources,
   JMS listeners and message-driven beans, Quartz and other schedulers, file pollers, batch `main` entry points;
   written as a route list beside the report, and from it an OpenAPI or AsyncAPI skeleton. Agent hooks suit this.
2. **A harness for messages, schedules and files** with no broker: call a listener with a generated message, fire a
   trigger now, drop a file in a watched folder.
3. **A spider for old server-rendered UIs** that understands Struts tokens and JSF's view state.
4. **A differ for stand-in against real database** that measures noise, usable under adopters' licences.
5. **A new SQL shape as a reward** for any fuzzer, and each generated test tied to the statements it caused.
6. **Proof that EvoMaster's instrumentation and the airgap agent work in one JVM**: unknown until tried.

## A sketch of a component fuzzer under the agent

1. **Routes, from inside and outside.** Agent hooks note each mapping as it registers; a headless ZAP crawl finds
   what a user can reach. A route the crawl never reached is itself a finding.
2. **Inputs.** EvoMaster white-box for HTTP and AsyncAPI, Schemathesis as a second opinion, Jazzer for payloads that
   are parsed. A fixed test user in the stand-in's reference data.
3. **Oracles.** Approved answers (status and body, scrubbed); the SQL shapes each test sent, from `calls-sql.jsonl`,
   and the rows it changed; what the service stand-ins were sent; any new refused call.
4. **Reward.** New code covered, and a new statement shape, table or column, which is what finds the schema.
5. **The flush-out run.** The approved suite on two stand-ins (to measure noise) and on the real database; a difference
   beyond the noise is an edge case for the dialect rules or the schema guess.

## Candidate applications for a trial

Each was cloned and searched for `CREATE TABLE`, Hibernate's schema creation, Liquibase and Flyway; none was built or
run.

| Application | Build, Java, database | Schema in source? | Notes |
|---|---|---|---|
| [Books-Management-System](https://github.com/withstars/Books-Management-System) | Maven WAR; Spring MVC 4.2 with JdbcTemplate; Java 8; MySQL | The application never creates it; a `library.sql` dump sits at the root, unused by the code | Apache-2.0. Delete the dump for the trial and keep it as the answer the inferred schema is scored against |
| [BechDo e-marketplace](https://github.com/soumyadip007/E-Marketplace-for-buying-and-reselling-products-Web-Project-Using-JSP-Servlet-Jstl-Security-Jdbc) | No build tool: an Eclipse web project with jars in `WEB-INF/lib`; Java 8; MySQL | None | Apache-2.0. Shows the no-build-file case |
| [Doctor-Patient-Portal](https://github.com/mdtalalwasim/Doctor-Patient-Portal-AdvanceJavaWebProject) | Maven WAR; servlets; MySQL | None | No licence: trial privately only |
| [BOS logistics](https://github.com/RayXBuilds/BOS) (stretch) | Maven, several modules; Struts 2, Spring 4, Hibernate 5 with `hbm.xml`, Quartz, a SOAP client | Created by Hibernate unless switched off | Rich in calls the agent refuses; no licence |

All are small. No mature open-source Java application was found that leaves its schema entirely to someone outside
it.

## Not confirmed

Whether Schemathesis or CATS send telemetry; whether Microcks supports JMS; whether SoapUI's open-source edition has
security scans; whether RESTest writes JUnit; whether Burp's free edition has the crawler; whether WebExplor's code was
released; whether EvoMaster's agent and the airgap agent work together.
