---
status: accepted
decision-makers: Airgap maintainers
group: How this repo works
---

# The repo is Java only, and code that writes another language builds it with a DSL: JavaPoet for Java, jOOQ for SQL

## Context and Problem Statement

Local start writes Java (`<Application>ForTesting`, the behaviours' tests and the class they send with) and SQL (an
inferred schema, its changelog, its made-up rows). It built both by joining strings, and from `.java.template` files.
Nothing checks such text until it compiles or runs in someone else's project: an import missed, a quote not escaped,
a keyword in the wrong dialect. And text of one language held inside another is hard to read and review.

## Considered Options

* **For Java**  
  JavaPoet: types, methods and code blocks, with imports worked out and strings escaped, small and with no
  dependencies; JavaParser, which also parses, so generated code could be merged with an adopted file, but bigger
  and more verbose; Roaster, which edits existing source too but brings Eclipse's compiler; strings and templates, as
  before.
* **For SQL**  
  jOOQ's DSL, already a dependency of the dialect rules, which renders DDL and statements in each database's
  dialect; strings, as before.

## Decision Outcome

Accepted, as the maintainers chose in conversation.

* **The rule:** the repo is Java only. No main source holds HTML, CSS, SQL or Java as strings or text templates to
  write out; it builds them with a DSL. A string of another language stays only where it is data read or matched,
  such as a statement the application sent.
* **Java:** JavaPoet, Square's 1.13.0, its last release, which runs on Java 8 as local start does; bundled into the
  Gradle and Maven plugins' jars with local start.
* **SQL:** jOOQ's DSL, rendered in the database's dialect.
* AGENTS.md's rules that agents break most hold the rule, with an example of each.

### Consequences

* Good: generated Java has its imports, escaping and layout right by construction; generated SQL is in the dialect
  it is for.
* Good: a reviewer reads Java that builds Java or SQL, not text to imagine compiled.
* Bad: JavaPoet 1.13.0 gets no more releases; Palantir's fork is the way on once local start may need a newer Java.
* Bad: the plugins' jars carry JavaPoet's classes unrelocated.
* Affected: local start's generated Java (the behaviours' tests, `Requests`, `<Application>ForTesting`), the schema
  writers' DDL, changesets and rows.

## More Information

* Builds on: [Generated tests send each behaviour with RestAssured](0071-generated-tests-send-each-behaviour-with-restassured-check-the-whole-approved-response-and-start-the-application-once-a-run.md),
  [Each system's fixtures are generated with the tests and adopted with them](0072-each-systems-fixtures-are-generated-with-the-tests-and-adopted-with-them-the-schema-as-liquibase-changesets-the-tests-run-and-the-loop-reads-the-same-files.md)
* Later decisions that build on this: none yet
