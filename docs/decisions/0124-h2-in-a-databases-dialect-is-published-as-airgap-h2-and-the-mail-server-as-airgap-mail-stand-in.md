---
status: accepted
decision-makers: Airgap maintainers
group: How this repo works
---

# H2 in a database's dialect is published as airgap-h2, and the mail server as airgap-mail-stand-in

## Context and Problem Statement

`airgap-stand-ins` held two unrelated things: the JDBC driver that opens H2 in a database's dialect, and a mail server
for tests. The dialect rules it carries lived in `dialects/`, and their contract tests in `dialect-contracts/`, apart
from it. A team that wants only H2 that behaves like Oracle had to take the mail server too, and the folders didn't
show that the driver, its rules and their tests are one thing.

## Considered Options

* Keep `airgap-stand-ins` as it is.
* Publish the driver as `airgap-h2`, with the rules and contracts in folders under it, and the mail server as
  `airgap-mail-stand-in`.
* Publish the rules on their own as well.

## Decision Outcome

Chosen: `airgap-h2` and `airgap-mail-stand-in`, as the maintainers agreed in conversation.

- `airgap-h2/` is the published driver, with the rules built into its jar. `airgap-h2/rules/` holds the dialect
  rules, and `airgap-h2/contracts/` their contract tests, which are never published.
- `airgap-mail-stand-in/` is the mail server, with no dependencies.
- Every published module's folder carries its artifact's name, so the `airgap-` prefix marks what is published.
- The tests the local-start loop writes depend on `airgap-h2` where a setting names airgap's driver, and on
  `airgap-mail-stand-in` where they read mail.

### Consequences

* Good, because a team can take H2 in a dialect alone, as a library useful without the agent.
* Good, because the driver, its rules and their tests sit together.
* Bad, because a project that depended on `airgap-stand-ins` changes its dependency. No release has published it yet.
* Bad, because the rules still live in a module of their own inside `airgap-h2/`: the agent carries them too, and
  can't depend on the driver.

## More Information

* Replaces the artifact's name in [A component for testing reaches H2 in a database's dialect through airgap's own JDBC driver, published in airgap-stand-ins, not the agent](0063-a-component-for-testing-reaches-h2-in-a-databases-dialect-through-airgaps-own-jdbc-driver-published-in-airgap-stand-ins-not-the-agent.md); the rest of that decision stands.
* Builds on [The local-start loop is split into modules, each using only those below it](0123-the-local-start-loop-is-split-into-modules-each-using-only-those-below-it.md).
