---
status: accepted
decision-makers: Airgap maintainers
group: How it works
---

# The dialects module splits into the rules, the stand-in connection and the programs that run cases, depending one way

## Context and Problem Statement

The `dialects` module holds three kinds of code: the model of a dialect's rules, the JDBC connection that runs
statements on H2 through those rules, and the programs that run cases and the statement check in a JVM of their own.
Its main package had reached the limit of 20 classes. The agent, local start and `dialect-contracts` each use a
different part. How should the module be laid out?

## Considered Options

* **One module, one package**  
  No change, but the package can't grow, and every part can reach every other.
* **One module, split into packages that depend one way**  
  The rules model stays in the main package. The stand-in connection and the case programs get packages of their
  own. Each package grows within its limit, and the direction of use is plain.
* **Separate published modules**  
  Each part is its own jar, but the agent and local start then need several jars, versioned together.

## Decision Outcome

Accepted, as the maintainers chose in conversation: the dialects module splits into the rules, the stand-in
connection and the programs that run cases, depending one way.

* The main package keeps the rules model: `Dialect`, `Rule`, `RuleFiles`, `Outcomes`, `StatementListener`, `Strings`.
* `dialects.jdbc` holds what runs statements on H2: `H2StandIns`, `StandInConnection`, `Statements`, the skips,
  lookups and constraint naming.
* `dialects.cases` holds `CaseRunner`, `ContractCase` and `StatementCheck`, which run in their own JVM.
* `cases` depends on `jdbc`, and `jdbc` on the main package. The dependencies run only that way.
* Local start names `StatementCheck` by its package, so a local start and an agent from different releases don't mix.

### Consequences

* Good: each package has room to grow, and a change to one part touches one package.
* Good: the module stays one jar for the agent and local start.
* Bad: `RuleFiles` is public for its splitter of pack statements alone.
* Files: `airgap-h2/rules/.../airgap-h2/rules/`, `airgap-h2/rules/.../jdbc/`, `airgap-h2/rules/.../cases/`, `airgap-agent/.../jdbc/JdbcRedirects.java`,
  `airgap-h2/contracts/.../Replay.java`, `airgap-test-bench/loop/.../schemas/check/CheckCommand.java`, and the dialects module's
  README.

## More Information

* Builds on: [Code the build tools share is one module each builds into its jar, and the loop's packages depend one way](0038-code-the-build-tools-share-is-one-module-each-builds-into-its-jar-and-the-loops-packages-depend-one-way.md);
  [The code-quality rules come from the shared java-conventions plugin, pinned to a version](0023-the-code-quality-rules-come-from-the-shared-java-conventions-plugin-pinned-to-a-version.md)
* Later decisions that build on this: none yet.
* Background: [the conformance layer plan](../conformance-layer-plan.md#package-layout).
