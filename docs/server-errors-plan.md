# Plan: a feedback loop for server errors

*Draft.*

A request that gets a server error (a 5xx status) during exploration produces no behaviour and no test. Today the
explorer records the status and a guess at the cause in its summary. The response body usually holds only "Internal
Server Error", so a person reads the application's log to find the cause. This plan replaces the guess with evidence
gathered for each request, sorts each server error into a cause, and lets the loop act on the causes it can fix by
itself.

## The problem, in numbers

| Application | Routes with a server error | Evidence the response held |
|---|---|---|
| An API application of about 900 routes | 45 routes, 791 responses | "Internal Server Error" each time |
| An API application of about 300 routes | 6 routes | Spring's "CallableStatementCallback; uncategorized SQLException": a stored procedure |

The application's log holds the stack trace, but in a format of the application's own choosing, mixed with the lines
of every other request and of background jobs.

## Where the evidence is

A server error has a cause on the request's own thread. The agent and the stand-ins already see most of that cause:

| Evidence | Who records it now | Tied to the request by |
|---|---|---|
| A statement H2 rejected, or a statement that failed | The stand-in, in the SQL record (`rejected`, `failed` lines) | Time: the lines gained since the request was sent |
| A lookup that found no row | The SQL record, through the endpoint-to-SQL mapping | Time |
| A call the agent blocked: a service, a host, a file | The agent's report | Time, roughly |
| A stored procedure with no stub | The stand-in, as a failed `CALL` | Time |
| The exception and its stack trace | The application's log | Nothing: the log's format is the application's |

Time is a weak tie. A background job's statement can land between a request and its response, and the log can't be
read without knowing its format.

## The general solution: a request id, and the exception from the thread

### 1. Each request carries an id

The explorer sends a header, `X-Airgap-Request: <n>`, with each request. The agent reads the header where the request
enters the server, and keeps the id in a thread-local value for as long as the request runs on that thread:

| Entry point | Advice on |
|---|---|
| Any servlet container: Tomcat, Jetty, Undertow, WebLogic, WebSphere | `javax.servlet.http.HttpServlet.service` and `jakarta.servlet.http.HttpServlet.service` |
| A filter that answers before the servlet, such as Spring Security's | `FilterChain.doFilter`, on the first call for the request |

The same advice records, as the request leaves `service`, the status the response holds and any exception thrown out
of `service`. Every application served through a servlet container passes this point, whatever framework sits above.

### 2. Every record line carries the id

The stand-in writes the id with each statement, result and failure in the SQL record. The agent writes the id with
each blocked call in its report. The endpoint-to-SQL mapping then reads lines by id, not by time, and a background
job's statement, which carries no id, stays out of the request's mapping.

### 3. The exception, even when a framework catches it

Most frameworks catch the exception and write the 500 themselves, so the exception never leaves `service`. The agent
records it earlier, at the point where it is created:

* Advice on the constructor of `java.lang.Throwable` records, for a thread holding a request id, the exception's
  class, message and first frames of the application's own code, and its causes.
* The advice returns at once on a thread with no request id, so the cost falls only on requests during exploration.
* A request keeps at most 20 exceptions, and a repeated class and message once, since frameworks create exceptions
  for control flow.

At the end of the request, the agent writes one line to a new record, `<report>-requests.jsonl`:

```json
{"id":"412","method":"POST","path":"/loans","status":500,
 "exceptions":[{"class":"java.lang.NullPointerException","message":"...","at":"org.example.LoanService.create:88",
   "causes":[]}],
 "blocked":["smtp.example.invalid:25"],"sql_failed":["s-1931"]}
```

The record holds no request body, header or value, so a password can't reach it. A message can hold a value, so the
record is written only in local-start runs, as the SQL record's bound values are.

The application's log stays the fallback, for an application that serves requests without a servlet container. The
loop reads only the lines between the request's start and end, and keeps a line with a stack trace.

## Sorting each server error into a cause

A table of rules, kept as data beside the explorer's other rules, sorts each server error by its evidence. The first
rule that matches decides:

