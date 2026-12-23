---
status: "superseded by [The explorer's core chooses a create's body and its prerequisites from the handler's graph, and path reading, its rules file and the old choice of values go](0133-the-explorers-core-chooses-a-creates-body-and-its-prerequisites-from-the-handlers-graph-and-path-reading-its-rules-file-and-the-old-choice-of-values-go.md)"
decision-makers: Airgap maintainers
group: How it works
---

# The explorer's core turns its paths into a rules file of one rule per error site, chooses the body from the rules in a fixed order, and judges the paths only to check it

## Context and Problem Statement

[The explorer's core chooses a POST endpoint's body from the paths to its error sites, and a rule is a view written beside them, not the model](0130-the-explorers-core-chooses-a-post-endpoints-body-from-the-paths-to-its-error-sites-and-a-rule-is-a-view-written-beside-them-not-the-model.md)
had the solve choose a body from the paths: start from the API document's example, take the first path that fires,
try the edits its conditions suggest, and keep the edit with the lowest score. A score adds weights for paths left
undecided and for clear paths made undecided.

On the trial application's loan, that repair loop ran 36 rounds and sent a body that got a 400:

* An early round left out the principal to clear a check that runs only while `disbursementData` is sent.
* A later round left out `disbursementData`, so that check can no longer run.
* The repair loop adds edits but doesn't undo them, so the principal stayed out.

The loop repairs one path at a time. It doesn't use the kind of rule each path checks, or the condition that makes a
conditionally required field's check run, although path reading already sorts every path by its kind. The body
depends on the order of the paths, on ties broken by a field's name, and on weights. Each candidate edit judges every
path again, about 4.3 million judgings for the loan's 17,000 paths, in 36 to 48 seconds.

Path reading also drops what it can't write out. A value past the size bound becomes an unknown that keeps neither the
body fields it read nor why it was dropped. A rule on such a value appears to read no field.

## Considered Options

* **Keep the repair loop, with a pass that puts left-out fields back**
  Mends the loan's 400. The order dependence, the weights and the cost of judging every path for every edit stay.
* **Choose the body from the rules, from the required fields up**
  Leaves out every optional field of the example, so a field the code needs without checking it, and the values the
  API document holds, are lost.
* **Turn the paths into a rules file, start from the example, and keep each field that meets its rules**
  The body follows from the rules in a fixed order, and the paths are judged once, to check it. A path that fires on
  the chosen body is a gap in the readers, fixed in path reading.

## Decision Outcome

Chosen by the maintainers in conversation: turn the paths into a rules file, start from the example, and keep each
field that meets its rules.

* Path reading writes a rules file for each endpoint: JSON with a schema in `schema/`, beside the paths file. The
  paths file is a binary cache, stamped with a hash of the application's classes and of path reading's version.
* There is one rule for each error site. Paths that differ only in conditions off the body are merged, and each
  distinct condition on the body is a case. Each rule holds its site, the status the site ends the request with, its
  kind, the fields it checks, its trigger, its cases, and how it is decided: from the bytecode, by running the
  application's code, or undecided with the cause.
* A use of a body value that throws when the field is absent, and a call on a body value that throws an unchecked
  exception (a number's parse, an enum's `valueOf`), are error sites ending the request in a 500.
* A value past the size bound is an opaque value. It keeps the body fields and rows it reads, the call that computes
  it, and why and where its formula was dropped. A condition on it is decided by running that call in the
  application. While the solve runs, the airgap agent blocks each statement on its thread that could change rows, so
  running the application's code leaves the database as it was; the explorer's real requests are not blocked.
* The body is chosen in a fixed order: the example's fields that meet their rules, other values for those that don't,
  the required fields added, triggers followed, and complex rules and prerequisites chosen from their own fields. Every
  path is judged once on the body. A path that fires stops the endpoint as a gap in the readers. An undecided rule
  doesn't take a field out.
* The census is deleted: the rules file shows what path reading decides and what it loses.

It takes effect when the core is switched on by [the explorer's new core plan](../explorer-core-plan.md) (decision 15
there).

When the core is switched on, this record replaces:

* [Each create's rules are one ruleset, found before the first try and never changed, kept apart from the values to try and from what the tries showed](0128-each-creates-rules-are-one-ruleset-found-before-the-first-try-and-never-changed-kept-apart-from-the-values-to-try-and-from-what-the-tries-showed.md)
* [The rules model's public methods take value types and are named for what they return, with "field" meaning a request's field](0129-the-rules-models-public-methods-take-value-types-and-are-named-for-what-they-return-with-field-meaning-a-requests-field.md)
* [After a route's first 2xx, the explorer sends the optional fields no try sent, in groups it halves on a 400](0113-after-a-routes-first-2xx-the-explorer-sends-the-optional-fields-no-try-sent-in-groups-it-halves-on-a-400.md)
* [A create's next try starts from the body that got furthest, and a change that brings back a failure an earlier try got past is undone](0127-a-creates-next-try-starts-from-the-body-that-got-furthest-and-a-change-that-brings-back-a-failure-an-earlier-try-got-past-is-undone.md)

### Consequences

* Good: the same paths give the same body every run, with no weights and no rounds.
* Good: the solve judges each path once, not once for every edit it tries.
* Good: one record, the rules file, is read by the solve, by people and by each step's checks.
* Good: a value cut at the size bound keeps the fields and the call that a rule needs.
* Bad: running the application's code to decide a computed value depends on the write check being right. A call the
  check can't follow to its end counts as saving a row, so its condition stays undecided.
* Bad: an optional field of the example that meets its rules is sent, and may switch on a rule only running the code
  decides.
* The core plan's steps change: paths turned into rules (R2), a more complete inference (R3), and the body chosen from
  the rules (R4) come before chains in general. The repair loop's code, its fixtures for weights and pairs of edits,
  and `PathsCensus` go.

## More Information

* Builds on: [The explorer's core chooses a POST endpoint's body from the paths to its error sites, and a rule is a view written beside them, not the model](0130-the-explorers-core-chooses-a-post-endpoints-body-from-the-paths-to-its-error-sites-and-a-rule-is-a-view-written-beside-them-not-the-model.md), whose paths it keeps as the record the body is checked against
* Later decisions that build on this: none yet
* Background: [the explorer's new core plan](../explorer-core-plan.md), "Opaque values", "The rules file" and "Choosing the body"
