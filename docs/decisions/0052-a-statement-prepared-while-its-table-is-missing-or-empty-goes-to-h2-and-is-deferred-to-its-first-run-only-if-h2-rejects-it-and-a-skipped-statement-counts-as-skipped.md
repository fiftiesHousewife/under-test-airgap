---
status: accepted
decision-makers: Airgap maintainers
group: How it works
---

# A statement prepared while its table is missing or empty goes to H2, and is deferred to its first run only if H2 rejects it, and a skipped statement counts as skipped

## Context and Problem Statement

An application often prepares its statements early, before its tables have rows, and sometimes before they exist.
H2 rejects some statements that a real database accepts at that point, such as an `INSERT ... SELECT` over empty
tables. The stand-in skips some statements that can change nothing. A prepared statement that became a no-op for its
whole life would never change rows added later, and a statement cache keeps it for good. The statement check runs
each recorded statement on empty tables, so a skipped statement could look as if it compiled. What should the
stand-in do with such a statement, and how should the check count it?

## Considered Options

* **Send it to H2, and defer it only if H2 rejects it**  
  Most statements prepare on H2 as they are. A rejected one waits, and runs or fails once its tables allow it. The
  check counts a skipped statement as skipped, with why.
* **Always defer**  
  Every statement on an empty table waits for its first run, so a statement H2 can't compile at all is found late.
* **Fail at prepare**  
  H2's error reaches the application at once, but an application that prepares early fails at launch, though a real
  database would run it.

## Decision Outcome

Accepted, as the maintainers chose in conversation: a statement prepared while its table is missing or empty goes to
H2, and is deferred to its first run only if H2 rejects it, never dropped.

* A prepared statement passes only the skip rules. If H2 rejects it while it would change nothing, the application
  gets a `DeferredStatement`. It does nothing while that holds, and throws H2's own error once it doesn't.
* A plain statement that can change nothing is skipped.
* The statement check writes each skip as `<id> skipped <why>`. `h2-compatibility.json` holds each statement's verdict
  (compiled, skipped or rejected) and each system's count of skipped statements, and local start's message names how
  many were skipped.

### Consequences

* Good: rows added after a statement was prepared are changed when it runs.
* Good: the check's verdict for a statement is the true one, so H2 is chosen only on statements that compiled.
* Bad: a deferred statement's error reaches the application at its first run, later than a real database's.
* Files: `airgap-h2/rules/.../jdbc/DeferredStatement.java`, `airgap-h2/rules/.../jdbc/Skips.java`,
  `airgap-h2/rules/.../jdbc/Statements.java`, `airgap-h2/rules/.../jdbc/StandInConnection.java`,
  `airgap-h2/rules/.../cases/StatementCheck.java`, `airgap-test-bench/loop/.../schemas/check/` (`Checked`, `Verdicts`),
  `schema/airgap-h2-compatibility.schema.json`, and the local-start guide.

## More Information

* Builds on: [H2 stands in for a database only if every SQL statement the application is known to send compiles in H2](0033-h2-stands-in-for-a-database-only-if-every-sql-statement-the-application-is-known-to-send-compiles-in-h2.md);
  [A database gets the first stand-in on a ladder whose check passes, H2 flipped to its dialect first](0034-a-database-gets-the-first-stand-in-on-a-ladder-whose-check-passes-h2-flipped-to-its-dialect-first.md)
* Later decisions that build on this: none yet.
* Background: [the conformance layer plan](../conformance-layer-plan.md#the-skipped-verdict-end-to-end).
