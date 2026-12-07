# Making the application start on its own

Get an old application running on your machine, with nothing it reaches being real.

- Under the agent, a risky call is refused: it fails as it would on an unplugged machine. A risky call reaches
  another machine, or changes this one.
- So a launch under the agent stops at the first call to another machine.
- Local start launches it again and again, with a stand-in for each system it reached, until it is done.
- It is done when the application launches with no call refused.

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

- With Gradle, local start starts the application as `bootRun` would.
- With Maven, it starts the main class: the one annotated `@SpringBootApplication`, or `-Dairgap.mainClass=...`.
  `-Dairgap.java=...` names the `java` to run it with.
- The agent must be on the start task. Local start fails if `guardJavaExec = false`.

## How local start works

![Local start. It reads the settings and launches the application under the agent. Each refused call gets its system's stand-in, and it launches again. An address the settings don't list stops local start, unless automatic lets it choose. A ready launch is explored, and local start builds schemas and responses. It is done when a launch builds nothing new.](../diagrams/local-start-loop.svg)

Local start repeats these steps until it is done:

1. Launch the application under the agent, with the `local` profile active.
2. A call refused? Write that system's stand-in into
   `build/airgap/local-start/application-local.properties` (`target/` with Maven). Go back to 1.
3. Not ready, and no call refused? Stop, and say why.
4. Ready? Make it send its SQL: run your `exercise` program, or explore its pages.
5. Build what the next launch needs: each database's schema, responses for each stand-in server. Built something new?
   Go back to 1.
6. Nothing new: done. The application launches with no call refused.

## What you see

The console prints each launch as it happens, with what happened in it indented below:

```
airgap: launch 1
airgap:   [x] db.example.invalid:1521 -> stood in: spring.datasource.url
airgap: launch 2
airgap:   [ok] ready, 0 new refused
airgap:   explore [########-------] 150 requests, 42 new statements
airgap:   [+] built a database's schema for: orders-db
airgap: launch 3
airgap:   [ok] ready, 0 new refused
airgap: finished: ready, and stayed so, with no call refused
```

