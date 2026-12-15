---
status: "superseded by [Generated tests send each behaviour with RestAssured](0071-generated-tests-send-each-behaviour-with-restassured-check-the-whole-approved-response-and-start-the-application-once-a-run.md)"
decision-makers: Airgap maintainers
group: How it works
---

# The explorer's behaviours become Playwright tests in Java, sent with Playwright's request API and run by JUnit, one test per behaviour in replay order

## Context and Problem Statement

The explorer's behaviours are the requests it sent and the responses the application returned, approved by a person.
Local start replays them on each launch. A team also wants them as ordinary tests it can read, run and change in its
own build, against the application running airgapped. Playwright is a common tool for such tests. It drives a real
browser, and it also has a request API that sends HTTP requests with no browser. What form should the tests take?

## Considered Options

* **Java tests with Playwright's request API and JUnit**  
  The tests are in the project's own language and test framework. They send each request over HTTP and check its
  response, with no browser to download.
* **A real browser**  
  The tests can click and run a page's scripts, but Playwright downloads Chromium first. A company's network often
  blocks that download, and the behaviours are requests and responses, which need no browser.
* **TypeScript**  
  Playwright's main language, but a Java team then needs Node.js, npm and a second test runner.

## Decision Outcome

Accepted, as the maintainers chose in conversation: when local start is done, it writes the explorer's behaviours as
Playwright tests in Java, sent with Playwright's request API and run by JUnit, one test per behaviour in replay order.

* Local start writes `ApplicationBehavioursTest.java`, a JUnit class, in its folder.
* Each test sends one behaviour's request again, in the order the explorer sent them, through one request context
  that keeps cookies. It checks the response's status and where the request ended.
* A GET's values are query parameters, and a POST's are a form.
* A value the explore settings hold, such as a password, is read from a system property, `airgap.value.<field>`, and
  never written into the test.
* A date kept relative to the day it was found is made on the day the test runs.
* The base address is the `airgap.base` property, else the explorer's.
* With [the record on writing an airgapped component into src/test](0042-when-local-start-finishes-it-writes-an-airgapped-version-of-the-component-into-src-test-replacing-each-system-through-the-components-own-seams-first.md),
  the tests go to `src/test` and launch `<Application>ForTesting`.

### Consequences

* Good: a team runs the behaviours as tests in its own build, with no browser download.
* Good: secrets stay out of the generated code.
* Bad: the tests check HTTP requests and responses, so a page's scripts are left untested.
* Bad: this repo tests the generated text, but can't compile it, since Playwright isn't one of its dependencies.
* Files: `airgap-test-bench/loop/.../playwright/` (`PlaywrightTests`, `TestSource`, `Fields`), `airgap-test-bench/loop/.../Afterwards.java`,
  and the local-start guide.

## More Information

* Builds on: [The explorer's requests are kept as behaviours a person approves, and each start replays them in order](0039-the-explorers-requests-are-kept-as-behaviours-a-person-approves-and-each-start-replays-them-in-order.md);
  [When local start finishes, it writes an airgapped version of the component into src/test, replacing each system through the component's own seams first](0042-when-local-start-finishes-it-writes-an-airgapped-version-of-the-component-into-src-test-replacing-each-system-through-the-components-own-seams-first.md)
* Later decisions that build on this: [A behaviour keeps a date near the day it was found relative to that day, so a replay on a later day still holds](0056-a-behaviour-keeps-a-date-near-the-day-it-was-found-relative-to-that-day-so-a-replay-on-a-later-day-still-holds.md)
* Background: [the end-to-end automation plan](../end-to-end-automation-plan.md#playwright-tests-from-the-explorers-behaviours).
