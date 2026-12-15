---
status: accepted
decision-makers: Airgap maintainers
group: How this repo works
---

# The local-start loop is split into modules, each using only those below it

## Context and Problem Statement

The local-start module had grown to 642 main classes and 47,000 lines, 328 of them the explorer's. A change to one
part rebuilt and retested all of it, and nothing stopped one part from reaching into another. The packages were
already nearly layered: only 23 imports pointed from a lower part to a higher one, mostly at a few shared types.

## Considered Options

* **Keep one module**  
  Nothing to move. Each change keeps rebuilding and retesting everything, and the layering stays unchecked.
* **Split by package into layered modules, each using only those below it**  
  Gradle checks the layering, since a module can't compile against one above it. Each module is built, tested and
  held to 80% coverage on its own. The few types used across layers move to the lowest layer using them, and test
  helpers used across modules become test fixtures.
* **Publish each module as its own artifact**  
  Users would gain nothing: the plugins are the only users, and they bundle the loop into their jars so that a
  build applying them gets no new dependency.

## Decision Outcome

Chosen: split by package into layered modules, none published. The maintainers chose it in conversation, in the
order: commit the work in progress, make the move-only split through the full check, then build the constraints
model in its own module. In order from the bottom: `local-start-base`, `api-document`, `schema-inference`,
`stand-in-servers`, `constraints`, `explorer`, `generated-tests`, `local-start`. Each compiles to Java 8, and both
plugins bundle all eight.

### Consequences

* Good: the layering is checked by the build, and a module's tests run alone.
* Good: the constraints model, the next piece of work, has a module of its own.
* Bad: eight modules to keep listed in `settings.gradle.kts` and in both plugins' `bundled` dependencies.
* Bad: the constraints module's fixtures are compiled classes that tests read from a folder, so the explorer's and
  schema inference's tests reach them through the configuration `fixtureClasses`, not as ordinary test fixtures.
* `stand-in-servers` isn't [stand-ins](../../airgap-h2/README.md): that one is the published JDBC driver, which runs
  inside the application.

## More Information

* Builds on: [The Gradle plugin makes an application start on its own, by a loop that stands in for each system a start reaches](0031-the-gradle-plugin-makes-an-application-start-on-its-own-by-a-loop-that-stands-in-for-each-system-a-start-reaches.md)
* [local-start's README](../../airgap-test-bench/loop/README.md) lists the modules.
