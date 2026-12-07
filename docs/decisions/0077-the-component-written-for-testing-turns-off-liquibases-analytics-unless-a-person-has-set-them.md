---
status: accepted
decision-makers: Airgap maintainers
group: How it works
---

# The component written for testing turns off Liquibase's analytics, unless a person has set them

## Context and Problem Statement

The component written for testing runs each database's changelog fixture with Liquibase before the application
starts ([Each system's fixtures are generated with the tests and adopted with them](0072-each-systems-fixtures-are-generated-with-the-tests-and-adopted-with-them-the-schema-as-liquibase-changesets-the-tests-run-and-the-loop-reads-the-same-files.md)).
From 4.30, Liquibase sends what it ran to its makers, at `config.liquibase.com`, unless
`liquibase.analytics.enabled` is `false`. Run under the agent, the first run of Petclinic's and Oracle HR's generated
tests had that call refused and reported, so the examples' check failed. Run without the agent, from an IDE, the
call would go out from a developer's machine.

## Considered Options

* **Turn the analytics off in the generated code, unless the property is already set**  
  No call goes out, with or without the agent. A person who wants the analytics, or sets the property elsewhere,
  keeps their own value.
* **Allow the call in the examples' settings**  
  The tests pass under the agent, but an unguarded run still sends it, and every project adopting the component
  would need the same allowance.
* **Leave it refused**  
  The agent reports it on every run, and the examples' check fails.

## Decision Outcome

Chosen in conversation by the maintainers: `AirgapChangelogs`, generated beside the component, sets
`liquibase.analytics.enabled` to `false` before it runs a changelog, unless the system property is already set.
Liquibase before 4.30 has no such property and ignores it.

### Consequences

* A library local start adds to a project is checked for calls home when it is added, and they are turned off in
  the generated code, as here.
* The agent's report stays empty for the generated tests, so the examples' check holds.
* `ChangelogsSource` writes the property; `ForTestingSourceTest` checks it is there.

## More Information

* Builds on: [Each system's fixtures are generated with the tests and adopted with them](0072-each-systems-fixtures-are-generated-with-the-tests-and-adopted-with-them-the-schema-as-liquibase-changesets-the-tests-run-and-the-loop-reads-the-same-files.md),
  [This repo runs its own builds under its own agent, and fails on any risky call](0009-this-repo-runs-its-own-builds-under-its-own-agent-and-fails-on-any-risky-call.md)
* Later decisions that build on this: none yet
