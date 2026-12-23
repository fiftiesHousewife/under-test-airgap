---
status: accepted
decision-makers: Airgap maintainers
group: How it works
---

# The explorer's core chooses a create's body and its prerequisites from the handler's graph, and path reading, its rules file and the old choice of values go

## Context and Problem Statement

The explorer had two cores for choosing a create's body:

* **Path reading**: every path to an error site read from the bytecode before the first request, turned into a rules
  file of one rule per site, and a solver that judged the paths on a body and repaired the ones that would fail.
* **The handler's graph**: each method's gates, calls, returns and throws joined into one graph for the handler. A
  route to the return is chosen on the body; a request is sent; the gates nearest where the agent's records show it
  threw are edited.

The graph's core got the trial application's loan product, client and loan creates to a 2xx; path reading's did not.
Keeping both doubled the code to maintain and to keep in agreement, through a test of the graph against path
reading.

In the loop, the old explorer still chose every create's values, by halving, ledgers of guesses, tries and their
states, offers and value sources. Its frame did not choose values: the login, the order of creates, the GETs,
updates and deletes, and the behaviours, `explore.jsonl` and `explore-results.jsonl` that the acceptance step and the
generated tests read.

A create's prerequisite rows were partly guessed: path ids from the path's shape (`CreatesByDepth`, `ParentRows`),
ids in the body given by hand to the graph's core.

## Considered Options

* **Keep both cores, the graph's first.** Path reading stays as a second opinion. Every change to the walk is kept in
  agreement with both, and the path solver's 100 tests keep running on a design that is no longer used.
* **Replace the explorer whole with the graph's core.** The behaviours, the log, the login, the GETs and the order of
  creates are written again for the graph, though nothing in them chooses a value.
* **The graph's core chooses each create's values inside the explorer's frame, and finds its prerequisites itself.**
  The frame's one place that builds a create's run builds a run on the graph instead, sending through the frame's own
  sender, so each request is still a behaviour and a line of the log. A repository gate reading a body or path field
  names a row the create needs and the table its query reads; the create whose recorded insert goes into that table is
  its maker, run first through its API.

## Decision Outcome

Chosen by the maintainers in conversation: the graph's core chooses each create's values inside the explorer's frame,
and finds its prerequisites itself. In order:

1. What the graph doesn't use goes: the agreement test of the graph against path reading, the rules file and its
   trial, the solve hook and its programs, the path solver, and the replay programs of the old explorer's tries.
2. `CreatesFirst` builds a run on the graph's solve and edits for each create. Prerequisites come only from the
   graph; the order by path depth and the newest row's id go, the frame running a maker when a create's graph asks for
   its row, and each chain is recorded for the generated test.
3. Everything behind how a create chose its values goes: the halving, ledgers, tries and their states, offers, value
   sources, and the earlier engine outside `paths.walk`.
4. The building of paths to error sites is cut out of the walk the graph is read in.

### Consequences

* Good: one core to maintain; the walk serves only the graph; a create's prerequisites follow from its code, not
  from the shape of its path.
* Good: the acceptance step, the generated tests and the console read the same files as before.
* Bad: until step 2 is built, the loop's creates still choose their values the old way, and the graph's core runs only
  by hand, through `GraphCreate`.
* Bad: the rules file a person could read for each endpoint goes; what the graph decided is seen in the requests
  `GraphCreate` logs, and later in a drawing of the graph.
* Affected: `airgap-test-bench/constraints` (`paths.walk` and the packages outside it), `airgap-test-bench/api-explorer`
  (`CreatesFirst`, `creates`, the graph package), the test-the-explorer-interactively skill, and
  [the explorer's core plan](../explorer-core-plan.md).

## More Information

* Builds on: [The explorer's core turns its paths into a rules file of one rule per error site, chooses the body from the rules in a fixed order, and judges the paths only to check it](0132-the-explorers-core-turns-its-paths-into-a-rules-file-of-one-rule-per-error-site-chooses-the-body-from-the-rules-in-a-fixed-order-and-judges-the-paths-only-to-check-it.md), which this replaces.
* Later decisions that build on this: none yet.
* Background: [the explorer's core plan](../explorer-core-plan.md), its section "Next, as agreed".
