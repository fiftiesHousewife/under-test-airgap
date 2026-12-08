---
status: "superseded by [The generated tests are characterization tests, in the source set characterizationTests, generated into build/generated/airgap/characterization-tests and adopted into src/characterization-tests](0095-the-generated-tests-are-characterization-tests-in-the-source-set-characterizationtests-generated-into-build-generated-airgap-characterization-tests-and-adopted-into-src-characterization-tests.md)"
decision-makers: Airgap maintainers
group: How it works
---

# Local start generates the component for testing into a source set the plugin sets up, and a task adopts it into src/airgap-tests

## Context and Problem Statement

When local start finishes, it writes the component written for testing: `<Application>ForTesting`, its stand-ins'
settings, and the behaviours' tests
([the decision](0042-when-local-start-finishes-it-writes-an-airgapped-version-of-the-component-into-src-test-replacing-each-system-through-the-components-own-seams-first.md)).
Without `automatic: apply` the files go into a folder in local start's build folder, for a person to copy into
`src/test`, with the build file's changes as `<build file>.proposed`.

On Apache Fineract that folder held one class and a settings file, and nothing to build them with. Opened in an IDE,
nothing resolved. The class needs the application's own classes and everything they load: for Fineract, dozens of
modules and hundreds of jars, at the versions its build resolves.

## Considered Options

* **A source set the plugin sets up, over a generated folder**  
  The build already has the class path: the source set compiles against the application's classes and runtime class
  path, and the plugin adds airgap's stand-ins, H2 and the test libraries. An IDE imports it with the build. Nothing in
  the project's own folders or build file changes. Only a build with the airgap plugin has it; local start already
  needs the plugin.
* **A project of its own, with its own build file**  
  Opens alone in an IDE, but must restate the application's whole class path, which goes stale as soon as the
  application's build changes. Hardest for a build of many modules.
* **Written into `src/test`, as now with `automatic: apply`**  
  Uses the project's own test class path, but changes the project's tests and build file before a person has chosen
  to keep them.

## Decision Outcome

Accepted, as the maintainers chose in conversation: local start generates the component into
`build/generated/airgap/tests/`, and the plugin sets that folder up as its own source set, `airgapTests`, with its own
test task. A task, `airgapAdoptTests`, adopts them: it copies the generated files into `src/airgap-tests/` for a person to commit,
and local start stops generating them.

* **Generated:** `build/generated/airgap/tests/java` and `resources`, written again each time local start finishes.
  Everything they are made from (the approved behaviours, kept schemas, stubs) is in `testing/`, so a `clean` loses
  nothing.
* **The source set:** compiles the generated folder until the tests are adopted, and `src/airgap-tests/` from then on. Its
  class path is the application's classes and runtime class path, `airgap-stand-ins`, H2 and the test libraries the
  behaviours' tests use, added by the plugin. Its task runs the tests under the agent, as a guard.
* **Adopted:** `airgapAdoptTests` never writes over a file already in `src/airgap-tests/`. Once the tests are
  adopted, local start no longer generates them: they are the project's own, changed by a person like any other test.
* **Maven:** the Maven plugin adds the same folder as a test source root, and the extension adds the dependencies;
  an `adopt-tests` goal adopts them into `src/airgap-tests/`.
* Local start no longer writes into `src/test`, nor proposes changes to the build file. This replaces where
  [the decision on writing the component](0042-when-local-start-finishes-it-writes-an-airgapped-version-of-the-component-into-src-test-replacing-each-system-through-the-components-own-seams-first.md)
  puts its files; what it writes is unchanged.

### Consequences

* Good: the component compiles and runs, in the build and in an IDE, as soon as local start finishes, with no file of
  the project's changed.
* Good: adopting the tests is one task, and the adopted copy is committed apart from the project's own tests.
* Bad: a build without the airgap plugin can't run them, adopted or not.
* Bad: a later local start that finds something new doesn't change adopted tests; a person adds to them.
* Bad: Maven has one test source tree, so there the tests run with the project's own.
* Affected: the Gradle plugin, the Maven plugin and extension, `localstart.fortesting`, the local-start guide, the
  make-the-application-start-locally skill, and the examples' approved files.

## More Information

* Builds on: [A component for testing reaches H2 in a database's dialect through airgap's own JDBC driver](0063-a-component-for-testing-reaches-h2-in-a-databases-dialect-through-airgaps-own-jdbc-driver-published-in-airgap-stand-ins-not-the-agent.md),
  [A component for testing needs the agent only as a guard](0064-a-component-for-testing-needs-the-agent-only-as-a-guard-and-warns-when-it-runs-without-one.md)
* Later decisions that build on this: none yet
* Background: the Fineract trial, in the backlog item's notes
