---
status: accepted
decision-makers: Airgap maintainers
group: How it works
---

# Local start marks each launch in the SQL record, and judges faults only after the last mark

## Context and Problem Statement

The agent records the SQL an application sends in one file, `calls-sql.jsonl`, across all of local start's launches.
Each line is a statement's shape, or a fault: a statement H2 rejected, or one that failed when run. An early launch
fails on tables the inferred schema doesn't have yet; a later launch, with the schema, runs clean. Acceptance and the
ending's list of refused statements read the record. Read whole, it shows faults that the last launch already fixed.
How should local start tell the last launch's faults from earlier ones?

## Considered Options

* **A mark line before each launch, faults judged only after the last mark**  
  One file still holds every statement for inference. Acceptance and the ending read only what follows the last
  mark.
* **One record per launch**  
  Each launch's faults are separate, but inference has to read and merge every file, and the agent needs a new file
  name each launch.
* **Judge all launches**  
  The simplest, but a fault the schema already fixed blocks acceptance, and the ending lists statements that now run.

## Decision Outcome

Accepted, as the maintainers chose in conversation: local start writes a `{"line":"launch"}` mark into the SQL record
before each launch, and judges faults only after the last mark.

* The mark is one of the record's line kinds in `schema/airgap-sql.schema.json`.
* Acceptance's check for faults, and the ending's list of refused and failed statements, read only the lines after
  the last mark.
* Every line, before and after the marks, still feeds schema inference.

### Consequences

* Good: a schema that fixed an earlier launch's faults is accepted on the strength of the last launch.
* Good: one file still holds every statement the application sent.
* Bad: a reader of the record has to find the last mark first.
* Files: `airgap-test-bench/loop/.../LoopRun.java`, `airgap-test-bench/loop/.../FailedStatements.java`,
  `airgap-test-bench/loop/.../accepting/Cleanliness.java`, `airgap-test-bench/loop/.../schemas/SchemaRound.java`,
  `schema/airgap-sql.schema.json`, and the local-start guide.

## More Information

* Builds on: [The Gradle plugin makes an application start on its own, by a loop that stands in for each system a start reaches](0031-the-gradle-plugin-makes-an-application-start-on-its-own-by-a-loop-that-stands-in-for-each-system-a-start-reaches.md);
  [H2 stands in for a database only if every SQL statement the application is known to send compiles in H2](0033-h2-stands-in-for-a-database-only-if-every-sql-statement-the-application-is-known-to-send-compiles-in-h2.md)
* Later decisions that build on this: [An inferred schema takes its tables and types from the SQL sent and the JPA entities, and local start infers one only where the application makes no schema](0045-an-inferred-schema-takes-its-tables-and-types-from-the-sql-sent-and-the-jpa-entities-and-local-start-infers-one-only-where-the-application-makes-no-schema.md);
  [Local start accepts what it built only when the run finished clean, never over a project's file, and behaviours only once one more launch replays them all as approved](0044-local-start-accepts-what-it-built-only-when-the-run-finished-clean-never-over-a-projects-file-and-behaviours-only-once-one-more-launch-replays-them-all-as-approved.md)
* Background: [the schema discovery plan](../schema-discovery-plan.md).
