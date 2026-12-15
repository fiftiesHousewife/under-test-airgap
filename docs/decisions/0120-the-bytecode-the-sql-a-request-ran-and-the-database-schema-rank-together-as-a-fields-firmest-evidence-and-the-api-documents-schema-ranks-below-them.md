---
status: accepted
decision-makers: Airgap maintainers
group: How it works
---

# The bytecode, the SQL a request ran and the database schema rank together as a field's firmest evidence, and the API document's schema ranks below them

## Context and Problem Statement

The explorer chooses each field's value from several sources: the application's bytecode, the SQL a request ran and
the rows it read, the database schema, messages, the API document, its examples and names. Where two disagree, one
must win. [A field's allowed values](../explorer-plan.md#how-a-fields-value-is-chosen) ranked the schema the stand-in was made from
first and the bytecode second, and the review of [the cases a field's value can meet](../explorer-value-cases-research.md)
asked whether the SQL and the schema should come before the bytecode or beside it.

The bytecode shows how the application reads and checks a value. The SQL a request ran, and the rows it read, show
what it did with the value, and the database schema holds what the stand-in enforces. The API document's schema is
enforced by nothing: the application doesn't check a body against it, and its types, required fields and examples
can be wrong, as the generated tests expected to fail for a document's mismatches show.

## Considered Options

* **The bytecode, the SQL and the database schema together, the API document's schema below them**
  The sources the application and its database enforce decide. It needs a rule for where the bytecode and the SQL
  disagree.
* **The SQL and the database schema first, the bytecode second**
  As the plan had it. A value the code checks more tightly than its column is then tried first with what the column
  takes.
* **The bytecode first, the SQL and the database schema second**
  The code's checks decide, but a row the code looks a value up in is only known from the SQL.

## Decision Outcome

Chosen by the maintainers in conversation: the bytecode, the SQL a request ran and the database schema rank
together, and the API document's schema below them.

The order, firmest first:

1. the bytecode, the SQL the request ran with the rows it read, and the schema the stand-in was made from;
2. a schema inferred from SQL, or changed by a dialect rule;
3. a message the framework wrote that quotes a value sent and names its Java type;
4. the API document's schema;
5. the document's example;
6. names;
7. the words of error messages.

Where the sources of the first rank disagree, the SQL and the database schema decide which row a value names and
what its column takes, and the bytecode decides a value's type and the application's checks. A value has to pass
both. The run's log keeps each.

### Consequences

* Good: a field's value comes from what the application and its database enforce, not from a document nothing checks.
* Good: a document that is wrong about a field doesn't hold the explorer back, and the mismatch still gets its test.
* Bad: where the document is right and the code can't be read, as with reflection or a framework the readers don't
  know, the document's constraint is read later than it could be.

## More Information

* Builds on: [The explorer learns from the SQL a request caused before a response's wording, and each wording rule is tested on two response formats](0110-the-explorer-learns-from-the-sql-a-request-caused-before-a-responses-wording-and-each-wording-rule-is-tested-on-two-response-formats.md)
* The plan: [A field's allowed values, from the API, the code and the database](../explorer-plan.md#how-a-fields-value-is-chosen)
* The research: [The cases a field's value can meet](../explorer-value-cases-research.md#which-evidence-decides-first)
