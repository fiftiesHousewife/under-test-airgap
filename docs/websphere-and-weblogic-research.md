# Research: what local start needs for an application written for WebSphere or WebLogic

The local-start loop and the explorer work today for Spring Boot and plain main classes, started through the Gradle
and Maven plugins, with H2 standing in for the database through a hook on `Driver.connect` and on three vendors'
`DataSource.getConnection`. This report lists what changes when the application is an old one deployed to IBM
WebSphere (traditional or Liberty) or Oracle WebLogic. The backlog already holds three items for this:
`the-agent-discovers-what-an-application-expects-of-its-java-ee-server`,
`the-local-start-loop-runs-a-java-ee-application-with-its-servers-resources-stood-in-for` and
`try-local-start-on-an-application-written-for-websphere-and-one-for-weblogic`, plus
`local-start-starts-an-application-built-with-ant-or-deployed-to-an-application-server`. The findings below add detail
those items don't have yet.

"Uncertain" marks a claim this research could not confirm from a vendor page or the source. The two spikes at the end
are in the backlog as `the-agent-runs-on-ibms-jdks-and-in-open-liberty-with-a-stand-in-data-source` and
`a-weblogic-developer-install-runs-under-the-agent-with-a-stand-in-data-source`.

## Summary table

| # | Complexity | Why it matters for airgap | How hard | What it would need |
|---|---|---|---|---|
| 1 | Getting a server to run at all | The loop has to start the server on a locked-down machine with no Docker. Liberty comes from Maven Central; WebLogic and WebSphere traditional need a licence click-through, a login and a large install | Liberty: low. WebLogic: medium. WebSphere traditional: high | Liberty fetched as a Maven artifact and started by the loop. WebLogic and WebSphere traditional only where a team has one installed: the loop takes its home folder |
| 2 | Choosing which server stands in | Liberty can run many traditional WebSphere applications, but not EJB 2.x entity beans; WebLogic has no free open equivalent | Medium | A decision record: Liberty for WebSphere applications, the real WebLogic for WebLogic ones, an open server for plain Java EE; a check that names what the chosen server can't run |
| 3 | The JDK: IBM J9 and OpenJ9 | WebSphere traditional 9 runs only on IBM's Java 8 SDK (J9). Liberty recommends OpenJ9. The agent and its route checks are proved on HotSpot builds only | Medium, uncertain | Run the self-check and the JDK route check on IBM Java 8 and on Semeru 11, 17, 21; add a JDK to CI if they pass |
| 4 | OSGi boot delegation | Liberty and WebSphere traditional load their own code, the JDBC wrappers included, in OSGi bundles. Advice inlined there refers to airgap classes on the boot class path, which OSGi doesn't delegate to unless told | Low to medium | Set `org.osgi.framework.bootdelegation` (or its `.extra` form) to airgap's package in `bootstrap.properties` or on the command line; a test that a hooked bundle class runs |
| 5 | Data sources in the server's configuration, found by JNDI | The database's host and port live in `server.xml`, `config.xml` or `resources.xml`, not the application. The loop must read them to know what to stand in for, and change them to point at the stand-in | Medium | Readers for the three formats (already in the discovery item), and a writer that rewrites each data source for the run |
| 6 | How the server opens connections | Servers open connections through `XADataSource.getXAConnection` and `ConnectionPoolDataSource.getPooledConnection`, which airgap doesn't hook. The redirect may then never fire, and the real driver's connect is blocked by the network hooks instead | High | Either hooks on both, returning H2's XA and pooled connections wrapped as stand-ins, or (better) the configuration pointed at airgap's own driver; airgap's stand-ins module then needs a `ConnectionPoolDataSource` and an `XADataSource` |
| 7 | The server's own vendor code and wrappers | The server picks a helper by the driver's class (Liberty's `OracleHelper`, WebSphere's `DataStoreHelper`, WebLogic's wrappers that copy the vendor's interfaces) and calls Oracle-only methods. A stand-in proxy implements only `java.sql.Connection` | High | Configure the server with the generic helper and a generic driver type, so it never sees "Oracle"; for application code that casts to `OracleConnection`, a proxy that also implements the vendor's interfaces |
| 8 | Statement caching and wrapper layers in the record | Pools keep prepared statements across requests, and every wrapper class (`WSJdbcPreparedStatement`, WebLogic's generated wrappers) also implements `PreparedStatement`, so the bind and execute hooks fire in both the wrapper and the stand-in | Medium | Check that bound values are recorded once per execution through two layers; the "outermost statement on a thread" rule covers the SQL record, but not obviously the bind hooks |
| 9 | JTA, XA and container-managed transactions | Commits happen when the container ends the transaction, possibly as a two-phase commit, after the servlet returns. The request's window and the stand-in's reset both depend on when SQL really lands | Medium | Prefer non-XA (`ConnectionPoolDataSource`, or Liberty's `transactional` with one resource) so commit is a one-phase commit on the request's thread; check H2's XA support if XA can't be avoided |
| 10 | Threads | Requests run on server pools (WebLogic's self-tuning `ExecuteThread`s, Liberty's `Default Executor`), and work moves to other threads through `@Asynchronous` EJBs, work managers, CommonJ timers, EJB timers and message-driven beans. Matching by thread name misses that SQL, or takes another task's SQL as the request's | Medium to high | Keep one request at a time and the quiet gap; switch background work off in local-start runs (timers, MDBs); carry a request id across the server's executors (the open question already in the explorer plan) |
| 11 | Background SQL from the server | EJB persistent timers and some servers' own stores write to a database the server is configured with | Low to medium | Point that store at its own stand-in or switch it off, and keep it out of the explorer's mapping |
| 12 | Class loading in WebLogic and in EARs | WebLogic's filtering class loader and `prefer-application-packages`, EAR library folders and shared libraries deployed apart from the application change which jar a class comes from | Medium | The loop reads the EAR's class path and the server's shared libraries; the agent's own classes stay on the boot class path, which every loader reaches |
| 13 | Routes in each server | `ServletRoutes` reads the servlet registrations at the first `GenericServlet.init`. Liberty defers servlet start by default, so that hook may not fire at start. Routes don't carry a context root, and an EAR has several. JAX-RS (CXF, RESTEasy, Wink, Jersey), JSF, EJB web services and JAX-RPC aren't read | Medium to high | `deferServletLoad="false"` in the run's `server.xml`; the context root in each route; readers for Jersey's and CXF's resource models, from what the servers start |
| 14 | Login managed by the container | Form login through `j_security_check`, realms, LTPA tokens and user registries (LDAP) are in the server's configuration. airgap's `passwords=any` only covers Spring Security | Medium | Replace the registry with a local one (Liberty `basicRegistry`, WebLogic's embedded authenticator), with a user per role from the binding files; teach the explorer the `j_security_check` form |
| 15 | Other systems the server brings | IBM MQ through its resource adapter, WebLogic JMS, remote EJBs over IIOP or T3, LDAP. Each connects over TCP and is blocked, which stops the start | Medium to high | JMS to Liberty's embedded messaging or the in-JVM broker item; remote EJBs to recorded responses; T3 and IIOP reported by name in the discovery item |
| 16 | The deployment form | EARs with several WARs and EJB jars, `application.xml`, `ibm-web-bnd.xml`, `ibm-application-bnd.xml`, `weblogic.xml`, `weblogic-application.xml`; often built with Ant | Medium | A reader for each, already planned in the discovery item; IBM's binary scanner can make a Liberty `server.xml` from WebSphere's configuration |
| 17 | Start time and readiness | WebSphere traditional takes minutes to start, and "ready" is when each application has started, not when a port opens | Low to medium | Readiness from the server's own message (Liberty's `CWWKZ0001I`, WebLogic's `RUNNING` state) and a longer time-out |

## Each complexity, with sources

### 1. Getting a server to run at all

- **Open Liberty** comes from Maven Central as `io.openliberty:openliberty-runtime`, a zip, and the Liberty Maven plugin
  installs it from there ([Maven Central](https://central.sonatype.com/artifact/io.openliberty/openliberty-runtime),
  [the plugin's install docs](https://github.com/OpenLiberty/ci.maven/blob/main/docs/install-server.md)). IBM's
  WebSphere Liberty also has runtimes such as `com.ibm.websphere.appserver.runtime:wlp-javaee8` on Central
  ([repo1 listing](https://repo1.maven.org/maven2/com/ibm/websphere/appserver/runtime/wlp-javaee8/)); whether
  current versions are still published there is uncertain. This fits airgap's way of delivering through Maven, and
  needs no Docker.
- **WebLogic** for developers is a 626 MB installer, needs JDK 17 or 21 for 15.1.1, and is "intended only for
  development", with a licence to accept on first download
  ([Installing WebLogic Server for Developers](https://docs.oracle.com/en/middleware/standalone/weblogic-server/15.1.1/wlsig/installing-weblogic-server-developers.html)).
  A domain is then made with the Configuration Wizard or WLST. Container images are only on Oracle's registry, behind an
  Oracle login and a licence accepted in the browser
  ([Oracle's blog](https://blogs.oracle.com/weblogicserver/the-oracle-container-registry-has-gone-live),
  [the registry](https://container-registry.oracle.com/ords/ocr/ba/middleware/weblogic)). airgap can't fetch it for a
  developer; the loop can only take a home folder a team already has.
- **WebSphere traditional 9.0.5** must be installed with IBM's Java 8 SDK, through Installation Manager
  ([IBM: installing the SDK](https://www.ibm.com/docs/SSAW57_9.0.5/com.ibm.websphere.installation.nd.doc/ae/tins_installation_jdk.html)).
  A free development use limited to 2 GB of heap was found only on a translated IBM page; a "for Developers" edition
  exists for 8.5 ([IBM downloads](https://www.ibm.com/downloads/cas/QEJJBJWY)). Treat its free use as uncertain. It is
  the hardest to run on a developer's machine.

### 2. Choosing which server stands in

Liberty leaves out EJB 2.x entity beans, uses a different ORB (Yoko) and naming service, and some remote lookups that
work on traditional WebSphere fail on it
([IBM community: migrating EJB applications to Liberty](https://community.ibm.com/community/user/viewdocument/migrating-ejb-applications-to-websphere-liberty)).
The two IBM community guides found disagree on Liberty's EJB level, so check before relying on either. IBM's binary
scanner reports what an application needs that Liberty lacks and migrates XML bindings and `DataStoreHelper` settings
to Liberty ([What's new in the binary scanner](https://www.ibm.com/docs/en/SSRQNQ/applicationBinaryMigration/newInRelease.html),
[Configuration migration](https://www.ibm.com/docs/en/SSRQNQ/applicationBinaryMigration/generateConfig.html)). Its
licence for use inside airgap would need checking. WebLogic has no open server that runs its own APIs (`weblogic.*`),
which the backlog item already notes.

### 3. The JDK: IBM J9 and OpenJ9

WebSphere traditional 9 needs IBM's Java 8 SDK, 64-bit only (the IBM page in section 1). Open Liberty recommends an
OpenJ9 JVM, IBM Semeru, for start time and memory ([Open Liberty: Java SE support](https://openliberty.io/docs/latest/java-se.html)).
IBM's Java 8 replaces parts of the class library (ORB, JSSE, XML), so the JDK internals the hooks rewrite, listed in
`airgap-agent/.../airgap-agent/hooks/`, may differ; the route check `jdkRoutesOnJdk<version>` has never read an IBM JDK. Byte Buddy
detects J9 and supports it, and an IBM fix for stale methods after retransformation shipped in Java 8 SR3 FP12
([IBM APAR IJ06892](https://ibm.com/support/pages/apar/IJ06892)); a Byte Buddy issue reports attach failing on OpenJ9
([issue 1118](https://github.com/raphw/byte-buddy/issues/1118)), which doesn't affect `-javaagent`. Whether every hook
holds on J9 is uncertain until the self-check runs there. This is the first spike.

### 4. OSGi boot delegation

Liberty's runtime is OSGi (Equinox). Agent vendors report `NoClassDefFoundError` on Liberty until their package is added
to `org.osgi.framework.bootdelegation`, set in the server's `bootstrap.properties`
([Open Liberty bootstrap properties](https://openliberty.io/docs/latest/reference/bootstrap-properties.html),
[AppDynamics: OSGi infrastructure](https://help.splunk.com/en/appdynamics-saas/application-performance-monitoring/26.9.0/install-app-server-agents/java-agent/install-the-java-agent/agent-installation-by-java-framework/osgi-infrastructure-configuration),
[Broadcom on Liberty](https://knowledge.broadcom.com/external/article/199707/uma-agent-liberty-server-javalangnoclas.html)).
IBM fixed one such case by adding a package to Liberty's default list ([APAR PH68018](https://www.ibm.com/support/pages/apar/PH68018)).
Atlassian recommends the `.extra` property, so the default list stays
([Atlassian](https://confluence.atlassian.com/display/JIRAKB/Using+javaagent+with+JIRA)). airgap's advice is inlined
into the hooked class and calls `Gate` and friends on the boot class path, so a hook on Liberty's own
`WSJdbcPreparedStatement` (in a bundle) would fail the same way. WebSphere traditional also runs on Equinox, so the
same applies there; WebLogic doesn't use OSGi for its core. The fix is one property; the work is a test that proves it.

### 5. Data sources in the server's configuration

The database's host, port, user and driver are in Liberty's `server.xml` `dataSource` element, WebLogic's JDBC module
files referenced from `config.xml`, or WebSphere's `resources.xml`. The application only looks up a JNDI name. Liberty
chooses `XADataSource`, then `ConnectionPoolDataSource`, then `DataSource` when no `type` is given (JDBC 4.3 features;
the order differs for 4.2 and earlier), and lets a `type` and a `jdbcDriver` name any driver's class
([Open Liberty: relational database connections](https://openliberty.io/docs/latest/relational-database-connections-JDBC.html)).
Liberty takes `java.sql.Driver` as a type too (same page), which is the route to airgap's `AirgapDriver`. WebSphere
traditional requires the class to implement `ConnectionPoolDataSource` or `XADataSource`
([IBM: data sources](https://www.ibm.com/docs/en/SSAW57_8.5.5/com.ibm.websphere.nd.multiplatform.doc/ae/cdat_datasor.html),
[IBM messages](https://www.ibm.com/docs/SSEQTP_8.5.5/com.ibm.websphere.messages.doc/CONM.html)), so it can't take
`AirgapDriver` as it is. The readers are in the discovery item; the writer, which rewrites each data source for one run
only, is new.

### 6. How the server opens connections

airgap redirects at `Driver.connect` and at `getConnection` of Oracle's, Microsoft's and jTDS's data sources
(`ApplicationHooks.withJdbc`). Nothing hooks `getXAConnection` or `getPooledConnection`. Liberty's default for Oracle is
an XA data source (section 5), and WebSphere traditional always uses one of the two. Whether Oracle's
`getPooledConnection` passes through its own `getConnection` inside the driver is uncertain. If it doesn't, the real
driver connects, the network hooks block it, and the start fails with no stand-in. Two ways out:

- **Hook both and wrap H2's.** H2 has its own XA connection (`org.h2.jdbcx.JdbcXAConnection`); the stand-in would wrap
  the connection that `XAConnection.getConnection()` returns. Higher risk: the server also calls the vendor's helpers on
  it (section 7).
- **Rewrite the configuration to name airgap's driver.** Clean on Liberty and WebLogic, which take a plain driver. For
  WebSphere traditional, airgap's stand-ins module needs a `ConnectionPoolDataSource`. This is the better route.

### 7. The server's own vendor code and wrappers

Liberty's `OracleHelper` looks up and calls Oracle-only methods by reflection: `getDefaultRowPrefetch`,
`setSessionTimeZone`, `isProxySession`, `clearDefines`, `setLobPrefetchSize`, `setEndToEndMetrics` and more
([OracleHelper.java](https://github.com/OpenLiberty/open-liberty/blob/integration/dev/com.ibm.ws.jdbc/src/com/ibm/ws/rsadapter/impl/OracleHelper.java)).
A stand-in proxy that implements only `java.sql.Connection` fails these. WebSphere traditional does the same through
its `DataStoreHelper`s, with a `GenericDataStoreHelper` for drivers it has no helper for
([IBM: data access portability](https://setgetweb.com/p/WAS70/Data_access_portability_features676.html)). WebLogic's
wrappers support "all extension methods exposed as a public interface in the vendor's JDBC driver", so application code
can cast a pooled connection to `oracle.jdbc.OracleConnection`, or reach the physical one through `getVendorConnection`
([WebLogic: API extensions](https://docs.oracle.com/cd/E21764_01/web.1111/e13726/thirdparty.htm),
[WebLogic: physical connections](https://docs.oracle.com/en/middleware/fusion-middleware/weblogic-server/14.1.2/jdbcp/phys_conr.html)).
WebSphere's equivalents are `WSCallHelper` and `WSJdbcUtil.getNativeConnection`
([IBM: extensions to data access APIs](https://www.ibm.com/support/knowledgecenter/en/SSEQTP_9.0.5/com.ibm.websphere.base.doc/ae/rdat_cextiapi.html)).
Rewriting the configuration to airgap's driver (section 6) keeps the server's helpers generic. Application code that
casts to Oracle's types still needs a stand-in proxy that also implements those interfaces, which is a change to
`StandInConnection` and its statement proxies. Old Oracle applications do this often (for `ARRAY`, `STRUCT`, LOBs).

### 8. Statement caching and wrapper layers in the record

Each pooled connection keeps a cache of prepared statements, 10 by default in Liberty, WebSphere traditional and
WebLogic ([Liberty dataSource](https://openliberty.io/docs/latest/reference/config/dataSource.html),
[WebSphere cookbook](https://publib.boulder.ibm.com/httpserv/cookbook/WebSphere_Application_Server-WAS_traditional-Java_Database_Connectivity_JDBC.html),
[WebLogic tuning](https://docs.oracle.com/cd/E17904_01/web.1111/e13737/ds_tuning.htm)). A cached statement is
prepared once and executed for many requests, so a record that ties bound values to the `prepareStatement` call would
lose them; airgap's bind hooks fire on every setter, which helps. `SqlHooks` instruments every class that implements
`PreparedStatement`, so both the server's wrapper and the stand-in record each setter. `SqlRecord` keeps only the
outermost statement on a thread; whether `BindAdvice` does the same is not clear from the code read. Setting the cache
to 0 in local-start runs is the safe default.

### 9. JTA, XA and container-managed transactions

With container-managed transactions the commit happens after the bean method or servlet returns, and with XA it is a
prepare and a commit through `XAResource`. The explorer's window already runs to the last byte, so a commit before
the response ends is inside it. Liberty's `transactional` setting and a one-resource transaction give a one-phase
commit ([Liberty dataSource](https://openliberty.io/docs/latest/reference/config/dataSource.html)). XA with two
resources (a database and JMS) means a transaction manager log, and recovery at the next start that replays work
against the stand-in. Using non-XA stand-ins avoids it. H2's XA support exists but how well it holds under a real
transaction manager is uncertain.

### 10. Threads

WebLogic runs all work managers' requests on one self-tuning pool of up to 400 threads by default, and offers
`commonj.work` and `commonj.timers` for work on other threads
([WebLogic: administering server environments](https://docs.oracle.com/en/middleware/standalone/weblogic-server/14.1.1.0/cnfgd/administering-server-environments-oracle-weblogic-server.pdf)).
WebLogic also renames its threads as their state changes (`[ACTIVE]`, `[STANDBY]`, `[STUCK]`), so a thread's name is not
fixed even within one thread's life (from the ThreadPoolRuntimeMBean's states; the renaming itself is from experience,
uncertain from a vendor page). The stand-in records `Thread.currentThread().getName()` (`SqlValues`). Within one
request the name holds, so matching by name still works for work done on the request's thread. It fails for
`@Asynchronous` EJB methods, message-driven beans and work submitted to a work manager, whose SQL runs on another
thread, perhaps after the response. The explorer plan already lists carrying a request id through an application's own
thread pools as an open question; servers add their own executors to that question.

### 11. Background SQL from the server

EJB persistent timers need a database (Liberty uses `DefaultDataSource` unless told otherwise), and WebLogic can keep
JMS and transaction logs in a JDBC store. That SQL runs on timer threads at any time. In a local-start run it should
go to its own stand-in, or the timers should be off, so it doesn't enter the mapping. The quiet gap between requests
catches some of it.

### 12. Class loading in WebLogic and in EARs

WebLogic's filtering class loader, set by `prefer-application-packages` in `weblogic.xml` or
`weblogic-application.xml`, lets an application use its own copy of a library the server also has. EARs add a `lib/`
folder, `Class-Path` entries in manifests and shared libraries deployed apart from the application. airgap's classes
on the boot class path are reached by every loader that delegates to its parent, which WebLogic's do. The loop's job
is to find the class path (for the static discovery and for the schema inference that reads classes), not to change
loading. Uncertain: whether Liberty's application and shared-library loaders delegate a non-`java.*` boot class; if
not, the hooks on the application's driver class fail as in section 4.

### 13. Routes in each server

- `ServletRoutes` reads `getServletRegistrations` once the first servlet's `init` runs. Liberty defers loading a
  servlet until its first request by default (`deferServletLoad`, default true)
  ([Open Liberty: webContainer](https://openliberty.io/docs/latest/reference/config/webContainer.html)), and WebSphere
  traditional has the same setting. With no servlet marked `load-on-startup`, no route is read before the explorer
  starts. The run's `server.xml` should set it to false.
- `ServletRoutes` already leaves out `weblogic.` and `com.ibm.ws.` servlets, but a route holds no context root. An EAR
  has a context root per WAR, from `application.xml` or the server's binding files. The explorer needs it in the
  address.
- JAX-RS: WebLogic 14.1.1 runs Jersey 2.29 built in
  ([WebLogic: RESTful web services](https://docs.oracle.com/en/middleware/standalone/weblogic-server/14.1.1.0/restf/intro-restful-service.html)).
  Liberty's `jaxrs-2.x` features use Apache CXF and `restfulWS-3.0` and later use RESTEasy
  ([Open Liberty: restfulWS-3.0 changes](https://www.openliberty.io/docs/22.0.0.9/reference/jaxrs-dif.html)); its
  JAX-RS 1.1 came from Apache Wink ([IBM: deploying JAX-RS to Liberty](https://www.ibm.com/support/knowledgecenter/SSEQTP_liberty/com.ibm.websphere.wlp.doc/ae/twlp_dep_jaxrs.html)).
  None of these registries is read today. Reading the annotations on the application's resource classes would cover
  all four, at the cost of missing resources added in code.
- JSF pages, EJB web services and JAX-RPC endpoints (common in old WebSphere applications) have their own registries.
  The research table in `docs/exploring-an-application-research.md` already notes that EJB 2.x needs `ejb-jar.xml`
  and the binding files.

### 14. Login managed by the container

Form login posts to `j_security_check` with `j_username` and `j_password`; the user registry is in the server's
configuration (Liberty's `basicRegistry` or `ldapRegistry`, WebLogic's security realm with its embedded LDAP
authenticator, WebSphere's federated repositories), and roles map to groups in `ibm-application-bnd.xml` or
`weblogic.xml`. airgap's `passwords=any` hooks only Spring Security (`LoginHooks`). In a local-start run the loop would
replace the registry with a local one holding a user per role, with a password set in its settings, and teach the
explorer the `j_security_check` form. An LDAP registry left in place is blocked by the JNDI hooks, which stops the start; that is
correct, but the console should say which setting to change.

### 15. Other systems the server brings

IBM MQ is reached through its resource adapter over TCP; WebLogic JMS runs inside the server, so a local domain needs
no stand-in for it unless the application uses a foreign JMS server. Remote EJBs to other servers use IIOP or T3. The
agent blocks each as TCP; it doesn't yet name T3 or IIOP, which the discovery item plans. JMS stand-ins depend on
`the-local-start-loop-stands-in-for-message-brokers-inside-the-jvm`; on Liberty, its embedded messaging engine
(`wasJmsServer`) could take MQ's place by a change to `server.xml`. Remote EJBs need recorded responses, like the
stored-procedure stubs.

### 16. The deployment form

An EAR has `application.xml` (each module and its context root), and the servers' own files: `ibm-web-bnd.xml`,
`ibm-ejb-jar-bnd.xml`, `ibm-application-bnd.xml` for WebSphere, `weblogic.xml`, `weblogic-ejb-jar.xml` and
`weblogic-application.xml` for WebLogic. They bind each resource reference to a JNDI name the server's configuration
defines. Liberty reads WebSphere's binding files, and IBM's scanner migrates bindings
([What's new in the binary scanner](https://www.ibm.com/docs/en/SSRQNQ/applicationBinaryMigration/newInRelease.html)).
The loop needs these to link "the application's `jdbc/OrdersDS`" to "the server's data source at host:port", which is
what the stand-in is chosen from. Many such applications are built with Ant from committed jars, which the Ant item
covers.

### 17. Start time and readiness

The loop counts an application ready today by Spring Boot's events or a main class running. A server is ready when
each application in it has started: Liberty logs `CWWKZ0001I` per application, WebLogic reports a `RUNNING` state.
WebSphere traditional's start is measured in minutes, so the time-out needs to scale. Uncertain: the exact figures,
which depend on the machine.

## Recommended order of work

1. **Spike: the agent on IBM's JDKs and inside Liberty** (below). It settles sections 3, 4 and part of 12, which
   decide whether anything else is worth doing.
2. **Liberty from Maven Central, started by the loop**, with a run's `server.xml` written by the loop
   (`deferServletLoad="false"`, boot delegation, statement cache 0, timers off) and readiness from Liberty's messages.
   Try it on a plain WAR first, with no EJBs.
3. **Data sources pointed at airgap's driver by configuration**, not by hooking pooled and XA connections: Liberty with
   `type="java.sql.Driver"`, then a `ConnectionPoolDataSource` in the stand-ins module for WebSphere traditional and
   for any server that insists on one.
4. **Routes with context roots, and JAX-RS by annotation**, so an EAR's WARs and REST resources are explored.
5. **Container login** with a local registry and the `j_security_check` form.
6. **The discovery item's readers** for `config.xml`, `resources.xml`, the binding files and `application.xml`, feeding
   steps 2 to 5 instead of a person's settings.
7. **The real WebLogic**, where a team has one, through its home folder, with the same rewritten configuration. Then
   the real WebSphere traditional, last.
8. **Threads and asynchronous work**: the request id carried across server executors, once the simpler cases run.
9. **Oracle's own types through the stand-in** (casts to `OracleConnection`), driven by the first application that
   needs them.

## Spikes that settle the biggest unknowns

1. **The agent on J9 and in Liberty, with a stand-in data source.** Run the agent's self-check and
   `jdkRoutesOnJdk<version>` on IBM Java 8 and on Semeru 17. Then start Open Liberty from Maven Central on Semeru, with
   the agent in `jvm.options`, a sample WAR whose data source names an Oracle host, and `server.xml` set two ways: the
   Oracle driver (expect the XA route and `OracleHelper` to show sections 6 and 7 failing, and see how) and airgap's
   driver as `java.sql.Driver`. Record whether boot delegation is needed, whether every statement and bound value
   reaches `calls-sql.jsonl` once, and how long the start takes. One to two days.
2. **The same WAR on a WebLogic developer install**, where a maintainer can download it: the agent in the domain's
   start script, a JDBC module naming airgap's driver, and a page that casts to `OracleConnection`. This shows what
   WebLogic's wrappers do with a stand-in, and whether its renamed threads and work managers break the matching. One
   day, once the install is done.
