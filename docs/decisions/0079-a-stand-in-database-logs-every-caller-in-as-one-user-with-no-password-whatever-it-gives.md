---
status: proposed
decision-makers: Airgap maintainers
group: How it works
---

# A stand-in database logs every caller in as one user with no password, whatever it gives

## Context and Problem Statement

H2 makes an in-memory database's only user from the first connection's user and password, and refuses any other.
Under local start the application was the first and only caller. The component written for testing now runs
Liquibase first, with no user, so when Petclinic then connected as `petclinic` H2 refused it: `Wrong user name or
password`. Two data sources on one database with different users would fail the same way.

## Considered Options

* **Log in to H2 as `sa` with no password, whatever the caller gives**  
  Every caller gets in, in any order. A stand-in holds nothing secret, and no dialect rule reads the user.
* **Give Liquibase the application's user and password**  
  Works only where the component can tell which setting holds them, and fails again for a second data source.
* **Remember the first caller's user and let later callers in as it**  
  The user then depends on which caller came first, so the same test could see a different user from run to run.

## Decision Outcome

Proposed: `H2StandIns` connects to H2 with the caller's other properties, but as user `sa` with an empty password.
`LoginTest` checks that a caller with no user and one with its own log in as the same user.

### Consequences

* The password an application gives never reaches H2.
* A test that reads the current user sees `SA`, not the application's user.

## More Information

* Builds on: [Each system's fixtures are generated with the tests and adopted with them](0072-each-systems-fixtures-are-generated-with-the-tests-and-adopted-with-them-the-schema-as-liquibase-changesets-the-tests-run-and-the-loop-reads-the-same-files.md)
* Later decisions that build on this: none yet
