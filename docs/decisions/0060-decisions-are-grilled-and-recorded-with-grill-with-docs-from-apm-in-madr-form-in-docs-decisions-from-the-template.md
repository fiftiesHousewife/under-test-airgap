---
status: accepted
decision-makers: Airgap maintainers
group: How this repo works
---

# Decisions are grilled and recorded with grill-with-docs from APM, in MADR form in docs/decisions/ from the template

## Context and Problem Statement

Decisions about the agent are settled in conversation, often with an AI assistant. A decision settled that way is
easy to leave unrecorded, or to record without the options weighed. This repo keeps its decisions in MADR form
(Markdown Architectural Decision Records) in `docs/decisions/`, from its template, with an index built by
`./gradlew buildDecisionIndexes`. APM (Agent Package Manager) installs pinned skills for maintaining the repo. The
grill-with-docs skill interviews a person about a plan and writes decision records and glossary entries as it goes,
through the grilling and domain-modeling skills. Domain-modeling writes its records to `docs/adr/` by default. How
should decisions be grilled and recorded?

## Considered Options

* **grill-with-docs from APM, writing MADR records in docs/decisions/ from the template**  
  A person is asked one question at a time, and each settled decision becomes a record in the repo's own form and
  folder. Each new term goes into GLOSSARY.md.
* **This repo's own write-a-decision-record skill alone**  
  It drafts a record once a decision is settled, but asks no questions first, so options and consequences depend on
  what came up in conversation.

## Decision Outcome

Accepted, as the maintainers chose in conversation: decisions are grilled and recorded with grill-with-docs, in MADR
form in `docs/decisions/` from the template.

* `apm.yml` names grill-with-docs, grilling and domain-modeling as `devDependencies`, from `mattpocock/skills` at
  `v1.3.2`. `apm install` installs them.
* Records go in `docs/decisions/` from [the template](template.md), never in domain-modeling's default `docs/adr/`.
  AGENTS.md says so.
* Each term a grilling settles goes into [GLOSSARY.md](../../GLOSSARY.md).
* In Claude Code, the grilling asks one question at a time with the AskUserQuestion tool.

### Consequences

* Good: each decision is asked about before it is recorded, and lands in the same form and index as the rest.
* Good: the skills are pinned, so their behaviour changes only when the pin moves.
* Bad: the skills come from another repository, so a maintainer reads their changes before moving the pin.
* Files: `apm.yml`, AGENTS.md's skills table, and `docs/decisions/`.

## More Information

* Builds on: [The code is held to strict quality checks run by the build, and pushes go through a script that syncs the issues](0007-the-code-is-held-to-strict-quality-checks-run-by-the-build-and-pushes-go-through-a-script-that-syncs-the-issues.md)
* Later decisions that build on this: none yet.
* Background: [the decisions index](README.md); [the write-a-decision-record skill](../../.github/skills/write-a-decision-record/SKILL.md).
