---
status: proposed
decision-makers: Airgap maintainers
group: How it works
---

# The explorer finds the values a field accepts by sending a made-up value and recording what the application compares it with

## Context and Problem Statement

Knowing which fields a route reads is not enough when only certain values work. Fineract's 93 operations that take
`?command=` (approve, disburse or reject a loan, and the rest) do nothing without the right command; its code compares
the parameter with each command in 125 places. Its OpenAPI document names the commands only in prose. Every request
body is checked against the keys its resource accepts, with `supportedParams.contains(key)`. Without these values the
explorer can create a loan but never move it on, and much of the SQL is behind those steps.

## Considered Options

* **The person gives the values, in the explore settings' `values`**  
  Nothing to build. Not automatic: a person must know every command.
* **Read the values from the document's descriptions**  
  Small. Works for documents written as Fineract's is; a guess elsewhere, and nothing without a document.
* **Send a made-up value, and record each constant it is compared with and each collection it is looked up in**  
  The agent rewrites the call sites of `String.equals`, `equalsIgnoreCase`, `Collection.contains` and `Map.get` in
  the application's own packages, with Byte Buddy's `MemberSubstitution`, and records the other side when one side is
  the explorer's made-up value. One request per operation finds every command, and every key a body accepts. The
  JDK's own classes are never rewritten. Rewriting the application's own code is new for the agent.

## Decision Outcome

Proposed: **send a made-up value and record what it is compared with**, with the person's `values` still first, and
only under local start. To be discussed before it is built, after the next Fineract run shows how much is missed
without it.

### Consequences

* Good, because the values come from the code that checks them, so they are right however the document is written,
  or with none.
* Bad, because the agent rewrites the application's own classes for the first time, which the design and the
  security plan must say, with why it is safe: only under local start, only comparisons, only recording.
* Bad, because a comparison made in a library rather than in the application's own packages is missed.
* Work: the backlog item `the-explorer-finds-the-values-a-field-accepts-by-sending-a-made-up-value`.

## More Information

* Builds on: [The explorer finds routes from each framework's registry, with annotations as the fallback, and the fields each route reads from hooks while its requests run](0080-the-explorer-finds-routes-from-each-frameworks-registry-with-annotations-as-the-fallback-and-the-fields-each-route-reads-from-hooks-while-its-requests-run-not-from-static-analysis.md).
* Later decisions that build on this: none yet.
* Background: EvoMaster's white-box heuristics, section 5, <https://arxiv.org/abs/2309.08360>;
  [Finding endpoints from the HTTP handling itself](../exploring-an-application-research.md#finding-endpoints-from-the-http-handling-itself);
  [the plan](../api-end-to-end-plan.md).
