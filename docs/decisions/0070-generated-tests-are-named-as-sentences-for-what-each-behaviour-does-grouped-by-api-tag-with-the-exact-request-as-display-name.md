---
status: accepted
decision-makers: Airgap maintainers
group: How it works
---

# Generated tests are named as sentences for what each behaviour does, grouped by API tag, with the exact request as display name

## Context and Problem Statement

Local start writes the explorer's behaviours as tests. The first tests, for Petclinic and the Oracle HR example, were
one class, `ApplicationBehavioursTest`, with numbered methods such as `behaviour001_get_owners`. Apache Fineract's
OpenAPI document has 971 operations under 50 or more tags. Numbered names in one class say nothing about what broke,
and break the glossary's rule against codes and numbers.

## Considered Options

* **Sentences, grouped by tag**  
  `ClientsBehavioursTest.retrievesAClient`: reads as the behaviour, as this repo's own tests do; a failure names what
  broke.
* **The method and path**  
  `getClientsClientId_200`: exact, but reads as a code, and the path already shows in the report.
* **Numbered, in one class**  
  As before: stable, but meaningless, and unreadable at hundreds of tests.

## Decision Outcome

Accepted, as the maintainers chose in conversation: sentences, grouped by tag.

* **Class:** `<Tag>BehavioursTest`, one for each OpenAPI tag (`ClientsBehavioursTest`, `LoanProductsBehavioursTest`);
  with no document, one for each handler class; for pages, one for each first part of the path. It is in the
  sub-package `<main package>.airgap`, apart from the project's own tests.
* **Method:** a sentence in camelCase. The operation's summary made a verb phrase (`retrievesAClient`), or with no
  summary, its method and path in words (`getsTheClientById`). The outcome is added only when it isn't success
  (`createsAClientWithoutAnOfficeAndIsRefusedAsBadRequest`, `retrievesAClientAndIsNotFound`). Two behaviours with the
  same name are told apart by what differs in their request (`…ForAClosedLoan`), never by a number.
* **Display name:** the exact request and status, `@DisplayName("GET /clients/{clientId}: 200 OK")`.
* **Order:** `@Order(n)`, the behaviours' order within the class; never in a name.
* **Approved response:** a file for each test, named for it, beside its class in the resources:
  `org/apache/fineract/airgap/ClientsBehavioursTest/retrievesAClient.json`.

### Consequences

* Good: a failing test says which behaviour broke, in words; a review shows one file per changed response.
* Bad: names come from summaries a project wrote, which can be poor; a person renames an adopted test like any other.
* Affected: the writer of the behaviours' tests in local start, Petclinic's and the Oracle HR example's approved
  files, the local-start guide.

## More Information

* Builds on: [The explorer's requests are kept as behaviours a person approves](0039-the-explorers-requests-are-kept-as-behaviours-a-person-approves-and-each-start-replays-them-in-order.md),
  [Local start generates the component for testing into a source set the plugin sets up](0068-local-start-generates-the-component-for-testing-into-a-source-set-the-plugin-sets-up-and-a-task-adopts-it-into-src-airgap-tests.md)
* Later decisions that build on this: none yet
