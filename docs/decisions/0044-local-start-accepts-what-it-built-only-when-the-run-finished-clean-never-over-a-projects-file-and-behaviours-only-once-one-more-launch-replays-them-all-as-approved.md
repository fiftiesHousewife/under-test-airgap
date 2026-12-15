---
status: accepted
decision-makers: Airgap maintainers
group: How it works
---

# Local start accepts what it built only when the run finished clean, never over a project's file, and behaviours only once one more launch replays them all as approved

## Context and Problem Statement

Local start builds files as it goes: an inferred schema for each database, built responses for each stand-in server,
and the explorer's behaviours. They live in local start's build folder, so the next run builds them again. A team
wants to keep what works, in `testing/`, and commit it. A file built in an early launch may still be wrong, and a
project may already keep its own version. When should local start copy what it built into the project, and what
proves it is good enough?

## Considered Options

* **Accept what is clean after a finished run, and behaviours after one more launch replays them**  
  Local start copies a schema or a set of responses when the run finished and the last launch shows no fault. The
  behaviours need a launch of their own, since only a replay shows they hold. A project's file always wins.
* **Accept without the replay launch**  
  One launch fewer, but behaviours that respond otherwise on a second launch, such as a delete that already ran, are
  kept.
* **Never accept**  
  A person copies each file by hand, so only what they checked is kept. A run's work is lost unless they copy it.

## Decision Outcome

Accepted, as the maintainers chose in conversation: with `automatic: apply`, a finished run accepts what local start
built into `testing/` only when it is clean, never over a project's file, and behaviours only once one more launch
replays them all as approved.

* **Finished:** the last launch built nothing new, so what was built is stable.
* **Clean, for a schema:** every statement compiles in H2 with it, and the SQL record holds no fault for a missing
  table or column or a value's type after the last launch's mark. Each schema goes to `testing/airgap-schemas/`.
* **Clean, for responses:** no request to that system got the default empty response. Each server's built responses
  go to `testing/airgap-stand-ins/`, marked `accepted_by`.
* **Behaviours:** local start copies the last launch's behaviours to `testing/airgap-behaviours.json` and launches
  once more. They stay only if every one responds as approved; otherwise local start removes them and says how many
  responded otherwise. It tries them only when the run kept some.
* **A project's file:** local start never writes over it.
* **The log:** each decision is a line in `testing/airgap-accepted.jsonl` and a row on the console.
* Each attempt clears what local start built in its own folder, so an earlier run's files are never accepted.
* With [the record on writing an airgapped component into src/test](0042-when-local-start-finishes-it-writes-an-airgapped-version-of-the-component-into-src-test-replacing-each-system-through-the-components-own-seams-first.md),
  the same rules hold for what local start writes into `src/test`.

### Consequences

* Good: a team commits files that worked in a launch, with a log line saying why each was kept.
* Good: a person's own file stays as they wrote it.
* Bad: accepting behaviours costs one more launch.
* Bad: a file that fails any check stays in the build folder, and a person decides about it.
* Files: `airgap-test-bench/loop/.../accepting/` (`Acceptance`, `Cleanliness`, `BuiltThings`, `BuiltFiles`, `BehavioursTrial`,
  `Relaunch`, `AcceptedLog`), `Afterwards`, `schema/airgap-accepted.schema.json`, and the local-start guide's section
  on accepting what local start built.

## More Information

* Builds on: [Local start chooses a stand-in for a system the settings don't list only when asked, by rules kept as data](0041-local-start-chooses-a-stand-in-for-a-system-the-settings-dont-list-only-when-asked-by-rules-kept-as-data.md);
  [When local start finishes, it writes an airgapped version of the component into src/test, replacing each system through the component's own seams first](0042-when-local-start-finishes-it-writes-an-airgapped-version-of-the-component-into-src-test-replacing-each-system-through-the-components-own-seams-first.md);
  [The explorer's requests are kept as behaviours a person approves, and each start replays them in order](0039-the-explorers-requests-are-kept-as-behaviours-a-person-approves-and-each-start-replays-them-in-order.md);
  [Local start marks each launch in the SQL record, and judges faults only after the last mark](0046-local-start-marks-each-launch-in-the-sql-record-and-judges-faults-only-after-the-last-mark.md)
* Later decisions that build on this: none yet.
* Background: [the end-to-end automation plan](../end-to-end-automation-plan.md#accepting-what-the-loop-built).
