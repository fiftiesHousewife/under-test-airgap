---
name: test-the-explorer-interactively
description: Find why the test bench explorer gets no 2xx from a route, by sending its creates and replaying its tries against the application kept running on its stand-ins, and recreating the failure on the small lending API in test-bench's tests, then fixing it there before a full run. Use when a trial run leaves routes with no 2xx, when a change to the explorer needs measuring on a real application, or when the explorer seems to ignore what the prerequisite map found.
---

# Testing the explorer interactively

A full test bench run on a large application takes about 15 minutes. Most of what the explorer gets wrong can be
found in minutes instead, against the application kept running, and fixed against a small application in the tests.

## Three ways to work against the running application

| To | Do | Takes |
|---|---|---|
| Count how many creates get a 2xx, before and after a change | [Send every create](#sending-every-create) | A minute or two |
| See why one try failed, and whether a value clears it | [Replay it by its id](#replaying-one-try) | Seconds |
| Fix the explorer | [Recreate the failure on the small lending API](#recreating-a-failure-on-the-small-lending-api) | Minutes |

Work in this order:

1. Send every create and keep the log as the count before the change.
2. Pick a create that got no 2xx. Replay its tries until the cause is clear.
3. Recreate that failure on the small lending API, with a test that fails as the application did.
4. Fix the explorer in its general code until the test passes.
5. Restart the application on a fresh database and send every create again. Compare the two logs create by
   create, not only the totals.
6. Run a full the test bench only once every step of the work is built.

## Keeping the application running

Start it with the kept-running start (see the test bench guide's "Keeping the application running"), in the
background:

```
./gradlew :<module>:airgapTestBench -Pairgap.keepRunning
```

Once it is ready, the loop writes `build/airgap/test-bench/running.json`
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

Delete `running.json` to stop the application. Stop it before a full test bench run, which needs the same port.

Don't start the generated component's `<main class>ForTesting` for this. It points the application at airgap's JDBC
driver rather than the agent's redirects, so no H2 server is listed for the explorer, and the login server's signing
keys aren't stood in for.

## Sending every create

The loop runs the creates alone, in the order of the tables, and keeps the application running after them:

```
./gradlew :<module>:airgapTestBench -Pairgap.createsOnly
```

(`-Dairgap.createsOnly=true` with the Maven goal.) See the test bench guide's "Measuring the creates". No program
of your own and no start script: the loop starts the application, logs in as its explore settings say, and writes
`running.json` once the creates have ended, for replays.

Each drive, in this order:

1. Publish the airgap build the trial uses (`publishToMavenLocal`), so the drive runs the code just changed.
2. Delete the loop's folder's `calls-sql.jsonl` and `calls-requests.jsonl`, so the record holds this drive only, and
   start the command above in the background, with Flight Recorder on the application's JVM for a slow drive.
3. Read the console's line for each create as it ends; `explore-results.jsonl` holds them all once the creates end.
4. Read the comparison with the drive before, which the console prints once the creates end: the creates made and
   the tries sent by each, and each create whose ending changed. Look at those creates' tries in `explore.jsonl`.
5. Read `value-mismatches.jsonl`, the rework the value source needs: a `broken` line is a value that broke a rule its
   create's model held, a bug in how the value was chosen; an `unexplained` line is the last try of a create that ended
   failed with every rule met, so the model lacks a rule. Replay an unexplained try by its id to find that rule, and fix
   the commonest first.
6. Delete `running.json` to stop the application before the next drive. Its database keeps every row this drive made,
   and a create sent again meets its own earlier row ("already exists"), so every drive starts the application afresh.

## Sending some creates again, live

To see what a change to the explorer does to a few creates, run them again against the application the drive kept
running, in seconds, with no new drive:

```
java -cp <airgap-gradle-plugin jar> io.github.fiftieshousewife.airgap.testbench.explore.replay.CreatesLive \
    <project folder> <loop folder> POST /loans [<method> <path ending> ...]
```

Each create named runs as a creates-only run runs it, from its first try, logged in with the token the drive's login
got, together with each create whose path its own is under (`POST /loans` for `POST /loans/{loanId}/charges`), which
makes its parent rows. A path ending matches every create that ends with it: name more of the path to pick one.

- It writes where a drive writes, beside the agent's report, so its server faults are read. Once it ends, what it
  wrote (`explore.jsonl`, `explore-sources.jsonl`, `explore-results.jsonl` and the maps) goes to `live/` in the loop's
  folder, with the console's lines in `console.txt`, and the drive's own files are put back. They are copied to
  `live/drive/` first, so a run stopped part way loses none: a run won't start while that folder is there, and putting
  them back is moving them to the loop's folder and removing it. Replay a live try with
  `live/` as the loop folder's log by copying it back, or read it there.
- Its stage copies in `stages/`, its tries in `endpoints/` and its server faults, numbered from `run1`, are written
  over the drive's.
- The application's database keeps the rows each run makes, so a create run twice may meet its own earlier row.
- Creates that weren't named don't run, so one whose rows are put in a state through another create's API may fail
  live and succeed in a drive.

## Sending one create through the graph

To try the explorer's new core on one create, its body chosen from the handler's graph and edited at each throw the
agent recorded, against the application the drive kept running:

```
java -Xss64m -XX:StartFlightRecording=duration=120s,filename=graph.jfr \
    -cp <airgap-gradle-plugin jar> io.github.fiftieshousewife.airgap.testbench.explore.graph.GraphCreate \
    <project folder> <loop folder> POST /loans [<field>=<JSON value> ...]
```

- It reads the routes file for the create's handler, the application's class path from `running.json`, and the
  stand-in database through the largest H2 server.
- Each request is a line of `graph-creates.jsonl` in the loop's folder: the edit that made its body, the body, its
  status and the frame it threw at; the last line is how the create ended, with the response. The solve writes what
  it found to `graph-solve.log`.
- A value given is sent whatever the document's example holds, as the id of a row an earlier create made
  (`productId=1`); `null` leaves the field out. A value the path holds (`loanId=7` for `POST /loans/{loanId}/notes`)
  goes in the path.
- It won't run if the agent was built again after the application started, as its records would be the old agent's. Chains of prerequisites aren't made yet: create each one first and
  give its id.
- Give the JVM a time limit and a recording, as for every trial run.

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
4. **Send the try again by its id**, with any value changed, with `ReplayTry`, which the published Gradle plugin's
   jar carries. It builds the request as the explorer does, from the loop's `api-document.json`, logs in with the
   explore settings' headers, and sends it only to the application's own address:

   ```
   java -cp <airgap-gradle-plugin jar> io.github.fiftieshousewife.airgap.testbench.explore.replay.ReplayTry \
       <project folder> <loop folder> <request id> [<field path>=<value> | -<field path> ...]
   ```

   Each replay is a line of `replays.jsonl` in the loop's folder: its status, its response, and `compared`, the
   values the code compared each field with in that request, by the field's whole path and by keyword (`enum`,
   `examples` or `pattern`), as the explorer reads them (from `calls-comparisons/<id>.jsonl`, kept when the settings list
   the application's packages). A replay that gets the same response shows the application behaves as the run
   showed, so the cause is in what the explorer chose to send; one with a value changed shows whether that value
   clears the rule, without a drive. `-<field path>` leaves the field out, to see whether an optional field the
   explorer sent is what breaks a rule. Don't write a script of your own to replay: a replay the command can't send is
   a gap in the command. Read the stand-in databases' rows through the H2 servers in `calls-h2-servers.jsonl`.

## Recreating a failure on the small lending API

The small lending API is in `airgap-test-bench/api-explorer/src/test/java/.../explore/lending/`:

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

## Timing a change to path reading

Time path reading with the code before a change and after it, back to back, on mains power, with nothing else heavy
running; a time from another day or another run of the machine is not a fair comparison.

```
JAVA_HOME=<JDK 25 home> GRADLE_ARGS="-Psandbox -Dorg.gradle.java.installations.paths=<the four JDKs' homes>" \
    maintainer-tools/trials/compare-path-reading.sh <commit before> <class folders file> <owner> <method> <descriptor>
```

It builds the earlier commit from a git archive copy, runs each version in turn under JFR and a time limit, and
prints each run's time; the recordings are kept beside the paths files it writes.

## Pitfalls

- A run in test mode leaves bound values out of its record. Only a test bench run's record, a kept-running start's
  included, maps a field to a column.
- A run on a database an earlier run used counts fewer creates made, and the agreement check's cases fail: restart
  first.
- JSON numbers reach the small API as decimals (`1.0`): read them as the application's JSON reader would.
- A wait for the application on an address it doesn't serve, HTTPS where it serves HTTP or the wrong port, or on a
  `running.json` a start of your own doesn't write, runs until it is stopped. Read the address from what this start writes.
- A laptop that sleeps pauses the run. Keep it awake (`caffeinate -i`) during a long run.
