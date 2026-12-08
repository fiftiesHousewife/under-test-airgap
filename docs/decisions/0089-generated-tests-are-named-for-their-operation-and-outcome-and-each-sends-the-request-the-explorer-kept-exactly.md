---
status: proposed
decision-makers: Airgap maintainers
group: How it works
---

# Generated tests are named for their operation and outcome, and each sends the request the explorer kept, exactly

## Context and Problem Statement

Two accepted records settle how the behaviours' tests are written:
[Generated tests are named as sentences](0070-generated-tests-are-named-as-sentences-for-what-each-behaviour-does-grouped-by-api-tag-with-the-exact-request-as-display-name.md)
and
[Generated test classes are split by the path's first two words](0076-generated-test-classes-are-split-by-the-paths-first-two-words-and-each-test-re-sends-what-the-explorer-sent-before-it.md).
Both were written for an application of pages, and both broke on Apache Fineract, an API of 971 operations:

* A class for each tag or each first two words of the path held dozens of operations. Cut to fit 150 lines, it
  became numbered classes (`OwnersEditBehaviours2Test`), against the glossary's rule against numbers in names.
* Each test sent its values as one form-encoded text, in the query, or as a form for a POST. Fineract takes JSON
  bodies, path parameters and headers. The tests sent `{clientId}` unfilled, no body, and no login or tenant header,
  so 11 of 13 failed on the first class run, where the explorer had been answered.
* A test written from the explorer's values had to rebuild the request the explorer sent, so any difference between
  the two ways of building it showed up as a test that failed for no reason in the application.

## Considered Options

* **Names**
  * **For the operation and the outcome.** A class for each operation, named for it (`PlaceAnOrderTest`, from the
    summary Place an Order; `GetOwnersTest` with no summary), in a package for its group, the API document's tag or
    the path's first word. A class that would pass 150 lines goes on in `PlaceAnOrderContinuedTest`. Each method is
    the outcome in words: `placesTheOrder` for success, `isRejectedWithoutName` for a 400 naming a field,
    `isNotFound`, `failsWithAServerError`. A success with no operation name is a sentence from its method and path:
    `showsTheFormForANewPet`, `addsAPet`, `updatesTheOwner`, `getsOwners`.
  * **As before, by tag or by path, with a sentence for each test.** A class mixes operations, and its sentences
    repeat the operation's words.
* **What a test sends**
  * **The request the explorer kept, exactly.** The explorer keeps each request as it sent it: its address with the
    path filled in, its body and type, and its operation's headers. The test sends that, so a test and the explore
    can't differ in how a request is built. A value the explore settings hold is kept as `{given.<name>}` and a date
    near the day as `{today+n}`; both are made when the test runs. The settings' headers, a login or a tenant, go
    with every request, read from the settings when the tests run.
  * **The values, rebuilt into a request.** As before: two ways to build one request, which must agree for every
    kind of API.

## Decision Outcome

Proposed: named for the operation and the outcome, and each test sends the request the explorer kept, exactly. Once
accepted, it replaces the two records above.

* A test is one statement:
  `assertAll(requests.upTo(12).send("POST /orders", "application/json", "{\"name\":\"Ann\"}").respondedWith(201, "/orders"))`,
  with `.header(name, value)` before `send` for an operation's own header.
* `Explored` re-sends the requests before a test's own that may have changed the data, from `explored.json`, which
  now holds each such request as sent, with its place in the run: any but a GET, HEAD or OPTIONS, unless it got a
  status an application sends before doing anything (400, 401, 404, 405, 406, 415). One refused later, such as a 403
  or a 500, may have used up an id. Re-sending every request made a large application's tests take hours.
  Requests that change nothing, such as a GET of a form page, aren't sent again, so a session or a form's token a
  test needs comes from its own requests.
* `Given` reads the loop's settings file when the tests run: its headers and its values. It is generated with the
  settings file's path from the project's folder, where a build runs its tests, and `-Dairgap.localStartSettings`
  names another. With no file there are no headers to send, so a test that needs no value runs from any folder; one
  that needs a value the file would hold fails, naming the file it looked for.
* Behaviours written before requests were kept still have tests: their values are sent as a query, or a form for a
  POST, as before.

### Consequences

* Good: a test sends what the explorer sent, so a test that fails shows a difference in the application, not in the
  writer.
* Good: no number in any generated name; a test's class names its operation, and its method its outcome.
* Bad: a request with a long JSON body makes a long test; the body is cut into pieces of 70 characters, joined with
  `+`.
* Bad: a test that sends a value the settings hold, such as a password, or a header they hold, needs the loop's
  settings file when it runs, where the generated `Given` says or named with `-Dairgap.localStartSettings`.
* Affected: the behaviours' writer in local start, the behaviours file's
  [schema](../../schema/airgap-behaviours.schema.json), [the local-start guide](../guides/local-start.md), and the
  examples' approved tests.

## More Information

* Builds on: [Generated tests send each behaviour with RestAssured](0071-generated-tests-send-each-behaviour-with-restassured-check-the-whole-approved-response-and-start-the-application-once-a-run.md),
  [The code local start generates is held to this repo's own checks](0074-the-code-local-start-generates-is-held-to-this-repos-own-checks.md)
* Replaces, once accepted: [Generated tests are named as sentences](0070-generated-tests-are-named-as-sentences-for-what-each-behaviour-does-grouped-by-api-tag-with-the-exact-request-as-display-name.md),
  [Generated test classes are split by the path's first two words](0076-generated-test-classes-are-split-by-the-paths-first-two-words-and-each-test-re-sends-what-the-explorer-sent-before-it.md)
* Later decisions that build on this: none yet
