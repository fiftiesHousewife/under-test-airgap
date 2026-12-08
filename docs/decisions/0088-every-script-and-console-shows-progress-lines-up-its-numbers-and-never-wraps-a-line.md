---
status: accepted
decision-makers: Airgap maintainers
group: How this repo works
---

# Every script and console shows progress, lines up its numbers, and never wraps a line

## Context and Problem Statement

A person runs this repo's scripts and watches what they print: the release script, the skill evals, the trial
scripts that build and start a real application, and the local-start loop's console. Some of them printed nothing
for minutes, sending everything to a log and summing it up at the end, so a run that was compiling looked the same as
one that had hung. Counts in rows that follow each other were written at their natural width, so the columns moved
from row to row. Long paths ran past the terminal's width and wrapped, breaking boxes and tables.

## Considered Options

* **One set of rules for all output a person watches**  
  Each script and console follows the same rules, so a person learns one way of reading them, and a review can check
  any script against them.
* **Rules for the local-start console only**  
  The loop's console is what users see most. The maintainers' scripts and the trial scripts stay as they are, and
  keep going quiet for minutes.
* **No rules: each script as its writer chooses**  
  Nothing to keep up, and the problems above come back with each new script.

## Decision Outcome

Chosen: **one set of rules for all output a person watches**, by the maintainers in conversation.

| Rule | What it means |
|---|---|
| Show progress | A step that can count its work shows a bar or a count of the total, such as `[######....]  60%  1800/3000`. A step that can't, such as waiting for Gradle, shows a spinner and the time taken. Nothing is silent for more than a few seconds |
| Show what is happening | Each step's name is shown as it starts, such as the task Gradle is running |
| Line up numbers | Numbers in rows that follow each other, or in a table, are right-aligned in fixed-width columns, so the same column is in the same place on every row |
| Headers in ASCII | A section starts with a header drawn in plain ASCII, such as `-- launch 2 ------`, and an ending is drawn in an ASCII box. No other characters, so any terminal and any log shows them |
| No line wraps | No line is longer than the width the script draws to. A path is shown from the project's folder, and a long value is cut short with `...`, or broken at a word, inside the box it's in |
| Keep everything in a log | The whole output goes to a log file, named in the last line, while the screen shows only what a person needs |
| Never go quiet into a log | A script never sends all its output to a log and shows nothing: it sends it to the log and shows the progress lines as they come |
| The result last | The last lines say whether it worked, how long it took, and where the log is |

### Consequences

* Good: a slow run can be told apart from a stuck one, and rows can be compared at a glance.
* Good: one set of rules for the review in [The code is held to strict quality checks run by the build, and pushes go through a script that syncs the issues](0007-the-code-is-held-to-strict-quality-checks-run-by-the-build-and-pushes-go-through-a-script-that-syncs-the-issues.md) to check a script against.
* Bad: each script needs work to follow them: the release script, the skill evals' script and the trial scripts.
* Bad: a spinner or bar written with `\r` doesn't read well in a log. Progress is written to the screen, and the log
  keeps whole lines.
* The local-start console already draws its bars, headers and box; its rows of counts and its paths are brought into
  line with these rules.

## More Information

* Builds on: [The code is held to strict quality checks run by the build, and pushes go through a script that syncs the issues](0007-the-code-is-held-to-strict-quality-checks-run-by-the-build-and-pushes-go-through-a-script-that-syncs-the-issues.md)
* Later decisions that build on this: none yet
