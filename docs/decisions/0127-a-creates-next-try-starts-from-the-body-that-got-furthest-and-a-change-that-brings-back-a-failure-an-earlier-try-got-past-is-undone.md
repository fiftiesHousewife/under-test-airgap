---
status: proposed
decision-makers: Airgap maintainers
group: How it works
---

# A create's next try starts from the body that got furthest, and a change that brings back a failure an earlier try got past is undone

## Context and Problem Statement

The explorer chooses each try's body from the last try's failure alone. Several readers can each change fields after
one failure (the code's values, its checks, the values after the one sent, a message's dates and lists, the
required fields only, the markers kept), and nothing measures whether the change moved the request forward. So a
create can lose ground an earlier try won, and later tries go on from the worse body.

Drives of the trial application showed it:

- A fixed deposit product got past its date checks in one try. The next failure named no field, and the try after it
  changed 12 fields at once. Then the required fields only were sent, which left out the chart's `dateFormat`. Each
  later try failed on a date again, or on a field the smaller body lacked, and the create ended with no 2xx. An
  earlier drive had succeeded on it.
- A general ledger account got past one check by leaving out two fields. The next failure was about another field,
  and the try after it sent one of the two again, with a value that failed.

The explorer already records, for each try, the exception its request met, the code's comparisons by the request's
id, and the response. Counted over one drive's tries of the fixed deposit product, the comparison places the
application's own classes reached rose to 107 at the try that had passed the dates, then fell to about 80 as the
later tries lost ground. But the count also fell, from 87 to 76, at a try that fixed the locale and moved on, so the
count alone can mislead.

## Considered Options

* **Keep the body that got furthest, and undo a change that brings back a failure an earlier try got past**  
  Each failure is identified by its check: the message's code where the response has one, with the field or the
  arguments it names, as one code can cover many fields; else the frame of the application's own code that called
  the shared method that threw. A try that fails a check an earlier try passed has gone back, so the next try starts
  from the best body so far and leaves out the group of changes that caused it (a try's changes are grouped by the
  reader that made them). Between two tries where neither went back, the one whose request reached more
  of the application's comparison places is the better, as a tie-break only. The failed checks are kept by the create's
  tries. Going back costs one try to undo; the bodies undone aren't sent again, so undoing can't repeat; and a change
  that is right but brings back an earlier failure for another reason is tried only after the others.
* **The count of comparison places alone**  
  Simple, and the data is there. But a try that fixes one check can stop at the next one sooner, and reach fewer
  places, as the locale fix did; the explorer would undo progress.
* **Fewer errors in the response**  
  A framework that gathers every error before it fails lists fewer as a request gets better, but one that stops at
  the first lists one each time. The trial application does both, so the count orders nothing.
* **Keep choosing from the last failure alone**  
  No new state, but the loss of ground stays, and each fix to a reader can move other creates' paths, as the last
  drives showed.

## Decision Outcome

Proposed: keep the body that got furthest, and undo a change that brings back a failure an earlier try got past,
with the count of comparison places as a tie-break only.

### Consequences

* Good: a create can't lose a check it got past; a fix to one reader can't undo another reader's progress.
* Good: the log can say, for each try, which checks it failed and whether it went back, which makes a drive's
  regressions readable without replaying them.
* Bad: one more try for each time a create goes back, and a request that fails for a reason outside the body, such
  as a 403 after the session ended or a stand-in's error, has to be told apart and counted as no failed check.
* Bad: a failure with no message code and no exception, such as a bare 403, can't be identified; such a try counts as
  no failed check.
* `CreateTries`, `FailureChanges` and the ledger in `creates/tries` change; `explore-sources.jsonl` gains each try's
  checks passed and failed, and its schema with it. A case on the small lending API, recorded from the trial
  application's tries, proves it first.

## More Information

* Later decisions that build on this: none yet
* Builds on: [The bytecode, the SQL a request ran and the database schema rank together as a field's firmest evidence, and the API document's schema ranks below them](0120-the-bytecode-the-sql-a-request-ran-and-the-database-schema-rank-together-as-a-fields-firmest-evidence-and-the-api-documents-schema-ranks-below-them.md)
* The plan: [What the regressions show](../explorer-plan.md#8-what-the-regressions-show)
* Background: the explorer's records of each request's exceptions and comparisons, in
  [Server errors](../explorer-plan.md#server-errors)
