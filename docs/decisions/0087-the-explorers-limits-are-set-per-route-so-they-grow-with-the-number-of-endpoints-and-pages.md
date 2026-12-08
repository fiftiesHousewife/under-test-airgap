---
status: accepted
decision-makers: Airgap maintainers
group: How it works
---

# The explorer's limits are set per route, so they grow with the number of endpoints and pages

## Context and Problem Statement

The local-start loop's explorer stops at the first of two limits in its settings: `requests`, the most requests it
sends after a start, and `patience`, how many requests in a row may find nothing new. Both were fixed numbers, 400
and 80 by default.

A fixed number suits one size of application only:

* A small application of 20 pages is explored to the end well before 400 requests.
* Apache Fineract, an API of over 800 operations, used up 3,000 requests with 428 of its routes tried only once.
  A route tried once has had no second try with the fields its 400 named, so its create never worked, and the
  routes that need what it creates were left responding 404.
* `patience` of 80 ends the explore of a large API early. One pass over its routes can find nothing new for more
  than 80 requests in a row while most routes still have tries left.

So each person has to work out the numbers for their application, and they're wrong once it grows.

## Considered Options

* **Per route: each limit is a number for each route the explorer knows**  
  The most requests is `requests_per_route` times the routes known, and the run with nothing new may last
  `patience_per_route` times the routes known. A route is an endpoint, a page, a form or an API operation. The
  routes known grow as responses name more, so the limits grow with them. The same settings suit a small and a
  large application.
* **Fixed numbers, with larger defaults**  
  Nothing changes in the code. A large application still needs its own numbers, and a small one may run for longer
  than it needs, since patience is what ends it.
* **Per route, with a fixed ceiling as well**  
  It bounds a run on an application whose routes keep growing, such as one that links to a new address on every
  page. It's two settings for each limit, and a ceiling right for one application is wrong for another, the problem
  this decision is meant to solve.

## Decision Outcome

Chosen: **per route**, by the maintainers in conversation. The explore settings' `requests` and `patience` are
replaced by `requests_per_route`, 10 by default, and `patience_per_route`, 3 by default. Each limit is worked out
again before each request, from the routes the explorer knows then. A settings file with the old keys stops the loop
with an error naming the new ones, so a number meant as a total isn't read as one per route.

### Consequences

* The settings' [schema](../../schema/airgap-local-start.schema.json) and [the local-start guide](../guides/local-start.md)
  describe the new keys; the examples' settings files use them.
* The explore bar shows how far the explorer has got against the limit as it stands, so its percentage can go down
  when new routes are found.
* An application that names a new address on each page explores for longer. Its `avoid` setting leaves such
  addresses out.

## More Information

* Builds on: [The explorer finds routes from each framework's registry, with annotations as the fallback](0080-the-explorer-finds-routes-from-each-frameworks-registry-with-annotations-as-the-fallback-and-the-fields-each-route-reads-from-hooks-while-its-requests-run-not-from-static-analysis.md)
* Later decisions that build on this: none yet
