---
status: "superseded by [Each generated test class loads the data its tests read, as the explorer met it, and reverts to the reference data after](0092-each-generated-test-class-loads-the-data-its-tests-read-as-the-explorer-met-it-and-reverts-to-the-reference-data-after.md)"
decision-makers: Airgap maintainers
group: How it works
---

# Generated tests start from the application's reference data, reset only after a write, and create the rows they need, rather than replay the explorer's run

## Context and Problem Statement

The explorer sends thousands of requests, and some of them create rows that later requests read. To make each test
meet the data the explorer met, the generated tests replay the explorer's run. Before each class they reset every
database standing in to the copy taken once the application had started. Then, before each test, they send again
every request the explorer sent before it that may have changed data, as
[Generated test classes are split by the path's first two words, and each test re-sends what the explorer sent before it](0076-generated-test-classes-are-split-by-the-paths-first-two-words-and-each-test-re-sends-what-the-explorer-sent-before-it.md)
settled, through the generated `Explored`.

On an API application with about a thousand routes, this was the trial's result:

| Measure | Count |
|---|---|
| Tests | 1,935 in 920 classes |
| Writes kept for replay | 1,116 |
| Requests replayed in a run | about 470,000 |
| Time per test | about 3 seconds |

Half the classes only read, yet each one reset the databases and replayed every earlier write. Of the 1,930 tests,
310 expect a 2xx, and only 75 of those name an id that a row the explorer made could supply.

## Considered Options

* **Keep the replay, and reset only when needed, with the classes in the order the explorer sent them**  
  The tests stay as they are. A simulation of the trial's tests cut the replays to about 160,000, still about 20 minutes
  of requests. Each test still depends on the whole run before it.
* **Keep the replay, and save a copy of the databases every few writes, to restore the nearest one**  
  The simulation cut the replays to about 6,000, but needed about 430 restores. The cost is more generated code, a
  new copy API on the stand-in driver, and dozens of temporary files. Each test still depends on the whole run
  before it.
* **Start every class from the reference data, reset only after a write, and have a class make the rows its tests need**  
  The reference data is the schema and rows the application has once started, from its migrations and its own start;
  the copy taken then is already kept. Nothing is replayed. The stand-in driver marks a database changed when a
  statement other than a plain read runs through it, and a class's teardown puts the databases back only if that mark
  is set. A class whose tests name rows the explorer made first sends the requests that made them, found from the
  response that gave the explorer each id. The classes become independent of each other and of the run's order.
* **Reset before each test, and have each test make its own rows**  
  Each test is independent of the others in its class too. Tried on a large API, it cost about 4.5 s a test: nearly
  every test signs in and creates, so the databases, hundreds of tables, are put back before nearly every test.
* **Start from the reference data, and disable a test that needs a row the explorer made**  
  Quick, but up to 75 behaviours go untested until a person writes their setup.
* **Explore from the reference data too, resetting before each request**  
  What the explorer records would match what the tests meet. The explorer would then never reach anything behind a
  create.

## Decision Outcome

Chosen by the maintainers in conversation: **start every class from the reference data, reset only after a write, and
have a class make the rows its tests need.** Each test class takes care of its own setup and teardown. The replay of
the explorer's run is removed.

* A class's tests share its setup's rows, and run in the order the explorer sent their requests, so a test that
  changes or removes a row comes after those that read it, as when explored.
* The teardown puts the databases back after the class's tests, if a statement since may have changed them. After a
  class that only read, it does nothing.
* The explorer keeps an id that a successful POST's response gave its own resource as a token in the requests after
  it, `{made.<place>.<key>}`: the request's place in the order sent, and the JSON key the id came under.
* A class's setup, `Requests.setUp(...)` in its `@BeforeAll`, sends each request that made an id its tests'
  requests name, and those that made the ids those name, earliest first, each named in a comment above it. Each must
  be taken, or the class fails saying which and what it responded. What each responds fills the tokens. Its
  `@AfterAll` calls `Requests.tearDown()`.
* The setup also signs in first: the first POST the application took that sends a value the explore settings give,
  such as a password, unless every test's own request sends such a value.
* The generated `Setup` reads those requests from `setup.json` beside the tests; `Explored` and `explored.json` are
  gone.

### Consequences

* Good: each test sends its own request and, at most, the few creates its row needs, so a suite of about two thousand
  tests runs in minutes, not an hour and a half.
* Good: a test reads on its own. Its setup shows the rows it needs, and it passes in any order.
* Good: a class that only reads never resets the databases.
* Bad: the explorer must record which earlier response gave each value it sent, and the generator must write those
  requests into a test as its setup.
* Bad: a test that depends on a change the explorer made without a response naming it, such as a setting changed by
  one request and read by another, may see a different outcome from the one kept. The first run after this change
  shows how many.
* Bad: the changed mark comes from SQL text, so a write the driver can't see, such as one made by a connection that
  doesn't go through the stand-in driver, doesn't set it. Any statement that isn't a plain read sets it, a procedure's
  call and a read of a sequence's next value included, to be safe.
* Bad: the application's own background work, such as a scheduled job that writes, sets the mark too, so the databases
  are put back more often than the tests need.
* Affected: `dialects`' `StartedCopies` and `ListenedCall`, local start's explorer (`Made`, `ValueTokens`) and
  `behaviourtests` (`Setups`, `Setup`, `Requests`, `Ended`, `Given`, `TestClass`), the behaviours' schema, the
  local-start guide, and [the design](../design.md).

## More Information

* Replaces, in part: [Generated test classes are split by the path's first two words, and each test re-sends what the explorer sent before it](0076-generated-test-classes-are-split-by-the-paths-first-two-words-and-each-test-re-sends-what-the-explorer-sent-before-it.md),
  whose split of the classes still stands.
* Builds on: [Generated tests are named for their operation and outcome, and each sends the request the explorer kept, exactly](0089-generated-tests-are-named-for-their-operation-and-outcome-and-each-sends-the-request-the-explorer-kept-exactly.md)
* Later decisions that build on this: none yet.
* Background: the trial's numbers are in the backlog item's notes.
