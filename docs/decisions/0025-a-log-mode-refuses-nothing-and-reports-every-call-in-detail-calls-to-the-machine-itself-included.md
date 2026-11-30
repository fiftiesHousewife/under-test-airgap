---
status: proposed
decision-makers: Airgap maintainers
group: How it works
---

# A log mode refuses nothing and reports every call in detail, calls to the machine itself included

**Decided by:** Airgap maintainers · **Status:** proposed

## Context and Problem Statement

Engineers run old services against stand-ins on their own machine: a database, a message daemon or a mock server on
`localhost`. They want to see everything the code does, not only what it would have sent elsewhere. The agent never
reported calls to the machine itself, since test runners and build tools make thousands of them, and its lines carry a
trimmed stack and a program's name without its arguments. The `report` mode lets calls go ahead but reports only
calls to other machines, in that same short form.

Calls to the machine itself aren't always local in effect: a daemon or tunnel on `localhost` (TIBCO Rendezvous's
`rvd`, an SSH tunnel, a local proxy) can carry them on to other machines.

## Considered Options

* **A new mode, `log`**  
  Refuses nothing. Every call is recorded, calls to the machine itself included (outcome `allowed`, `allowed_by:
  always`), with the time (from an injected clock), the thread, the whole stack without the agent's own frames, and the
  target's detail: a program's whole command, or a Rendezvous transport's network and daemon. The other modes don't
  change.
* **A separate `detail` setting, orthogonal to the mode**  
  More combinations to explain and test, for no case anyone has asked for: detail is wanted when nothing is refused.
* **Reporting calls to the machine itself in every mode**  
  Floods every report with the test runner's and build tool's own connections, and changes every approved report.

## Decision Outcome

Proposed: a new mode, `log`. It is for runs against stand-ins on the machine itself, never against production: it
refuses nothing. A Spring context started with a production profile still fails to start in this mode, as in every
mode but `off`, which installs no hooks. Maven runs choose it with `-Dairgap.mode=log`, the try-it init script with `-Dairgap.mode=log`, and the Gradle
plugin with `airgap { mode = "log" }`.

### Consequences

* `Mode.LOG`; `Decider` records local calls in it; `CallLines` builds each line, in detail in this mode.
* The report schema gains `time`, `thread` and `detail`; the settings schema's `mode` gains `log`.
* A process line's `detail` holds the whole command, arguments included, so it may hold a secret passed as an
  argument. The report stays on the engineer's machine, in the build folder.
* In-project file writes and the JDK's and build tool's own native libraries stay unreported in this mode too.
* A settings file can set `mode: log`, as it can `report`: a project that does refuses nothing on every machine.

## More Information

* Builds on: [The report is one line of JSON per call, with a schema, and feeds the connection list](0006-the-report-is-one-line-of-json-per-call-with-a-schema-and-feeds-the-connection-list.md)
* Later decisions that build on this: [Connections to other programs on the machine are allowed and reported, and container engines' sockets are refused unless allowed](0027-connections-to-other-programs-on-the-machine-are-allowed-and-reported-and-container-engines-sockets-are-refused-unless-allowed.md)
* Background: [the design: how a call is refused](../design.md#how-a-call-is-refused)
