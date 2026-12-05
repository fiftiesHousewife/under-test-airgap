---
status: accepted
decision-makers: Airgap maintainers
group: How it works
---

# A component for testing needs the agent only as a guard, and warns when it runs without one

## Context and Problem Statement

Under local start the agent does two jobs. It stands in, sending database connections to H2 in the database's
dialect. It guards, refusing every call to another machine that no stand-in replaced. The component that local start
writes into `src/test` stands in through properties and airgap's own JDBC driver
([the decision](0063-a-component-for-testing-reaches-h2-in-a-databases-dialect-through-airgaps-own-jdbc-driver-published-in-airgap-stand-ins-not-the-agent.md)),
so it can start without the agent. A developer runs it from the IDE, where the build's plugins don't attach the agent.
What should it do then?

## Considered Options

* **Start, and print one line saying the agent isn't guarding the run, with how to add it**  
  The component runs from the IDE with no set-up. A developer sees what is missing, and how to add it.
* **Refuse to start without the agent**  
  Every run is guarded, but every IDE run configuration needs `-javaagent` first, which is what the component set out
  to avoid.
* **Attach the agent itself, by relaunching with `-javaagent`**  
  Every run is guarded, but the component's `main` starts a second JVM, which a debugger in the IDE doesn't follow.

## Decision Outcome

Accepted, as the maintainers chose in conversation: the component needs the agent only as a guard. Its `main` starts
without it, and prints one line saying the run isn't guarded and how to add the agent to the IDE's run configuration.

* Run by the build (tests, `bootRun`, Maven's runs), the Gradle plugin and the Maven extension attach the agent as a
  guard, as for any other run.
* The agent stands in only for a system with no property or bean seam, such as a hard-coded address.

### Consequences

* Good: the component starts and debugs from the IDE like any class with a `main`.
* Good: a run through the build stays guarded.
* Bad: an IDE run without the agent can reach a system that local start missed, or one that new code adds. The line
  at start, and the README's limits, say so.
* Files: the `ForTesting` writer in `local-start`; the local-start guide; the README.

## More Information

* Builds on: [When local start finishes, it writes an airgapped version of the component into src/test, replacing each system through the component's own seams first](0042-when-local-start-finishes-it-writes-an-airgapped-version-of-the-component-into-src-test-replacing-each-system-through-the-components-own-seams-first.md)
* Builds on: [A component for testing reaches H2 in a database's dialect through airgap's own JDBC driver, published in airgap-stand-ins, not the agent](0063-a-component-for-testing-reaches-h2-in-a-databases-dialect-through-airgaps-own-jdbc-driver-published-in-airgap-stand-ins-not-the-agent.md)
* Later decisions that build on this: none yet.
