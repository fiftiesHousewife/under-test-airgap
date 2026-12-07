---
status: accepted
decision-makers: Airgap maintainers
group: How it works
---

# The Gradle plugin and the Maven extension write the shipped skills into the project on each run, updating only their own

## Context and Problem Statement

The agent ships four skills for its users' AI assistants: adopt-airgap, triage-airgap-refusals,
make-the-application-start-locally and add-a-dialect-rule. Until now a project got them only through APM (Agent
Package Manager), by naming this repo in its own `apm.yml`. Few teams use APM, and a company's developers may not be
allowed to install it, so most projects that use the agent never get the skills. How should the skills reach a
project?

## Considered Options

* Through APM only, as before
* An explicit task or goal that writes them, run when a person asks
* The Gradle plugin and the Maven extension write them on each run of their own tasks

## Decision Outcome

Accepted, as the maintainers chose in conversation, one question at a time: the Gradle plugin and the Maven extension
write them on each run.

* **When:** every airgap task (`airgapTest`, `airgapLocalStart`, a test run under the Maven extension, the Maven
  plugin's `local-start` goal) writes each shipped skill that is missing or out of date, with a console row for each
  skill it writes.
* **Where:** in the build's root, in `.claude/skills/<skill>/`, which Claude Code reads, and in
  `.github/skills/<skill>/`, which GitHub Copilot reads.
* **Never over a person's change:** beside each skill it writes, `.airgap-skill` holds the plugin's version and the
  SHA-256 of each file it wrote. A skill whose files still match is replaced by a newer one; a changed skill is left as
  it is, with a `[!]` row, and the newer one is written into `build/airgap/skills/` (`target/airgap/skills/` with
  Maven) to compare. A skill folder with no `.airgap-skill`, such as one APM installed, is left alone.
* **Turning it off:** `skills: false` in `testing/airgap.yaml`, the settings file both build tools read already.
* **APM** stays a second way in, for projects that use it.

### Consequences

* Good: every project that runs the agent gets the skills, and gets new versions with the plugin, with nothing else to
  install.
* Good: a skill a person edited is never lost; the newer one is beside it to compare.
* Good: one switch, in a file with a schema, for both build tools.
* Bad: the plugin writes files into the project that the person didn't ask for, and they show up as new files to
  commit; the console row and the guide say what they are.
* Bad: two copies of each skill, one for each assistant.
* Affected: the Gradle plugin, the Maven extension and Maven plugin, `shared` (writing the skills, which both build
  into their jars), the settings file's schema, the README and the guides.

## Pros and Cons of the Options

### Through APM only

* Good: nothing written into a project unasked.
* Bad: APM is one more tool to install, which a locked-down machine may not allow; projects without it never see the
  skills.

### An explicit task or goal

* Good: nothing written unasked.
* Bad: a person has to know the task exists, which is the problem the skills are there to solve.

### On each run of the plugin's tasks

* Good: the skills arrive with the agent, and stay current with it.
* Bad: files written unasked, mitigated by the console rows and the switch.

## More Information

* [This repo is an APM package](../../apm.yml), which stays a second way in.
* The skills: [`.github/skills/`](../../.github/skills/), with their evaluations in
  [`.github/evals/`](../../.github/evals/README.md).
