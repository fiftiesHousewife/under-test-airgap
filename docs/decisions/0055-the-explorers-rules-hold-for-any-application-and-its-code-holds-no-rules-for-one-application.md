---
status: accepted
decision-makers: Airgap maintainers
group: How it works
---

# The explorer's rules hold for any application, and its code holds no rules for one application

## Context and Problem Statement

The explorer requests an application's pages, fills in its forms and presses its buttons, so the application sends
the SQL and calls it would send in use. To do that it needs rules: which field is a password or an email address,
which hidden field is a token to send back, which routes to try first. Rules written while trying one application
tend to fit that application: a word list that matches `add` inside `address`, or a token found only the way one
framework issues it. Where should the explorer's rules come from, and how far should they reach?

## Considered Options

* **General rules in the code, with no rules for one application**  
  Every rule is written so it holds for any web application, and each has a test with neutral data. A rule found on
  one application is kept only in a form that fits all.
* **Per-application rules in settings**  
  A team writes rules for its own application. Each team writes and keeps them, and the explorer does little on an
  application with none.

## Decision Outcome

Accepted, as the maintainers chose in conversation: the explorer's rules hold for any application, and its code holds
no rules for one application.

* **Names match whole words.** A name splits into words at a change of case, between letters and digits, and at any
  other character. `tel` doesn't match `hotel`, and `id` doesn't match `paid`. A `2` confirms only a secret or an
  email address.
* **Tokens, found by name, by cookie and by reissue.** A hidden field is a token when its name says so (`csrf`,
  `xsrf`, `token`, `nonce`, `authenticity`), when a cookie has its name, or when the same page shown again holds
  another long value that isn't a number. Two pages each holding one long value for their forms, not the same, mark a
  token too. A token takes the latest value from any page, or from its cookie, and is sent back.
* **Routes in an order that keeps what other pages need:**
  1. Routes with values from a page, a link, a response or a name hint come first.
  2. A GET whose fields have no value yet waits until those have been tried. A form, and a route the settings hold
     values for, such as a login, never wait.
  3. A route whose path or button says it deletes, removes, purges or clears waits until every other has been
     tried.
* A value a template fills in (`${...}`, `<%= %>`, `{{...}}`) counts as empty, so the rendered page's value is used.

### Consequences

* Good: the explorer reaches more of an application written by others with no settings beyond its address and login.
* Good: two explorer runs of the same application send the same requests, so they record the same SQL.
* Bad: a rule an application needs and others don't has to wait for a general form, or a person drives that part with
  an exercise of their own.
* Files: `airgap-test-bench/loop/.../explore/` (`Words`, `FieldNames`, `Tokens`, `Candidates`, `RouteTable`, `Route`,
  `FormFields`, `PageReader`, `Explorer`), `airgap-test-bench/loop/.../classpath/WebApps.java`, and the local-start guide's
  section on exploring.

## More Information

* Builds on: [The explorer's requests are kept as behaviours a person approves, and each start replays them in order](0039-the-explorers-requests-are-kept-as-behaviours-a-person-approves-and-each-start-replays-them-in-order.md)
* Later decisions that build on this: none yet.
* Background: [the research on exploring an application](../exploring-an-application-research.md);
  [the end-to-end automation plan](../end-to-end-automation-plan.md#finding-every-way-in-and-driving-it).
