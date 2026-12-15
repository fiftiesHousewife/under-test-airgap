---
status: "superseded by [Results measured on Oracle's and SQL Server's free editions are committed and shown in CI, with no licence notice](0107-results-measured-on-oracles-and-sql-servers-free-editions-are-committed-and-shown-in-ci-with-no-licence-notice.md)"
decision-makers: Airgap maintainers
group: How it works
---

# Results measured on real vendor databases stay out of the repository for now, because of the vendors' licence terms

## Context and Problem Statement

The conformance layer checks the stand-in against real Oracle and SQL Server databases in containers. Each run
measures, case by case, where H2 in a dialect agrees with the real database and where it differs. Oracle XE's licence
forbids disclosing "results of any program benchmark tests" without Oracle's consent, and SQL Server's terms on
publishing results haven't been read in full. On a public repository, a workflow run's artifacts and logs are public
too, and a failing task prints expected and actual values. A committed list of compared cases, beside a list of
differences, implies every other case agreed. Where should these results be kept?

## Considered Options

* **Keep every vendor result out of the repository for now**  
  The repository holds only airgap's own cases, the expected settings and the cases' hashes. The detail stays in a
  maintainer's build folder, and the public CI log shows a pass or a fail.
* **Commit the results**  
  Anyone can read where the stand-in agrees, but the repository may disclose results the vendors' terms forbid.
* **Run the comparison in a private repository's CI, or encrypt each artifact to the maintainers' keys**  
  The results are kept and shared among maintainers, at the cost of a second repository or key handling in the job.

## Decision Outcome

Accepted, as the maintainers chose in conversation: results measured on Oracle or SQL Server stay out of the
repository for now, because of the vendors' licence terms. A later record can change this.

* **Committed:** airgap's own cases, `settings.txt` with the expected settings, and the case hashes `check` reads.
* **In a maintainer's build folder only:** an approval's `compared.txt` and `differences.txt`, `claims.txt`, and the real
  database's codes, rows and messages.
* **The public CI:** logs only a pass or a fail, and uploads no artifact.
* A company running the comparison on its own licensed database keeps everything in its own build.

### Consequences

* Good: the repository discloses no measured result on a vendor's database.
* Good: `check` can still fail on a stale case, from the hashes alone.
* Bad: readers of the repository can't see where the stand-in agrees with each real database, only that the last run
  passed.
* Bad: each maintainer approves a run from their own build folder, so approvals aren't shared through source control.
* Files: [the conformance layer plan](../conformance-layer-plan.md#what-is-committed-while-the-licence-question-is-open),
  `airgap-h2/contracts/`, the real-database job the plan adds to CI, and the backlog's decision item on the licence
  question.

## More Information

* Builds on: [H2 stands in for Oracle, SQL Server and Sybase ASE through its own modes and airgap's dialect rules, each mode probed on every JDK and each dialect held to approved ledgers](0050-h2-stands-in-for-oracle-sql-server-and-sybase-ase-through-its-own-modes-and-airgaps-dialect-rules-each-mode-probed-on-every-jdk-and-each-dialect-held-to-approved-ledgers.md)
* Later decisions that build on this: none yet.
* Background: [the conformance layer plan](../conformance-layer-plan.md#the-real-database-layer).
