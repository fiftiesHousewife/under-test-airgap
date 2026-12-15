---
status: accepted
decision-makers: Airgap maintainers
group: How it works
---

# Every count the loop shows names its unit, and the units are endpoints, POST endpoints, creates, requests, behaviours and tests

## Context and Problem Statement

The local-start loop's console showed several counts with no unit, each with a different denominator. The creates bar
showed "146 of 146: 69 made, 37 stopped, 40 blocked". The 146 were the POST requests in the API document whose path
ends in a word, and many of those change rows or report on them rather than insert one. The explore bar showed
"71 of 110 routes with a 2xx". There, 110 was the number of routes known so far, a number that grew as responses named
more. A create run again during the explore phase pushed the creates bar to "148 of 146". "Route", "endpoint",
"operation", "create" and "try" were used for overlapping things, and the glossary defined only "endpoint".

## Considered Options

* **Endpoint as the one word for a method and a path.** It is in the glossary already, and in the endpoint-to-SQL
  mapping. The code's `RouteTable` and the routes record keep their names until they are next changed.
* **Route.** This matches the code, but the glossary and the plans would change.
* **Operation.** This is the API document's word, and it doesn't fit a page's form or link.
* **A create is any POST endpoint.** This is simple, but the counts then mix inserts with other POSTs.
* **A create is a POST endpoint whose 2xx inserted a row, as the SQL shows.** This is exact, and it is known only once
  the endpoint has succeeded.

## Decision Outcome

Chosen by the maintainers in conversation:

* Every count names its unit, as rule 10 of the [glossary](../../GLOSSARY.md) says.
* The units are endpoint, POST endpoint, create, request, behaviour and test.
* A create is a POST endpoint whose 2xx inserted a row.
* A POST endpoint ends as succeeded, failed or not sent, not as made, stopped or blocked. "Blocked" stays the agent's
  word for a call it doesn't let through.
* A request is counted as a request, not as a try.
* A pass is one run through the POST endpoints. The console shows the pass's number.

### Consequences

* Good: each count on the console can be read alone, and two counts with the same unit can be compared.
* Good: "blocked" means one thing again.
* Bad: the console's words, `explore-results.jsonl`'s `ended` values and its schema change. A results file an earlier
  run wrote is still read for the comparison with the run before.
* The local-start guide, the explorer's plans and the skills use the units from now on. Older plan text changes when
  it is next edited.

## More Information

* Builds on: [the glossary](../../GLOSSARY.md)
