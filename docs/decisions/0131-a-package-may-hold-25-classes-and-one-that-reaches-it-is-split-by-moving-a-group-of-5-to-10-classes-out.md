---
status: accepted
decision-makers: Airgap maintainers
group: How this repo works
---

# A package may hold 25 classes, and one that reaches it is split by moving a group of 5 to 10 classes out

## Context and Problem Statement

The shared java-conventions plugin fails a package of more than 20 classes. Kept under that limit, code grew packages
of one or two classes, split off only to stay under it: about 55 packages in this repo hold fewer than 5. A package
that small shows nothing about how the code is arranged, and moving a class across one adds a public member.

## Considered Options

* **Keep the limit of 20**  
  Packages stay small, and each split to stay under the limit makes packages too small to mean anything.
* **Raise the limit to 25, and split by a group of 5 to 10 classes**  
  A package grows a little past 20 before a split, and a split moves out a group of classes that belong together.

## Decision Outcome

Accepted, as the maintainers chose in conversation: **a package may hold 25 classes. One that reaches it is split by
moving a group of 5 to 10 related classes into a new package, never into packages of one or two classes. A package
holds at least 5 classes, unless it must stand alone,** as the agent's hook packages do: each handles one kind of
call, they don't import each other, and the hooks for application classes load only if the application loads them.

### Consequences

* `PackageSize` in `build-logic` sets java-conventions' limit to 25 in every module; the agent's own setting of 40
  still holds for its main package and its advice packages.
* The packages of fewer than 5 classes are folded into a neighbour as the code near them changes; those in the old
  explorer go when the explorer's new core replaces it.
* [AGENTS.md](../../AGENTS.md)'s code standards say the same.

## More Information

* Builds on: [The code-quality rules come from the shared java-conventions plugin, pinned to a version](0023-the-code-quality-rules-come-from-the-shared-java-conventions-plugin-pinned-to-a-version.md)
* Later decisions that build on this: none yet
