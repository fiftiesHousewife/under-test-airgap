---
status: accepted
decision-makers: Airgap maintainers
group: How it works
---

# A made create is sent once more with only its required fields, and a server error from a calculation on its rows gets a test expecting a 2xx

## Context and Problem Statement

The explorer aims for successes and doesn't look for server errors. A create's tries end at its first 2xx, so a
request the API document allows but no try sent is never seen.

On Apache Fineract, `POST /search/advance` was first sent dates in the wrong pattern. Its later tries left the dates
out, and the search then failed with a 500. Its report divides what the loans owe by what they are expected to repay,
and the loans the run made are expected to repay nothing, so the database raised a division by zero. The same happens
on Postgres: it is a fault in the application. Once the dates were sent as ISO writes them, the first try succeeded,
and the request that shows the fault was no longer sent.

The server-error rules sorted the error as "a constraint the values sent break", since Spring reports it as a
`DataIntegrityViolationException`. That cause counts as the stand-ins', so no test was written for it. A test
expecting a 4xx would be wrong anyway: the request was valid.

## Considered Options

* **Send a made create once more with only its required fields**
  The document allows that request, and it is the least a person trying the create must send. It costs one request
  for each create made, and finds faults that hide behind the optional fields.
* **Keep the server errors met on earlier tries**
  This costs nothing. But the fault is found only when a run happens to send the failing body, and with the date fixed,
  no run would.
* **Write a fixed reproduction only**
  This needs nothing new in the explorer. But the generated suite would not hold the fault.

## Decision Outcome

Chosen by the maintainers in conversation: send a made create once more with only its required fields.

* Once a create is made, its last body is sent once with only the fields that are required, if that leaves out any.
  The response is kept as a behaviour, whatever it is, and its status is in `explore-results.jsonl` as
  `required_only`.
* A server error whose exception, or a cause's, is a division by zero is sorted as "a calculation on the rows the
  application reached that divides by zero, where it should respond with a 2xx", ahead of the constraint rule.
* Its generated test sends the request again, expects a 2xx, reads "succeeds", and is expected to fail with the
  exception and its cause, as other server errors the application caused are.
* The explorer still doesn't look for server errors: the extra request is a valid one, sent once.

### Consequences

* Good: a fault that hides behind the optional fields is found and kept as a test that reports it.
* Good: a division by zero is no longer taken for a broken constraint and dropped.
* Bad: one more request for each create made, which adds to a run's time and may make one more row.
* Bad: a 2xx from the required fields alone makes another row, which the creates' tries count apart from.

## More Information

* Builds on: [A server error the explorer meets whose cause is the application gets a generated test expected to fail](0115-a-server-error-the-explorer-meets-whose-cause-is-the-application-gets-a-generated-test-expected-to-fail.md)
* The explorer's server errors: [Server errors](../explorer-plan.md#server-errors), in the explorer's plan
