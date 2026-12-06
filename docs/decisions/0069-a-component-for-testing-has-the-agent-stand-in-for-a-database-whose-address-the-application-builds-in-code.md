---
status: accepted
decision-makers: Airgap maintainers
group: How it works
---

# A component for testing has the agent stand in for a database whose address the application builds in code

## Context and Problem Statement

A component written for testing stands in for a database through its settings: each setting that holds the
database's address gets airgap's driver, `jdbc:airgap:<dialect>:<system>`, and needs no agent
([the decision](0064-a-component-for-testing-needs-the-agent-only-as-a-guard-and-warns-when-it-runs-without-one.md)).

Apache Fineract builds each tenant's database address in code. It reads the host, port and database name from its
tenants database, takes the URL's prefix from the driver's class name (`org.postgresql.Driver` gives
`jdbc:postgresql`), and opens a connection pool of its own for each tenant. No setting holds those addresses, and
airgap's driver's class name gives no prefix Fineract knows. Under local start it started on H2 only because the agent
redirected each connection as it was made, from `jdbc-redirects.txt` beside its report.

## Considered Options

* **The agent redirects, as under local start**  
  Works for any application, whatever builds its addresses. The plugin's test task attaches the agent already; an IDE
  run needs `-javaagent:`.
* **A driver that poses as the real one**  
  Needs a class named `org.postgresql.Driver` ahead of the real one on the class path: fragile, and it shadows the
  real driver for everything else.
* **A bean that replaces the application's own data source factory**  
  Works without the agent, but is code written against one application's internals, which local start can't generate
  in general.

## Decision Outcome

Accepted, as the maintainers chose in conversation: where no setting holds a database's address, the component
written for testing has the agent stand in for it, by redirecting each connection to H2 in the database's dialect.
Settings stay the first choice where they hold the address.

* Every setting that held part of the address, in a settings file or filled from an environment variable (for
  Fineract, `fineract.tenant.host` and `spring.datasource.hikari.jdbcUrl`), gets a local value in
  `airgap-for-testing.properties`, passed to Spring as command-line arguments so it wins over the environment. The
  host becomes a name of the stand-in's own, `<system>.airgap.invalid`, that never resolves. So the component needs
  no environment variable set, and no production address is written into it.
* The component is self-contained: it needs no system property or environment variable set from outside, and any
  it needs it sets itself. What it stands in with, the logins its tests use among them, is in its own resources.
* Local start writes the redirects into the component's resources, keyed by that name, as
  `airgap-jdbc-redirects.txt`, with the kept or inferred schema and any procedure stubs beside them.
* The plugin's test task for the component copies them beside the agent's report, where the agent reads them, so the
  agent takes files only from where it does today.
* Run without the agent, the application fails to reach its database, since the stand-in's name never resolves; the
  class warns first, naming the `-javaagent:` to add. It never reaches the real database.

### Consequences

* Good: any application starts on H2 in its component written for testing, however it builds its addresses.
* Bad: such a component needs the agent to run at all, not only as a guard, so it runs only under the airgap plugin
  or with `-javaagent:` in an IDE.
* Affected: `localstart.fortesting`, the Gradle and Maven plugins' test tasks for the component, the local-start guide.

## More Information

* Builds on: [A component for testing needs the agent only as a guard](0064-a-component-for-testing-needs-the-agent-only-as-a-guard-and-warns-when-it-runs-without-one.md),
  which this replaces for a database no setting holds;
  [Local start generates the component for testing into a source set the plugin sets up](0068-local-start-generates-the-component-for-testing-into-a-source-set-the-plugin-sets-up-and-a-task-adopts-it-into-src-airgap-tests.md)
* Later decisions that build on this: none yet
* Background: the Fineract trial, in the backlog's notes
