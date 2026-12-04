# Making the application start on its own

Get an old application running on your machine, with nothing it reaches being real.

- Under the agent, a risky call is refused: it fails as it would on an unplugged machine. A risky call reaches
  another machine, or changes this one.
- So a start under the agent stops at the first call to another machine.
- The local-start loop starts it again and again, with a stand-in for each system it reached.
- It finishes when the application starts with no call refused.

![Start 1: the application, started under the agent, reaches the orders database and the rates service; both are refused, and named in the report](../diagrams/local-start-the-first-start.svg)

## Quick start

```sh
./gradlew airgapLocalStart                      # Gradle
./gradlew :app:airgapLocalStart                 # Gradle, one module of several
mvn compile io.github.fiftieshousewife.airgap:airgap-maven-plugin:local-start            # Maven
mvn -pl app compile io.github.fiftieshousewife.airgap:airgap-maven-plugin:local-start    # Maven, one module
```

Put the settings in `testing/airgap-local-start.json` ([schema](../../schema/airgap-local-start.schema.json)):

```json
{
  "arguments": ["--spring.profiles.active=postgres,local", "--server.port=0"],
  "automatic": "apply",
  "systems": [{
    "id": "orders-db",
    "addresses": ["jdbc:postgresql://db.orders.example.com:5432/orders"],
    "approach": "h2-in-dialect",
    "schema": "infer"
  }],
  "explore": {"base": "http://localhost:8080", "start": ["/"]}
}
```

- With Gradle, the loop starts the application as `bootRun` would.
- With Maven, it starts the main class: the one annotated `@SpringBootApplication`, or `-Dairgap.mainClass=...`.
  `-Dairgap.java=...` names the `java` to run it with.
- The agent must be on the start task. The loop fails if `guardJavaExec = false`.

## The loop, step by step

![The local-start loop. It reads the settings and starts the application under the agent. Each refused call gets its system's stand-in, and the loop starts again. An address the settings don't list stops the loop, unless automatic lets the loop choose. A ready start is explored, and its rounds build schemas and answers. The loop finishes when a start builds nothing new.](../diagrams/local-start-loop.svg)

1. Start the application under the agent, with the `local` profile active.
2. For each refused call, write its system's stand-in into
   `build/airgap/local-start/application-local.properties` (`target/` with Maven).
3. Start again.
4. Once a start is ready, make it send its SQL: run your `exercise` program, or explore its pages.
5. Rounds build what the next start needs: a database's schema, a stand-in server's answers.
6. Finish when a start is ready, stays ready, refuses nothing, and the rounds build nothing new.

## What you see

The console draws each start in a box. It is plain ASCII, so a CI log keeps it as it is.

```
airgap: +- start 1 ----------------------------------------------------------------+
airgap: | [x] db.example.invalid:1521 -> stood in: spring.datasource.url           |
airgap: +--------------------------------------------------------------------------+
airgap: +- start 2 ----------------------------------------------------------------+
airgap: | [ok] ready, 0 new refused                                                |
airgap: | explore  [########.......]  150 requests, 42 new statements              |
airgap: +--------------------------------------------------------------------------+
airgap: +- finished ---------------------------------------------------------------+
airgap: | finished: ready, and stayed so, with no call refused                     |
airgap: +--------------------------------------------------------------------------+
```

