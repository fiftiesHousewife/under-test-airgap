---
status: accepted
decision-makers: Airgap maintainers
group: How it works
---

# A create's prerequisites are made through the application's API where it has a request for them, and with SQL kept in the reference data only where it has none

## Context and Problem Statement

Many of the creates the explorer can't make stop on a prerequisite, not on a value of their own body:

- a parent row, such as a product an account is opened on;
- a row in a state, such as an active savings account, a disbursed loan or an account with a balance;
- a setting switched on, such as the business date;
- a second row of a table, such as a debit account and a credit account that must differ.

The explorer makes rows two ways today: through the creates the API document lists, and with SQL, from a failed
lookup's conditions or from the check a row must pass (`GuardStates`). A replay of an API trial application's stops
found prerequisites of all four kinds, and each one had a request in the API that makes it: the account's activate
and deposit commands, the loan's approve and disburse commands, the settings endpoint, the GL accounts create.

## Considered Options

* **Make each prerequisite through the application's API where it has a request for it; with SQL only where it has
  none, keeping a row made with SQL in the reference data once the create it serves is made**
  The application's own code makes the row, so derived columns, child rows and its events are as it makes them: a
  balance comes with its transactions, and a disbursed loan with its schedule. The explorer has to find the request
  that changes a row's state, which is the work of reading commands (`?command=activate`). Rows made with SQL become
  part of the data every generated test starts from, so each test doesn't make them again.
* **Make each prerequisite with SQL, from the columns the check reads**
  Quicker to build on what `GuardStates` does now. A state the application derives from other rows, such as a balance
  kept from its transactions, can't be set by one column without leaving the data inconsistent, and the application
  can then fail later in ways no real data would cause.
* **Leave the prerequisites to a person**
  Every create behind one stops, and the run can't reach them without a person each time.

## Decision Outcome

Chosen: the API where it has a request for the prerequisite, SQL only where it has none, with the rows made with SQL
kept in the reference data once they work. The maintainers chose this in conversation, while reviewing the stops
behind each create's first stop.

### Consequences

* The explorer reads the requests that change a row's state, such as commands on an existing row, and the settings
  endpoint, as ways of making a prerequisite, beside the creates.
* `GuardStates` and the rows made with SQL from a lookup's conditions become the fallback, used where the API has no
  request that makes the row or puts it in the state.
* A row made with SQL that a create then works with is kept in the reference data, as the explorer's data plan keeps
  the outermost tables.
* [The explorer in the order of the tables](../explorer-reach-plan.md#rows-in-the-state-a-create-needs) and [a field's
  allowed values](../explorer-allowed-values-plan.md) change to follow it.

## More Information

* Builds on: [the explorer's data from SQL](../explorer-data-from-sql-plan.md#5-the-baseline-and-the-registry)
* Later decisions that build on this: none yet
* Background: [the stops behind the first](../explorer-allowed-values-plan.md#the-stops-behind-the-first)