| Evidence on the request | Cause | The loop's action |
|---|---|---|
| A blocked call | A system with no stand-in | Stop exploring this route; add the system to the start's report, so the start loop writes a stand-in, as for a call at startup |
| A `CALL` the stand-in failed, for a procedure with no stub | A stored procedure with no stub | Write a stub draft for the procedure, with its parameters from the call; the person fills its results |
| A statement H2 rejected | A dialect gap | Report the statement for the fix-a-dialect-gap skill; retry once a rule exists |
| A lookup that found no row, then a `NullPointerException`, `NoSuchElementException`, `EmptyResultDataAccessException` or `EntityNotFoundException` | A missing row the application doesn't check for | Add the table to the prerequisite map, as for a 404; make the row, then send the request again; generate a test expected to fail, as the application should respond with a 404 |
| A `NumberFormatException`, `DateTimeParseException`, `IllegalArgumentException` or a JSON parse exception, with the field's value in the message | A value the application doesn't validate | Send the field's other candidate values; record a finding: the application should respond with a 400, and generate a test expected to fail ([the decision](decisions/0115-a-server-error-the-explorer-meets-whose-cause-is-the-application-gets-a-generated-test-expected-to-fail.md)) |
| A constraint violation from H2 (unique, foreign key, not null) | A row the explorer's values break | Give the unique column a fresh value, or fill the foreign key from the registry, then send again |
| Any other exception | The application's own fault, or an environment the stand-ins don't provide (a file, a setting, a clock) | Report, with the exception and its first frames in the application's code |

Each cause maps to an action the loop already has: the start loop's stand-ins, the stored-procedure stubs, the dialect
rules, the prerequisite map and the explorer's candidate values. The new part is the evidence that chooses between
them.

## The feedback loop

1. The explorer sends a request and gets a server error.
2. The loop reads the request's line in `<report>-requests.jsonl` and the SQL record's lines with the same id.
3. The rules sort the error into a cause.
4. If the cause has an action the loop can take by itself, the loop takes the action and sends the request again,
   at most three times for each route and cause.
5. If the cause needs a stand-in, a stub or a rule, the loop writes the draft, and the next startup uses it.
6. Otherwise the loop reports the route, the cause and the evidence, in the summary and in the console.

A route whose server error comes from a value the explorer chose, and which reaches a 2xx with another value, gets a
behaviour as usual. The server error itself produces no test, since generated tests cover successes only. A value the
application should have rejected with a 400 is listed as a finding, beside the document mismatches.

## The steps

1. **The application's log, by time.** Read the log between each request's start and end, and keep the first stack
   trace. This works today, for every application, and shows the causes on the trial applications before any agent
   change.
2. **The request id.** The header, the servlet advice, and the id on each line of the SQL record and the agent's
   report. The endpoint-to-SQL mapping reads by id.
3. **The exceptions.** The constructor advice and `<report>-requests.jsonl`, with the limits above. Measure the cost
   on a full exploration with JFR before and after.
4. **The rules and the actions.** The table of causes as data, each action reusing the loop's existing parts, and a
   test for each rule with a recorded request line.
5. **The report.** Server errors by cause in the summary, with the counts the console shows.

## How to check it

* A unit test for each rule, from a recorded line of `<report>-requests.jsonl`, with no application started.
* An example application with one route for each cause: a missing row, a value it doesn't validate, a blocked call, a
  procedure with no stub and a statement H2 rejects. The example's approved summary lists each route under its cause.
* On the trial applications, the number of routes with an unexplained server error, before and after.

## Open questions

* Advice on `Throwable`'s constructor is in the bootstrap class loader's code. The agent already rewrites JDK
  classes, but the self-check and the route checks for each JDK must cover the new advice.
* A request that hands its work to another thread, such as an asynchronous servlet or a reactive framework, loses
  the thread-local id. The servlet advice can't follow it. Such requests fall back to the log.
* Whether a 500 the application returns on purpose, with a body it chose, counts as a behaviour to keep.
