---
status: proposed
decision-makers: Airgap maintainers
group: How it works
---

# The dialect rules are published as Test Stand-Ins, a library of their own, once schema discovery has shaped them, Postgres first

**Decided by:** Airgap maintainers · **Status:** proposed

## Context and Problem Statement

The `dialects` module makes H2 stand in for a database in that database's dialect
([0034](0034-a-database-gets-the-first-stand-in-on-a-ladder-whose-check-passes-h2-flipped-to-its-dialect-first.md)).
The connection names itself as the database it stands in for, so Liquibase and Hibernate write that database's SQL.
A pack adds the functions and views H2 lacks, rewrites cover what H2 writes differently, and constraints get the
names the database would give them. With these, all of Fineract's changesets run where plain H2's Postgres mode fails
on the first. `dialect-contracts` holds it to a schema recorded from a real Postgres: Spring Batch's and Quartz's
schemas come out the same, and Fineract's differ in a known, approved list.

The module has no dependencies, compiles to Java 8, and is reached only by the agent, by reflection from the
bootstrap class path. Outside airgap, teams that test against Postgres have three choices: H2's own Postgres mode,
which is weak; an embedded real Postgres (Zonky), a native binary that needs System V shared memory, which macOS
limits to 32 segments and which some sandboxes refuse; and Testcontainers, which needs Docker, the first thing a
locked-down machine refuses. The question is whether to publish the dialect rules for that wider use.

## Considered Options

* **Publish them, from this repo, as an artifact of their own, Test Stand-Ins, after schema discovery, Postgres only at first**  
  Teams without Docker or a native Postgres get a stand-in that runs wherever the JVM does, with its differences
  from Postgres stated, not discovered. It needs a public interface (a JDBC URL such as
  `jdbc:h2-dialect:postgresql:mem:<db>`, a `DataSource`, a JUnit extension, probably Spring Boot test support), which
  becomes a promise kept across releases. Waiting until the schema-discovery work, which will push the rules hardest,
  keeps that interface from being fixed too early. One repo and one release process carry it.
* **Publish them now**  
  Sooner use, but the interface would be fixed before schema discovery shows what it needs, and the differences list
  is one corpus deep.
* **Publish them as a project of their own, in another repo**  
  A cleaner identity, but two release processes, and the rules would drift from the agent that carries them.
* **Keep them inside airgap**  
  No promises to keep beyond the agent's, and no pull on the maintainers' time from users of databases airgap doesn't
  need; but the gap other teams have stays open, and the work is used only by airgap's users.

## Decision Outcome

Proposed: publish them, from this repo, as an artifact of their own, Test Stand-Ins, once the schema-discovery work
is done, with
Postgres the only dialect at first. Before the first release:

1. Its public interface is designed and recorded in a decision of its own.
2. Its documentation leads with what it is for (starting an application, and tests that don't depend on the real
   database's exact behaviour) and with the approved differences from a real Postgres, published as its
   compatibility report, so nobody mistakes it for Postgres.
3. It is called Test Stand-Ins (artifact `test-stand-ins`, under `io.github.fiftieshousewife`), the person's choice:
   a home for stand-ins in general, H2 in a dialect the first. Its documentation says each stand-in is not the system
   it stands in for, and suggests no endorsement by the Postgres or H2 projects.
4. Another dialect is added only when an airgap trial needs one.

### Consequences

* Good: teams on locked-down machines, or in CI without Docker, get a Postgres stand-in that runs in the JVM, with
  its differences stated by a check the build runs.
* Good: wider use finds statements the rules don't yet handle, each becoming a rule with its case.
* Bad: a public interface to keep stable, H2 upgrades to follow promptly, and issues from users of dialects airgap
  doesn't need.
* Bad: it will be used for testing data behaviour, where its known differences (`TIME` precision, `oid`, JSON kept as
  text) matter; the documentation has to make them impossible to miss.
* The agent keeps carrying the module as it does now; the published artifact adds the public interface around it.
* The MongoDB and message-broker stand-ins, when built, could join Test Stand-Ins; they mostly wrap existing
  projects, so whether each does is decided when it comes.

## More Information

* Builds on: [A database gets the first stand-in on a ladder whose check passes, H2 flipped to its dialect first](0034-a-database-gets-the-first-stand-in-on-a-ladder-whose-check-passes-h2-flipped-to-its-dialect-first.md),
  [H2 stands in for a database only if every SQL statement the application is known to send compiles in H2](0033-h2-stands-in-for-a-database-only-if-every-sql-statement-the-application-is-known-to-send-compiles-in-h2.md)
* Later decisions that build on this: none yet
* Background: [the database stand-in plan](../database-stand-in-plan.md), whose layer 3 results are the
  differences this would publish
