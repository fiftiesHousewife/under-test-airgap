---
status: accepted
decision-makers: Airgap maintainers
group: How it works
---

# The explorer finds routes from each framework's registry, with annotations as the fallback, and the fields each route reads from hooks while its requests run, not from static analysis

## Context and Problem Statement

Local start's explorer must call every endpoint an application answers, with the fields each one reads, to make it
send the SQL it sends only when used. Today routes come from Spring MVC's, the servlet container's, Struts 2's and
Struts 1's registries, read at run time
([The agent reads an application's routes from each framework's registry at run time](0067-the-agent-reads-an-applications-routes-from-each-frameworks-registry-at-run-time-once-it-is-complete-not-from-source-or-configuration-files.md)),
from `web.xml`, from links and forms in pages, and from an OpenAPI or Swagger document.

Fineract showed the gap. Its API is JAX-RS on Jersey, which no reader covers; its servlet mapping shows only
`/api/*`. It registers its resources in code and turns off Jersey's own list of them (WADL). 78 of its handlers take
the body as a raw `String` and read its fields by name through Gson, so no declared type shows the body's shape. It
was explored only because it ships an OpenAPI document. Most old applications don't, or ship one out of date.

A registry lists routes before any request, but not the fields a handler reads from a raw body. Code running during
a request sees the fields it really reads, but only for requests that reach it.

## Considered Options

* **Each framework's registry at run time, and nothing more**  
  Every registered route, including those built in code, with its declared parameters and body type. A field read
  from a raw body, or from a JSON tree, is never found. One reader per framework.
* **Static analysis of the bytecode: annotations, and a call graph from each handler to the request accessors**  
  Annotations are cheap to scan and list most declared routes. The call graph is costly, and attaches a field read
  by shared code to every route that reaches it. It misses routes built in code and prefixes set in configuration.
* **Hooks on dispatch and on the libraries that read a request, while the explorer's requests run**  
  The fields each handler really reads: the names passed to `getParameter` and `getHeader`, the class Jackson, Gson
  or JAXB builds the body into, each name read from a JSON tree. Works for any framework built on servlets. Sees
  nothing until a request reaches the handler, so it can't list routes alone.
* **Documents and configuration only, as an OpenAPI document is read now**  
  What is written down, which is often not what runs.
* **Registries for the routes, annotations as their fallback, and hooks while requests run for the fields**  
  The routes before any request, and the fields as the explorer runs. Each part covers what the other misses.

## Decision Outcome

Chosen in conversation by the maintainers: **registries for the routes, annotations as their fallback, and hooks
while requests run for the fields.**

- The agent reads each framework's registry once it is complete, as decision 0067 says, adding Jersey's resource
  model next, then RESTEasy's and CXF's, each route joined with its servlet mapping's prefix.
- Where no registry reader matches, the JAX-RS and Spring annotations on the application's loaded classes list the
  routes.
- Under local start, while each request runs, the agent records, by the thread serving it, each field it reads and
  the class its body is built into. The fields join the route, and the explorer's next request sends what was read
  and missing.
- An OpenAPI or Swagger document, when there is one, is read as now, and its operations join the routes.
- Static call-graph analysis is not used.

### Consequences

* Good, because routes built in code and handlers no document describes are found, and so are fields no type
  declares.
* Good, because the hooks are on libraries, named as text like every other hook, so they work on every supported
  JDK, and only under local start.
* Bad, because each framework still needs its own registry reader, tested on its oldest and newest supported
  version.
* Bad, because a request handed to another thread loses its link to the fields read, so an asynchronous handler's
  fields may be missed.
* Work: the backlog items `the-agent-records-the-routes-jax-rs-registers` and
  `the-agent-records-the-fields-each-request-reads`; the routes file's schema gains the declared parameters and the
  fields read; the local-start guide and the design say so.

## More Information

* Builds on: [The agent reads an application's routes from each framework's registry at run time](0067-the-agent-reads-an-applications-routes-from-each-frameworks-registry-at-run-time-once-it-is-complete-not-from-source-or-configuration-files.md).
* Later decisions that build on this: [The explorer finds the values a field accepts by sending a made-up value and recording what the application compares it with](0082-the-explorer-finds-the-values-a-field-accepts-by-sending-a-made-up-value-and-recording-what-the-application-compares-it-with.md).
* Background: [Finding endpoints from the HTTP handling itself](../exploring-an-application-research.md#finding-endpoints-from-the-http-handling-itself),
  and EvoMaster's white-box heuristics, <https://arxiv.org/abs/2309.08360>; [the plan](../api-end-to-end-plan.md).
