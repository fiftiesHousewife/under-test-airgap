---
status: accepted
decision-makers: Airgap maintainers
group: How it works
---

# When local start finishes, it writes an airgapped version of the component into src/test, replacing each system through the component's own seams first

## Context and Problem Statement

Local start launches an old component with a stand-in for each system it reaches, until a launch is clean. What it
built (settings, inferred schemas, recorded responses, behaviours, Playwright tests) lives in its build folder and in
`testing/`, and the component runs airgapped only through local start and the agent. A team wants to keep the
airgapped component: launch it from the IDE, run tests against it, and commit it with the code. Where should local
start write it, in what form, and how should it replace each system?

## Considered Options

* **Keep everything in local start's folders**  
  Nothing changes in the source tree, but the airgapped component runs only through local start and the agent.
* **Write it into the project's own structure when local start finishes**  
  `src/test` holds a class that launches the component airgapped, its local properties, the fakes it needs and the
  Playwright tests. A team commits them, and runs the component from the IDE.
* **The agent's redirect for every system**  
  One way for all systems, but every launch needs the agent, even where a property would do.
* **The component's own seams first, the agent last**  
  A property, then an override, then the agent's redirect. Most systems need only properties; the agent is attached
  only for a system with no seam.

## Decision Outcome

Accepted, as the maintainers chose in conversation: when local start finishes with a clean launch, it writes an
airgapped version of the component into the project's own folders, ready to commit, replacing each system through the
component's own seams first.

* **When:** only once local start has finished with a clean launch. With `automatic: apply` the files go into the
  project; with `off` or `propose` they go to local start's build folder as proposals.
* **What, in `src/test`:**
  * `<Application>ForTesting`, with a `main` that starts the stand-ins and launches the component with the local
    properties. A developer runs it from the IDE or the build; the Playwright tests launch it the same way.
  * the local properties, such as `src/test/resources/application-local.properties`;
  * the fakes for systems replaced by an override;
  * the Playwright tests from the explorer's behaviours.
* **Seams, in order, for each system:**
  1. A property that points the component at its stand-in, such as `spring.datasource.url`.
  2. A bean or subclass override in `<Application>ForTesting`, such as a fake `RatesClient`.
  3. The agent's redirect, only when neither works, such as a hard-coded URL or a static factory. `ForTesting`
     attaches the agent only then.
* **Stand-ins:** the generated code uses airgap's stand-ins (H2 in its dialect, the recorded-response servers,
  procedure stubs) through a test dependency on airgap's jars, from Maven Central.
* **The build file:** local start adds the test dependencies (airgap's jars, H2, Playwright) as new lines, marked as
  airgap's, and never changes or removes a line.
* **Existing files:** local start never overwrites a file. Its new version goes beside the old one as `.proposed`.

### Consequences

* Good: the airgapped component is part of the project: committed, reviewed, and run from the IDE.
* Good: most components need no agent at run time, only properties and stand-ins.
* Good: fixes to the stand-ins reach teams through upgrades of a test dependency.
* Bad: local start has to find each system's seam, which needs code for each framework: Spring properties and beans
  first.
* Bad: local start edits the build file, though it only adds lines.
* Files: a new writer in `local-start` for `ForTesting`, properties and fakes; the build-file editors for Gradle and
  Maven; the Playwright generator, which then launches `ForTesting`; the local-start guide; the settings schema.

## More Information

* Builds on: [Local start chooses a stand-in for a system the settings don't list only when asked, by rules kept as data](0041-local-start-chooses-a-stand-in-for-a-system-the-settings-dont-list-only-when-asked-by-rules-kept-as-data.md)
* Later decisions that build on this: [Local start accepts what it built only when the run finished clean, never over a project's file, and behaviours only once one more launch replays them all as approved](0044-local-start-accepts-what-it-built-only-when-the-run-finished-clean-never-over-a-projects-file-and-behaviours-only-once-one-more-launch-replays-them-all-as-approved.md);
  [The explorer's behaviours become Playwright tests in Java, sent with Playwright's request API and run by JUnit, one test per behaviour in replay order](0048-the-explorers-behaviours-become-playwright-tests-in-java-sent-with-playwrights-request-api-and-run-by-junit-one-test-per-behaviour-in-replay-order.md)
* Background: [the end-to-end automation plan](../end-to-end-automation-plan.md).
