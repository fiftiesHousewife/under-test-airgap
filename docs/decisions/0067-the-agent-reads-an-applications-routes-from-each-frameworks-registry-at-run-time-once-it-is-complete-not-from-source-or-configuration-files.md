---
status: proposed
decision-makers: Airgap maintainers
group: How it works
---

# The agent reads an application's routes from each framework's registry at run time, once it is complete, not from source or configuration files

## Context and Problem Statement

Local start's explorer finds an application's pages by following links, forms and addresses in its pages' scripts.
It can't reach a page no link names: an administration page, an action reached by a guessed id, an endpoint only
another system calls. Each page it misses is SQL left unsent, so it is also missing from the inferred schema and from
the behaviours ForTesting's tests replay.

Every web framework keeps a registry of its routes, and each registry has a call that lists them once the framework
has started. Two tools that read routes from source were tried on real applications
([Static route finders, tried](../exploring-an-application-research.md#static-route-finders-tried)):

| Application | Routes the static tool found | What it missed |
|---|---|---|
| Books-Management-System, Spring MVC | 34 paths | Every parameter |
| BOS, Struts 2 with Spring | 17 to 19, its JSP files only | Every Struts action. The explorer found 82 routes |

## Considered Options

* **Read each framework's registry from inside the JVM, once it is complete, by reflection**  
  The registry holds what the application registered at run time, however it was configured: annotations, XML,
  Spring beans named by wildcard, code. The agent already runs in the JVM and already hooks application classes as
  they load. Each framework needs its own hook at the point its registry is complete, and each hook is proved on the
  oldest and newest version of its framework. Reflection keeps the frameworks' classes out of the agent's own code,
  as its Spring and Feign hooks do. Datadog's dd-trace-java (Apache 2.0) reads Spring MVC's routes this way, at the
  end of `DispatcherServlet.onRefresh`.
* **Read source and configuration files before the application starts**  
  It needs nothing running. But it sees only what is written down in the forms it knows: it missed every Struts
  action and every parameter in the trials above. It must also follow each framework's configuration rules itself,
  and one tool fetched a DTD from the internet while reading `struts.xml`, which a locked-down machine refuses.
* **Record only what is served, as OpenTelemetry's agent does**  
  It names the route of each request served, so it shows what was reached. It can't list what wasn't, which is the
  explorer's whole problem.
* **Read an OpenAPI description or Spring Boot Actuator's mappings**  
  Old applications have neither.

## Decision Outcome

Proposed: the agent reads an application's routes from each framework's registry at run time, by reflection, once
that registry is complete, and writes them beside its report under local start. The explorer tries every route listed
and names each one no request reached.

Spring MVC comes first: its annotation and XML mappings, at the end of `DispatcherServlet.onRefresh`. Servlets come
next, then Struts 2 and Struts 1, which need each action's Spring bean resolved to its class and each wildcard name
expanded into that class's methods.

### Consequences

* Good: the explorer reaches pages no link names, so more of the application's SQL is sent, its schema inferred more
  fully, and its behaviours tested.
* Good: a route the explorer never reached is named, so a person can give it the values it needs.
* Bad: a hook for each framework, at the point its registry is complete, which can move between versions (Spring 5.3's
  path patterns, `javax` to `jakarta`). Each is tested on every supported JDK and on its framework's oldest and newest
  supported version.
* Bad: asking a framework for its routes runs its code. The agent asks only for the list, never asks a mapping to
  match a request, since OpenTelemetry found that asking every Spring mapping to match crashed Grails applications.
* The list has a schema in `schema/`, and the local-start guide says what it holds.

## More Information

* Builds on: [The explorer's requests are kept as behaviours a person approves, and each start replays them in order](0039-the-explorers-requests-are-kept-as-behaviours-a-person-approves-and-each-start-replays-them-in-order.md)
* Research: [Finding every entry point from inside the JVM](../exploring-an-application-research.md#finding-every-entry-point-from-inside-the-jvm)
* Backlog item: the-agent-records-the-routes-an-application-registers
