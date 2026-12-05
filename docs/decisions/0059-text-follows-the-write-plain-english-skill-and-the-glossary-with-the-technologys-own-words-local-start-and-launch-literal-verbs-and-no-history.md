---
status: accepted
decision-makers: Airgap maintainers
group: How this repo works
---

# Text follows the write-plain-english skill and the glossary, with the technology's own words, local start and launch, literal verbs, and no history

## Context and Problem Statement

Much of this repo's text is drafted by an AI: guides, comments, commit messages, decision records. Readers spot
model-written English in a sentence or two, and then trust it less. Common signs are negative subjects, em-dash
asides, made-up lists of three, and things that act like people ("the setting gives", "the report tells"). Without
a rule, one idea takes several words: a launch called a start or a round, local start called the loop, an HTTP
response called an answer. Comments and guides fill with how a behaviour was found. How should the repo keep its text
plain and consistent?

## Considered Options

* **A written skill and the glossary, followed for every text**  
  The skill lists each pattern with a rewrite and a before-and-after example from the repo. The glossary decides the
  word for each idea. An AI and a person follow the same rules.
* **Style left to review**  
  Each reviewer applies their own sense of style. The same patterns come back with each draft, and words drift.

## Decision Outcome

Accepted, as the maintainers chose in conversation: text follows the
[write-plain-english](../../.github/skills/write-plain-english/SKILL.md) skill and
[GLOSSARY.md](../../GLOSSARY.md).

* **The technology's own words:** request and response for HTTP; query, result set and row for a database;
  connection and host lookup for the network.
* **Local start and launch:** local start is the thing that acts, and a launch is one launch of the application under
  the agent. The loop is only the shape of local start.
* **Literal verbs:** a file holds, a setting names, a test shows. A thing doesn't give, claim, tell, know or want. The
  glossary's defined terms, such as refuse, stay.
* **Real subjects:** a sentence's subject is a thing that exists, never "nobody" or "no system".
* **No history** in guides, comments or the README: what was tried, which trial found something, or what something
  used to be goes in commit messages, the backlog's `notes:` and decision records.
* The skill applies to docs, guides, comments, Javadoc, commit messages, backlog notes and replies to a person.

### Consequences

* Good: text reads the same whoever drafted it, and each idea has one word.
* Good: a reviewer points to a row in the skill instead of arguing taste.
* Bad: each new rule means rereading existing text against it.
* Bad: the skill is one more thing to keep current as new patterns turn up.
* Files: `.github/skills/write-plain-english/SKILL.md`, `GLOSSARY.md`, AGENTS.md's section on words and references,
  the README, the guides, and local start's console lines.

## More Information

* Builds on: [The code is held to strict quality checks run by the build, and pushes go through a script that syncs the issues](0007-the-code-is-held-to-strict-quality-checks-run-by-the-build-and-pushes-go-through-a-script-that-syncs-the-issues.md)
* Later decisions that build on this: none yet.
* Background: the skill's sources, named in its commit: Wikipedia's Signs of AI writing, studies of excess vocabulary
  in PubMed abstracts, and the Microsoft, Google and digital.gov style guides.
