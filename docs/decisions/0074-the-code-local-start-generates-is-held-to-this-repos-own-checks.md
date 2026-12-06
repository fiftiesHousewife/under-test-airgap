---
status: accepted
decision-makers: Airgap maintainers
group: How this repo works
---

# The code local start generates is held to this repo's own checks

## Context and Problem Statement

Local start writes code into a person's project: `<Application>ForTesting`, the class its tests send requests with,
the behaviours' test classes, and soon each system's fixtures. A team adopts that code and keeps it. Code that this
repo would reject for its own sources (methods too long, names that say nothing, copy-pasted blocks, bug patterns)
would be low-quality code put into their project under our name. Nothing checked it until it compiled in theirs.

## Considered Options

* **This repo's own checks, run over the generated code in this repo's build**  
  The java-conventions Checkstyle and PMD rules over the sources generated for each example, and SpotBugs over them
  once compiled. A rule the generator breaks fails this repo's build, not the person's.
* **Running the person's own checks over it**  
  Their rules vary, and many old projects have none; it says nothing about the generator's own quality.
* **No check, only review**  
  What it was. A change to the generator is reviewed as Java that builds Java; the code it writes is seen by no one
  until it lands in a project.

## Decision Outcome

Accepted, as the maintainers chose in conversation: the generated code is held to this repo's own checks.

* A test generates the component written for testing, its fixtures and its tests for each example, and runs the
  java-conventions Checkstyle and PMD rules over them. Any finding fails the build.
* SpotBugs runs over the generated classes once compiled, in the examples' run.
* A rule left out for generated code is listed, with why; for example, one assertion per test may be relaxed for a
  test that checks a whole approved response in one `assertAll`.

### Consequences

* Good: what a team adopts already meets the bar this repo keeps for itself.
* Good: the generator is tested on what it writes, not only on whether that compiles.
* Bad: the build takes longer by a generation and a lint for each example.
* Affected: `local-start`'s generated sources and the examples' run.

## More Information

* Builds on: [The repo is Java only, and code that writes another language builds it with a DSL](0073-the-repo-is-java-only-and-code-that-writes-another-language-builds-it-with-a-dsl-javapoet-for-java-jooq-for-sql.md),
  [The code is held to strict quality checks run by the build](0007-the-code-is-held-to-strict-quality-checks-run-by-the-build-and-pushes-go-through-a-script-that-syncs-the-issues.md)
* Later decisions that build on this: none yet
