---
status: accepted
decision-makers: Airgap maintainers
group: How it works
---

# The agent doesn't start on a machine whose host name matches production_hosts, and the JVM stops, saying why

## Context and Problem Statement

The agent is for tests and for starting an application on a developer's machine. On a production server it would do
harm either way: it blocks the calls a live application must make, and the local-start loop sends a database's
connections to H2. [A production Spring profile already fails start-up](0024-in-spring-applications-the-report-names-the-setting-and-profiles-behind-each-call-and-a-production-profile-fails-start-up.md),
but only for Spring applications that name their profile. Many companies name production hosts by a letter at the
end of the short name, such as `ledger01p` beside `ledger01d` and `ledger01u`.

## Considered Options

* **Stop the JVM at start**  
  Nothing runs under the agent on that machine: no test, no local start, no application. An application started in
  production with the agent by mistake fails to start, with the reason, rather than running with its calls blocked.
* **The agent switches itself off**  
  The program runs as if the agent weren't there. A live application keeps working, but tests or the local-start
  loop on that machine reach the real systems.
* **Off for an application's run, stop for the rest**  
  Two behaviours to explain, and a test or loop started as an application's run gets the unsafe one.

## Decision Outcome

Chosen: **stop the JVM at start**, by the maintainers in conversation. Before anything else, the agent compares this
machine's short host name, the part before the first dot, with the settings file's `production_hosts`, a regular
expression matched in full, ignoring case; by default `.*p`, a name ending in p. If it matches, the agent throws, and
the JVM stops with a message naming the host and the pattern. The host name comes from `HOSTNAME` or `COMPUTERNAME`,
then Linux's `/proc/sys/kernel/hostname`, and only then from the JDK, so the check makes no lookup the operating
system would see on Linux.

### Consequences

* `testing/airgap.yaml` takes `production_hosts`; [its schema](../../schema/airgap-settings.schema.json) and
  [the guide to the settings](../guides/) say so.
* The default also matches a developer's machine named `laptop` or `desktop`, and any host whose name ends in p. Such
  a machine sets `production_hosts` to a pattern that leaves it out, such as `(?!laptop).*p`.
* A company whose production hosts are named otherwise sets its own pattern in each project, or in the settings file
  above them.
* Proved by `ProductionHostTest`, and with the agent attached by `ProductionHostsTest`.

## More Information

* Builds on: [In Spring applications, a production profile fails start-up](0024-in-spring-applications-the-report-names-the-setting-and-profiles-behind-each-call-and-a-production-profile-fails-start-up.md)
* Later decisions that build on this: none yet
