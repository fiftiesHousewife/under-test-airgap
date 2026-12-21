---
status: "superseded by [The explorer's core turns its paths into a rules file of one rule per error site, chooses the body from the rules in a fixed order, and judges the paths only to check it](0132-the-explorers-core-turns-its-paths-into-a-rules-file-of-one-rule-per-error-site-chooses-the-body-from-the-rules-in-a-fixed-order-and-judges-the-paths-only-to-check-it.md)"
decision-makers: Airgap maintainers
group: How it works
---

# The explorer's core chooses a POST endpoint's body from the paths to its error sites, and a rule is a view written beside them, not the model

## Context and Problem Statement

The explorer chooses a create's body by trying: it sends a body, reads the failure, changes fields and sends again.
[Each create's rules are one ruleset, found before the first try and never changed](0128-each-creates-rules-are-one-ruleset-found-before-the-first-try-and-never-changed-kept-apart-from-the-values-to-try-and-from-what-the-tries-showed.md)
made a ruleset the model of a create, and the explorer rules model plan gave each kind of rule a class.

A spike read, from the bytecode of the method handling each request, every path to an error site: the conditions
under which that site runs, in terms of the request. Solved into a body inside the running application, the trial
application's loan product, client and loan each reached a 2xx on the first request.

Of the kinds of failure found, those decided from the bytecode alone, as a rule can state them, were 9 of the loan's
18, 4 of the loan product's 14 and 3 of the client's 6. The rest held only given a stored row (an active client, a
product's start date), a value the application's code computes (a first repayment date derived through calendars),
or the user and tenant. Some paths are partial: a merged value whose branches lost their conditions, a value past the
size bound.

## Considered Options

* **Rules as the model**  
  A rule (required, a range, one of a set, a type, a row that must exist) is easy to read and maps to a JSON Schema.
  It has no room for a stored row's state, a computed value, a condition on another field, or the site a rule comes
  from. About half the trial application's rules don't fit, and a partial path written as a rule is wrong, not
  incomplete.
* **Paths as the model, rules as a view written beside them**  
  The body is solved from the paths, evaluated against the body, the chain's rows and the application's own methods.
  Each condition is classified once when it is read (a field present, a field against a constant or a set, a field
  against another field, a row that exists, a row's column in a state, a value the code computes, a switch, the user
  and tenant). The rules view is the paths whose conditions on the body read one field, each other condition written
  as when it applies. It is written for people, for comparing with the API document and for the generated tests'
  names, and the choice doesn't read it.
* **Both as models, kept in step**  
  Two models of one create, each able to disagree with the other: the drift [the simplification plan](../explorer-simplification-plan.md)
  set out to remove.

## Decision Outcome

Proposed: paths as the model, rules as a view written beside them. It takes effect when the core is switched on by
[the explorer's new core plan](../explorer-core-plan.md) (decision 15 there); until then the search and its records
stand.

When accepted, it replaces:

* [Each create's rules are one ruleset, found before the first try and never changed, kept apart from the values to try and from what the tries showed](0128-each-creates-rules-are-one-ruleset-found-before-the-first-try-and-never-changed-kept-apart-from-the-values-to-try-and-from-what-the-tries-showed.md)
* [The rules model's public methods take value types and are named for what they return, with "field" meaning a request's field](0129-the-rules-models-public-methods-take-value-types-and-are-named-for-what-they-return-with-field-meaning-a-requests-field.md)
* [After a route's first 2xx, the explorer sends the optional fields no try sent, in groups it halves on a 400](0113-after-a-routes-first-2xx-the-explorer-sends-the-optional-fields-no-try-sent-in-groups-it-halves-on-a-400.md): the body sends each field of the example no firing path stops
* [A create's next try starts from the body that got furthest, and a change that brings back a failure an earlier try got past is undone](0127-a-creates-next-try-starts-from-the-body-that-got-furthest-and-a-change-that-brings-back-a-failure-an-earlier-try-got-past-is-undone.md): there is one send, and no next try

### Consequences

* Good: the same body every run, from the same bytecode and rows; each failure is a gap in the analysis, fixed in
  general with a fixture test.
* Good: rules that hold only given a row, or a computed value, are used where they hold instead of being dropped.
* Good: path reading writes, before the first request, the rules view, each selector's cases (the valid variants,
  from the constants each selector field is compared with) and the discrepancies between the rules view and the API
  document, each feeding the generated test that records it.
* Bad: a path is harder to read than a rule; the log has to say, for each field, the path that set or left it out.
* Bad: partial paths are undecided until the analysis follows them (merges keeping their conditions, error lists
  followed across methods), and choosing works round them meanwhile.
* The explorer rules model plan, the explorer simplification plan, the up-front rule discovery plan and the code-only
  validations plan are superseded by the core plan, apart from the generated tests the code-only validations plan
  sets out.

## More Information

* Builds on: [Each create's rules are one ruleset, found before the first try and never changed, kept apart from the values to try and from what the tries showed](0128-each-creates-rules-are-one-ruleset-found-before-the-first-try-and-never-changed-kept-apart-from-the-values-to-try-and-from-what-the-tries-showed.md), whose aim (every rule before the first request) it keeps
* Later decisions that build on this: [The explorer's core turns its paths into a rules file of one rule per error site, chooses the body from the rules in a fixed order, and judges the paths only to check it](0132-the-explorers-core-turns-its-paths-into-a-rules-file-of-one-rule-per-error-site-chooses-the-body-from-the-rules-in-a-fixed-order-and-judges-the-paths-only-to-check-it.md)
* Background: [the explorer's new core plan](../explorer-core-plan.md), "What the spikes found"
