---
status: accepted
decision-makers: Airgap maintainers
group: How it works
---

# A call the launch was ready without is kept refused, judged by what the launch showed, with no list of hosts

## Context and Problem Statement

A launch can make calls the application doesn't need to become ready: a news feed, a check for updates, a metrics
endpoint. Local start sees each refused call to an unlisted system. When the settings ask it to choose, it decides for
each call whether to stand in for the system or keep it refused. A stand-in for a call the application can do without
adds a system to keep and more launches to wait for. Which calls should local start keep refused, and how does it
decide?

## Considered Options

* **Keep refused a call the launch was ready without, judged by what the launch showed**  
  A launch that reached its ready line with the call refused shows the application does without it. A rule matches
  `ready_without` and chooses `keep-refused`. A team that needs the system adds a rule of its own, read first.
* **Stand in for every refused call**  
  Every system gets a stand-in, those the application never needed included. Local start writes and starts more
  stand-ins, and each one guesses at a system's responses.
* **A list of hosts to ignore**  
  Local start ships names such as well-known update and telemetry hosts. The list misses an organisation's own hosts,
  and goes stale.

## Decision Outcome

Accepted, as the maintainers chose in conversation: local start keeps refused a call the launch was ready without,
judged by what the launch showed, with no list of hosts.

* Each refused call to an unlisted system carries whether the launch was ready, and the setting that held its
  address, from the launch to the choosing.
* Local start's own rules come in this order:
  1. A database's driver, then its usual port, chooses `h2-in-dialect`.
  2. An HTTP client's call, its address held in a setting, chooses `recorded-responses`.
  3. Any other call the launch was ready without chooses `keep-refused`.
* A system kept refused goes into `testing/airgap-chosen-systems.json` like any other choice, marked with the rule
  that chose it.
* A team that needs one host stood in for adds a rule for it in `testing/airgap-choosing-rules.json`.

### Consequences

* Good: local start writes no stand-in for a system the application does without, so it finishes in fewer launches.
* Good: the choice rests on how the application behaved, so it holds for any organisation's hosts.
* Bad: a call the application needs after it is ready, such as a page that fetches a feed, stays refused until a team
  adds a rule. The explorer's list of server errors shows such a page.
* Bad: the rule needs a launch that reached its ready line. A call refused in a failed launch gets a stand-in or a
  question instead.
* Files: `airgap-test-bench/loop/.../choosing/` (`ChoosingRule`, `ChoosingRules`, `CallToUnknownSystem`), `RefusedCall`,
  `Outcome` and `KeptRefused` in `local-start`, `choosing-rules.json`, `schema/airgap-choosing-rules.schema.json`,
  and the local-start guide.

## More Information

* Builds on: [Local start chooses a stand-in for a system the settings don't list only when asked, by rules kept as data](0041-local-start-chooses-a-stand-in-for-a-system-the-settings-dont-list-only-when-asked-by-rules-kept-as-data.md);
  [Refused calls fail as an unplugged machine would, never with made-up success](0003-refused-calls-fail-as-an-unplugged-machine-would-never-with-made-up-success.md)
* Later decisions that build on this: none yet.
* Background: [the end-to-end automation plan](../end-to-end-automation-plan.md#choosing-each-systems-stand-in).
