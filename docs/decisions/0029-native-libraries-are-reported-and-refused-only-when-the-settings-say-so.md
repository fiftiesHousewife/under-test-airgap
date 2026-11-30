---
status: proposed
decision-makers: Airgap maintainers
group: How it works
---

# Native libraries are reported, and refused only when the settings say so

**Decided by:** Airgap maintainers · **Status:** proposed

## Context and Problem Statement

[Native libraries are refused unless allowed, except the JDK's and the build tool's own](0012-native-libraries-are-refused-unless-allowed-except-the-jdks-and-the-build-tools-own.md)
refused every other native library in `refuse` mode. In practice a refused library stops far more than one call: a
database driver, a TLS provider or a compression library that can't load fails every test that touches it, and often
the whole test run, before the report says anything useful. Each project then needs `native:` entries before its first
run, against the aim of dropping the agent onto old projects with no changes.

## Considered Options

* **Report native libraries by default; refuse them when the settings file says `native_libraries: refuse`**  
  As writes outside the project are, with `file_writes`. The report still names every library loaded.
* **Keep refusing, with a list of common libraries allowed by default**  
  Less breakage, but a list to keep up to date, and still a whole suite lost to any library not on it.
* **Keep refusing unless allowed**  
  The safest, but the costliest to adopt.

## Decision Outcome

Proposed: report native libraries by default; refuse them when the settings file says `native_libraries: refuse`.
A native library is code the agent can't see into, but loading one is not itself a call to another machine: the
network calls it makes through the JVM are still caught.

### Consequences

* A project that wants native code stopped sets `native_libraries: refuse`, and `native:` entries then allow
  libraries as before. The agent's own tests set it, so a native hook that stops matching still fails them.
* Native code that makes its own network calls, outside the JVM's sockets, isn't seen, as before; now it also runs.

## More Information

* Builds on: [Native libraries are refused unless allowed, except the JDK's and the build tool's own](0012-native-libraries-are-refused-unless-allowed-except-the-jdks-and-the-build-tools-own.md)
* Later decisions that build on this: none yet
* Background: [the design: what counts as a risky call](../design.md#what-counts-as-a-risky-call-and-wheres-its-caught)
