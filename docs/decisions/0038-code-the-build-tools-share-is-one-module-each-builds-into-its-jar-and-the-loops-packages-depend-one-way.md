---
status: proposed
decision-makers: Airgap maintainers
group: How this repo works
---

# Code the build tools share is one module each builds into its jar, and the loop's packages depend one way

## Context and Problem Statement

The Gradle plugin, the Maven extension and the Maven plugin each build the repo's own modules into their jars (the
`bundled` configuration), so a build applying one brings no other dependency. Code they all needed had no home they all
had: a reading of the code found the baseline file identical in two plugins, the agent's command line built three
times, where a settings file is found twice, the report's names in four places and this JVM's `java` twice. The Maven
extension built the whole local-start loop into its jar to read a baseline. Inside the loop, `local-start`'s main
package held both the types every part used (the settings, a start's result, a round) and the loop that drives the
parts, so the parts imported it and it imported them: `databases`, `schemas`, `servers` and `starting` were each in a
cycle with it, and `databases` with `schemas`. With no package below them, small helpers (reading a text file, writing
one, ending a program) were copied into each.

## Considered Options

* **One module, `shared`, below the loop, which every plugin builds into its jar; the loop's packages made to depend
  one way, with a test that fails on a cycle**  
  Each copy has one home. The Maven extension builds only `shared` in. A fourth module is one more `bundled` line in
  each plugin. The loop stays one module, so `OwnCode` (the class path its child JVMs run on) names two places in the
  repo's own builds and one in a plugin's jar.
* **Split `local-start` into a module for each stage as well (stand-ins, databases, explore, the loop)**  
  Each part would be its own unit, but each plugin would bundle five modules, by hand, and the child JVMs' class path
  would span five folders in the repo's builds. With the packages acyclic, the split can be made later by moving
  packages, when a stage (the behaviour suite, conformance, migrations) needs a module of its own.
* **Leave the copies, and catch new ones with a lower copy-paste threshold**  
  Keeps the layout, but the copies stay, and the threshold finds copies, not the cycles that left them nowhere else to
  go.

## Decision Outcome

Proposed: one `shared` module and acyclic packages. `shared` holds JSON, the baseline file and its entries, the agent's
command line (`AgentCommandLine`), `SettingsFiles`, `ReportFiles` and `RunningJava`. In `local-start`, `settings` holds
the settings and what they say of a system (`LocalStartSettings`, `ExternalSystem`, `Addresses`, `Dialects`, `Kinds`,
`SettingNames`); `starting` holds a start, its result, its rounds and `Processes`; `classpath` holds `OwnCode`;
`files` holds `TextFiles`; the main package drives the loop. `PackagesTest` fails when a package reaches itself through
those it imports.

### Consequences

* A plugin that needs something another plugin has puts it in `shared`, which stays Java 8 with no library of its own.
* A new package in `local-start` may import those below it, never the main package.
* The Maven extension's jar no longer holds the loop.
* A settings file is named to the agent with any links resolved, in every plugin (Gradle's already was).

## More Information

* Builds on: [The code-quality rules come from the shared java-conventions plugin, pinned to a version](0023-the-code-quality-rules-come-from-the-shared-java-conventions-plugin-pinned-to-a-version.md)
* Later decisions that build on this: none yet
