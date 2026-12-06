---
status: accepted
decision-makers: Airgap maintainers
group: How it works
---

# Generated tests send each behaviour with RestAssured, check the whole approved response, and start the application once a run

## Context and Problem Statement

[The earlier decision](0048-the-explorers-behaviours-become-playwright-tests-in-java-sent-with-playwrights-request-api-and-run-by-junit-one-test-per-behaviour-in-replay-order.md)
wrote every behaviour as a Playwright test, in one class, in replay order. That suits server-rendered pages. Apache
Fineract is an API of 971 operations on Jersey, with no pages; it takes about a minute to start, and its loans need a
client, which needs an office. Its tests need a library made for HTTP APIs, groups that can run apart, and one start
for many classes.

## Considered Options

* **Which library**  
  RestAssured, against the application started on its port, for any HTTP API (Jersey, RESTEasy, CXF, Spring MVC);
  MockMvc or WebTestClient for Spring MVC alone, faster but past the servlet container, filters and security, where
  old applications break; Playwright for pages, as a real browser.
* **What a test checks**  
  The status alone; the status and the response's shape; the status and the whole approved response, with values that
  change between runs masked; that and the SQL sent too.
* **Order and state**  
  Each class independent from the same starting database, its tests in order; every test independent, making its own
  data; one ordered chain for the whole application.
* **Starting the application**  
  A JUnit extension; a plain static method each class calls; a JUnit Platform listener; the build starting it first.

## Decision Outcome

Accepted, as the maintainers chose in conversation.

* **One test for each behaviour:** one request the explorer sent and its response. Flows are a later layer.
* **Libraries:** RestAssured for every request the explorer sent, to an HTTP API, Spring's included, or a
  server-rendered page, against the real application; plain JUnit for a batch job, running it on an input and
  comparing its output. No MockMvc. Playwright for UI tests, which drive a real browser through a page, once the
  explorer drives one. Not for a request alone: Playwright starts a Node.js program of its own, even for its request
  API, and the agent refuses it, since it can't see what such a program does; UI tests will need it allowed.
* **What it checks:** the status and the whole approved response; until the explorer records responses, the status
  and where the request ended. A value that differs when the explorer sends the
  behaviour twice is masked as `{any}`; an id an earlier test made is named, `{clientId}`, and checked to be that id;
  a person can name more fields to mask in the settings. The SQL is judged by the H2 compatibility verdicts, not here.
* **A server error on H2:** the behaviour is written as a test, `@Disabled`, its reason the error and the statement H2
  rejected, and the console counts them, so each gap stays in sight while the run passes.
* **Order and state:** each class starts from the same database and runs its tests in order, sharing the ids they
  make; a class never needs another to have run.
* **Starting:** each class calls `<Application>ForTesting.running().reset()` in a plain `@BeforeAll`. `running()`
  starts the application on first use and keeps it for the run, until the JVM ends; `reset()` puts the database back
  to its starting rows and returns the address to send to. No JUnit extension, so each class shows what it starts, and
  it runs the same from an IDE.

### Consequences

* Good: one way to test every API, through the real server; a failure stays in its class; the application starts once.
* Good: gaps on H2 are tests, counted, not lost.
* Bad: RestAssured through a real server is slower than MockMvc; a team can add MockMvc tests of its own.
* Bad: a class's tests depend on each other's order; a person reading one test reads the class.
* Affected: the explorer (sending each behaviour twice), the writer of the behaviours' tests, `<Application>ForTesting`,
  the test dependencies local start adds, the local-start guide, and the examples' approved files.

## More Information

* Builds on: [Generated tests are named as sentences for what each behaviour does](0070-generated-tests-are-named-as-sentences-for-what-each-behaviour-does-grouped-by-api-tag-with-the-exact-request-as-display-name.md),
  and replaces [the decision to write the behaviours as Playwright tests](0048-the-explorers-behaviours-become-playwright-tests-in-java-sent-with-playwrights-request-api-and-run-by-junit-one-test-per-behaviour-in-replay-order.md)
* Later decisions that build on this: none yet
