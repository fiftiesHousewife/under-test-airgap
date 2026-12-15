---
status: accepted
decision-makers: Airgap maintainers
group: How it works
---

# A component for testing reaches H2 in a database's dialect through airgap's own JDBC driver, published in airgap-stand-ins, not the agent

## Context and Problem Statement

Local start stands in for Postgres, MySQL, Oracle, SQL Server and Sybase with H2 in the database's dialect. The agent
sends each JDBC connection to H2 and passes its statements through the dialect rules and procedure stubs. The
component that local start writes into `src/test`
([the decision](0042-when-local-start-finishes-it-writes-an-airgapped-version-of-the-component-into-src-test-replacing-each-system-through-the-components-own-seams-first.md))
replaces each system through the component's own seams first, and attaches the agent last. How should it reach H2 in
a dialect without the agent?

## Considered Options

* **airgap's own JDBC driver, in a published test jar**  
  The property becomes `jdbc:airgap:postgresql:petclinic`. The driver opens H2 in that mode with the schema, and
  wraps the connection in the dialect module's stand-in connection, as the agent does. Every dialect gets a property
  seam. The dialect rules are published, as
  [the decision on publishing them](0035-the-dialect-rules-are-published-as-test-stand-ins-a-library-of-their-own-once-schema-discovery-has-shaped-them-postgres-first.md)
  planned.
* **Plain H2 where every statement passes without rules**  
  Nothing new is published. Old Oracle and Sybase code rarely passes, so most would need the agent.
* **Always the agent for these databases**  
  The least code, but every launch needs the agent, which the decision on the component's seams put last.

## Decision Outcome

Accepted, as the maintainers chose in conversation: airgap's own JDBC driver, in `airgap-stand-ins`, a test
dependency published on Maven Central.

* The URL is `jdbc:airgap:<dialect>:<name>`, with the schema and procedure stubs as URL properties
  (`;schema=classpath:...;stubs=classpath:...`).
* The driver reuses the dialects module's stand-in connection, so the agent and the driver apply the same rules.
* `airgap-stand-ins` later carries the stand-in servers for HTTP services too.

### Consequences

* Good: a component on H2 in any dialect runs from the IDE with a property and a test dependency, without the agent.
* Good: a fix to a dialect rule reaches teams through an upgrade.
* Bad: a sixth published artifact, with its own release checks.
* Files: a new `stand-ins` module; `airgap-h2/rules/`; the local-start guide; the release steps in AGENTS.md.

## More Information

* Builds on: [When local start finishes, it writes an airgapped version of the component into src/test, replacing each system through the component's own seams first](0042-when-local-start-finishes-it-writes-an-airgapped-version-of-the-component-into-src-test-replacing-each-system-through-the-components-own-seams-first.md)
* Builds on: [The dialect rules are published as test stand-ins, a library of their own, once schema discovery has shaped them, Postgres first](0035-the-dialect-rules-are-published-as-test-stand-ins-a-library-of-their-own-once-schema-discovery-has-shaped-them-postgres-first.md)
* Later decisions that build on this: none yet.
