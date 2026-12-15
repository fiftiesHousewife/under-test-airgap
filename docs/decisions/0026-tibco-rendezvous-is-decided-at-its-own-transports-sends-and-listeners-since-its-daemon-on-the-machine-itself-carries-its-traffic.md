---
status: proposed
decision-makers: Airgap maintainers
group: How it works
---

# TIBCO Rendezvous is decided at its own transports, sends and listeners, since its daemon on the machine itself carries its traffic

**Decided by:** Airgap maintainers · **Status:** proposed

## Context and Problem Statement

A TIBCO Rendezvous program doesn't send to the network itself. Its Java library connects to a daemon, `rvd`, by
default on the machine itself (`tcp:7500`), and the daemon sends every message to the network, by multicast or
broadcast, to every machine listening on that service. In its Java form the agent sees only a TCP connection to
loopback, which is always allowed and was never reported; in its native form it loads `tibrvj`, which the agent
refuses unless a `native:` entry allows it, and once allowed sees nothing more. So Rendezvous traffic went out
unrefused and unreported.

## Considered Options

* **Hook Rendezvous's own classes, as Spring's and JUnit 4's are**  
  `TibrvRvdTransport`'s constructors are decided by service (7500 by default), refused as a machine with no daemon
  would refuse them (`TibrvException`, status `DAEMON_NOT_FOUND`, both read from the application's own classes); each
  `send`, `sendReply` and `sendRequest` on a transport, and each `TibrvListener`, is decided and reported with its
  subject. A `tibrv:` entry allows a service, exactly or by wildcards. Works for the Java and native forms alike, and
  names what the program publishes and listens to.
* **Treat loopback connections to the daemon's port as remote**  
  Covers the Java form only, names no subject, and needs a list of ports that mean "a relay" for every product.
* **Refuse loopback connections in general**  
  Breaks every stand-in, and the test runner's and build tool's own connections.

## Decision Outcome

Proposed: hook Rendezvous's own classes. The classes are rewritten if and when the application loads them, read by
reflection, so the agent needs no Rendezvous jar. The agent's tests prove the hooks against stand-ins with
Rendezvous's class names and signatures on every supported JDK, since the real library can't be a dependency here.

### Consequences

* A new kind, `tibco-rv`, in the report and summary schemas; `Target.ofRendezvous`; `tibrv:` allowlist entries.
* `RendezvousGate` and its helpers, in `airgap-agent/tibco/`; three advice classes; `ApplicationHooks` wires them.
* A certified transport's sends are named by the Rendezvous transport it wraps, through `getTransport`.
* Not covered: Rendezvous's agent transport (`TibrvRvaTransport`) connects by TCP to `rva`, so the TCP hooks decide
  it as long as `rva` isn't on the machine itself; other relays on loopback (SSH tunnels, local proxies, other
  vendors' daemons) are allowed and reported, as `this-machine` (see [Connections to other programs on the machine are allowed and reported, and container engines' sockets are refused unless allowed](0027-connections-to-other-programs-on-the-machine-are-allowed-and-reported-and-container-engines-sockets-are-refused-unless-allowed.md)).
* To prove on real code: a project that uses Rendezvous, run under the agent, before release.

## More Information

* Builds on: [In Spring applications, the report names the setting and profiles behind each call, and a production profile fails start-up](0024-in-spring-applications-the-report-names-the-setting-and-profiles-behind-each-call-and-a-production-profile-fails-start-up.md)
* Later decisions that build on this: none yet
* Background: [the design: what counts as a risky call](../design.md#what-counts-as-a-risky-call-and-where-its-caught)
