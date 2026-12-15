---
status: accepted
decision-makers: Airgap maintainers
group: How it works
---

# A behaviour keeps a date near the day it was found relative to that day, so a replay on a later day still holds

## Context and Problem Statement

The explorer fills in date fields, often with the form's own default, such as tomorrow. A behaviour keeps the request
it sent, so the date is fixed to the day it was found. Many applications check dates against today: a visit must be
in the future, a report covers the last month. On a later day the same date can fall on the wrong side of today. The
application then rejects the request, its insert is never sent, and a replay responds otherwise than approved. The
schema inferred from that launch can also lose the only statement that showed a column is a date. How should a
behaviour keep a date?

## Considered Options

* **Keep a date near the day it was found relative to that day**  
  A replay reads the date as the same distance from the day it runs, so the request stays on the same side of today.
* **Freeze the clock at the recorded day**  
  The application sees the day the behaviour was found. Local start then has to change the clock of the
  application's JVM, and the database's and every stand-in's too, and timestamps in the data no longer match the
  real day.

## Decision Outcome

Accepted, as the maintainers chose in conversation: a behaviour keeps a date near the day it was found relative to
that day.

* A date within 31 days of the day the explorer sent it is written as `{today}`, `{today+N}` or `{today-N}`.
* A replay reads it as the date that far from the day it runs. The explorer takes a `Clock`, so tests fix the day.
* The Playwright tests make the same date on the day they run.
* A date further away is kept as it was sent.

### Consequences

* Good: approved behaviours replay as approved on any later day.
* Good: the clock stays real for the application and its stand-ins.
* Bad: a date more than 31 days away that the application checks against today still breaks on a far later day.
* Files: `airgap-test-bench/loop/.../explore/RelativeDates.java`, `airgap-test-bench/loop/.../explore/Replay.java`,
  `airgap-test-bench/loop/.../explore/Behaviours.java`, `schema/airgap-behaviours.schema.json`,
  `example-applications/petclinic/testing/airgap-behaviours.json`, and the local-start guide.

## More Information

* Builds on: [The explorer's requests are kept as behaviours a person approves, and each start replays them in order](0039-the-explorers-requests-are-kept-as-behaviours-a-person-approves-and-each-start-replays-them-in-order.md);
  [The explorer's behaviours become Playwright tests in Java, sent with Playwright's request API and run by JUnit, one test per behaviour in replay order](0048-the-explorers-behaviours-become-playwright-tests-in-java-sent-with-playwrights-request-api-and-run-by-junit-one-test-per-behaviour-in-replay-order.md)
* Later decisions that build on this: none yet.
* Background: [the end-to-end automation plan](../end-to-end-automation-plan.md#wrong-answers-not-only-stops).
