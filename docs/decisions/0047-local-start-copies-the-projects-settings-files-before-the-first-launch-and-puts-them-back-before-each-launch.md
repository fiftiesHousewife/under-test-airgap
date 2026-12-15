---
status: accepted
decision-makers: Airgap maintainers
group: How it works
---

# Local start copies the project's settings files before the first launch and puts them back before each launch

## Context and Problem Statement

An application can write its own settings files while it runs. The explorer presses every button it finds, so it
can press one that changes a setting: a language, a setup step, a feature turned off. The change lasts into the next
launch, which then behaves otherwise. A launch that prints its ready line in another language never matches the
line local start waits for. Should local start protect the project's settings files between
launches, and when?

## Considered Options

* **Copy them before the first launch, and put them back before each launch**  
  Every launch begins from the files as the project had them. A launch's changes are visible until the next launch
  begins.
* **Put them back only after the run**  
  The project ends as it began, but each launch inherits the last one's changes, so launches still differ.
* **Never touch them**  
  Local start changes nothing in the project, and a team finds and undoes each change by hand.

## Decision Outcome

Accepted, as the maintainers chose in conversation: local start copies the project's settings files before the first
launch and puts them back before each launch.

* **Which files:** XML, properties, JSON, YAML and the like, up to a megabyte each, in the folder the application is
  launched in. Local start passes over build output, source control and `testing/`.
* **When:** it copies them once, before the first launch. Before each later launch it puts back any file a launch
  changed.

### Consequences

* Good: each launch begins the same way, so the explorer's behaviours replay against the same settings.
* Good: a page that changes a setting can be explored without breaking the next launch.
* Bad: a change a person makes to a settings file during a run is undone at the next launch.
* Bad: settings an application keeps outside its launch folder, or in a database, are left as they are.
* Files: `airgap-test-bench/loop/.../starting/SettingsFiles.java`, `airgap-test-bench/loop/.../LoopRun.java`, and the local-start guide.

## More Information

* Builds on: [The Gradle plugin makes an application start on its own, by a loop that stands in for each system a start reaches](0031-the-gradle-plugin-makes-an-application-start-on-its-own-by-a-loop-that-stands-in-for-each-system-a-start-reaches.md);
  [The explorer's requests are kept as behaviours a person approves, and each start replays them in order](0039-the-explorers-requests-are-kept-as-behaviours-a-person-approves-and-each-start-replays-them-in-order.md)
* Later decisions that build on this: none yet.
* Background: [the end-to-end automation plan](../end-to-end-automation-plan.md#pages-that-act-and-the-stand-in-database-restored).
