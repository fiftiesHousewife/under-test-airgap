---
status: accepted
decision-makers: Airgap maintainers
group: How it works
---

# A package of generated tests may hold more than twenty classes

## Context and Problem Statement

Local start writes a test class for each operation, in a package for its group: the API document's tag, or the path's
first word. This repo's checks allow no more than 20 classes in a package, and the code local start generates is held
to them ([The code local start generates is held to this repo's own checks](0074-the-code-local-start-generates-is-held-to-this-repos-own-checks.md)).
A large API has groups with more operations than that: on one tried, two tags had 24 and 25 classes.

## Considered Options

* **Split a large group by the path's next word**  
  Keeps the limit, but a group's tests spread over packages no API document names, and one operation's tests can
  land apart from its group's.
* **Let a package of generated tests hold as many as its group has**  
  One package for each group, as the API document names it.

## Decision Outcome

Accepted, as the maintainers chose in conversation: **a package of generated tests may hold more than twenty
classes.** The limit stays for this repo's own code, and for the small sample of generated code it checks, which never
reaches it.

### Consequences

* Good: each group's tests are in one package, named as the API document names the group.
* Bad: a project that adopts the tests and holds its own tests to such a limit has to leave them out of it.
* Affected: local start's `behaviourtests`, and the local-start guide.

## More Information

* Builds on: [The code local start generates is held to this repo's own checks](0074-the-code-local-start-generates-is-held-to-this-repos-own-checks.md)
