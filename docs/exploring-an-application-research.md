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

## Finding every entry point from inside the JVM

Researched by agents from public sources and the agents' own source code; claims marked unconfirmed came from
documentation not re-read or from memory, and need checking before code depends on them.

**No tool lists an old application's entry points locally.** Only two agents list routes before any request comes:
Contrast's (commercial; it marks each route "discovered" at start and "exercised" once reached, and shows them only in
its own platform: [route coverage](https://docs.contrastsecurity.com/en/route-coverage.html)) and Datadog's
[dd-trace-java](https://github.com/DataDog/dd-trace-java) (Apache-2.0), whose endpoint collection waits for Spring's
`DispatcherServlet.onRefresh` and reads each `RequestMappingHandlerMapping`'s `getHandlerMethods()`: Spring MVC only,
sent only to Datadog. OpenTelemetry's agent works out a request's route as it is served
([`HttpServerRoute`](https://github.com/open-telemetry/opentelemetry-java-instrumentation/blob/main/instrumentation-api/src/main/java/io/opentelemetry/instrumentation/api/semconv/http/HttpServerRoute.java)),
which measures what was reached but can't list what wasn't. [Spring Boot Actuator's
mappings](https://docs.spring.io/spring-boot/api/rest/actuator/mappings.html) list Boot's routes, which old
applications don't have. EvoMaster discovers nothing: it reads an OpenAPI description the application already
serves. The static tools that write OpenAPI from code ([Respector](https://conf.researchr.org/details/icse-2024/icse-2024-research-track/137/Generating-REST-API-Specifications-through-Static-Analysis),
[AutoOAS](https://arxiv.org/html/2410.23873v1)) read Spring Boot and Jersey only. AutoOAS measured springdoc's run-time
reading at under a third of routes right, mostly because the services wouldn't start: what the local-start loop solves.

**One way covers every framework: wait until its registry is complete, then ask it.** Each framework keeps its routes
in a registry with a call that lists them, which an agent can make by reflection, keeping its own code free of the
framework's classes:

| Framework | Registry complete at | Listed by |
|---|---|---|
| Servlets 3.0+ | Start of the web application | `ServletContext.getServletRegistrations()`, each with `getMappings()` |
| Servlets 2.x | The container's start | Tomcat's `StandardContext.findServletMappings()`, Jetty's `ServletHandler.getServletMappings()`, Undertow's `DeploymentInfo.getServlets()`, or `web.xml` |
| Spring MVC 3.1+ | The end of `DispatcherServlet.onRefresh` | `getHandlerMethods()` on each `RequestMappingHandlerMapping`, as dd-trace-java does |
| Spring MVC configured in XML, and Spring's remoting exporters | The same | `AbstractUrlHandlerMapping.getHandlerMap()`, without HTTP methods (Spring 2.5's behaviour unconfirmed) |
| Struts 2 and WebWork | The end of `DefaultConfiguration.rebuildRuntimeConfiguration` | `getRuntimeConfiguration().getActionConfigs()`, by namespace and name (the 2.x package, and how wildcard actions are kept, unconfirmed) |
| Struts 1 | The end of `ActionServlet.initModuleConfig` | `ModuleConfig.findActionConfigs()` |
| JAX-RS, any implementation | A resource class loading | Its `@Path` and HTTP-method annotations, as OpenTelemetry reads them |
| Jersey 2, RESTEasy, CXF, Axis2 | Their start | `ResourceModel.getResources()`, `ResourceMethodRegistry.getBounded()`, `ServerRegistry.getServers()`, `AxisConfiguration.getServices()` |
| Grails, Micronaut, Vert.x, Tapestry 5, Wicket, Stripes, Play 1 | Their start | Each has one: `UrlMappingsHolder.getUrlMappings()`, `Router.uriRoutes()`, `Router.getRoutes()`, `getPageNames()`, the root request mapper, `UrlBindingFactory.getPathMap()`, `Router.addRoute` |

Two warnings from OpenTelemetry's code: asking every Spring handler mapping to match had "application-crashing
side-effects with grails", so it asks only the annotation ones; and each framework's API moves between versions
(Spring 5.3's path patterns, `javax` to `jakarta`). For BOS, the Struts 2 list has three more jobs a static reader
can't do: resolve each action's Spring bean id to its class, expand a wildcard name (`userAction_*`) into that class's
public methods, and list its setters as the fields to send.

**What else an explorer needs, per route:** the method selector (Struts 1's `DispatchAction` parameter, Struts 2's
wildcards and `action!method`, Spring's `MultiActionController`), the fields (form beans, setters, `validation.xml`),
and the state to send back (Struts' token, JSF's `javax.faces.ViewState`, Spring Web Flow's `execution`, Seam's `cid`,
`_csrf`). JSF, Wicket, Tapestry, Vaadin, ZK and GWT have views, not routes: their actions are postbacks carrying the
server's state, reached by an explorer that reads a page and posts it back, or drives a browser.

**The ways in that aren't HTTP**, each seen as it registers and triggered locally without its real system:

| Entry point | Seen at | Triggered by |
|---|---|---|
| Quartz 2.x (1.x unconfirmed) | Its `Scheduler` | `getJobKeys`, then `triggerJob`, with the scheduler on standby; a JDBC job store sends SQL to its `QRTZ_*` tables |
| Spring's `@Scheduled` (5.0.2+) | `ScheduledTaskHolder.getScheduledTasks()` | Running each task |
| `java.util.Timer`, `ScheduledExecutorService` | A hook on `schedule*`, keeping the task | Running it |
| Spring Batch, JSR-352 batch | `JobOperator.getJobNames()` | `start`, with new job parameters each time |
| EJB timers | `TimerService.getAllTimers()` (EJB 3.2) | A server's own API, or a call to the timeout method |
| EJB session beans | Every EJB 3.1+ bean is bound under `java:global/…`: a hook on `Context.bind`, or a walk of JNDI | A call through the container's proxy; EJB 2.x needs `ejb-jar.xml`, the server's binding files and `home.create()` |
| Message-driven beans, JCA inbound connectors | `ResourceAdapter.endpointActivation`, keeping its endpoint factory | `createEndpoint`, then a made-up message: no broker |
| JMS, Kafka, RabbitMQ listeners | `MessageConsumer.setMessageListener`; Spring's listener registries | A made-up message to the listener |
| Spring Integration, Camel | Polling adapters; `CamelContext.getRoutes()` (unconfirmed) | A message sent to the channel or route |
| SOAP (JAX-WS, JAX-RPC, Axis, CXF, Spring-WS) | `Endpoint.publish`, CXF's and Axis's registries | Requests made from the service's `?wsdl` |
| DWR, GWT RPC, Hessian, Spring's HttpInvoker, RMI | `dwr.xml`; the RPC servlets; `Registry.bind`; Spring's exporters | Calling the service's methods in the JVM |
| WebSocket | `ServerContainer.addEndpoint` (unconfirmed) | A local client |
| JMX operations | `MBeanServer.queryNames` | Invoking the application's own operations: "reload", "rerun", "purge" often send SQL |
| Mail, FTP and folder pollers | `Store.connect`, the FTP client, `Path.register` | A stand-in server, or a file dropped in the folder |
| `main` methods, batch scripts | The manifest's `Main-Class`, the scripts | A new JVM under the agent |

Code run at start (servlet context listeners, `load-on-startup`, `@Startup` singletons) already sends its SQL in the
loop's start; code run at the end (`contextDestroyed`, `@PreDestroy`) needs a clean shutdown, and code run when a
session ends needs a session made and ended. No tool was found that drives an old application's ways in that aren't
HTTP: EvoMaster drives RPC only through a hand-written driver, and Microcks mocks AsyncAPI channels, mostly Kafka.

**Which frameworks old estates hold.** No survey measures old estates. Snyk's 2018 report had Spring MVC at 36%, JSF
19% and Struts nearly 1 in 10, and Tomcat at 41% of servers, JBoss 15% and WebLogic, WebSphere and GlassFish at 5–6%
each ([Snyk 2018](https://snyk.io/blog/jvm-ecosystem-report-2018-platform-application)); by 2020 JSF was at 11%. Struts
has left the surveys but not the estates: [Sonatype counted](https://www.sonatype.com/blog/years-old-apache-struts2-vulnerability-downloaded-325k-times-in-the-past-week)
387,549 Struts downloads in one week in January 2026, about 98% of them versions past their end of life. So the order
to support: plain servlets (under everything), Spring MVC in XML and annotations, JSF, Struts 2 and Struts 1, then the
rest.

## Finding endpoints from the HTTP handling itself

The question: is there a way to list every endpoint an application answers, and the fields each one reads, that
works for any framework, without reading each framework's configuration or registry, and without an OpenAPI
document? Researched from public sources and from Apache Fineract's source at the version tried
(`aae4feb292`); claims about other tools come from their documentation.

### Fineract, the case that raised it

Fineract's API is JAX-RS on Jersey, behind one servlet mapped to `/api/*`. The servlet registry holds only that
mapping, so the explorer had no routes until it read Fineract's OpenAPI document. What its source shows:

| What | Where | What it means for discovery |
|---|---|---|
| Resources registered in code | `JerseyConfig.setup()` registers every Spring bean annotated `@Path`, found through `getBeansWithAnnotation` | No configuration file lists them. The annotations and Jersey's resource model do |
| WADL switched off | `property(ServerProperties.WADL_FEATURE_DISABLE, true)` | Jersey's own description of its resources, at `application.wadl` and in `OPTIONS` responses, is on by default ([Jersey's WADL support](https://eclipse-ee4j.github.io/jersey.github.io/documentation/latest/wadl.html)), but not here |
| One `POST` for many actions | `LoansApiResource` compares `?command=` with `"reject"`, `"approve"`, `"disburse"` and more, through `CommandParameterUtil.is`; 125 such comparisons in the source | The OpenAPI document has 93 operations with a `command` parameter, none with its values listed: they are only in the operation's prose. Annotations show the parameter, not its values |
| Bodies read as raw JSON | 78 resource methods take the body as a `String`; validators read each field by name through Gson's `JsonObject.has` and `get` (`JsonParserHelper`) | No class describes the body's shape. Neither annotations nor a type's setters show the fields |
| Accepted keys checked against a set | `FromJsonHelper.checkForUnsupportedParameters` calls `supportedParams.contains(key)` for each key sent; 308 calls in the source | One request with a made-up key makes the application look up its whole set of accepted keys |

So Fineract needs two things beyond the servlet mapping: its JAX-RS routes, and the fields and values each one
accepts. A route list alone, from any source, leaves out the second.

### The approaches

**1. Hooking dispatch at the bottom.** A hook on `HttpServlet.service` or the filter chain sees every request as it
arrives, in any framework built on servlets. It sees only requests something sent, so it can't list a route before a
request reaches it. What it adds, once the explorer sends a request:

* **Which handler a request reached.** A hook on the framework's lookup (Spring's `lookupHandlerMethod`, Jersey's
  resource method invoker) records the route template matched, as OpenTelemetry's agent does
  ([`HttpServerRoute`](https://github.com/open-telemetry/opentelemetry-java-instrumentation/blob/main/instrumentation-api/src/main/java/io/opentelemetry/instrumentation/api/semconv/http/HttpServerRoute.java)).
  The explorer can then tell a request that reached a handler from one that reached an error page.
* **The fields a handler reads.** While a request runs, the agent records each name passed to
  `getParameter`, `getParameterValues`, `getHeader` and `getHeaders`; whether the body was read raw through
  `getInputStream` or `getReader`; each class Jackson's `readValue` and `convertValue`, Gson's `fromJson` or JAXB's
  `unmarshal` is asked to build, whose properties are the body's shape; and each name read from a JSON tree
  (Jackson's `JsonNode.get`, Gson's `JsonObject.get` and `has`). A name read and found missing is a field the
  explorer didn't send, so the next request sends it. This is how EvoMaster's white-box mode finds query
  parameters, headers and body types its OpenAPI schema leaves out
  ([Advanced White-Box Heuristics for Search-Based Fuzzing of REST APIs](https://arxiv.org/abs/2309.08360),
  sections 3.4 and 4.4).
* **The values a handler accepts.** EvoMaster also sends a made-up query parameter and header
  (`EMextraParam123`), then records each collection looked up with that name and each string it is compared with.
  For Fineract, a `command` set to a made-up value is compared with every command the resource handles, one after
  another; a body with a made-up key makes `checkForUnsupportedParameters` look it up in the set of every accepted
  key. One request each shows them all. EvoMaster runs this for about a tenth of its search, and skips collections of
  more than 16 elements, to keep the cost down (same paper, section 5).

The reads are tied to a request by the thread serving it. Work handed to another thread (Servlet 3's asynchronous
requests, Spring WebFlux, a command queue) loses the link unless the hook follows the hand-over.

**2. Static analysis of the bytecode.** Read every class in the application's own jars and folders, with the ASM
library Byte Buddy already carries, before or as the application starts:

* **Annotations.** JAX-RS (`@Path` on classes and methods, `@GET` and the other method annotations, `@QueryParam`,
  `@FormParam`, `@HeaderParam`, `@BeanParam`, `@ApplicationPath`), Spring's `@RequestMapping` family, `@WebServlet`,
  Micronaut's `@Controller` and Quarkus's RESTEasy Reactive, which uses JAX-RS's. A JAX-RS sub-resource locator, a
  method with `@Path` and no method annotation, is followed to the class it returns; one that returns `Object` can't be
  followed. [Respector](https://conf.researchr.org/details/icse-2024/icse-2024-research-track/137/Generating-REST-API-Specifications-through-Static-Analysis)
  and [AutoOAS](https://arxiv.org/html/2410.23873v1) write OpenAPI this way for Spring Boot and Jersey;
  [smallrye-openapi](https://github.com/smallrye/smallrye-open-api) does it from a Jandex index of the annotations.
* **Request accessors.** Each constant passed to `getParameter`, `JsonObject.get` or a helper like Fineract's
  `extractStringNamed`, and each constant compared with a parameter. In a plain servlet that reads its own
  parameters this is direct. In Fineract the names sit in validator beans that resources reach through Spring's
  injection, so a static reader needs a call graph across interfaces and beans. A class-hierarchy call graph links
  every implementation of an interface, so it finds the names and attaches them to too many routes.

Static analysis lists a route that no request has reached, and runs none of the application's code. It misses routes
built in code (Spring's `RouterFunction`, Jersey's programmatic `Resource.builder`), prefixes set in configuration
(the servlet mapping, `spring.jersey.application-path`), and anything decided at run time. The trial of a static route
finder above missed every Struts action and every parameter.

**3. Reading each framework's registry at run time,** as the agent does for Spring MVC, servlets and Struts
([the decision](decisions/0067-the-agent-reads-an-applications-routes-from-each-frameworks-registry-at-run-time-once-it-is-complete-not-from-source-or-configuration-files.md)).
For the frameworks not yet read:

| Framework | Registry complete at | Listed by |
|---|---|---|
| Jersey 2 and 3 | `ApplicationEvent.Type.INITIALIZATION_FINISHED`, to an `ApplicationEventListener`; or the end of `ApplicationHandler`'s initialisation | `ApplicationEvent.getResourceModel()` ([source](https://java-browser.yawk.at/org.glassfish.jersey.core/jersey-server/3.0.0/org/glassfish/jersey/server/monitoring/ApplicationEvent.java)), or `ExtendedResourceContext.getResourceModel()` ([Javadoc](https://javadoc.io/static/org.glassfish.jersey.core/jersey-server/2.36/org/glassfish/jersey/server/ExtendedResourceContext.html)): resources, child resources, methods, locators, programmatic resources included |
| Jersey 1 | Its servlet's initialisation | Its `WebApplication`'s resource classes (unconfirmed) |
| RESTEasy | Its dispatcher's start | `ResourceMethodRegistry.getBounded()` |
| CXF | Each server's start | `ServerRegistry.getServers()`, then each endpoint's class resource information (unconfirmed) |
| JAX-WS | `Endpoint.publish`, or the container's start | The service's WSDL, at `?wsdl` |
| Spring WebFlux | Its handler mapping's start | `getHandlerMethods()`, as Spring MVC; functional routes through `RouterFunction.accept(RouterFunctions.Visitor)` ([Javadoc](https://docs.spring.io/spring-framework/docs/current/javadoc-api/org/springframework/web/reactive/function/server/RouterFunctions.Visitor.html)) |

A registry holds what was registered, however: Fineract's `getBeansWithAnnotation` loop and Jersey's programmatic
resources included, with the prefixes joined. Its cost is a hook per framework, proved on each one's oldest and newest
versions. A registry shows declared parameters (`@QueryParam`, the entity's type), not the fields read from a raw
body or the values a parameter accepts.

**4. Documents and configuration, as now.** An OpenAPI document, `web.xml`, `struts.xml`. Where one exists it is
the cheapest source and has examples a person wrote. Most old applications have none, and Fineract's has the
`command` values only in prose.

### What each finds

| | Dispatch hooks, while requests run | Static bytecode analysis | Registries at run time | Documents and configuration |
|---|---|---|---|---|
| Lists routes before any request | No | Yes, those declared by annotation | Yes, all registered | Yes, those written down |
| Routes built in code | When reached | No | Yes | Only if written down |
| Handlers no document describes | When reached | Yes | Yes | No |
| Prefixes from configuration | Yes | No | Yes | Partly |
| Declared parameters | When read | Yes | Yes | Yes |
| Fields read from a raw body | Yes, those read on the path run | Partly, through a call graph, attached to too many routes | No | Only if written down |
| Values a parameter accepts | Yes, with a made-up value | Partly, constants compared | No | Only in prose |
| Body shape from a bound type | Yes, the type built | Yes, the entity's type | Yes, the entity's type | Yes |
| Works for any framework | Any on servlets; the readers are libraries (Jackson, Gson, JAXB) | Any annotation-based one | One hook each | One reader each |
| Runs application code | Only what a request runs | None | The framework's listing call | None |
| Cost to build | Hooks on the request and three JSON and XML libraries, tied to a request by thread | A class-path scan, cheap; a call graph, costly and imprecise | A hook per framework | Done for OpenAPI |

### Existing tools

| Tool | Finds endpoints by | Finds fields by | For this use |
|---|---|---|---|
| [EvoMaster](https://github.com/WebFuzzing/EvoMaster), white-box | An OpenAPI document it is given | Instrumenting request accessors, Jackson and Gson, and comparisons with made-up names, as above | The field and value methods to copy. It finds no routes itself |
| [OpenTelemetry's agent](https://github.com/open-telemetry/opentelemetry-java-instrumentation) | The route of each request served | No | Names what was reached, as the dispatch hook would |
| [Contrast](https://docs.contrastsecurity.com/en/route-coverage.html), [dd-trace-java](https://github.com/DataDog/dd-trace-java) | Routes at start, from each framework's registry; Datadog's [API inventory](https://docs.datadoghq.com/security/application_security/api_posture/api_inventory/api_endpoints/) adds schemas seen in traffic, and a static Spring reader in preview | Schemas from traffic (Datadog) | Commercial platforms; the data goes to them |
| [Akto](https://docs.akto.io/traffic-connector/ebpf), [Levo](https://appsecsanta.com/levo-ai) | Traffic, captured by eBPF on Linux or from gateways | From the traffic | Need traffic that already exists; Linux only for eBPF |
| [OWASP ZAP](https://www.zaproxy.org/), Burp | Crawling links and forms | Forms on pages | Find nothing in an API with no pages, such as Fineract's |
| swagger-core's run-time scan, [springdoc](https://github.com/springdoc/springdoc-openapi), [smallrye-openapi](https://github.com/smallrye/smallrye-open-api) | JAX-RS or Spring annotations, or Spring's registry, when added to the application | Declared parameters and entity types | Need adding to the application's build, which local start doesn't change |
| [RESTler](https://github.com/microsoft/restler-fuzzer), [Schemathesis](https://github.com/schemathesis/schemathesis) | An OpenAPI document they are given | The document | Users of a document, not a source of one |

### How each fits the agent

* **Dispatch hooks** are hooks on library classes as they load, like the agent's Spring and Feign hooks: servlet
  request classes (each container's own, so matched by the interface they implement), Jackson, Gson and JAXB, named
  as text so the agent stays free of them. They run on Java 8 to 25. They cost something only on requests, only under
  local start.
* **Comparisons with a made-up value** need call sites in the application's own classes rewritten: each
  `String.equals`, `equalsIgnoreCase`, `Collection.contains` and `Map.get` replaced by one that records an argument
  equal to the made-up value. Byte Buddy's `MemberSubstitution` does this, for the application's packages only. The
  JDK's own `String` is never rewritten.
* **Static analysis** needs no hook: a scan at start of the classes in the application's own jars, with Byte Buddy's
  ASM. Annotations alone are cheap. A call graph is a project of its own, larger than the rest together.
* **Registries** follow [the decision](decisions/0067-the-agent-reads-an-applications-routes-from-each-frameworks-registry-at-run-time-once-it-is-complete-not-from-source-or-configuration-files.md):
  one hook each, by reflection, written beside the report with the routes already read.

### Recommendation

No single approach covers both halves. Routes come best from registries at run time, and fields and values come best
from hooks while the explorer's requests run. With no document, Fineract needs three pieces:

1. **Jersey's resource model, read at `INITIALIZATION_FINISHED`,** then RESTEasy's and CXF's registries, joined with
   the servlet mapping's prefix. This lists every one of Fineract's operations with its declared parameters, before
   any request. Where no registry reader matches, the JAX-RS and Spring annotations on the application's loaded
   classes are the fallback.
2. **The fields a request read, recorded while it runs:** request accessors, the class a body is bound to, and names
   read from a JSON tree. Each route's fields grow with each request, and the explorer sends what was read and
   missing.
3. **The values a field accepts, from a made-up value:** the constants it is compared with, and the collection it is
   looked up in. For Fineract this finds each `command` and each body's accepted keys in one request per operation.

Static call-graph analysis is left out. Its findings on Fineract would be less precise than the hooks', and it would
cost more than all three pieces together.

## What doesn't exist, and would be built

1. **Routes discovered from inside an application not on Spring Boot**: servlet and Struts mappings, JAX-RS resources,
   JMS listeners and message-driven beans, Quartz and other schedulers, file pollers, batch `main` entry points;
   written as a route list beside the report, and from it an OpenAPI or AsyncAPI skeleton. Agent hooks suit this.
2. **A harness for messages, schedules and files** with no broker: call a listener with a generated message, fire a
   trigger now, drop a file in a watched folder.
3. **A spider for old server-rendered UIs** that understands Struts tokens and JSF's view state.
4. **A differ for stand-in against real database** that measures noise, usable under adopters' licences.
5. **Each generated test tied to the statements it caused**, and to the tables whose rows it needed.
6. **Proof that EvoMaster's instrumentation and the airgap agent work in one JVM**: unknown until tried.

## A sketch of exploring a component under the agent

1. **Routes, from inside and outside.** Agent hooks note each mapping as it registers; a headless ZAP crawl finds
   what a user can reach. A route the crawl never reached is itself a finding.
2. **The tables, in order.** The stand-in's schema gives every table's foreign keys. Tables with none come first,
   then each table after the tables it refers to.
3. **Requests, in that order.** Each create is sent once its table's turn comes, and the SQL it caused shows the table
   it made a row in, or the lookup that found no row. A create's INSERTs become the way to make that table's rows,
   so the rows another endpoint depends on are made with SQL before it is sent. A GET, PUT or DELETE reads or changes
   only rows a create made. A fixed test user in the stand-in's reference data.
4. **Oracles.** Approved answers (status and body, scrubbed); the SQL shapes each test sent, from `calls-sql.jsonl`,
   and the rows it changed; what the service stand-ins were sent; any new refused call.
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
