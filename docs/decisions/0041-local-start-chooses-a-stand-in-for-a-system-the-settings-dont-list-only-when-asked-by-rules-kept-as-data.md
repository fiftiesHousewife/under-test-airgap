---
status: accepted
decision-makers: Airgap maintainers
group: How it works
---

# Local start chooses a stand-in for a system the settings don't list only when asked, by rules kept as data

## Context and Problem Statement

A launch under the agent can reach a system the settings don't list. Local start then has no stand-in for it, and a
person has to add the system and choose its stand-in before local start can go on. On an old application that may
happen for every database and service it reaches, one launch at a time. Many of these choices follow from the call
itself: a connection made by Postgres's driver needs a Postgres stand-in. Should local start choose, and if so, when,
how, and where does it write what it chose?

## Considered Options

* **Never choose: always stop for a person**  
  Every stand-in is a person's choice. Each unlisted system costs a person a round trip, even where the answer follows
  from the call.
* **Choose only when the settings ask, by rules kept as data**  
  `automatic` in the settings is off by default; propose writes what local start would choose, and stops; apply
  chooses and launches again. The rules are JSON: the ones local start ships, and a project's own, read first. A
  team sees every rule applied, and changes one without code or a release.
* **Choose by default**  
  The fewest questions, but a stand-in is chosen in a project whose settings never asked for one.
* **Rules as code a team registers**  
  Matching can do more, but a team needs code and a build to change a rule, and the rules are harder to review.

## Decision Outcome

Accepted, as the maintainers chose in conversation: local start chooses only when the settings ask, by rules kept as
data.

* `automatic` is `off` by default. `propose` writes the choice to `chosen-systems.proposed.json` in local start's
  folder and stops. `apply` chooses, writes the choice, and launches again, set up afresh.
* What local start chooses goes in a file of its own, `testing/airgap-chosen-systems.json`, each system marked
  `chosen_by` with the rule that chose it, read after the settings. A system the settings list always wins, by id or
  address, and local start never overwrites a system already in the file. Moving a system into the settings makes it
  the person's own.
* The rules are data: local start's own `choosing-rules.json`, and a project's `testing/airgap-choosing-rules.json`,
  read first. The first rule that matches a call wins. A rule matches on the call's kind, its port, a host pattern, a
  frame its stack begins with, whether a setting held its address, and whether the launch was ready without it.

### Consequences

* Good: a project that asks gets a stand-in for each database its driver or port names, with no question.
* Good: the person's settings stay as they wrote them, and every choice is in one file they can review, edit or delete.
* Good: a team corrects a wrong choice with a rule of its own, read before local start's.
* Bad: a rule can choose wrongly; `propose` exists so a team can read the choices before applying them.
* Files: `airgap-test-bench/loop/.../choosing/`, `choosing-rules.json`, `schema/airgap-choosing-rules.schema.json`,
  `schema/airgap-chosen-systems.schema.json`, the settings schema's `automatic`, and the local-start guide's
  section on letting local start choose.

## More Information

* Builds on: [The Gradle plugin makes an application start on its own, by a loop that stands in for each system a start reaches](0031-the-gradle-plugin-makes-an-application-start-on-its-own-by-a-loop-that-stands-in-for-each-system-a-start-reaches.md)
* Later decisions that build on this: [When local start finishes, it writes an airgapped version of the component into src/test, replacing each system through the component's own seams first](0042-when-local-start-finishes-it-writes-an-airgapped-version-of-the-component-into-src-test-replacing-each-system-through-the-components-own-seams-first.md);
  [A call the launch was ready without is kept refused, judged by what the launch showed, with no list of hosts](0043-a-call-the-launch-was-ready-without-is-kept-refused-judged-by-what-the-launch-showed-with-no-list-of-hosts.md);
  [Local start accepts what it built only when the run finished clean, never over a project's file, and behaviours only once one more launch replays them all as approved](0044-local-start-accepts-what-it-built-only-when-the-run-finished-clean-never-over-a-projects-file-and-behaviours-only-once-one-more-launch-replays-them-all-as-approved.md);
  [An inferred schema takes its tables and types from the SQL sent and the JPA entities, and local start infers one only where the application makes no schema](0045-an-inferred-schema-takes-its-tables-and-types-from-the-sql-sent-and-the-jpa-entities-and-local-start-infers-one-only-where-the-application-makes-no-schema.md)
* Background: [the end-to-end automation plan](../end-to-end-automation-plan.md), step 3.
