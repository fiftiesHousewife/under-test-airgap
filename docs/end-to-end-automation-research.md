# Research: prior art for a fully automated local start ("one command, no questions")

For the maintainers. Extends, and doesn't repeat, `docs/prior-art-research.md`,
`docs/exploring-an-application-research.md`,
`docs/stored-procedure-stubs-plan.md` and the
conformance research. Licences and Maven Central coordinates below were read from each artifact's POM on
`repo1.maven.org`; Java versions from the class-file version of a class in the released jar, where it says
"(class file)". Anything else is marked as from documentation or unconfirmed.

Verdicts: **REUSE** = a dependency of the loop (which runs in the build, never in the agent); **BORROW** = re-implement
the idea or the file format; **LEARN-ONLY** = useful to know, nothing to take.

---

## Gap 1. Choosing each system's stand-in from the refused calls

| Prior art | Licence / Central / Java / offline | Mechanism | Verdict |
|---|---|---|---|
| [Quarkus Dev Services](https://quarkus.io/guides/databases-dev-services) | Apache-2.0; part of Quarkus; starts containers | The rule is purely declarative: **a datasource extension is on the class path and no URL is configured → start a stand-in of the database kind**; the image follows the "db-kind"; it is reused while its configuration is unchanged, and switched off per service or globally. | **BORROW the rule**, reversed: a refused call of a recognised kind gets its default stand-in unless the settings name another. No question asked; the settings file only records overrides. |
| Spring Boot `@ServiceConnection` / `ConnectionDetailsFactory` | Apache-2.0 | Each factory recognises a container (by type or image name) and produces the connection details the application's auto-configuration needs. | **BORROW** the shape: one small recogniser per protocol, chosen by what was refused (JDBC URL prefix, driver class, port, first bytes), each emitting the stand-in's settings. |
| [Speedscale](https://docs.speedscale.com/guides/replay/mocks) (commercial) | Proprietary; Kubernetes/proxy | Recording labels each outbound dependency with a detected technology ("Tech" column); in replay, every dependency is **Included (mocked) by default**; "Passthrough" sends unrecognised requests to the real host; the report gives a "Mock Accuracy"/responder-match rate. | **BORROW** the defaults and the measure: everything stood in by default, per-system override, and a *match rate* per stand-in in the report. Passthrough itself is the opposite of airgap's promise. |
| [Keploy](https://keploy.io/docs/keploy-explained/how-keploy-works/) | Apache-2.0; Go, eBPF (Linux) | In test mode "all dependencies automatically virtualized": an outgoing TCP stream is matched to a protocol parser ("integration packages") from its bytes, and unknown protocols fall back to fuzzy matching of recorded byte streams. | **BORROW** protocol recognition by first bytes for raw sockets the agent can't name (HTTP verb, TLS ClientHello, TDS pre-login `0x12`, Postgres startup message, LDAP BER `0x30`, SMTP waits for a greeting). Needs a listening stand-in on loopback to receive the bytes, since the agent refuses before any connection. Not reusable: eBPF, Linux, records real data. |
| [Parasoft Virtualize JDBC driver + controller](https://docs.parasoft.com/x/3VZdB) (commercial) | Proprietary | One JDBC driver wraps the real one, with per-connection modes **record / passthrough / virtualize / hybrid / failover** switchable without restarting the application; failover routes a query to the virtual asset when the live database throws. Records query *templates*, not data. | **BORROW** the mode vocabulary for each system in the settings (the agent already has refuse/log; "hybrid" and "failover" belong only to a team's readable test database, never by default). |
| [Spring Cloud Contract Stub Runner](https://docs.spring.io/spring-cloud-contract/reference/project-features-stubrunner/stub-runner-core.html) | Apache-2.0; `org.springframework.cloud:spring-cloud-contract-stub-runner:5.0.3` (Java 17); offline in `LOCAL`/`CLASSPATH` mode | Stubs travel as Maven artifacts with a `stubs` classifier, resolved by coordinates (`group:artifact:version:stubs:port`) from `~/.m2` or the class path, each started on a port. | **BORROW** strongly: a team publishes a *stand-in bundle* (HTTP stubs, procedure stubs, approved schema, kept rows) for a service to its internal Maven repository; the loop resolves it by coordinates and needs no question. This is the only distribution channel a locked-down machine already has. |
| [LocalStack](https://blog.localstack.cloud/localstack-single-image-next-steps/) | Was Apache-2.0; **now a single image needing an auth token; community repo archived** | Emulates AWS APIs in a container. | **LEARN-ONLY**: a warning that an emulator can become account-gated; airgap's stand-ins must stay in its own code. |
| Testcontainers | MIT; needs Docker | — | **LEARN-ONLY** (Docker is excluded). |

**What it adds up to.** No tool *chooses* a stand-in from failures; they either virtualise everything (Keploy,
Speedscale) or start one per configured client (Dev Services). For airgap the defaults can be total: JDBC → H2 in the
dialect the URL names; HTTP(S) → the stand-in server (answering recorded or generated responses, 404 when nothing is
known, and counting misses); any other recognised protocol → its embedded stand-in if the loop has one; anything else
→ kept refused and named in the report. A person is then needed only to *change* a choice, and the choice travels with
a bundle.

---

## Gap 2. Things only a person has: credentials, licence files, setup wizards, captchas

### A login user
| Prior art | Facts | Mechanism | Verdict |
|---|---|---|---|
| [EvoMaster auth](https://raw.githubusercontent.com/WebFuzzing/EvoMaster/master/docs/auth.md) | LGPL-3.0 (`org.evomaster:evomaster-client-java-controller:6.2.0`, POM read) | Users must exist in the database via an init script (`DbSpecification.withInitSqlOnResourcePath("/init_db.sql")`), and the clear-text credentials are given separately (`getInfoForAuthentication()`, `AuthUtils.getForDefaultSpringFormLogin()`), because "EvoMaster can read SQL data but cannot reverse-engineer hashed passwords". Login declared in `em.yaml` in the [Web Fuzzing Commons](https://github.com/WebFuzzing/Commons/blob/master/auth.md) format: login endpoint, then a cookie or a token taken from the JSON reply. It **cannot register a user itself**. | **BORROW** the declarative login format (WFC's licence not checked). Not REUSE: LGPL. |
| [Burp Scanner crawl](https://portswigger.net/burp/documentation/scanner/crawling) (commercial) | — | Crawls **unauthenticated first** to find login and self-registration; **self-registers a user by default**; optionally submits invalid usernames to reach recovery pages (never wrong passwords for given users, to avoid lockouts); then crawls once per credential set. | **BORROW**: if the explorer finds a registration form, use it before logging in; the stand-in keeps the row. |
| [Spring Security `DelegatingPasswordEncoder`](https://docs.spring.io/spring-security/reference/features/authentication/password-storage.html) | Apache-2.0 | Stored passwords are `{id}encoded`; `{noop}secret` is matched as plain text. | **BORROW**: for Spring Security 5+ applications, a seeded row `{noop}<generated>` logs in without computing any hash. |
| `spring-security-crypto` | Apache-2.0; `org.springframework.security:spring-security-crypto:5.8.16` is the last Java 8 line (7.2.0 current) | BCrypt, PBKDF2, SCrypt, Argon2 encoders. | **REUSE** in the loop to write a hash in the format the existing kept rows or column show (`$2a$10$…` 60 chars = bcrypt; 32/40/64 hex = MD5/SHA-1/SHA-256). jBCrypt (`org.mindrot:jbcrypt:0.4`, ISC-style) is the smaller alternative. |

**What airgap can do that none of these do.** The login request's SQL is already recorded: the statement it sends
names the user table, the column compared with the submitted user name, and the column read back as the password.
The loop can therefore seed one row (kept rows already exist for this), choose the hash format from (a) a
`DelegatingPasswordEncoder` prefix, (b) a hash-library call the agent sees (`BCrypt.checkpw`, `MessageDigest.getInstance("MD5")`
on the login path), or (c) the column's length, and hand the explorer the generated clear-text password. A last resort,
only in the stand-in world: call the application's own encoder bean found by reflection. Verify login the way ZAP
does (Gap 5).

### Captchas
- **reCAPTCHA**: Google publishes [test keys whose verification always passes](https://developers.google.com/recaptcha/docs/faq).
  Simpler for airgap: `www.google.com/recaptcha/api/siteverify` is an outbound HTTP call, so the HTTP stand-in answers
  `{"success": true}` (and a score for v3). **BORROW**; no key change needed.
- **Server-side image captchas** (Kaptcha, JCaptcha, SimpleCaptcha) keep the answer in the `HttpSession`; Kaptcha under
  `Constants.KAPTCHA_SESSION_KEY` or the `kaptcha.session.key` init parameter
  ([example](https://cnblogs.com/tv151579/p/3084882.html); constant's value unconfirmed). The explorer currently
  avoids `captcha`/`validatecode` URLs; instead the agent could read the session attribute the captcha servlet just
  set (`HttpSession.setAttribute` from a class whose name contains `captcha`) and give it to the explorer.
  **BORROW** (own design; no prior tool found does this).

### Licence files and setup wizards
No general prior art was found. What exists are per-product switches (Jenkins' `jenkins.install.runSetupWizard=false`
system property is the well-known example). **BORROW** the *catalogue* idea from OpenRewrite recipes / ZAP add-ons:
a declarative, versioned list of known products' switches, matched by class names on the class path, shipped as data.
For licence files, the agent already sees the failed file read and can name the exact path; forging a signed licence
is out of scope, so this stays a person's job, asked once and kept in the bundle.

---

## Gap 3. Stored-procedure stubs: drafts and recorded answers

The plan already settles Mockrunner, jOOQ's file format, Acolyte, Parasoft's workflow and the recording proxy. New
material:

| Prior art | Facts | Mechanism | Verdict |
|---|---|---|---|
| JDBC `DatabaseMetaData.getProcedureColumns` / `getFunctionColumns` | JDK | Parameters, directions, types, return value, for any driver. Oracle's `ALL_ARGUMENTS`, SQL Server's `sys.parameters`/`sp_sproc_columns`, Sybase's `sp_sproc_columns` underneath. | **REUSE** (no library) in the recording mode: signatures from a database the team may read, no data. |
| [SchemaCrawler](https://www.schemacrawler.com/) | **EPL-2.0 OR LGPL-3.0 OR GPL-3.0** (POM); `us.fatehi:schemacrawler:18.0.4` | Reads routines and their parameters with everything else; **offline snapshots** (`--output-format=ser`, then `--server=offline --database=x.ser`), but only readable by the same SchemaCrawler version. | **BORROW** the *offline snapshot* workflow (one command where the database is readable, a file used everywhere else) in airgap's own JSON. REUSE only under EPL-2.0 and only if a company's policy allows EPL. |
| [grammars-v4](https://github.com/antlr/grammars-v4) PL/SQL and T-SQL | PlSql: **Apache-2.0**; TSql: **MIT** (file headers read); runtime `org.antlr:antlr4-runtime:4.13.2` (BSD-3) | Full parse trees for `CREATE PROCEDURE/FUNCTION/PACKAGE`. | **REUSE in the loop** (not the agent) to read signatures, and the tables a procedure body reads and writes, from `.sql`/`.pks`/`.pkb` files kept in the repo; the agent's own lexer stays for calls. The generated parsers are large and slow; parse only the declarations' files. |
| [Microcks dispatchers](https://microcks.io/documentation/explanations/dispatching/) | Apache-2.0; containers | On import it **compares the variable parts across examples of one operation** and infers which inputs key the response (`URI_PARTS`, `URI_PARAMS`, `QUERY_ARGS`), computing a "dispatch criteria" fingerprint per example; `FALLBACK` gives a named default answer when nothing matches. | **BORROW** for drafts: from several recorded calls of one procedure, the parameters whose values vary *and* whose answers differ become the case key; the others are ignored; one case is marked fallback. |
| [WireMock recording](https://wiremock.org/docs/record-playback/) | Apache-2.0; `org.wiremock:wiremock-standalone:3.13.2` (Java 11, class file); 4.0 betas | `repeatsAsScenarios` (default true): identical requests with different responses become an ordered scenario, the last one repeating; `requestBodyPattern: auto` picks the matcher from content type; filters and `StubMappingTransformer`s edit stubs as they are written. | **BORROW** scenarios for procedures called repeatedly with the same arguments (sequence generators, `get_next_id`, queue pops). |
| [Mountebank proxies](https://www.mbtest.org/) | MIT; Node | `predicateGenerators` say which request fields become the recorded stub's predicates (`proxyOnce`/`proxyAlways`). | **BORROW**: a per-procedure setting naming key parameters, overriding the inferred ones. |
| Mockito's default answers | MIT | `RETURNS_DEFAULTS`/`RETURNS_SMART_NULLS`: a type-correct empty answer for any unstubbed call. | **BORROW** for a draft with no recording: return status 0, OUT numbers 0, strings null, cursors empty with the right columns (from the source or metadata), so the start goes on and the report names the guessed answer. |
| [tSQLt `SpyProcedure`](https://tsqlt.org/) / [utPLSQL](https://www.utplsql.org/) | Apache-2.0; `org.utplsql:utplsql-java-api:3.2.5` | tSQLt replaces a procedure with one that logs each call's arguments to a `<proc>_SpyProcedureLog` table and optionally runs a command. Neither drafts answers. | **LEARN-ONLY** (the call-log shape is already borrowed). |
| [Mining stateful service behaviour](https://arxiv.org/html/2510.18519v1) | Paper, CC BY 4.0; no code found | Partitions a trace by a *key payload*, infers a per-key state machine with kTail, answers by following it and substituting request values; 88% identical responses for LDAP vs 0.1–33% for earlier service-virtualisation methods. | **LEARN-ONLY** now; the route to procedures whose answer depends on earlier calls (insert-then-fetch). |
| IBM Rational Integration Tester's JDBC stubs, Parasoft's "hybrid" | Commercial | Record through a JDBC proxy against the live database, then replay. | Already borrowed by the plan. |

---

## Gap 4. Reviewing and accepting the inferred schema

| Prior art | Facts | Mechanism | Verdict |
|---|---|---|---|
| Liquibase `generateChangeLog` / `diffChangeLog` | **Liquibase 5.0+ is `FSL-1.1-ALv2`** (POM of `org.liquibase:liquibase-core:5.0.4`), not open source until each release's two-year conversion; **4.33.0 is the last Apache-2.0 release** and is what this repo pins | Writes a changelog from a live database; diffs two. | **REUSE 4.33.0 only**; record in a decision that 5.x can't be taken. |
| SchemaCrawler lint | Licence as above | Rules flagging tables without primary keys, nullable unique columns, etc. | **LEARN-ONLY** (a few rules worth re-implementing as warnings on the inferred schema). |
| Keploy's dynamic dedup ([docs](https://keploy.io/docs/server/sdk-installation/java/)) | Apache-2.0; `io.keploy:keploy-sdk:2.4.0`; JaCoCo | Per-test coverage from JaCoCo; a recorded test that adds no coverage is listed in `duplicates.yaml` and can be removed. | **BORROW** for *evidence*: keep, per inferred table and column, the statements and routes that implied it. |

**No tool accepts a schema automatically.** The defensible automatic policy, assembled from the pieces above and the
existing conformance levels: accept the inferred schema when (1) every statement the run sent compiles on it (already
measured), (2) a second run with a different crawl order infers the same schema (stability, as Gap 6), (3) no observed
value contradicts a type or constraint, and (4) each column is backed by at least one statement that names it rather
than only `SELECT *`. Anything failing goes in a short "needs a person" list instead of blocking the start; the
schema is a stand-in, so a wrong guess costs a later round, not data.

---

## Gap 5. Getting the application used: login, dangerous pages, entry points that aren't web pages

### Logging in and staying logged in
- **[ZAP Authentication Helper](https://www.zaproxy.org/docs/desktop/addons/authentication-helper/)** (Apache-2.0;
  `org.zaproxy:zap:2.17.0`, Java 17; calls home, see the earlier research). Browser-based authentication needs only
  a `loginPageUrl` and credentials and finds the fields itself; passive rules flag the authentication request (10111),
  the session token's response (10112) and a **verification request (10113), preferring URLs whose response contains
  the user name** ([blog](https://www.zaproxy.org/blog/2023-05-02-authentication-auto-detection/)). The
  [verification strategies](https://www.zaproxy.org/docs/desktop/start/features/authstrategies/) apply logged-in /
  logged-out regexes to every response, every request, both, or a polled URL. **BORROW** all of it; the explorer
  already knows the user name it seeded, so "a page showing the user name" is a free logged-in indicator, and "a
  response containing a password field or redirecting to the login URL" a logged-out one, then re-login.
- **Burp's crawler** identifies a location **by its content, not its URL**, after stripping volatile parts (tokens,
  cache busters), and records the *state-changing path* to a location instead of calling it non-deterministic.
  **BORROW** the content fingerprint: "landed on the login page's fingerprint" is logout; two URLs with one
  fingerprint are one page.
- Research crawlers: [Enemy of the State](https://www.usenix.org/conference/usenixsecurity12/technical-sessions/presentation/doupe)
  (USENIX Sec 2012) infers the server's state machine from the same request giving different responses;
  [Black Widow](https://www.cse.chalmers.se/research/group/security/black-widow) (IEEE S&P) combines navigation
  modelling, traversal and inter-state dependencies, reporting 63–280% more code coverage than other crawlers.
  **LEARN-ONLY**; their ideas fit the explorer's ordering.
- **Browsers.** Selenium and Playwright need browser binaries or drivers downloaded at run time: excluded. **HtmlUnit**
  (Apache-2.0; `org.htmlunit:htmlunit:4.21.0` is Java 8 by class file, 5.9.0 is Java 17) is a pure-Java browser with a
  JavaScript engine on Maven Central: **REUSE** in the loop for pages whose links and forms are built by script, as a
  second explorer mode. Crawljax (`com.crawljax:crawljax-core:5.2.3`, Apache-2.0, last published 2023, Selenium
  underneath): **LEARN-ONLY** (its state-abstraction function: page equality by DOM, or tree edit distance).

### Avoiding pages that restart, log out or send mail
**No prior tool detects destructive actions automatically.** Burp's docs and ZAP rely on scope exclusions
("logout.aspx") and recorded-login hygiene ("end the sequence without logging out"); Burp avoids lockouts only by
never sending wrong passwords for given users. This is where airgap is ahead, because the agent sees the effect
inside the JVM. **BORROW from nobody; build**: after each request, classify it by what it caused and add it to the
avoid list automatically:

| Effect seen by the agent | Meaning |
|---|---|
| `HttpSession.invalidate()` on the request's thread, or the session cookie changed | logout |
| `System.exit`/`Runtime.halt` refused, a servlet context or Spring context closing | restart or shutdown |
| A refused SMTP connection or `Transport.send` | sends mail (worth keeping as a behaviour, not repeating) |
| `UPDATE`/`DELETE` without `WHERE`, `DROP`, `TRUNCATE` on the stand-in | destroys reference data |
| A refused process start | runs a program |

Destructive database effects can additionally be undone: snapshot the H2 stand-in before a risky form and restore it
after (H2's `SCRIPT`/`RUNSCRIPT`, or a copy of an in-memory database). The explorer then needs no words to avoid.

### Entry points that aren't web pages
The earlier research lists each registry and trigger. Two additions:
- **[OpenTelemetry Java instrumentation](https://github.com/open-telemetry/opentelemetry-java-instrumentation/tree/main/instrumentation)**
  (Apache-2.0; `io.opentelemetry.javaagent:opentelemetry-javaagent:2.34.0`) has a maintained module per entry-point
  framework: `jms`, `kafka`, `rabbitmq-2.7`, `quartz-2.0`, `spring` (scheduling, integration, web services, RMI),
  `jaxws`, `jaxrs`, `rmi`, `camel-2.20`, `apache-elasticjob-3.0`, `xxl-job`, `powerjob-4.0`, `struts`, `jsf`,
  `wicket-8.0`, `tapestry-5.4`, `gwt-2.0`, `grails-3.0`, `vaadin-14.2`, `servlet`. Each module's
  `TypeInstrumentation` names the exact class and method where a message, job or call *enters*, by framework version,
  with tests. **BORROW** these as the list of advice points for "this entry point ran" (coverage of entry points),
  complementing the registries for "this entry point exists". Don't reuse the agent itself: two agents' advice on the
  same classes is untested, and it exports telemetry.
- **[Jandex](https://github.com/smallrye/jandex)** (Apache-2.0; `io.smallrye:jandex:3.6.1`, Java 8 by class file)
  indexes annotations across jars **without loading classes**. **REUSE** in the loop before the start to list
  `@MessageDriven`, `@Schedule`/`@Timeout`, `@WebService`, `@Path`, `@JmsListener`, `@KafkaListener`, `@Scheduled`,
  `@Stateless`/`@Singleton` and `@Startup` classes, so the run-time registry check knows what it should find, and a
  registered entry point the index missed (or the reverse) is a finding. SmallRye OpenAPI builds an OpenAPI description
  from such an index (`io.smallrye:smallrye-open-api-core:4.4.1`, Apache-2.0): optional REUSE to feed EvoMaster.
- **EvoMaster's driver** (start, reset, stop, auth) is the piece EvoMaster users write by hand. The loop already
  starts, resets (stand-in snapshot) and stops the application and knows the login, so it could *write* an EvoMaster
  driver. EvoMaster is LGPL-3.0, so only as a separately fetched tool the user chooses: **LEARN-ONLY** for shipped code.

---

## Gap 6. Approving recorded behaviours and deciding a run is good enough

| Prior art | Facts | Mechanism | Verdict |
|---|---|---|---|
| [insta](https://insta.rs/docs/quickstart/) (Rust) | Apache-2.0 | `INSTA_UPDATE`: `auto` (default; never writes on CI), `new` (pending `.snap.new` for review), **`unseen`** (writes snapshots never seen before without review, sends *changed* ones to review), `always`, `no`. | **BORROW** the policy names: in "one command" mode, new behaviours are accepted (`unseen`), changed ones are pending, and CI never accepts. |
| Keploy noise detection ([v0.8 docs](https://pkg.go.dev/go.keploy.io/server@v0.8.1)) | Apache-2.0 | At record time a deduplicated request is **sent a second time to the same instance**, and fields that differ are saved as noise; current docs add pattern-based detection (timestamps, ids) plus `noise` in `keploy.yaml`. | **BORROW**: replay each behaviour twice; scrub what differs; accept when the rest agrees. |
| Keploy coverage dedup | JaCoCo per test | Drop recorded tests that add no coverage. | **BORROW**: keep a behaviour automatically only if it adds a route, a SQL shape, a table, or coverage. |
| Diffy | (in earlier research) | Two primaries measure noise; a candidate's difference beyond it is real. | Already borrowed. |
| ApprovalTests | Apache-2.0; `com.approvaltests:approvaltests:32.2.0` | Reporters; the C++ port documents `AutoApproveReporter` and `AutoApproveIfMissingReporter` selected by `APPROVAL_TESTS_USE_REPORTER` ([docs](https://approvaltestscpp.readthedocs.io/en/latest/generated_docs/Reporters.html)); Java equivalents not confirmed. | **BORROW** "approve if missing" as the first-run policy. |
| java-snapshot-testing | MIT; `io.github.origin-energy:java-snapshot-testing-junit5:4.0.8` | Update by a system property. | LEARN-ONLY. |
| [FlakyCatch](https://arxiv.org/abs/2603.28452) | Paper | Detecting and handling flakiness in EvoMaster's generated REST tests, on 36 APIs. | **LEARN-ONLY**; read before writing the stability rule. |
| PIT mutation testing | Apache-2.0 | A test that kills no mutant adds nothing. | **LEARN-ONLY** for behaviours (too slow per run); fine as a periodic check. |
| Speedscale's responder match rate; ZAP's auth report ("No indication found of being logged in") | — | Quantified run quality. | **BORROW** as stop criteria. |

**A "good enough" run, automatically.** Borrowing from these and from fuzzing's saturation criteria: the run is good
when (1) the application started and stayed up; (2) login was verified by the logged-in indicator; (3) every outbound
call was answered or deliberately refused (stand-in miss rate 0, like Speedscale's 100% responder rate); (4) the
explorer saw no new route, SQL shape or table in its last N actions (a plateau); (5) every accepted behaviour agreed
across two replays after scrubbing. The report says which of the five failed, and that becomes the only question for a
person.

---

## Gap 7. Stand-in fidelity, and detecting wrong answers rather than stops

The conformance plan and its research already cover error translation (Spring's `sql-error-codes.xml`, Babelfish,
mssql-jdbc's state table), SQLancer and sqllogictest. Additions about *detecting* a wrong answer at run time:

- **Near-misses.** WireMock reports, for an unmatched request, the closest stubs and how they differ (`/__admin/near-misses`);
  Speedscale reports each responder miss. **BORROW** for every stand-in: a statement that compiled but whose
  procedure stub or recorded answer had no exact case gets a near-miss line ("answered from the fallback case;
  closest case differs in `p_region`").
- **Application-side symptoms** the agent can see without understanding the answer: an exception thrown through a
  framework's dispatcher (the OpenTelemetry advice points above already catch these per framework), an HTTP 5xx or an
  error page fingerprint (Burp-style), a `SQLException` caught and logged, `getUpdateCount()` read as 0 after an
  `UPDATE` the application expected to change a row, a `ResultSet` read past its end. Each ties a symptom to the last
  stand-in answer on that thread. **BORROW** (from OpenTelemetry's error capture), build the link.
- **Differential checks.** Parasoft's "hybrid/failover" and Diffy's three-way comparison are the run-time version of
  the conformance claims: where a team has a readable test database, replay approved behaviours on it and on the
  stand-in and report differences beyond noise. Already in the plans; nothing new to take.
- **Metamorphic checks inside H2** (SQLancer's TLP/NoREC, `com.sqlancer:sqlancer:2.0.0`, MIT, Java 11) find H2's own
  wrong answers, not dialect gaps; already noted.

---

## Extensibility patterns that worked

| Tool | Pattern | Lesson for the loop |
|---|---|---|
| WireMock | ~12 typed extension interfaces (`ResponseTransformerV2`, `RequestMatcherExtension`, `ServeEventListener`, `MappingsLoaderExtension`, Handlebars helpers…), registered programmatically or **discovered by `ServiceLoader`** from the class path ([docs](https://wiremock.org/docs/extending-wiremock/)) | A `ServiceLoader` SPI in the loop (never the agent) lets a team ship a recogniser, a stub answerer or a seeder as a Maven dependency. Version the interfaces (WireMock had to add `V2`s). |
| ZAP | Scripts typed by hook point (authentication, session, HTTP sender, active/passive rule) in JS/Groovy/Zest; the Automation Framework as YAML | Typed hook points worked; script engines didn't age well on the JDK (Nashorn left in JDK 15). Prefer Java SPIs plus data. |
| Microcks | Inferred dispatcher, overridable by a `SCRIPT` dispatcher (Groovy/JS) or API metadata files that survive re-import | Infer, let people override in a file, keep overrides across re-inference. |
| Keploy | One `keploy.yaml`: noise fields, filters, globals | Declarative first. |
| Spring Cloud Contract | Stubs as Maven artifacts | Distribution through Maven repositories. |
| EvoMaster | One driver class per application | The step users find hardest; the loop should generate it. |

---

## Ranked reuse / borrow table

| Rank | What | Verdict | For gap |
|---|---|---|---|
| 1 | Default-stand-in rule (Quarkus Dev Services) + per-protocol recognisers (Spring `ConnectionDetailsFactory`, Keploy's first-bytes parsing) | BORROW | 1 |
| 2 | Stand-in bundles as Maven artifacts with a classifier (Spring Cloud Contract Stub Runner) | BORROW | 1, 2, 3, 4 |
| 3 | Login seeding from the recorded login SQL + `{noop}` / `spring-security-crypto` hashes; Burp's self-registration | BORROW + REUSE `spring-security-crypto` | 2, 5 |
| 4 | ZAP's verification request (page showing the user name) and logged-in/out indicators; Burp's content fingerprints | BORROW | 5 |
| 5 | Side-effect classification of dangerous pages from inside the JVM, with H2 snapshot/restore | Build (no prior art) | 5 |
| 6 | Keploy's replay-twice noise + coverage dedup; insta's `unseen` policy | BORROW | 6, 4 |
| 7 | Microcks' dispatcher inference, WireMock's scenarios, Mockito's defaults for procedure drafts | BORROW | 3 |
| 8 | grammars-v4 PL/SQL (Apache-2.0) and T-SQL (MIT) with `antlr4-runtime` 4.13.2 | REUSE in the loop | 3 |
| 9 | Jandex 3.6.1 (Java 8) for a static entry-point index; OpenTelemetry modules as the advice-point catalogue | REUSE / BORROW | 5 |
| 10 | HtmlUnit 4.21.0 (Java 8) for script-built pages | REUSE in the loop | 5 |
| 11 | WireMock near-misses; reCAPTCHA `siteverify` answered by the HTTP stand-in | BORROW | 7, 2 |
| 12 | Liquibase pinned at 4.33.0 (5.x is FSL) | REUSE, pinned | 4 |
| — | SchemaCrawler (EPL/LGPL/GPL), EvoMaster (LGPL-3), Hoverfly-java (jar carries 7 native Go binaries, 53 MB, run from the temp folder), MockServer 9.x (Java 17, Apache-2.0, nothing beyond WireMock), Microcks, LocalStack, Speedscale, Parasoft, Tricentis OSV, Burp | LEARN-ONLY | — |

---

## Five lessons for the design

1. **Default everything; ask only to override.** Every tool that removed questions did it by a total default (Keploy
   and Speedscale virtualise *all* dependencies; Dev Services starts a stand-in whenever no URL is configured) plus an
   override file. The loop should never stop to ask which stand-in; it should pick, report the pick and the match
   rate, and let a settings file or a bundle change it.
2. **The agent's view from inside the JVM is the advantage the outside tools lack.** ZAP and Burp can't tell a logout
   or a mail-sending page from any other and fall back to exclusion lists; EvoMaster can't reverse a password hash.
   The agent sees `HttpSession.invalidate`, the refused SMTP call, the login's SQL and the hash library called. Use it
   to remove the "words to avoid" and "login details" questions entirely.
3. **Acceptance should be measured, not reviewed.** The automatic policies that exist are stability (Keploy's
   replay-twice, Diffy), novelty (Keploy's coverage dedup) and review only of *changes* (insta's `unseen`). Combine
   them, and turn what fails into a short named list rather than a gate.
4. **Distribute what a person once decided through Maven.** Spring Cloud Contract shows stubs as classified Maven
   artifacts work offline; for locked-down machines, a team's stand-in bundle (stubs, schema, kept rows, licence file
   path, login seed) on its internal repository is how "one command" survives the first person's answers.
5. **Watch the licences move.** Liquibase went to FSL at 5.0 and LocalStack to an account-gated image in 2026; EvoMaster,
   SchemaCrawler and Acolyte carry LGPL/GPL options. Pin the last permissive versions, keep the stand-ins' core in
   airgap's own code, and prefer borrowing formats and rules over depending on products.

## Not confirmed
- Whether ApprovalTests.Java has the C++ port's `AutoApproveIfMissingReporter`.
- ZAP's exact heuristics for verification and session auto-detection beyond "prefers responses containing the user name".
- Whether Keploy still replays requests twice in its current version.
- Kaptcha's default session key value; licence of the Web Fuzzing Commons auth format.
- Whether Burp has any automatic "destructive action" avoidance; the docs found describe none.
