---
status: accepted
decision-makers: Airgap maintainers
group: How it works
---

# The explorer can sign in with any password for a user the application holds, through the agent skipping Spring Security's password check

## Context and Problem Statement

The explorer calls every operation of an application's API with one login, from its `headers` or `values`. On
Fineract, at its 2,791st request it changed the password of the user it signed in as (`POST /users/1/pwd`); every
request after that got a 401, 206 of them. Avoiding the page works for one application, but each application names its
password change differently, and the change is a behaviour worth a test.

## Considered Options

* **Avoid the password change by a word in `avoid`**  
  Works per application, once someone notices; the behaviour goes untested.
* **The agent skips Spring Security's password check when told**  
  Any password signs in a user the application holds; an unknown user, a locked or disabled account, and each
  user's roles are still the application's to check. Only applications that sign in through Spring Security's
  `DaoAuthenticationProvider` or a subclass, which covers most Spring applications with a user table.
* **Stand in for the whole login: every request as a user with every permission**  
  Covers more frameworks, but replaces the application's own users and roles, so the tests check a different
  application from the one that runs.

## Decision Outcome

Chosen: **the agent skips Spring Security's password check when told**, by the maintainers in conversation, after
asking for a "fake auth override". The explorer's settings take `"passwords": "any"`. The loop then gives the agent in
each start `passwords=any`, and the Gradle plugin gives it to the `airgapTest` task, so the tests written from the
explorer's behaviours sign in as it did. The agent's hook skips `additionalAuthenticationChecks` in
`DaoAuthenticationProvider` and every subclass that has one, such as Fineract's
`TemporaryPasswordAwareAuthenticationProvider`. The default, `checked`, leaves the check on.

### Consequences

* A setting in [the loop's settings schema](../../schema/airgap-local-start.schema.json), the agent's `passwords`
  setting, and a section in [the local-start guide](../guides/local-start.md).
* Proved with the agent attached by `AnyPasswordTest`, on Spring's provider and on a subclass with its own check.
* The Maven plugin's test runs don't take the setting yet.
* Applications that sign in some other way (a custom filter, OAuth2, container security) are untouched; standing in
  for those is a later decision.

## More Information

* Builds on: [The explorer finds the values a field accepts by sending a made-up value and recording what the application compares it with](0082-the-explorer-finds-the-values-a-field-accepts-by-sending-a-made-up-value-and-recording-what-the-application-compares-it-with.md)
* Later decisions that build on this: none yet
