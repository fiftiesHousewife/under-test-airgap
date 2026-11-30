---
status: proposed
decision-makers: Airgap maintainers
group: How it works
---

# The Gradle plugin makes an application start on its own, by a loop that stands in for each system a start reaches

**Decided by:** Airgap maintainers · **Status:** proposed

## Context and Problem Statement

The first thing anyone tries with an old service is to start it. Under the agent in `refuse` mode, a start stops at
the first call to another machine, so one start shows the first system the application needs, not all of them.
Getting it to start means starting it, reading the report, standing in for what was refused, and starting it again,
many times. Done by hand, or by an AI assistant deciding afresh each time, two people get different stand-ins and a
different number of starts, and nobody can say when it is finished. A `report` or `log` start would show everything
at once, but would let the calls reach the real systems, production included.

The connection-paths work proposed a loop, with a prototype tried on spring-petclinic, and asked for it to live with
the agent: the plugin and the extension already guard the application's start and own the report, and the loop is
built from the same repeated runs as [the baseline](0030-a-committed-baseline-lets-known-calls-go-ahead-reported-so-only-new-calls-are-refused.md).

## Considered Options

* **A task of the Gradle plugin, `airgapLocalStart`, running the loop**  
  It runs the start task's own command (`bootRun` by default), as Gradle would, with the agent made to refuse,
  without running the task itself. Before the first start, each system with a chosen stand-in and settings gets it.
  After each start, each new system the start reached gets its stand-in, a setting written into the `local` profile.
  It finishes when a start becomes ready, and stays so for a while, with nothing refused, and otherwise stops and
  says why, naming the call and the line of code that made it. The systems and their stand-ins come from
  `testing/airgap-local-start.json`, or an external systems list it names.
* **A program of its own, run beside the build**  
  Works for any build tool, but needs the start command written out by hand, agent and all, and is one more thing to
  install; the prototype was this.
* **Leave the loop to the person or their assistant**  
  Handles anything, but two runs differ, and nothing records why each stand-in was chosen.

## Decision Outcome

Proposed: a task of the Gradle plugin, and the same loop as the `local-start` goal of a small Maven plugin,
`airgap-maven-plugin`, since a core extension can't run a loop around a goal. The goal runs the module's main class
(the one annotated `@SpringBootApplication`, the only class with a main method, or `-Dairgap.mainClass`) on its
runtime class path, with the agent, a dependency of the plugin, refusing.

### Consequences

* The loop's code is a module of its own, `local-start`, with no library of its own: it reads JSON itself. Its
  classes are built into the Gradle plugin's jar and the Maven plugin's, so neither brings a new dependency, and it
  isn't published on its own. The Maven plugin's descriptor is written by hand, so no Maven build is needed.
* The command is put together from the start task's parts (program, JVM arguments, class path, main class,
  arguments), since `getCommandLine()` on Gradle 9 gives only `[null]` for a task whose java comes from a toolchain.
  The program and main class are read by reflection on newer Gradle, since the plugin is compiled against 5.6.
* The local profile is written under `build/airgap/local-start/`, and each start told to read it with
  `--spring.config.additional-location`: the agent reads it as something the build made, and the checkout stays
  clean. A person who wants the stand-ins kept copies the file into the project and commits it.
* The setting a system's list entry names comes first; the one the report names is used only when there is none,
  since it may be an environment variable inside a placeholder (`${POSTGRES_URL:...}`), which a settings file can't
  override. When such a stand-in doesn't take, the loop says so.
* A call to a system the first pass already stood in for stops the loop at once: its stand-in didn't take.
* Only Spring applications get setting names in the report, so for others the loop can only list what to stand in
  for. Starting in-process or recorded-responses servers, and readiness from Spring's own ready event, are later
  work.

## More Information

* Builds on: [In Spring applications, the report names the setting and profiles behind each call, and a production profile fails start-up](0024-in-spring-applications-the-report-names-the-setting-and-profiles-behind-each-call-and-a-production-profile-fails-start-up.md),
  [A committed baseline lets known calls go ahead, reported, so only new calls are refused](0030-a-committed-baseline-lets-known-calls-go-ahead-reported-so-only-new-calls-are-refused.md)
* Later decisions that build on this: none yet
* Background: [the design: where it runs](../design.md#where-it-runs)
