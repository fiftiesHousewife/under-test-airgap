---
status: accepted
decision-makers: Airgap maintainers
group: How it works
---

# Local start shows its progress as plain lines, one per step, through a progress listener the Gradle task and the Maven goal share

## Context and Problem Statement

Local start can run for many minutes: launches, schema rounds, the explorer's requests. A person watching the build
needs to see what it is doing and why it stopped. The same output also lands in a CI log. The Gradle task and the
Maven goal each have their own logger. How should local start show its progress, and how much of the console's
design should be settled now?

## Considered Options

* **Plain lines through a shared progress listener, other consoles later**  
  Local start reports each step to a listener. The default listener prints a heading for each launch and what
  happened in it, indented, as it happens. Each build tool passes its own logger.
* **Settle a richer console now**  
  Boxes, bars or colour look better in a terminal, but break or clutter a CI log, and the design takes time to
  settle.
* **No record**  
  The console stays an unrecorded detail, and each new console reopens the question.

## Decision Outcome

Accepted, as the maintainers chose in conversation: local start shows its progress as plain lines, one per step,
through a progress listener the Gradle task and the Maven goal share. Other consoles are later listeners.

* `Progress` in `airgap-test-bench/loop/.../console/` receives each launch's beginning, each line of what happened, a measure
  of how far the explorer has got, and how local start ended.
* `Steps`, the default (`"console": "steps"`), prints a heading for each launch with its lines indented below, then
  the ending as a plain line. `"console": "lines"` prints each launch's line and the ending when local start ends.
* The Gradle task and the Maven goal pass the same listener their own logger.
* Launch numbers carry on from one attempt to the next.

### Consequences

* Good: the output reads the same in a terminal and in a CI log.
* Good: a richer console is one more listener, with no change to local start.
* Bad: the terminal shows no bars or colour for now.
* Files: `airgap-test-bench/loop/.../console/` (`Progress`, `Steps`, `CarriedOnNumbers`), `airgap-gradle-plugin/.../RunLocalStart.java`,
  `airgap-maven-plugin/.../LocalStartMojo.java`, the settings schema's `console`, and the local-start guide.

## More Information

* Builds on: [The Gradle plugin makes an application start on its own, by a loop that stands in for each system a start reaches](0031-the-gradle-plugin-makes-an-application-start-on-its-own-by-a-loop-that-stands-in-for-each-system-a-start-reaches.md);
  [Code the build tools share is one module each builds into its jar, and the loop's packages depend one way](0038-code-the-build-tools-share-is-one-module-each-builds-into-its-jar-and-the-loops-packages-depend-one-way.md)
* Later decisions that build on this: none yet.
* Background: [the end-to-end automation plan](../end-to-end-automation-plan.md#the-console-as-the-loop-goes).
