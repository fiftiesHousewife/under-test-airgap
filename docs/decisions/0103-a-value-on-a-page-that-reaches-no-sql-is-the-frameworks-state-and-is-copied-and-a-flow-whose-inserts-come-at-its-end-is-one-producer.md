---
status: proposed
decision-makers: Airgap maintainers
group: How it works
---

# A value on a page that reaches no SQL is the framework's state and is copied, and a flow whose inserts come at its end is one producer

## Context and Problem Statement

A server-rendered page carries more than data. Spring Web Flow keeps its state in `execution` and `_eventId`, JSF in
its view state, and many applications a CSRF token. Each is a hidden field the application checks, and a made-up value
fails. A wizard may insert nothing until its last step.

Telling these from data by their names would break the rule that nothing is inferred from names.

The research found no form filler that takes values from the database. FormNexus, the best found, leaves out dropdowns
and models no backend state.

## Considered Options

* **Treat every field as data**  
  The explorer makes values for tokens, and every submit fails.
* **Know each framework's field names**  
  Works for the frameworks listed, and is inference from names.
* **Class a value by whether it reaches SQL**  
  A hidden value that never appears in any statement is the framework's state.

## Decision Outcome

Proposed: **class a value by whether it reaches SQL.**

* A hidden value that reaches no SQL is copied from the last page, never made.
* A select's option values that equal the values a column returned to the same page's SELECT map that parameter to
  the table; the submit's insert confirms it.
* A flow that inserts only at its last step is one producer: the whole flow, from its first page.

### Consequences

* Good: works for any framework, with no list of names.
* Good: a page's own options become valid values for its fields.
* Bad: a hidden value that reaches SQL only on a later page is first taken for state.
* Bad: options cached from an earlier request, or filled by script, aren't mapped.

## More Information

* Builds on: [The explorer maps each endpoint to the SQL its request causes](0097-the-explorer-maps-each-endpoint-to-the-sql-its-request-causes-and-maps-each-parameter-to-a-column-by-a-unique-value-it-sent.md).
* Background: [the plan for the explorer's data from SQL](../explorer-data-from-sql-plan.md);
  [the research](../explorer-data-from-sql-research.md); [the research on exploring an application](../exploring-an-application-research.md).
