---
status: accepted
decision-makers: Airgap maintainers
group: How it works
---

# H2 stands in for Oracle, SQL Server and Sybase ASE through its own modes and airgap's dialect rules, each mode probed on every JDK and each dialect held to approved ledgers

## Context and Problem Statement

Many old applications use Oracle, SQL Server or Sybase ASE (Adaptive Server Enterprise). A developer's machine in a
company rarely has any of them. H2 is a Java database with compatibility modes for Oracle and SQL Server, but each
mode covers only part of its database's SQL, and H2 has no Sybase mode. A rule that relies on a mode's behaviour
breaks silently if H2 behaves otherwise on another JDK or version. How should the stand-in cover these three
databases, and what shows that it agrees with them?

## Considered Options

* **H2's own modes, plus airgap's dialect rules where a mode falls short, probed and held to approved ledgers**  
  Runs in the JVM on JDK 8 and later, with no install. Each rule exists because a probe or a real schema showed the
  mode falls short. Real databases in containers check agreement in CI, away from the developer's machine.
* **Real databases in containers on the developer's machine**  
  The real behaviour, but it needs Docker, which many companies don't allow on a developer's machine, and the
  vendors' licensed images, which a company's rules may forbid.
* **An emulator per database**  
  Closest to each database, but a large program to write and keep for each, with no existing base to start from.

## Decision Outcome

Accepted, as the maintainers chose in conversation: H2 stands in for Oracle, SQL Server and Sybase ASE through its own
compatibility modes, plus airgap's dialect rules where a mode falls short.

* **Each dialect:** a folder in the `dialects` module with its mode, its settings, a lexer and its rewrites.
  * `oracle/`: H2's Oracle mode, nulls sorted last as Oracle sorts them, Oracle 19.0 in the metadata.
  * `sqlserver/`: H2's MSSQLServer mode, names and text compared without regard to case, as SQL Server's usual
    collation compares them.
  * `sybase/`: H2's MSSQLServer mode, keeping case as ASE's default sort order does, with double quotes making
    strings.
* **Probes:** a `probes` source set, run by `probesOnJdk<version>` on every supported JDK as part of `check`, records
  what each mode reads and rejects. A rule relies on a mode's behaviour only after a probe confirms it.
* **Contract tests:** `dialect-contracts` replays Spring Batch's and Quartz's scripts for each database, read from
  their jars, through its dialect into H2. `./gradlew check` fails if a ledger differs from the approved one in
  `airgap-h2/contracts/approved/`.
* **Each rule has its case**, a file in the dialect's test cases that shows what it rewrites.
* **Real databases:** [the conformance layer plan](../conformance-layer-plan.md) adds Oracle and SQL Server in
  containers, in CI only, to check agreement case by case.
* Local start recognises each database by its JDBC URL, and Oracle and SQL Server also by their usual ports.

### Consequences

* Good: an Oracle, SQL Server or Sybase application launches on a developer's machine with no install and no Docker.
* Good: a change in H2 or a JDK that breaks a mode's behaviour fails the build, before a rule relies on it.
* Bad: the stand-in agrees with each database only as far as the probes, the cases and the corpora reach.
* Bad: the Sybase dialect has no H2 mode of its own and no real database to compare with.
* Files: `airgap-h2/rules/.../oracle/`, `airgap-h2/rules/.../sqlserver/`, `airgap-h2/rules/.../sybase/`, `airgap-h2/rules/src/probes/`,
  `airgap-h2/rules/build.gradle.kts`, `airgap-h2/contracts/`, `airgap-test-bench/loop/.../databases/DialectStandIns.java`,
  `airgap-test-bench/loop/.../settings/Dialects.java`, and [the database dialects page](../database-dialects.md).

## More Information

* Builds on: [A database gets the first stand-in on a ladder whose check passes, H2 flipped to its dialect first](0034-a-database-gets-the-first-stand-in-on-a-ladder-whose-check-passes-h2-flipped-to-its-dialect-first.md);
  [The engine that stands in for a database is chosen by measuring each on the same corpora, H2 until another measures better](0036-the-engine-that-stands-in-for-a-database-is-chosen-by-measuring-each-on-the-same-corpora-h2-until-another-measures-better.md);
  [It runs on JDK 8 and later, needing no administrator rights or containers](0005-it-runs-on-jdk-8-and-later-needing-no-administrator-rights-or-containers.md);
  [Connections to other programs on the machine are allowed and reported, and container engines' sockets are refused unless allowed](0027-connections-to-other-programs-on-the-machine-are-allowed-and-reported-and-container-engines-sockets-are-refused-unless-allowed.md)
* Later decisions that build on this: [The stand-in rejects rules, schema files and checked statements that would run code, read files or reach a URL, and hands out only its own objects](0051-the-stand-in-rejects-rules-schema-files-and-checked-statements-that-would-run-code-read-files-or-reach-a-url-and-hands-out-only-its-own-objects.md);
  [Results measured on real vendor databases stay out of the repository for now, because of the vendors' licence terms](0054-results-measured-on-real-vendor-databases-stay-out-of-the-repository-for-now-because-of-the-vendors-licence-terms.md);
  [The stand-in returns a stored procedure call's results from a stub kept as data, matched on the call's arguments, and runs no stub code](0057-the-stand-in-returns-a-stored-procedure-calls-results-from-a-stub-kept-as-data-matched-on-the-calls-arguments-and-runs-no-stub-code.md)
* Background: [the conformance layer plan](../conformance-layer-plan.md);
  [the research on Oracle, SQL Server and Sybase](../oracle-sql-server-and-sybase-research.md);
  [the transaction behaviour plan](../transaction-behaviour-plan.md).