| Row | Means |
|---|---|
| `[x] <address> -> ...` | A call was refused, and how it was stood in for |
| `[?] <address> -> chose ...` | Local start chose a stand-in itself. See [Letting local start choose](#letting-local-start-choose) |
| `[ok]` / `[!]` | The launch was ready / not ready |
| `[+] built ...` | Local start built something for the next launch |
| `explore [###---]` | How far the explorer has got |
| `[+] accepted ...` / `[-] not accepted ...` | What local start put into `testing/`. See [Accepting what local start built](#accepting-what-local-start-built) |

`"console": "lines"` prints one line for each launch when local start ends, instead.

## Settings

| Key | Default | What it does |
|---|---|---|
| `systems` | none | The systems the application reaches, and the stand-in for each |
| `automatic` | `off` | Whether local start chooses stand-ins itself: `off`, `propose` or `apply` |
| `arguments` | `--spring.profiles.active=local --server.port=0` | Added to each launch. Keep `local` among the profiles |
| `task` | `bootRun` | Gradle only: the task whose command starts the application |
| `ready_log` | Spring Boot's "Started ... in ... seconds" | A regular expression for the log line that says the application is ready |
| `time_limit` | `180` | Seconds to wait for that line |
| `settle` | `15` | Seconds to keep a ready application running, for work that starts later |
| `max_starts` | `30` | The most launches local start tries |
| `exercise` | none | A program to run once a launch is ready: `["sh", "testing/call-pages.sh"]` |
| `explore` | none | Explore the application's pages once a launch is ready (see [Exploring](#exploring)) |
| `local_ports` | none | Ports on this machine a launch may also use: `[6379]` |
| `external_systems_list` | none | Read the systems from a CALM file (FINOS's Common Architecture Language Model) |
| `approach_values` | built in | The value each approach sets for each kind of system |
| `console` | `steps` | `steps`: printed as it goes; `lines`: printed at the end |

## Stand-ins

Each system has an `approach`: how local start stands in for it.

| Approach | For | What local start does |
|---|---|---|
| `in-process-server` | A database | Points its setting at an in-memory H2 inside the application |
| `h2-in-dialect` | A database whose URL your code builds, or whose SQL is its own | Sends each JDBC connection to H2 in the database's dialect. Writes no setting |
| `local-postgres-server` | A Postgres database H2 can't stand in for | Starts a real Postgres on your machine |
| `recorded-responses` | An HTTP service | Starts a server on your machine that sends the responses you recorded |
| `keep-refused` | A call the application works without | Keeps it refused, and goes on |

### `in-process-server`

```json
{"id": "orders-db", "addresses": ["jdbc:postgresql://db.orders.example.com:5432/orders"],
 "approach": "in-process-server", "settings": ["spring.datasource.url"]}
```

- H2 in memory, in the database's mode (`MODE=PostgreSQL` for `jdbc:postgresql:`).
- For Spring's data source, Hibernate makes the schema from your entities (`ddl-auto=update`).
- `value`, or settings in `also`, choose otherwise.

![Start 2: local start has written a stand-in setting for each: an in-memory H2 database inside the application, and a stand-in server on your machine sending the responses you recorded](../diagrams/local-start-with-stand-ins.svg)

### `h2-in-dialect`

```json
{"id": "billing-db", "addresses": ["db.prd.example.com:1521"], "approach": "h2-in-dialect", "schema": "infer"}
```

- Dialects: Postgres, MySQL, Oracle, SQL Server, Sybase.
- The agent sends each JDBC connection to one of the system's addresses to H2, however your code built the URL.
  That includes data sources set up by setters, as an application server or a pool does.
- The report has a line for each connection sent to H2, with no user name or password:

  ```json
  {"kind":"database","target":"jdbc:postgresql://db.orders.example.com:5432/orders","outcome":"redirected","redirected_to":"jdbc:h2:mem:orders;MODE=PostgreSQL;…"}
  ```
- The connection says it is that database, so Liquibase and the like write that database's SQL.
- The dialect's rules add the functions and views H2 lacks, and rewrite what H2 writes otherwise.
  [What H2 does in each database's dialect](../database-dialects.md) lists them.
- H2 still refuses a statement? Add a rule in `testing/airgap-dialects/<dialect>/`, with a case that proves it.
  The add-a-dialect-rule skill shows how.
- Local start puts H2 on your class path when the application has none.
- To run without the agent, as a component written for testing does, name airgap's driver in a property, with
  `airgap-stand-ins` as a test dependency. It applies the same rules:

  ```properties
  spring.datasource.url=jdbc:airgap:postgresql:petclinic;schema=testing/airgap-schemas/petclinic-db.sql
  spring.datasource.driver-class-name=io.github.fiftieshousewife.airgap.standins.AirgapDriver
  ```

  The URL may also name `stubs=<file>` and `rules=<folder>`, each a path from the folder the application runs in.
  `stubs=classpath:<resource>` reads the stubs from the class path instead, as the component written for testing
  does, so it runs from any folder.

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
| Transact-SQL's `EXEC`, for SQL Server and Sybase | `EXEC billing.post @customer_id = ?, @invoice_id = ? OUTPUT` |

A call in any of these forms is answered whether your code prepares it with `prepareCall` or `prepareStatement`.

- The first case whose `when` matches the call's values decides what the call returns. Values match by position, by name, or as
  written in the call.
- The call returns its `answers` in the order your code reads them: rows, or an error with the database's own code.
- Out parameters are read by index or by name. Rows `into` an out parameter are a cursor. Rows `into` `return` are
  a function's return value, read as parameter 1 of `{? = call f(?)}` or `begin ? := f(?); end;`.
- A call that matches no case fails, naming the procedure.
- The stand-in's metadata describes each stubbed procedure and its parameters, with each `type` you give. A framework
  that reads them first, such as Spring's `SimpleJdbcCall`, finds the procedure as it would on the real database.
- After a start, the loop drafts a stub for each procedure your code called that has none. The draft goes in
  `stubs/<system>/<procedure>.json` in the loop's folder, and the loop's report names it. A parameter your code set
  is drafted as `in`, typed by its setter (`setInt` as `integer`), and one it never set as `out`. Where the call
  failed before your code set anything, each parameter is drafted as `in` with no type, and the report says so: check
  each one. Its one case answers any call with nothing: fill in its cases and keep it in
  `testing/airgap-procedures/<system>/`.
- A stub is data. It names no class, script or statement to run.
- Stubs don't cover update counts, nor an `EXEC` that keeps the status in a variable (`EXEC @status = p`). Those go
  to H2.

#### A schema local start infers

Your project may keep no schema: no Liquibase, no Flyway, no `schema.sql`. Then give the system `"schema": "infer"`.

```mermaid
flowchart LR
  A[launch] --> B[SQL the application sent] --> C[infer tables, columns, types, keys]
  C --> D[check every statement in H2] --> E[launch again with the schema]
  E -->|new tables or columns| B
```

| File, in `build/airgap/local-start/` | What |
|---|---|
| `schemas/<system id>.sql` | The inferred schema, with a made-up row in each table |
| `schemas/<system id>.changelog.sql` | The same as a Liquibase changelog in formatted SQL |
| `schemas/<system id>.evidence.json` | Every piece of evidence for each column's type, and the type chosen ([schema](../../schema/airgap-schema-evidence.schema.json)) |
| `h2-compatibility.json` | Each statement's verdict: compiles, rejected, skipped by a rule (with why), or stubbed, a call a procedure's stub answers ([schema](../../schema/airgap-h2-compatibility.schema.json)) |

- Each guess says where it came from. Check the ones marked `airgap:`.
- A table already on the stand-in, such as a dialect's own view, is left out.
- Keep the schema: copy it to `testing/airgap-schemas/<system id>.sql` and commit it. A kept schema always wins, and
  local start then infers none.
- Keep the changelog as your first migration. Remove the made-up rows' changeset first (context
  `airgap-made-up-rows`).
- Rows your application needs to get anywhere, such as a user its login looks up, go in
  `testing/airgap-schemas/<system id>.rows.sql`, as INSERTs that list their columns.
- Hibernate's mapping files (`*.hbm.xml`) are read first. Their types are stronger evidence than any SQL.
- JPA entities are read too, from your compiled classes, without loading them: `@Table`, `@Column`, `@Id`,
  `@ManyToOne` joins, and the fields of a `@MappedSuperclass`. A name left out is snake case, as Spring Boot names it.
- A sequence the application takes values from (`orders_seq.nextval`, `NEXT VALUE FOR orders_seq`) is made too.
- Limits: a table your code never names isn't found. A column read only from rows is found once the table has a row.

Before the first launch, local start says whether your application makes its own schema:

| Sign | Found in |
|---|---|
| Liquibase changelogs | `db/changelog` |
| Flyway migrations | `db/migration` |
| `spring.sql.init.mode=always` | Spring's settings |
| Hibernate making tables | `ddl-auto` or `hibernate.hbm2ddl.auto` of `create`, `create-drop` or `update` |

#### Your own schema, checked

A system on `h2-in-dialect` whose schema local start doesn't infer is judged too, once each attempt ends. The run
itself is the check: your application sent every statement to H2, with its real values, against the schema it really
had, kept in `testing/airgap-schemas/<system id>.sql` or made by your migrations.

| The statement | Its verdict |
|---|---|
| Rejected by H2 when your application sent it | Rejected, with H2's error code |
| Prepared, then failed when run, for a value | Compiled |
| Anything else | Compiled |

- Each verdict goes into `h2-compatibility.json`, as for an inferred schema.
- The console says how many statements compiled, and names the first few H2 rejected, with the code that sent each:

```
airgap:   ledger-db: judged by the run, against the schema its own statements made; 212 of 214 statements compile in H2
              rejected: com.example.LedgerDao.close(LedgerDao.java:88): rejected by H2 when the application sent it
```

- A rejected statement needs a dialect rule, or a real database for that system. Local start leaves the system on H2.
- Only what your application sent is judged. Record SQL from a full run of your tests for a fuller answer.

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
- It runs only while local start does, and takes connections only from your machine.
- Its binaries are unpacked under the build folder, in `postgres-<system>/bin`. Endpoint protection may block
  programs unpacked there: ask for that folder to be allowed, or use `h2-in-dialect`.
- Postgres needs one shared memory segment. [When a run goes wrong](when-a-run-goes-wrong.md) covers a machine with
  none free.
- A Postgres left running by a local start that was killed is stopped by the next one, before it uses that folder.
- Two local starts at once for the same system use different folders and logs: `postgres-<system>`, then
  `postgres-<system>-2`.
- The application gets a user of its own, with a random password, which owns its databases and nothing more.
- Local start writes that user and password beside each address setting: `spring.datasource.url` gets
  `spring.datasource.username` and `spring.datasource.password`. `also` wins.
- A host setting gets just the host, a port setting just the port. List them together, or local start won't start: a
  host moved to your machine must never keep production's port.
- Each launch begins on a fresh database, made from the system's schema, kept or inferred.
- Replay the same approved behaviours on H2 and on Postgres. Each that responds otherwise is an edge case to name.

### `recorded-responses`

```json
{"id": "rates", "addresses": ["https://rates.example.com/api"], "approach": "recorded-responses",
 "settings": ["rates.url"]}
```

Record responses in `testing/airgap-stand-ins/<system id>.json`
([schema](../../schema/airgap-stand-in-responses.schema.json)):

```json
{"responses": [
  {"path": "/api/rates", "body": {"GBP": 1.25, "EUR": 1.17}},
  {"method": "POST", "path": "/api/quotes", "status": 201, "body": "accepted"}
]}
```

- Local start starts a server on your machine and points the system's settings at it, keeping the address's path.
- A request you didn't record gets an empty JSON object.
- A launch that fails names each request the server had no response for.

![Start 3: where nothing was recorded, the stand-in server responds with a value built from the class the application reads it into, written for you to review; the start is ready](../diagrams/local-start-with-a-built-answer.svg)

Often you need to record nothing. After an empty response makes a launch fail, local start builds one from the class the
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
- A response is kept only if the library reads it back.
- It is written to `build/airgap/local-start/stand-ins/<system id>.json`. Copy what you want to keep into
  `testing/airgap-stand-ins/`.
- Code that fetches the text itself and then calls Jackson or Gson isn't read.

### `keep-refused`

```json
{"id": "ehcache-update-check", "addresses": ["www.terracotta.org"], "approach": "keep-refused"}
```

- Its calls stay refused. Local start goes on, and names each when it ends.
- A library's own switch is better, where it has one: `-Dnet.sf.ehcache.skipUpdateCheck=true`.

## Letting local start choose

An address the settings don't list stops local start, for you to add it. `automatic` lets local start choose instead.

| `automatic` | What local start does |
|---|---|
| `off` (default) | Stops, and names the call |
| `propose` | Writes its choice to `chosen-systems.proposed.json` in its folder, then stops |
| `apply` | Adds its choice to `testing/airgap-chosen-systems.json`, sets everything up afresh, and starts again |

Local start chooses by rules. The first rule that matches the call wins.

| The call | Local start chooses |
|---|---|
| Made by a database's driver (Postgres, MySQL, Oracle, SQL Server) | `h2-in-dialect`, `schema: infer` |
| To a database's usual port (5432, 3306, 1521, 1433) | `h2-in-dialect`, `schema: infer` |
| Made by an HTTP client, its address in a setting | `recorded-responses` |
| Anything else, when the launch was ready anyway | `keep-refused` |

What it writes to `testing/airgap-chosen-systems.json` ([schema](../../schema/airgap-chosen-systems.schema.json)):

```json
{"systems": [{"id": "db-db.prd.example.com",
  "addresses": ["db.prd.example.com:1521", "jdbc:oracle:thin:@//db.prd.example.com:1521/"],
  "approach": "h2-in-dialect", "schema": "infer", "chosen_by": "loop: oracle by its driver"}]}
```

- `chosen_by` says which rule chose it.
- Its schema is inferred only when your application makes none of its own (Liquibase, Flyway, Hibernate's
  `ddl-auto`). Otherwise your migrations make it, as they would in production.
- Edit the file, or move a system into your settings to own it. Your settings always win, by id or address.
- Local start never overwrites a system already in the file.
- At most five new attempts.

Add your own rules in `testing/airgap-choosing-rules.json`
([schema](../../schema/airgap-choosing-rules.schema.json)). They come before local start's own:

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
| `ready_without: true` | Refused in a launch that was ready anyway |

## Accepting what local start built

With `"automatic": "apply"`, local start puts what it built into `testing/` when it is done, so the next run begins
from it.

| Built | Accepted into | When |
|---|---|---|
| An inferred schema | `testing/airgap-schemas/<system id>.sql` | Every statement compiles in H2, and none failed for a missing table, a missing column or a value's type |
| A stand-in server's built responses | `testing/airgap-stand-ins/<system id>.json` | No request to that system got the default empty response |
| The explorer's behaviours | `testing/airgap-behaviours.json` | One more launch replays them, and every one gets the same response as before |

- An accepted file is marked: `-- accepted_by: loop, ...` in a schema, `"accepted_by"` in responses.
- Local start never writes over a file you keep. If yours differs, it names the file it made instead.
- Each decision is a line in `testing/airgap-accepted.jsonl` ([schema](../../schema/airgap-accepted.schema.json)).
- Local start is done only when a launch builds nothing new, so what it built is stable.
- Behaviours cost one more launch. Ones that get another response are removed again, and the row says how many.

## Making the application send its SQL

Much SQL is sent only when a page is used. Two ways to use it:

```json
"exercise": ["sh", "testing/call-pages.sh"],
"explore": {"base": "http://localhost:8080", "start": ["/login.jsp"],
            "values": {"username": "admin", "password": "the kept user's"}, "avoid": ["editpassword"]}
```

- `exercise` runs your program once each launch is ready. Its output is in `exercise.log`.
- `explore` tries the application's pages itself. With both, your program runs first.

### Exploring

What the explorer requests:

- The pages you name in `start`.
- Each of the application's own pages, at its own address.
- Each address `WEB-INF/web.xml` maps exactly, in a war or in the project (`src/main/webapp`).
- Each route the application registered, as the agent read it once the application started:

  | From | What it reads |
  |---|---|
  | Spring MVC's `DispatcherServlet` | Each handler's paths and methods, the fields it reads, and a parameter that chooses it (`action=cancel`), which is set |
  | The servlet container (Servlet 3.0 and later) | Each servlet's mappings, from `web.xml`, `@WebServlet` and code alike, but not the container's own servlets for JSPs and static files |
  | Struts 2 | Each action by namespace and name, with the action extension (`.action` unless set), and its class's setters as fields, with its model's for a `ModelDriven` action. A name such as `userAction_*` with `method="{1}"` is tried once for each action method of its class, including a class named by a Spring bean's id |
  | Struts 1 | Each action in each module, at the servlet's mapping (`/search.do`), and its form bean's fields. A `DispatchAction` is tried once for each of its methods, with its parameter set (`method=save`) |

  A path variable gets `1`. A route for any method is sent as a GET. A path with a wildcard (`/api/*`, `*.do`) is
  left out.
- From each page: every form (once for each named button), every link, and every address in its scripts.
- A list's paging fields (`page` and `size`, `offset` and `limit`) on any address that responds with JSON.

The values it tries, in order:

1. Yours, from `values`, by the field's name.
2. The page's own, and values from the application's responses and links.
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
it sent, never their values. After each launch, a line names the routes that never responded, and those that responded with a
server error (5xx), with why:

| Why a page failed | What to do |
|---|---|
| A statement the stand-in refused, in the same request | Add a dialect rule, or fix the schema |
| One field changed from its best value | The application's own bug, such as a page size of 0 |
| Every field at its best value | A row is missing, or a field needs a value: give it in `values` |

### Behaviours

Each launch's requests are kept as behaviours in `behaviours.json` ([schema](../../schema/airgap-behaviours.schema.json)):
what was sent, the status, where it ended, and the new SQL it made the application send.

- A date within a month of the day is kept relative: `{today+1}`. A replay next week still sends "tomorrow".
- Approve them: copy the file to `testing/airgap-behaviours.json` and commit it.
- From then on, each launch replays them in order instead of exploring. `explore.jsonl` ends with how many responded as
  approved, and how each other differed: status, page, or SQL.
- To explore again, remove the file.

### The component written for testing

When local start finishes on a Spring Boot application, it writes the application with its stand-ins, and the
explorer's behaviours as tests of it. With Gradle, they are generated into `build/generated/airgap/tests/`, which the
airgap plugin compiles and runs as a source set of its own, `airgapTests`:

| File, under `build/generated/airgap/tests/` | What |
|---|---|
| `java/<package>/<Application>ForTesting.java` | Starts the application with each stand-in. `running()` starts it once for the whole run; `reset()` puts each H2 database back to the rows it had once started, and returns the address; `main` runs it from an IDE |
| `resources/airgap-for-testing.properties` | A setting for each database it stands in for |
| `resources/airgap/<system id>/stubs.txt` | The database's procedure stubs, from `testing/airgap-procedures/<system id>/`, which airgap's driver reads from the class path |
| `java/<package>/AirgapChangelogs.java` | Runs each database's changelog with Liquibase, before the application starts |
| `resources/airgap/<system id>/changelog.sql` | The database's schema as a Liquibase changelog: the schema you keep, or the one local start inferred. A later run appends what it has found since as new changesets, and never changes one already written, since Liquibase refuses a changeset that changed once it has run. The rows local start made up for the explorer are its seed rows, a changeset for each table in the context `airgap-seed`, so each test meets the rows the explorer met. To seed your own way, run the tests with `-Dairgap.seed-rows=false` |
| `java/<package>/airgap/<word>/<Words>BehavioursTest.java` | The behaviours as RestAssured tests: a class for each first two words of the path, numbers and parameters left out, in a package for the first, such as `owners/OwnersEditBehavioursTest` for `/owners/1/edit`; a class that would pass 150 lines goes on in `OwnersEditBehaviours2Test` |
| `java/<package>/airgap/Requests.java` | What the tests send with |
| `java/<package>/airgap/Form.java` | Reads a test's values, written as one form-encoded text such as `lastName=Lee&visitDate={today+1}`: a `{today+n}` date is made on the day the test runs, and a `{given}` value is read from the system property `airgap.value.<name>` |
| `java/<package>/airgap/Explored.java` | Re-sends, before each test, what the explorer sent before that test's request, so the test meets the state the explorer met, alone or in any order |
| `resources/<package>/airgap/explored.json` | The explorer's behaviours in the order it sent them, which `Explored` reads |
| `dependencies.txt` | What the tests need beyond what the plugin adds, such as RestAssured |

```sh
./gradlew airgapTest                 # run them, under the agent
./gradlew airgapAdoptTests           # copy them into src/airgap-tests, to commit
```

- `airgapTests` builds on your application's classes and their dependencies, never your tests' dependencies, so its
  JUnit can't clash with the one your own tests use.
- `airgapTest` runs the tests under the agent, which refuses anything they reach that isn't stood in for.
- To adopt the tests is to commit them and stop generating them: `airgapAdoptTests` copies them into
  `src/airgap-tests/`, never over a file there, and from then on the source set reads them from there and local start
  writes only their fixtures (see [Files you keep, once the tests are adopted](#files-you-keep-once-the-tests-are-adopted)).
- With Maven, local start writes them into `src/test` instead, with `automatic: apply`, and adds what they need to
  `pom.xml`, each line marked `airgap: added by local start`. Without `automatic: apply`, they go in `for-testing/`
  in its folder, with `pom.xml.proposed`. It never writes over a file you have: a different one goes beside it, ending
  `.proposed`.
- The stand-ins are passed to Spring as command-line arguments, so they win over every settings file and profile.
- A database H2 stands in for in its dialect gets airgap's driver, `jdbc:airgap:<dialect>:<system>`, with the schema
  in `testing/airgap-schemas/`. A database whose address the application builds in code, from a host setting, gets a
  host that never resolves, `<system>.airgap.invalid`, and the agent sends each connection to it to H2 in the
  database's dialect.
- A database H2 stands in for inside the application keeps the H2 address local start gave it.
- The console lists each system the class can't stand in for yet: one kept refused, one whose address no setting
  holds, and other approaches.
- Run without the agent, the class prints one line saying the run isn't guarded. From an IDE, add
  `-javaagent:path/to/airgap-agent.jar` to guard it.

#### Files you keep, once the tests are adopted

Once the tests are adopted, the files you keep for each system live with them, as fixtures under `airgap/<system id>/`
in their resources: `src/airgap-tests/resources/` with Gradle, `src/test/resources/` with Maven. The tests read them
from the class path, and local start reads them from there too. Before then, keep them under `testing/`.

| Before the tests are adopted | Once they are |
|---|---|
| `testing/airgap-schemas/<system id>.sql` | `airgap/<system id>/changelog.sql`, starting with the changeset `airgap:schema-kept-by-a-person`. To change the schema, append a changeset |
| `testing/airgap-schemas/<system id>.rows.sql` | `airgap/<system id>/rows.sql` |
| `testing/airgap-procedures/<system id>/<procedure>.json` | `airgap/<system id>/procedures/<procedure>.json`, from which local start writes `stubs.txt` beside them on each run |
| `testing/airgap-stand-ins/<system id>.json` | `airgap/<system id>/answers.json` |

- On each run once the tests are adopted, local start moves each file still under `testing/` into its fixture, with a
  `[~]` row for each. It deletes a file the fixture already holds, and leaves one that differs from it, with a `[!]`
  row: it reads the fixture, so merge what you need into it and delete the old file.
- A file it builds and you accept, such as a stand-in server's answers, goes into its fixture. An inferred schema is
  its changelog already, appended to as local start finds more, so it isn't accepted again.
- `testing/` keeps the settings, the baseline, the behaviours and `testing/airgap-dialects/`, for a dialect's rules.

### The behaviours' tests

Each test sends one behaviour's request again with RestAssured and checks its status and where it ended. First,
`upTo` re-sends what the explorer sent before it in the run, so the test meets the rows the explorer met.

```java
@Test
@Order(3)
@DisplayName("POST /owners/new: 200 OK")
void postsOwnersNew() {
    assertAll(requests.upTo(11).send("POST", "/owners/new",
            "firstName=Ann&lastName=Lee&city=Leeds").answered(200, "/owners/2"));
}
```

- Each class calls `<Application>ForTesting.running().reset()` before its tests, so the application starts once for
  the run, and each class starts from the same rows.
- A test's name is a sentence for what it does, with how it went when that isn't a success:
  `getsOwnersByOwnerIdAndIsNotFound`. Two alike are told apart by what they send, never by a number.
- Its display name is the exact request and status; its order in the class is the order the explorer sent them.
- Cookies, such as a login's session, carry from one test to the next in a class.
- A behaviour that failed with a server error is written `@Disabled`, with why, so the run passes and the gap shows.
- A value set in the explore settings, such as a password, comes from `-Dairgap.value.<field>`. It is never written.
- A date kept relative to today is made on the day the test runs.
- A token against forged requests is sent as it was recorded, so a test of a form that checks one may fail.

## Files local start writes

All in `build/airgap/local-start/` (`target/airgap/local-start/` with Maven). They start afresh each run.

| File | What |
|---|---|
| `application-local.properties` | The stand-in settings |
| `calls.jsonl` | The agent's report of each call ([schema](../../schema/airgap-report.schema.json)) |
| `calls-sql.jsonl` | Each SQL statement's shape, its line of code, and what was rejected ([schema](../../schema/airgap-sql.schema.json)) |
| `start.log` | Each launch's whole output |
| `stand-in-exchanges.jsonl` | Every request a stand-in server got, and its response ([schema](../../schema/airgap-stand-in-exchanges.schema.json)) |
| `files-written.txt` | The files in your project that the loop's starts wrote, such as a cache's lock. The next start reads them as usual, and the loop says how many there are. Delete it and they are refused again |
| `schemas/`, `h2-compatibility.json` | Inferred schemas, and each statement's verdict |
| `calls-routes.jsonl` | Each route the application registered, as the agent read it ([schema](../../schema/airgap-routes.schema.json)) |
| `explore.jsonl`, `behaviours.json` | The explorer's requests, and its behaviours |
| `chosen-systems.proposed.json` | What local start would choose, with `automatic: propose` |
| `for-testing/` | With Maven, the component written for testing, unless `automatic: apply` wrote it into the project |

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
| The launch failed with no call refused | Read Spring Boot's diagnosis in the message, and `start.log` |
| Statements the stand-in refused | The application may carry on without them. Each is named with its line of code |

## Each launch begins the same

- Each launch begins on a fresh stand-in database.
- The project's settings files (XML, properties, JSON, YAML and the like, up to a megabyte each) are copied before the
  first launch, and any a launch changed is put back before the next. A page the explorer used may have saved a
  setting, such as the application's language. Build output and `testing/` are left alone.

## Safe by default

- Every call stays refused unless a stand-in takes its place.
- A port on your machine is allowed only if local start opened it, for a stand-in server or a database server. Any other
  port may be a tunnel to production.
- A production Spring profile stops the launch before it reaches anything. List the profiles the agent treats as
  production in `testing/airgap.yaml` (`production_profiles: []` for none).
- The settings file stays in the build folder. Copy it into your project to keep it.
