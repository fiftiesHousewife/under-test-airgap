---
status: proposed
decision-makers: Airgap maintainers
group: How it works
---

# A committed baseline lets known calls go ahead, reported, so only new calls are refused

**Decided by:** Airgap maintainers · **Status:** proposed

## Context and Problem Statement

An old project's first run under the agent often names dozens of calls: databases, message brokers, other services,
files in the home folder. Each needs a stand-in before its tests can pass with those calls refused, and that work
takes weeks. Meanwhile the agent is only useful in `report` mode, where nothing stops a change that adds a new call to
production. Teams want to stop new calls now and work through the old ones over time.

## Considered Options

* **A baseline file of known calls, committed beside the settings file**  
  Every run writes `calls-baseline.json` beside its report: each distinct kind and target once, as the summary
  groups them, with the build's root as `$ROOT` and the home folder as `~`. Committed as
  `testing/airgap-baseline.json`, it lets the calls it lists go ahead, reported with `allowed_by: baseline`; anything
  else is decided as usual, so only new calls are refused.
* **Put the known calls in the settings file's `allow` list**  
  Mixes stand-ins someone chose with calls nobody has looked at yet, each needing a reason, and loses the difference
  in the report.
* **Compare each run's summary with an approved one after the run**  
  Fails the build after the call has been made: too late, the call already reached its target.

## Decision Outcome

Proposed: a baseline file of known calls, committed beside the settings file. Its presence turns it on; there is no
setting. Removing an entry, once its stand-in exists, makes that call refused again.

### Consequences

* `Baseline` reads the nearest `testing/airgap-baseline.json` above the folder the JVM starts in, as the settings
  file is found, or the build root's; and writes `calls-baseline.json` beside each summary.
* Paths are compared with the root and home folder replaced, so one baseline serves every machine; a path outside
  both is compared as written.
* A call is matched by kind and target only: a known target reached from a new place in the code still goes ahead.
* The report schema's `allowed_by` gains `baseline`; `schema/airgap-baseline.schema.json` describes the file.

## More Information

* Builds on: [The report is one line of JSON per call, with a schema, and feeds the connection list](0006-the-report-is-one-line-of-json-per-call-with-a-schema-and-feeds-the-connection-list.md)
* Later decisions that build on this: none yet
* Background: [the design: the allowlist](../design.md#the-allowlist)
