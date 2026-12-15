---
status: accepted
decision-makers: Airgap maintainers
group: How it works
---

# Results measured on Oracle's and SQL Server's free editions are committed and shown in CI, with no licence notice

## Context and Problem Statement

[Results measured on real vendor databases stay out of the repository for now, because of the vendors' licence terms](0054-results-measured-on-real-vendor-databases-stay-out-of-the-repository-for-now-because-of-the-vendors-licence-terms.md)
kept every outcome measured on Oracle or SQL Server out of the repository, its CI logs and its artifacts, until a
final choice. Each Oracle and SQL Server rule so far follows what the vendor's documentation says, and none is
measured on the database itself. The comparison against Oracle Database Free and XE, and SQL Server Developer and
Express, in containers is the next step, and where its results are kept decides whether readers of the repository can
see where the stand-in agrees.

## Considered Options

* **Keep the results out of the repository, as before**  
  Nothing measured is public; each maintainer approves from their own build folder, and readers see only a pass or a
  fail.
* **Commit the results and show them in CI**  
  Agreements, approved differences and the cases compared are in source control, approvals are shared, and a failing
  comparison shows its values in the CI log.
* **A private repository's CI, or artifacts encrypted to the maintainers' keys**  
  Results are shared among maintainers at the cost of a second repository or key handling.

## Decision Outcome

Chosen by the maintainers in conversation: results measured on Oracle's and SQL Server's free editions are committed
and shown in CI. The repository redistributes neither database: the containers are pulled from the vendors' own
registries when a comparison runs.

* Committed at an approval: `compared.txt` and `differences.txt` for each target, with the real database's side of
  each difference.
* The CI job may log counts, case paths and the values a failing case gave, and may upload its results.
* No file carries a notice or credit of either vendor's licence.

### Consequences

* Good: anyone reading the repository sees where the stand-in agrees with each database and where it differs, and why.
* Good: approvals are shared through source control, not kept in one maintainer's build folder.
* Bad: the earlier record's concern, the XE licence's term on disclosing benchmark results, and SQL Server's terms on
  publishing results, are set aside by this choice.
* Files: [the conformance layer plan](../conformance-layer-plan.md#what-is-committed-while-the-licence-question-is-open),
  `airgap-h2/contracts/`, and the backlog's items on the licence question and the first comparison with Oracle.

## More Information

* Builds on: [Results measured on real vendor databases stay out of the repository for now, because of the vendors' licence terms](0054-results-measured-on-real-vendor-databases-stay-out-of-the-repository-for-now-because-of-the-vendors-licence-terms.md),
  which it replaces
* Later decisions that build on this: none yet
* Background: [the conformance layer plan](../conformance-layer-plan.md#the-real-database-layer)
