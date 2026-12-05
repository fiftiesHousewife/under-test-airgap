---
status: accepted
decision-makers: Airgap maintainers
group: How this repo works
---

# The README is the front door, in Art of README's order, under about 200 lines, with the detail in guides

## Context and Problem Statement

The README had grown to nearly 300 lines. It held the quick start, every option of the try-it scripts, the
troubleshooting table, the check at start and how the agent is tested, while local start, the part a user now reaches
most, had three lines. Features landed in guides and not in the README. How should the README be shaped, and kept up
to date?

## Considered Options

* **Keep everything in the README**  
  One page to read, but it grows with each feature, and a reader can't tell in a minute whether the project is for them.
* **A front door in a known order, the detail in guides**  
  [Art of README](https://github.com/hackergrrl/art-of-readme) and [Standard Readme](https://github.com/RichardLitt/standard-readme)
  set the order; the README links to the [Diátaxis](https://diataxis.fr) kinds of docs, which this repo's guides,
  how-it-works and design already are.
* **A docs site, with a short README**  
  Good navigation, but another build and place to publish, for docs that read well on GitHub.

## Decision Outcome

Accepted, as the maintainers chose in conversation: the README is the front door, in Art of README's order, under
about 200 lines, with the detail in guides.

* The order: name, badges and one line; what it does, for whom; the quick start for each build tool; what the reader
  gets; the guides; limits; licence.
* Troubleshooting and the check at start are in [When a run goes wrong](../guides/when-a-run-goes-wrong.md); the try-it
  scripts' options in [Running the agent yourself](../guides/running-it-yourself.md).
* Every feature a user can reach has a line and a link in the README, checked when the feature lands.
* The write-plain-english skill's README section holds the checklist.

### Consequences

* Good: a reader sees in a minute what the agent and local start do, and how to start.
* Good: features have one place each in the README, so a stale README shows in review.
* Bad: a reader looking for a troubleshooting row follows a link.
* Files: `README.md`, `docs/guides/when-a-run-goes-wrong.md`, `docs/guides/running-it-yourself.md`,
  `.github/skills/write-plain-english/SKILL.md`.

## More Information

* Builds on: [Text follows the write-plain-english skill and the glossary, with the technology's own words, local start and launch, literal verbs and no history](0059-text-follows-the-write-plain-english-skill-and-the-glossary-with-the-technologys-own-words-local-start-and-launch-literal-verbs-and-no-history.md)
* Later decisions that build on this: none yet.
