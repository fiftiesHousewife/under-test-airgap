---
status: proposed
decision-makers: Airgap maintainers
group: How it works
---

# Connections to other programs on the machine are allowed and reported, and container engines' sockets are refused unless allowed

**Decided by:** Airgap maintainers · **Status:** proposed

## Context and Problem Statement

The agent allowed every call to loopback and the machine's own addresses, and reported none outside the `log` mode,
since test runners and build tools make thousands of them. But a program listening on the machine can carry a call on
to other machines: an SSH tunnel or `kubectl port-forward` to a production database, `cloud-sql-proxy`, a local HTTP
proxy, a metrics agent. A test run through one of those reached production and left no line in the report. Unix
domain sockets counted as the machine itself too, Docker's included, whose daemon pulls images from the internet and
starts containers that reach any network.

Most connections on the machine are to the JVM's own servers (a test's embedded web server, WireMock, an RMI
registry), and many of the rest are to stand-ins the engineer started: a database in a container. Refusing those would
stop ordinary test suites.

## Considered Options

* **Note this JVM's own ports, and report connections to any other port on the machine**  
  Each bind of a server socket, server socket channel, asynchronous server channel, UDP socket or UDP channel notes
  its port, through hooks that refuse nothing. A connection or packet on the machine to a noted port stays unreported;
  to any other port it is allowed and reported, with `allowed_by: this-machine`. The build tool's own connections to its
  own processes (a Gradle test worker to its daemon), recognised by the first class outside the JDK on the stack, stay
  unreported. A connection to a Unix socket is reported as `kind: unix-socket`; a container engine's socket
  (`docker.sock`, `podman.sock`) is refused unless a `unix:` entry allows it.
* **Refuse connections to other programs on the machine unless allowed**  
  Safest, but every project that tests against a local database or a container would need entries before its first
  run, and the agent is meant to be dropped onto old projects with no changes. A later setting, as `file_writes:
  refuse` is for writes, could offer this to projects that want it.
* **Report every connection on the machine**  
  Simple, but floods every report with the JVM's connections to itself, and changes every approved report.
* **Ask the operating system which process owns each port**  
  Would tell tunnels from databases, but needs a different native call or command on each system, and starting a
  command is itself a risky call.

## Decision Outcome

Proposed: note this JVM's own ports, and report connections to any other port on the machine. The report then names
every tunnel and proxy a run went through, and nothing an ordinary test suite does is refused. A container engine is
refused because what it does reaches the network, not the machine.

### Consequences

* New hooks: `tcp-server-bind`, `tcp-server-channel-bind`, `tcp-async-server-bind`, `udp-socket-bind` and
  `udp-channel-bind`. They refuse nothing, so the check at start proves them by their methods being there, and the
  agent's tests prove each on every supported JDK.
* `Target` has a fourth reach, another program on the machine; `Kind.UNIX_SOCKET` and `unix:` allowlist entries are
  new. The report schema gains `unix-socket` and `allowed_by: this-machine`.
* A port stays the JVM's own once noted, even after its socket closes: a relay later listening on that port isn't
  reported. Ports aren't told apart by TCP and UDP.
* Unix sockets reached through native code (junixsocket, JNA, Netty's native transports) aren't seen, though loading
  that native code is reported, and refused with `native_libraries: refuse` (see [Native libraries are reported, and refused only when the settings say so](0029-native-libraries-are-reported-and-refused-only-when-the-settings-say-so.md)).
* A tunnel to production still works, with a report line. Refusing these is left to a later setting.

## More Information

* Builds on: [A log mode refuses nothing and reports every call in detail, calls to the machine itself included](0025-a-log-mode-refuses-nothing-and-reports-every-call-in-detail-calls-to-the-machine-itself-included.md)
* Later decisions that build on this: none yet
* Background: [the design: what counts as a risky call](../design.md#what-counts-as-a-risky-call-and-wheres-its-caught) and [its limits](../design.md#its-limits)
