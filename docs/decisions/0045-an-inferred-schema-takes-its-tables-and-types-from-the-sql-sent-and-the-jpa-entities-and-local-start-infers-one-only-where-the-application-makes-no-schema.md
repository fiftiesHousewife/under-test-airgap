---
status: accepted
decision-makers: Airgap maintainers
group: How it works
---

# An inferred schema takes its tables and types from the SQL sent and the JPA entities, and local start infers one only where the application makes no schema

## Context and Problem Statement

An old application often keeps no schema in source control. Local start infers one from the SQL the application
sends, recorded by the agent. The SQL holds table and column names, but a column's type is often a guess from how it
is used. Many applications also map their tables in JPA entities, whose annotations name each column and its type.
Some applications make their own schema at launch, through Liquibase, Flyway or Hibernate. An inferred table then
meets the application's own `CREATE TABLE`, and the launch fails with "already exists". Where should an inferred
schema take its tables and types from, and when should local start infer one at all?

## Considered Options

* **The SQL sent, improved by entities read by airgap's own class-file reader, and only where the application makes
  no schema**  
  Local start reads the application's compiled classes without loading them, so it needs no Hibernate and runs no
  application code. It leaves out what the application makes itself.
* **Always infer**  
  Every chosen database gets a schema. Where the application makes its own, the two collide and every launch fails.
* **Use Hibernate's metadata**  
  Hibernate builds the full model from the entities, but only with Hibernate and the application's classes loaded,
  in the version the application uses, and only for applications that use Hibernate.

## Decision Outcome

Accepted, as the maintainers chose in conversation: an inferred schema takes its tables and types from the SQL sent,
improved by JPA entities read by airgap's own reader. It leaves out tables the application makes, and local start
infers one for a chosen database only when the application makes no schema of its own.

* **The SQL record:** every table, column and sequence the application's statements name, from every launch.
* **JPA entities:** each `@Entity`'s `@Table`, and its fields' `@Column`, `@Id`, identity `@GeneratedValue`, and
  `@ManyToOne` or `@OneToOne` join columns, typed by the other entity's id, with a `@MappedSuperclass`'s fields. A name
  left out is snake case, as Spring Boot names it. Local start reads them from the application's own classes (class
  path folders, and a war's or a Spring Boot jar's own classes), never a library's. Entities and Hibernate's mapping
  files are the strongest evidence.
* **Left out:** a table that already exists in the stand-in, and a table the application creates in a recorded
  `CREATE TABLE`, qualified or not.
* **No schema for a chosen database** when the application makes its own: Liquibase's changelogs, Flyway's
  migrations, `spring.sql.init.mode=always`, or Hibernate's `ddl-auto` set to make or update tables. Local start reads
  the class path before each attempt and removes the chosen system's schema before it infers anything. A person's own
  `schema: infer` still holds.
* **Liquibase by content:** a file whose text begins a `databaseChangeLog`, in XML or YAML, counts wherever the project
  keeps it.

### Consequences

* Good: columns get the types the application maps them to, so a date column is a date even when the statements
  don't show it.
* Good: an application that makes its own schema launches without a collision.
* Good: local start runs no application code and needs no Hibernate to read the entities.
* Bad: airgap keeps its own reader of class files and annotations, which has to follow the JPA annotations' rules.
* Bad: a schema the application makes in a way local start doesn't recognise still collides.
* Files: `airgap-test-bench/loop/.../schemas/sources/` (`JpaEntities`, `ClassFile`, `ConstantPool`, `AnnotationValues`,
  `EntityColumns`, `MappedTables`, `SchemaSources`), `airgap-test-bench/loop/.../schemas/Inference.java`,
  `airgap-test-bench/loop/.../schemas/reading/Sequences.java`, `LocalStartSettings`, and the local-start guide.

## More Information

* Builds on: [An inferred schema is also written as a Liquibase changelog in formatted SQL, its made-up rows in a changeset of their own](0040-an-inferred-schema-is-also-written-as-a-liquibase-changelog-in-formatted-sql-its-made-up-rows-in-a-changeset-of-their-own.md);
  [H2 stands in for a database only if every SQL statement the application is known to send compiles in H2](0033-h2-stands-in-for-a-database-only-if-every-sql-statement-the-application-is-known-to-send-compiles-in-h2.md);
  [Local start chooses a stand-in for a system the settings don't list only when asked, by rules kept as data](0041-local-start-chooses-a-stand-in-for-a-system-the-settings-dont-list-only-when-asked-by-rules-kept-as-data.md);
  [Local start marks each launch in the SQL record, and judges faults only after the last mark](0046-local-start-marks-each-launch-in-the-sql-record-and-judges-faults-only-after-the-last-mark.md)
* Later decisions that build on this: none yet.
* Background: [the schema discovery plan](../schema-discovery-plan.md);
  [discovering an application's database](../discovering-an-applications-database.md).
