---
name: test-the-explorer-interactively
description: Find why the local-start explorer gets no 2xx from a route, by sending its creates and replaying its tries against the application kept running on its stand-ins, and recreating the failure on the small lending API in local-start's tests, then fixing it there before a full run. Use when a trial run leaves routes with no 2xx, when a change to the explorer needs measuring on a real application, or when the explorer seems to ignore what the prerequisite map found.
---

# Testing the explorer interactively

A full local-start run on a large application takes about 15 minutes. Most of what the explorer gets wrong can be
found in minutes instead, against the application kept running, and fixed against a small application in the tests.

## Three ways to work against the running application

| To | Do | Takes |
|---|---|---|
| Count how many creates get a 2xx, before and after a change | [Send every create](#sending-every-create) | A minute or two |
| See why one try failed | [Replay it with curl](#replaying-one-try) | Seconds |
| Fix the explorer | [Recreate the failure on the small lending API](#recreating-a-failure-on-the-small-lending-api) | Minutes |

Work in this order:

1. Send every create and keep the log as the count before the change.
2. Pick a create that got no 2xx. Replay its tries until the cause is clear.
3. Recreate that failure on the small lending API, with a test that fails as the application did.
4. Fix the explorer in its general code until the test passes.
5. Restart the application on a fresh database and send every create again. Compare the two logs create by
   create, not only the totals.
6. Run a full local start only once every step of the work is built.

## Keeping the application running

Start it with the kept-running start (see the local-start guide's "Keeping the application running"), in the
background:

```
./gradlew :<module>:airgapLocalStart -Pairgap.keepRunning
```

Once it is ready, the loop writes `build/airgap/local-start/running.json`
([schema](../../../schema/airgap-running.schema.json)), which holds:

| Field | What |
|---|---|
| `base` | The address to send requests to |
| `headers` | The login headers to send with each request |
| `user` | The user the explorer is logged in as |
| `record` | The agent's SQL record, `calls-sql.jsonl` |
| `report` | The agent's report |

Beside the record are the files the explorer reads:

| File | What |
|---|---|
| `calls-h2-servers.jsonl` | The H2 servers of the stand-in databases, to read and make rows through |
| `calls-requests.jsonl` | The exception each request met, by the request's id (the `X-Airgap-Request` header) |
| `calls-routes.jsonl` | The routes the application registered |

Delete `running.json` to stop the application. Stop it before a full local-start run, which needs the same port.

Don't start the generated component's `<main class>ForTesting` for this. It points the application at airgap's JDBC
driver rather than the agent's redirects, so no H2 server is listed for the explorer, and the login server's signing
keys aren't stood in for.

## Sending every create

This runs the explorer's creates, in the order of the tables, with nothing else: the same `CreatesRun` the explorer
runs first, sending to the running application. There is no command for it in the repo yet. Write a small program on
local-start's compiled classes that:

1. Reads the API document the last run kept (`api-document.json` in the loop's folder) with
   `ApiDocument.operations`, and keeps each `POST` with no id in its path.
2. Builds a `CreatesRun` with the record, today's date, a salt of its own, the application's start command (for the
   code at an exception's frame), `ServerFaults` on the record's folder, and a sender that adds `running.json`'s
   headers to each request.
3. Writes each try (status, body, and the error) and how each create ended: made, and in which table, or stopped,
   and why.

Before counting, restart the application. Its database keeps every row an earlier run made, and a create sent again
meets its own earlier row ("already exists"), so a second run on the same database counts fewer creates made.

Each drive, in this order:

1. Compile local-start (its tests run do) before the drive, not during it: the program reads the compiled classes.
2. Stop the application, delete `calls-sql.jsonl` and `calls-requests.jsonl`, and start it again in the background.
3. Wait for it, with its login headers, until a GET of a list returns 200, on the address the start writes: `base` in
   `running.json` for the kept-running start, or the address its log prints for a start of your own, which writes no
   `running.json`. Check that the file or the address is there before waiting on it, and give the wait an end that
   prints what it last saw: a wait on an address the start doesn't serve, or on a file it doesn't write, runs until it is stopped.
4. Send every create, with the drive's JVM recorded by Flight Recorder.
5. Compare with the drive before: creates made, requests sent, commands sent to a try's own rows, and creates counted
   as made in a table that only records requests.

## Replaying one try

1. **List the routes that never got a 2xx** from the last run's `explore.jsonl`, with the status and error each try
   got. Group them by reason:

   | Reason | What it looks like |
   |---|---|
   | The route isn't served | A plain 404 with no SQL |
   | An id names no row | A 404 naming the id |
   | A value the application rejects | A 400 naming the field |
   | A state rule | A 403 |
   | A server error | A 500; read its exception in `calls-requests.jsonl` by the request's id |

2. **Read the prerequisite map** (`prerequisite-map.json`) for each route: the table it waits on, the create that
   makes its rows, and whether that create got a 2xx. A route whose maker got a 2xx and that still failed points at
   the explorer, not the application.
3. **Read the explorer's tries in order.** `path` holds the address sent, `ended_at` where it ended after redirects,
   and `values` the values by field. A value from your settings shows as `~withheld`. Look for a route tried before
   its rows existed, a value taken from the wrong column, and a delete that removed rows other routes needed.
4. **Send the try again with curl**, to `base` with `headers`. A replay that gets the same response shows the
   application behaves as the run showed, so the cause is in what the explorer chose to send. Read the stand-in
   databases' rows through the H2 servers in `calls-h2-servers.jsonl`.

## Recreating a failure on the small lending API

The small lending API is in `local-start/src/test/java/.../explore/lending/`:

| Class | What |
|---|---|
| `SmallLending` | Serves the routes |
| `LendingCreates` | Its creates at the top level, by path |
| `Lending` and the packages beside it | The rules and the tables |
| `LendingRecord` | Writes the agent's SQL record |
| `runs/SmallLendingExploredTest` | Runs the whole explorer on it |
| `runs/LendingAgreementTest` | Sends each case in `runs/agreement-cases.json` to the real application too, and checks both respond alike |

Add the route and the rule the application applies, and a test that fails as the run did. Add the case to the
agreement cases, so the mock is checked against the real application. Run the agreement check on a fresh start too: its cases
make rows, and a second run meets them, as a template whose name is taken does.

### What the small API's record must hold

The explorer reads the agent's SQL record. `LendingRecord` writes the same lines. A line left out maps nothing, and
nothing says so:

| Line | Holds |
|---|---|
| `statement` | The SQL once, with `placeholders`: `"param"` for each `?`. Without it no bound value is read |
| `ran` | `request: true`, for a statement run while a request was served |
| `values` | The values bound, by position, with `thread`; `updated` for an insert, update or delete |
| `rows` | The rows a query read, each column named `table.column`, with `thread`; `getGeneratedKeys` for an insert's key |

## Pitfalls

- A run in test mode leaves bound values out of its record. Only a local-start run's record, a kept-running start's
  included, maps a field to a column.
- A run on a database an earlier run used counts fewer creates made, and the agreement check's cases fail: restart
  first.
- JSON numbers reach the small API as decimals (`1.0`): read them as the application's JSON reader would.
- A wait for the application on an address it doesn't serve, HTTPS where it serves HTTP or the wrong port, or on a
  `running.json` a start of your own doesn't write, runs until it is stopped. Read the address from what this start writes.
- A laptop that sleeps pauses the run. Keep it awake (`caffeinate -i`) during a long run.