| Row | Means |
|---|---|
| `[x] <address> -> ...` | A call was refused, and how it was stood in for |
| `[?] <address> -> chose ...` | The loop chose a stand-in itself (see [Letting the loop choose](#letting-the-loop-choose)) |
| `[ok]` / `[!]` | The start was ready / not ready |
| `[+] built ...` | A round built something for the next start |
| `explore [###...]` | How far the explorer has got |

`"console": "lines"` prints plain lines when the loop ends, with no boxes.

## Settings

| Key | Default | What it does |
|---|---|---|
| `systems` | none | The systems the application reaches, and the stand-in for each |
| `automatic` | `off` | Whether the loop chooses stand-ins itself: `off`, `propose` or `apply` |
| `arguments` | `--spring.profiles.active=local --server.port=0` | Added to each start. Keep `local` among the profiles |
| `task` | `bootRun` | Gradle only: the task whose command starts the application |
| `ready_log` | Spring Boot's "Started ... in ... seconds" | A regular expression for the line that says the application is ready |
| `time_limit` | `180` | Seconds to wait for that line |
| `settle` | `15` | Seconds to keep a ready application running, for work that starts later |
| `max_starts` | `30` | The most starts the loop tries |
| `exercise` | none | A program to run once a start is ready: `["sh", "testing/call-pages.sh"]` |
| `explore` | none | Explore the application's pages once a start is ready (see [Exploring](#exploring)) |
| `local_ports` | none | Ports on this machine a start may also use: `[6379]` |
| `external_systems_list` | none | Read the systems from a CALM file (FINOS's Common Architecture Language Model) |
| `approach_values` | built in | The value each approach gives each kind of system |
| `console` | `boxes` | `boxes` or `lines` |

## Stand-ins

Each system has an `approach`: how the loop stands in for it.

| Approach | For | What the loop does |
|---|---|---|
| `in-process-server` | A database | Points its setting at an in-memory H2 inside the application |
| `h2-in-dialect` | A database whose URL your code builds, or whose SQL is its own | Sends each JDBC connection to H2, flipped to the database's dialect. Writes no setting |
| `local-postgres-server` | A Postgres database H2 can't stand in for | Starts a real Postgres on your machine |
| `recorded-responses` | An HTTP service | Starts a server on your machine that answers what you recorded |
| `keep-refused` | A call the application works without | Keeps it refused, and goes on |

### `in-process-server`

```json
{"id": "orders-db", "addresses": ["jdbc:postgresql://db.orders.example.com:5432/orders"],
 "approach": "in-process-server", "settings": ["spring.datasource.url"]}
```

- H2 in memory, in the database's mode (`MODE=PostgreSQL` for `jdbc:postgresql:`).
- For Spring's data source, Hibernate makes the schema from your entities (`ddl-auto=update`).
- `value`, or settings in `also`, choose otherwise.

![Start 2: the loop has written a stand-in setting for each: an in-memory H2 database inside the application, and a stand-in server on your machine answering what you recorded](../diagrams/local-start-with-stand-ins.svg)

### `h2-in-dialect`

```json
{"id": "billing-db", "addresses": ["db.prd.example.com:1521"], "approach": "h2-in-dialect", "schema": "infer"}
```

- Dialects: Postgres, MySQL, Oracle, SQL Server, Sybase.
- The agent sends each JDBC connection to one of the system's addresses to H2, however your code built the URL.
  That includes data sources set up by setters, as an application server or a pool does.
- The connection says it is that database, so Liquibase and the like write that database's SQL.
- The dialect's rules add the functions and views H2 lacks, and rewrite what H2 writes otherwise.
  [What H2 does in each database's dialect](../database-dialects.md) lists them.
- H2 still refuses a statement? Add a rule in `testing/airgap-dialects/<dialect>/`, with a case that proves it.
  The add-a-dialect-rule skill shows how.
- The loop puts H2 on your class path when the application has none.

#### Stored procedures

H2 can't run your database's procedures. Keep a stub for each one your application calls, in
`testing/airgap-procedures/<system id>/<procedure>.json` ([schema](../../schema/airgap-procedure-stub.schema.json)):

```json
{"procedure": "billing.invoice_lines",
 "parameters": [{"name": "customer_id", "direction": "in"}],
 "cases": [{"when": {"customer_id": 1},
            "answers": [{"rows": {"columns": [["line_no", "integer"], ["amount", "numeric(10, 2)"]],
                                  "values": [[1, 12.50]]}}]},
           {"answers": [{"error": {"code": 20001, "message": "ORA-20001: no such customer"}}]}]}
```

| Call form | Example |
|---|---|
| JDBC's escape form | `{call billing.invoice_lines(?, 'open')}` |
| A function | `{? = call billing.balance(?)}` |
| An Oracle block of one call | `BEGIN billing.post(?); END;` |

- The first case whose `when` matches the call's values answers it. Values match by position, by name, or as
  written in the call.
- Answers come in the order your code reads them: rows, or an error with the database's own code.
- Out parameters are read by index or by name. Rows `into` an out parameter are a cursor.
- A call that matches no case fails, naming the procedure.
- A stub is data. It names no class, script or statement to run.
- Update counts and `EXEC` go to H2. Stubs don't answer them.

#### A schema the loop infers

Your project may keep no schema: no Liquibase, no Flyway, no `schema.sql`. Then give the system `"schema": "infer"`.

```mermaid
flowchart LR
  A[start] --> B[SQL the application sent] --> C[infer tables, columns, types, keys]
  C --> D[check every statement in H2] --> E[start again with the schema]
  E -->|new tables or columns| B
```

| File, in `build/airgap/local-start/` | What |
|---|---|
| `schemas/<system id>.sql` | The inferred schema, with a made-up row in each table |
| `schemas/<system id>.changelog.sql` | The same as a Liquibase changelog in formatted SQL |
| `h2-compatibility.json` | Each statement's verdict: compiles, rejected, or skipped by a rule, with why ([schema](../../schema/airgap-h2-compatibility.schema.json)) |

- Each guess says where it came from. Check the ones marked `airgap:`.
- A table already on the stand-in, such as a dialect's own view, is left out.
- Keep the schema: copy it to `testing/airgap-schemas/<system id>.sql` and commit it. A kept schema always wins, and
  the loop then infers none.
- Keep the changelog as your first migration. Remove the made-up rows' changeset first (context
  `airgap-made-up-rows`).
- Rows your application needs to get anywhere, such as a user its login looks up, go in
  `testing/airgap-schemas/<system id>.rows.sql`, as INSERTs that list their columns.
- Hibernate's mapping files (`*.hbm.xml`) are read first. Their types are stronger evidence than any SQL.
- Limits: a table your code never names isn't found. A column read only from rows is found once the table has a row.
  JPA's annotations aren't read yet, so an annotated entity's types are guessed from names.

Before the first start, the loop says whether your application makes its own schema:

| Sign | Found in |
|---|---|
| Liquibase changelogs | `db/changelog` |
| Flyway migrations | `db/migration` |
| `spring.sql.init.mode=always` | Spring's settings |
| Hibernate making tables | `ddl-auto` or `hibernate.hbm2ddl.auto` of `create`, `create-drop` or `update` |

### `local-postgres-server`

```json
{"id": "ledger-db",
 "addresses": ["jdbc:postgresql://db.prd.example.com:5432/ledger"],
 "approach": "local-postgres-server",
 "settings": ["spring.datasource.url", "ledger.tenant.host", "ledger.tenant.port"],
 "databases": ["ledger_default"]}
```

- A real Postgres, from Zonky's embedded Postgres (`io.zonky.test:embedded-postgres`). Your build fetches it through
  its own repositories, the first time a system needs it.
- It runs only while the loop does, and takes connections only from your machine.
- The application gets a user of its own, with a random password, which owns its databases and nothing more.
- The loop writes that user and password beside each address setting: `spring.datasource.url` gets
  `spring.datasource.username` and `spring.datasource.password`. `also` wins.
- A host setting gets just the host, a port setting just the port. List them together, or the loop won't start: a
  host moved to your machine must never keep production's port.
- Each start begins on a fresh database, made from the system's schema, kept or inferred.
- Replay the same approved behaviours on H2 and on Postgres. Each that answers otherwise is an edge case to name.

### `recorded-responses`

```json
{"id": "rates", "addresses": ["https://rates.example.com/api"], "approach": "recorded-responses",
 "settings": ["rates.url"]}
```

Record answers in `testing/airgap-stand-ins/<system id>.json`
([schema](../../schema/airgap-stand-in-responses.schema.json)):

```json
{"responses": [
  {"path": "/api/rates", "body": {"GBP": 1.25, "EUR": 1.17}},
  {"method": "POST", "path": "/api/quotes", "status": 201, "body": "accepted"}
]}
```

- The loop starts a server on your machine and points the system's settings at it, keeping the address's path.
- A request you didn't record gets an empty JSON object.
- A start that fails names each request the server couldn't answer.

![Start 3: where nothing was recorded, the stand-in server gives an answer built from the class the application reads it into, written for you to review; the start is ready](../diagrams/local-start-with-a-built-answer.svg)

Often you need to record nothing. After an empty answer makes a start fail, the loop builds one from the class the
application reads it into:

| Read with | Built by |
|---|---|
| Spring's `RestTemplate`, `RestClient`, `WebClient`, or a Feign client | The JSON library that reads it |
| Jackson 2 or Jackson 3 | Every property Jackson would set, by its JSON name |
| Gson | Every field Gson would set, by its `@SerializedName` |
| `ResponseEntity`, `Optional`, `Mono`, `CompletableFuture` | The class inside |
| `Flux` | A list |

- Values are plausible: text named after its property, `1`, `1.5`, `true`, an enum's first constant, a date, one item
  in each list.
- An answer is kept only if the library reads it back.
- It is written to `build/airgap/local-start/stand-ins/<system id>.json`. Copy what you want to keep into
  `testing/airgap-stand-ins/`.
- Code that fetches the text itself and then calls Jackson or Gson isn't read.

### `keep-refused`

```json
{"id": "ehcache-update-check", "addresses": ["www.terracotta.org"], "approach": "keep-refused"}
```

- Its calls stay refused. The loop goes on, and names each when it ends.
- A library's own switch is better, where it has one: `-Dnet.sf.ehcache.skipUpdateCheck=true`.

## Letting the loop choose

An address the settings don't list stops the loop, for you to add it. `automatic` lets the loop choose instead.

| `automatic` | What the loop does |
|---|---|
| `off` (default) | Stops, and names the call |
| `propose` | Writes its choice to `chosen-systems.proposed.json` in its folder, then stops |
| `apply` | Adds its choice to `testing/airgap-chosen-systems.json`, sets everything up afresh, and starts again |

The loop chooses by rules. The first rule that matches the call wins.

| The call | The loop chooses |
|---|---|
| Made by a database's driver (Postgres, MySQL, Oracle, SQL Server) | `h2-in-dialect`, `schema: infer` |
| To a database's usual port (5432, 3306, 1521, 1433) | `h2-in-dialect`, `schema: infer` |
| Made by an HTTP client, its address in a setting | `recorded-responses` |
| Anything else, when the start was ready anyway | `keep-refused` |

What it writes to `testing/airgap-chosen-systems.json` ([schema](../../schema/airgap-chosen-systems.schema.json)):

```json
{"systems": [{"id": "db-db.prd.example.com",
  "addresses": ["db.prd.example.com:1521", "jdbc:oracle:thin:@//db.prd.example.com:1521/"],
  "approach": "h2-in-dialect", "schema": "infer", "chosen_by": "loop: oracle by its driver"}]}
```

- `chosen_by` says which rule chose it.
- Edit the file, or move a system into your settings to own it. Your settings always win, by id or address.
- The loop never overwrites a system already in the file.
- At most five new attempts.

Add your own rules in `testing/airgap-choosing-rules.json`
([schema](../../schema/airgap-choosing-rules.schema.json)). They come before the loop's own:

```json
{"rules": [{
  "when": {"kinds": ["host-lookup"], "host": "*.telemetry.example.com"},
  "choose": {"approach": "keep-refused"},
  "why": "telemetry the application works without"
}]}
```

| `when` | Matches a call |
|---|---|
| `kinds` | Of one of these kinds: `tcp`, `host-lookup` |
| `ports` | To one of these ports |
| `host` | To a host like this; `*` stands for any characters |
| `stack` | With a frame that begins with one of these, such as `org.postgresql.` |
| `setting: true` | Whose address was in a setting |
| `ready_without: true` | Refused in a start that was ready anyway |

## Making the application send its SQL

Much SQL is sent only when a page is used. Two ways to use it:

```json
"exercise": ["sh", "testing/call-pages.sh"],
"explore": {"base": "http://localhost:8080", "start": ["/login.jsp"],
            "values": {"username": "admin", "password": "the kept user's"}, "avoid": ["editpassword"]}
```

- `exercise` runs your program once each start is ready. Its output is in `exercise.log`.
- `explore` tries the application's pages itself. With both, your program runs first.

### Exploring

What the explorer requests:

- The pages you name in `start`.
- Each of the application's own pages, at its own address.
- Each address `WEB-INF/web.xml` maps exactly, in a war or in the project (`src/main/webapp`).
- From each page: every form (once for each named button), every link, and every address in its scripts.
- A list's paging fields (`page` and `size`, `offset` and `limit`) on any address that answers with JSON.

The values it tries, in order:

1. Yours, from `values`, by the field's name.
2. The page's own, and values the application answered with or gave in links.
3. Edge cases: empty, zero, negative, long.

How it behaves:

| Rule | Why |
|---|---|
| A field like `passwordConfirm` gets its pair's value | So the form is accepted |
| A token against forged requests gets the latest value, or its cookie | So the form is accepted |
| A route that made new SQL is tried again first | It is the most useful |
| A route waits until a page has shown values for its fields | An order's page needs an order's id |
| Routes that delete, remove or lock go last, and never get your values | So it never deletes or locks out its own user |
| It stops after a run of requests that find nothing new | Once every route is tried |

It never requests:

- An address off the application's host and port.
- An address with `logout`, `exit` or a login's picture check (`captcha`, `validatecode`).
- An address or button with a word you list in `avoid`. Name the page (`change-password`), not a field.

The explorer's own words match whole words in a name: `add` doesn't match `address`. Your `avoid` words match
anywhere in an address.

Each request is in `explore.jsonl` ([schema](../../schema/airgap-explore.schema.json)), with the names of the fields
it gave, never their values. After each start, a line names the routes never answered, and those that answered with a
server error (5xx), with why:

| Why a page failed | What to do |
|---|---|
| A statement the stand-in refused, in the same request | Add a dialect rule, or fix the schema |
| One field changed from its best value | The application's own bug, such as a page size of 0 |
| Every field at its best value | A row is missing, or a field needs a value: give it in `values` |

### Behaviours

Each start's requests are kept as behaviours in `behaviours.json` ([schema](../../schema/airgap-behaviours.schema.json)):
what was sent, the status, where it ended, and the new SQL it made the application send.

- A date within a month of the day is kept relative: `{today+1}`. A replay next week still sends "tomorrow".
- Approve them: copy the file to `testing/airgap-behaviours.json` and commit it.
- From then on, each start replays them in order instead of exploring. `explore.jsonl` ends with how many answered as
  approved, and how each other differed: status, page, or SQL.
- To explore again, remove the file.

## Files the loop writes

All in `build/airgap/local-start/` (`target/airgap/local-start/` with Maven). They start afresh each run.

| File | What |
|---|---|
| `application-local.properties` | The stand-in settings |
| `calls.jsonl` | The agent's report of each call ([schema](../../schema/airgap-report.schema.json)) |
| `calls-sql.jsonl` | Each SQL statement's shape, its line of code, and what was rejected ([schema](../../schema/airgap-sql.schema.json)) |
| `start.log` | Each start's whole output |
| `stand-in-exchanges.jsonl` | Every request a stand-in server got, and its answer ([schema](../../schema/airgap-stand-in-exchanges.schema.json)) |
| `schemas/`, `h2-compatibility.json` | Inferred schemas, and each statement's verdict |
| `explore.jsonl`, `behaviours.json` | The explorer's requests, and its behaviours |
| `chosen-systems.proposed.json` | What the loop would choose, with `automatic: propose` |

`calls-sql.jsonl` holds no value from your data. Your tests can write it too, with `sql: record` in
`testing/airgap.yaml`.

## When it stops

| It says | What to do |
|---|---|
| This address isn't in the settings | Add a system, or set `automatic` |
| The stand-in for a system isn't chosen | Give it an `approach` |
| The report names no setting | The address is built in code. Use `h2-in-dialect`, or a stand-in bean |
| A stand-in didn't take | Name the setting the application reads (`spring.datasource.url`), not an environment variable inside it (`${POSTGRES_URL:...}`) |
| It connected to a port on this machine | Close what is listening, or list the port in `local_ports` if the application needs it |
| A program can't be stood in for | Turn off what starts it, such as Spring Boot's Docker Compose support |
| The start failed with no call refused | Read Spring Boot's diagnosis in the message, and `start.log` |
| Statements the stand-in refused | The application may carry on without them. Each is named with its line of code |

## Safe by default

- Every call stays refused unless a stand-in answers it.
- A port on your machine is allowed only if the loop opened it, for a stand-in server or a database server. Any other
  port may be a tunnel to production.
- A production Spring profile stops the start before it reaches anything. List the profiles the agent treats as
  production in `testing/airgap.yaml` (`production_profiles: []` for none).
- The settings file stays in the build folder. Copy it into your project to keep it.
