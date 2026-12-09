---
status: proposed
decision-makers: Airgap maintainers
group: How it works
---

# The explorer spends its requests on routes making progress and routes with no 2xx first, and each route has its own patience

## Context and Problem Statement

[The explorer's limits are set per route, so they grow with the number of endpoints and pages](0087-the-explorers-limits-are-set-per-route-so-they-grow-with-the-number-of-endpoints-and-pages.md)
made `patience_per_route` a run-wide count: the run ends after `patience_per_route` times the routes known requests
in a row that find no new SQL. The explorer chose each next route by the new SQL it had found, less its tries.

On a large API this spends the requests badly:

* A run ends at its most requests, with routes still to try. In one run of a 968-route API, 40% of the requests went
  to routes that already had a 2xx.
* A create that responds with a 400 naming a field to fix gets no more tries than any other route. A run gave each of
  the API's root creates (clients, accounts) 9 of its 9,680 requests, and none got a 2xx.
* A route that fails because a row it needs isn't there isn't tried again after the create that makes the row
  succeeds.

## Considered Options

* **A budget per route, spent in order of progress and 2xx**  
  A request makes progress when it finds new SQL or the response corrects what the explorer sends. The order is: a
  route with no 2xx that just made progress; each untried route; routes with no 2xx; routes with a 2xx. Each route
  gets one request for each of its fields and `patience_per_route` more that make no progress. A spent route with no
  2xx gets them again, up to three times, when another route gets its first 2xx or writes a table in which its
  queries found no row. The run ends when every route is spent, or at the most requests. The setting keeps its name
  and default, with a new meaning.
* **Keep the run-wide patience, and only reorder**  
  Smaller change. The run still ends on a quiet stretch, which a large API hits while most routes have tries left.
* **A fixed share of requests for each route**  
  Simple to explain. A create that is being corrected step by step needs more than its share, and a route with no
  fields needs one.

## Decision Outcome

Proposed: **a budget per route, spent in order of progress and 2xx**. It replaces the part of the per-route limits
decision about `patience_per_route`; `requests_per_route` is unchanged.

### Consequences

* Good: the requests go where they can turn a failing route into a 2xx, and a route that needs another's row is tried
  again once that row may exist.
* Good: the run ends when it has nothing left to try, so a small application finishes early.
* Bad: a settings file's `patience_per_route` means something else, and a run may now be longer or shorter than
  before with the same number.
* Bad: a route may get up to four rounds of its patience, so a run on a large API more often reaches its most
  requests.
* The [local-start guide](../guides/local-start.md) and the settings' [schema](../../schema/airgap-local-start.schema.json)
  describe the setting's meaning and the order.

## More Information

* Builds on: [The explorer's limits are set per route, so they grow with the number of endpoints and pages](0087-the-explorers-limits-are-set-per-route-so-they-grow-with-the-number-of-endpoints-and-pages.md)
* Later decisions that build on this: none yet
* Background: the [API end-to-end plan](../api-end-to-end-plan.md), section "What each route with no 2xx showed"
