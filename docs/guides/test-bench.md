# Making the application start on its own

Get an old application running on your machine, with nothing it reaches being real.

- Under the agent, a risky call is blocked: it fails as it would on an unplugged machine. A risky call reaches
  another machine, or changes this one.
- So a launch under the agent stops at the first call to another machine.
- The test bench launches it again and again, with a stand-in for each system it reached, until it is done.
- It is done when the application launches with no call blocked.

![Start 1: the application, started under the agent, reaches the orders database and the rates service; both are blocked, and named in the report](../diagrams/test-bench-the-first-start.svg)

## Quick start

```sh
./gradlew airgapTestBench                      # Gradle
./gradlew :app:airgapTestBench                 # Gradle, one module of several
mvn compile io.github.fiftieshousewife.airgap:airgap-maven-plugin:test-bench            # Maven
mvn -pl app compile io.github.fiftieshousewife.airgap:airgap-maven-plugin:test-bench    # Maven, one module
```

Put the settings in `testing/airgap-test-bench.json` ([schema](../../schema/airgap-test-bench.schema.json)):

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

- With Gradle, the test bench starts the application as `bootRun` would.
- With Maven, it starts the main class: the one annotated `@SpringBootApplication`, or `-Dairgap.mainClass=...`.
  `-Dairgap.java=...` names the `java` to run it with.
- The agent must be on the start task. The test bench fails if `guardJavaExec = false`.
- On JDK 9 or later, the application also gets the `--add-opens` and `--add-exports` options your build gives its own
  JVM: Gradle's `org.gradle.jvmargs` in `gradle.properties`, or Maven's `.mvn/jvm.config`. Without them, a library
  that reads the JDK's classes, such as a JSON writer reading an exception's message, may fail, and an error becomes a
  bare 500.

## How the test bench works

![The test bench. It reads the settings and launches the application under the agent. Each blocked call gets its system's stand-in, and it launches again. An address the settings don't list stops the test bench, unless automatic lets it choose. A ready launch is explored, and the test bench builds schemas and responses. It is done when a launch builds nothing new.](../diagrams/test-bench-loop.svg)

The test bench repeats these steps until it is done:

1. Launch the application under the agent, with the `local` profile active.
2. A call blocked? Write that system's stand-in into
   `build/airgap/test-bench/application-local.properties` (`target/` with Maven). Go back to 1.
3. Not ready, and no call blocked? Stop, and say why.
4. Ready? Make it send its SQL: run your `exercise` program, or explore its pages.
5. Build what the next launch needs: each database's schema, responses for each stand-in server. Built something new?
   Go back to 1.
6. Nothing new: done. The application launches with no call blocked.

## What you see

The console prints airgap's banner, then each launch as it happens, with what happened in it indented below, and
how the test bench ended in a box:

```
       _
  __ _(_)_ __ __ _  __ _ _ __
 / _` | | '__/ _` |/ _` | '_ \
| (_| | | | | (_| | (_| | |_) |
 \__,_|_|_|  \__, |\__,_| .__/
             |___/      |_|      local loop

Starts your application with a stand-in for each system it calls, explores its HTTP endpoints
for the SQL they send, and writes what it finds as schemas and tests you can keep.

-- launch 1 -------------------------------------------------------------
  [x] db.example.invalid:1521 -> stood in: spring.datasource.url
-- launch 2 -------------------------------------------------------------
  [ok] ready, 0 new calls blocked
  explore: 971 operations in the API document
  explore  [##########....................]  33%    214 of   290 routes with a 2xx,  1000 HTTP requests:  2xx   610  3xx     0  4xx   372  5xx    18  none     0     42 new SQL statements
  [+] built a database's schema for: orders-db
-- launch 3 -------------------------------------------------------------
  [ok] ready, 0 new calls blocked

+--------------------------------------------------------------------------------------------------+
| finished: ready, and stayed so, with no call blocked                                             |
+--------------------------------------------------------------------------------------------------+
```

| Row | Means |
|---|---|
| `[x] <address> -> ...` | A call was blocked, and how it was stood in for |
| `[?] <address> -> chose ...` | The test bench chose a stand-in itself. See [Letting the test bench choose](#letting-the-test-bench-choose) |
| `[ok]` / `[!]` | The launch was ready / not ready |
| `[+] built ...` | The test bench built something for the next launch |
| `explore [###...]` | How far the explorer has got, each tenth of the most requests it may send |
| `[+] accepted ...` / `[-] not accepted ...` | What the test bench put into `testing/`. See [Accepting what the test bench built](#accepting-what-the-test-bench-built) |

`"console": "lines"` prints one line for each launch when the test bench ends, instead.

## Settings

| Key | Default | What it does |
|---|---|---|
| `systems` | none | The systems the application reaches, and the stand-in for each |
| `automatic` | `off` | Whether the test bench chooses stand-ins itself: `off`, `propose` or `apply` |
| `arguments` | `--spring.profiles.active=local --server.port=0` | Added to each launch. Keep `local` among the profiles |
| `task` | `bootRun` | Gradle only: the task whose command starts the application |
| `ready_log` | Spring Boot's "Started ... in ... seconds" | A regular expression for the log line that says the application is ready |
| `time_limit` | `180` | Seconds to wait for that line |
| `settle` | `15` | Seconds to keep a ready application running, for work that starts later; the explorer's time counts toward it |
| `max_starts` | `30` | The most launches the test bench tries |
| `exercise` | none | A program to run once a launch is ready: `["sh", "testing/call-pages.sh"]` |
| `explore` | none | Explore the application's pages once a launch is ready (see [Exploring](#exploring)) |
| `local_ports` | none | Ports on this machine a launch may also use: `[6379]` |
| `external_systems_list` | none | Read the systems from a CALM file (FINOS's Common Architecture Language Model) |
| `approach_values` | built in | The value each approach sets for each kind of system |
| `console` | `steps` | `steps`: printed as it goes; `lines`: printed at the end |

Each entry in `systems` holds these keys:

| Key | Default | What it does |
|---|---|---|
| `id` | required | The system's name: letters, digits, `.`, `_` and `-` only, as it names files and an H2 database |
| `addresses` | required | Where the application reaches it: a host, `host:port`, a URL or a JDBC URL |
| `approach` | `not-chosen`: a call to it stops the test bench | How it is stood in for (see [Stand-ins](#stand-ins)) |
| `kind` | from the address | What it is, such as `database` |
| `settings` | the one the report names | The settings that hold its address, which the stand-in is written to |
| `value` | the approach's own | The value that stands in for it, such as `jdbc:h2:mem:orders` |
| `also` | none | Other settings its stand-in needs, such as `{"database": "h2"}` |
| `schema` | none | `h2-in-dialect` only: `infer` to infer the schema from the SQL sent (see [A schema the test bench infers](#a-schema-the-test-bench-infers)) |
| `databases` | none | `local-postgres-server` only: other databases to make in the server |
| `chosen_by` | none | Written by the test bench for a stand-in it chose itself, with why (see [Letting the test bench choose](#letting-the-test-bench-choose)) |

## Stand-ins

Each system has an `approach`: how the test bench stands in for it.

| Approach | For | What the test bench does |
|---|---|---|
| `in-process-server` | A database | Points its setting at an in-memory H2 inside the application |
| `h2-in-dialect` | A database whose URL your code builds, or whose SQL is its own | Sends each JDBC connection to H2 in the database's dialect. Writes no setting |
| `local-postgres-server` | A Postgres database H2 can't stand in for | Starts a real Postgres on your machine |
| `recorded-responses` | An HTTP service | Starts a server on your machine that sends the responses you recorded |
| `signing-keys` | A login server whose tokens the application checks (OAuth2 or OpenID Connect) | Serves a key set of its own on your machine, and signs the explorer's tokens with it |
| `mail-server` | A mail server (SMTP) | Starts a mail server on your machine that takes every message and sends none on |
| `keep-refused` | A call the application works without | Keeps it blocked, and goes on |

### `in-process-server`

```json
{"id": "orders-db", "addresses": ["jdbc:postgresql://db.orders.example.com:5432/orders"],
 "approach": "in-process-server", "settings": ["spring.datasource.url"]}
```

- H2 in memory, in the database's mode (`MODE=PostgreSQL` for `jdbc:postgresql:`).
- For Spring's data source, Hibernate makes the schema from your entities (`ddl-auto=update`).
- `value`, or settings in `also`, choose otherwise.

![Start 2: the test bench has written a stand-in setting for each: an in-memory H2 database inside the application, and a stand-in server on your machine sending the responses you recorded](../diagrams/test-bench-with-stand-ins.svg)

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
- H2 still rejects a statement? Add a rule in `testing/airgap-dialects/<dialect>/`, with a case that proves it.
  The add-a-dialect-rule skill shows how.
- The test bench puts H2 on your class path when the application has none.
- To run without the agent, as a component written for testing does, name airgap's driver in a property, with
  `airgap-h2` as a test dependency. It applies the same rules:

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
| An Oracle block of several calls and nothing else, such as one setting an audit context on each connection | `BEGIN ctx.set_module(?); ctx.set_user(?, ?); END;` |
| Transact-SQL's `EXEC`, for SQL Server and Sybase | `EXEC billing.post @customer_id = ?, @invoice_id = ? OUTPUT` |

A call in any of these forms gets its stub's result whether your code prepares it with `prepareCall` or `prepareStatement`. A block
of several calls runs each call's stub in turn, each given the values set at its own placeholders. It returns no rows,
and it fails if any of its calls has no stub.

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
  is drafted as `in`, typed by its setter (`setInt` as `integer`), and one it didn't set as `out`. Where the call
  failed before your code set anything, each parameter is drafted as `in` with no type, and the report says so: check
  each one. Its one case answers any call with nothing: fill in its cases and keep it in
  `testing/airgap-procedures/<system>/`.
- A stub holds only data, not a class, script or statement to run.
- Stubs don't cover update counts, nor an `EXEC` that keeps the status in a variable (`EXEC @status = p`). Those go
  to H2.

#### A schema the test bench infers

Your project may keep no schema: no Liquibase, no Flyway, no `schema.sql`. Then give the system `"schema": "infer"`.

```mermaid
flowchart LR
  A[launch] --> B[SQL the application sent] --> C[infer tables, columns, types, keys]
  C --> D[check every statement in H2] --> E[launch again with the schema]
  E -->|new tables or columns| B
```

| File, in `build/airgap/test-bench/` | What |
|---|---|
| `schemas/<system id>.sql` | The inferred schema, with a made-up row in each table |
| `schemas/<system id>.changelog.sql` | The same as a Liquibase changelog in formatted SQL |
| `schemas/<system id>.evidence.json` | Every piece of evidence for each column's type, and the type chosen ([schema](../../schema/airgap-schema-evidence.schema.json)) |
| `h2-compatibility.json` | Each statement's verdict: compiles, rejected, skipped by a rule (with why), or stubbed, a call a procedure's stub answers ([schema](../../schema/airgap-h2-compatibility.schema.json)) |

- Each guess says where it came from. Check the ones marked `airgap:`.
- A table already on the stand-in, such as a dialect's own view, is left out.
- Keep the schema: copy it to `testing/airgap-schemas/<system id>.sql` and commit it. A kept schema always wins, and
  the test bench then infers none.
- Keep the changelog as your first migration. Remove the made-up rows' changeset first (context
  `airgap-made-up-rows`).
- Rows your application needs to get anywhere, such as a user its login looks up, go in
  `testing/airgap-schemas/<system id>.rows.sql`, as INSERTs that list their columns.
- Hibernate's mapping files (`*.hbm.xml`) are read first. Their types are stronger evidence than any SQL.
- JPA entities are read too, from your compiled classes, without loading them: `@Table`, `@Column`, `@Id`,
  `@ManyToOne` joins, and the fields of a `@MappedSuperclass`. A name left out is snake case, as Spring Boot names it.
- A sequence the application takes values from (`orders_seq.nextval`, `NEXT VALUE FOR orders_seq`) is made too.
- Limits: a table your code doesn't name isn't found. A column read only from rows is found once the table has a row.

Before the first launch, the test bench says whether your application makes its own schema:

| Sign | Found in |
|---|---|
| Liquibase changelogs | `db/changelog` |
| Flyway migrations | `db/migration` |
| `spring.sql.init.mode=always` | Spring's settings |
| Hibernate making tables | `ddl-auto` or `hibernate.hbm2ddl.auto` of `create`, `create-drop` or `update` |

#### Your own schema, checked

A system on `h2-in-dialect` whose schema the test bench doesn't infer is judged too, once each attempt ends. The run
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
  ledger-db: 212 of 214 statements compile in H2 (h2-compatibility.json)
    rejected: LedgerDao.close:88
```

- A rejected statement needs a dialect rule, or a real database for that system. The test bench leaves the system on H2.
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
- It runs only while the test bench does, and takes connections only from your machine.
- Its binaries are unpacked under the build folder, in `postgres-<system>/bin`. Endpoint protection may block
  programs unpacked there: ask for that folder to be allowed, or use `h2-in-dialect`.
- Postgres needs one shared memory segment. [When a run goes wrong](when-a-run-goes-wrong.md) covers a machine with
  none free.
- A Postgres left running by a test bench run that was killed is stopped by the next one, before it uses that folder.
- Two test bench runs at once for the same system use different folders and logs: `postgres-<system>`, then
  `postgres-<system>-2`.
- The application gets a user of its own, with a random password, which owns its databases and nothing more.
- The test bench writes that user and password beside each address setting: `spring.datasource.url` gets
  `spring.datasource.username` and `spring.datasource.password`. `also` wins.
- A host setting gets just the host, a port setting just the port. List them together, or the test bench won't start: a
  host moved to your machine must not keep production's port.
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

- The test bench starts a server on your machine and points the system's settings at it, keeping the address's path.
- A request you didn't record gets an empty JSON object.
- A launch that fails names each request the server had no response for.

![Start 3: where nothing was recorded, the stand-in server responds with a value built from the class the application reads it into, written for you to review; the start is ready](../diagrams/test-bench-with-a-built-answer.svg)

Often you need to record nothing. After an empty response makes a launch fail, the test bench builds one from the class the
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
- It is written to `build/airgap/test-bench/stand-ins/<system id>.json`. Copy what you want to keep into
  `testing/airgap-stand-ins/`.
- Code that fetches the text itself and then calls Jackson or Gson isn't read.

### `mail-server`

```json
{"id": "mail", "addresses": ["smtp://smtp.example.com:587"], "approach": "mail-server",
 "settings": ["spring.mail.host"]}
```

- The test bench starts a mail server on your machine and points the system's settings at it. A host setting gets its
  host, and the port setting beside it, such as `spring.mail.port`, gets its port.
- It takes every message, with any user and password, and sends none on.
- Each message is kept in `stand-in-mail.jsonl`, codes and keys included. The explorer reads the links in it: a
  link such as `/account/reset/finish?key=Xq81` gives a field named `key` the value `Xq81`, so a create that takes a
  key the application mailed, such as a password reset or an activation, can be made.
- A code in a message's text, such as "Your login token is X7K2Q", is offered to a field the application compares
  with a value it holds, as two-factor login compares the code it sent, when the text holds a word of the field's
  name, as "token" in `otpToken`. A message sent to an SMS gateway's HTTP API
  is read the same way, from the HTTP stand-in's `stand-in-exchanges.jsonl`.
- A login by a mailed code, as two-factor login is, the explorer makes itself: it asks for the code, sends back the
  code from the newest message, and sends the token it gets in each header the application reads. A later denial
  shaped as the ones before the login logs it in again. It writes the login to `explore-login.json`
  ([schema](../../schema/airgap-explore-login.schema.json)), and the generated tests replay it before each test's
  first request, with a mail stand-in of their own. That works today only where the application reads the mail
  server's address from its database. For one a setting points at, as above, the tests are not written yet, and the
  console says so.
- It takes TLS, both ways a client asks for it: STARTTLS on a plain connection, and TLS from the start, as SMTPS
  sends. The stand-in offers STARTTLS only when the application trusts its certificate, through the trust setting
  below or an `ssl.trust` setting in the system's `also`. A client that allows STARTTLS without requiring it would
  otherwise switch to TLS and fail on the certificate. The certificate is made for the run, for `localhost` and
  `127.0.0.1`. The test bench writes the setting that trusts it beside the host setting:

  | Host setting | Trust setting written |
  |---|---|
  | `spring.mail.host` | `spring.mail.properties.mail.smtp.ssl.trust` |
  | `mail.smtp.host` | `mail.smtp.ssl.trust` |
  | `mail.smtps.host` | `mail.smtps.ssl.trust` |

  For a host setting of another form, add the setting your application passes to JavaMail as `mail.smtp.ssl.trust`
  to the system's `also`, with the value `127.0.0.1`.
- The test bench replaces a mail server whose address the application reads from its database, not a setting, when
  that address is on this machine, such as `localhost:3025`. With no `settings`, the stand-in listens at that port.
  If something else holds the port, or it needs rights the run hasn't, as port 25 does, the start fails and says so.
  If the application requires STARTTLS, add `mail.smtp.ssl.trust` with the value `127.0.0.1` to the system's `also`.

  ```json
  {"id": "mail", "addresses": ["localhost:3025"], "approach": "mail-server"}
  ```

### `keep-refused`

```json
{"id": "ehcache-update-check", "addresses": ["www.terracotta.org"], "approach": "keep-refused"}
```

- Its calls stay blocked. The test bench goes on, and names each when it ends.
- An address on this machine stays blocked too, such as a mail server's `localhost:3025`: the test bench puts each
  address in the agent's `never` setting.
- A library's own switch is better, where it has one: `-Dnet.sf.ehcache.skipUpdateCheck=true`.

## Letting the test bench choose

An address the settings don't list stops the test bench, for you to add it. `automatic` lets the test bench choose instead.

| `automatic` | What the test bench does |
|---|---|
| `off` (default) | Stops, and names the call |
| `propose` | Writes its choice to `chosen-systems.proposed.json` in its folder, then stops |
| `apply` | Adds its choice to `testing/airgap-chosen-systems.json`, sets everything up afresh, and starts again |

The test bench chooses by rules. The first rule that matches the call wins.

| The call | The test bench chooses |
|---|---|
| Made by a database's driver (Postgres, MySQL, Oracle, SQL Server) | `h2-in-dialect`, `schema: infer` |
| To a database's usual port (5432, 3306, 1521, 1433) | `h2-in-dialect`, `schema: infer` |
| Made by an HTTP client, its address in a setting | `recorded-responses` |
| Made through JavaMail or Jakarta Mail, its address in a setting or on this machine | `mail-server` |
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
- The test bench doesn't overwrite a system already in the file.
- At most five new attempts.

Add your own rules in `testing/airgap-choosing-rules.json`
([schema](../../schema/airgap-choosing-rules.schema.json)). They come before the test bench's own:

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
| `ready_without: true` | Blocked in a launch that was ready anyway |

## Accepting what the test bench built

With `"automatic": "apply"`, the test bench puts what it built into `testing/` when it is done, so the next run begins
from it.

| Built | Accepted into | When |
|---|---|---|
| An inferred schema | `testing/airgap-schemas/<system id>.sql` | Every statement compiles in H2, and none failed for a missing table, a missing column or a value's type |
| A stand-in server's built responses | `testing/airgap-stand-ins/<system id>.json` | No request to that system got the default empty response |
| The explorer's behaviours | `testing/airgap-behaviours.json` | One more launch replays them, and every one gets the same response as before |

- An accepted file is marked: `-- accepted_by: loop, ...` in a schema, `"accepted_by"` in responses.
- The test bench doesn't write over a file you keep. If yours differs, it names the file it made instead.
- Each decision is a line in `testing/airgap-accepted.jsonl` ([schema](../../schema/airgap-accepted.schema.json)).
- The test bench is done only when a launch builds nothing new, so what it built is stable.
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
- Each of the application's own pages, at its own address, and the links in it.
- A library's page only if it is served, from `static/` or `META-INF/resources/` in its jar, and its links from where
  it is served. A library's other pages, such as a time-zone list or Javadoc, aren't read.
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
- Each operation in the application's API document (see [An API](#an-api)).
- From each page: every form (once for each named button), every link, and every address in its scripts.
- A list's paging fields (`page` and `size`, `offset` and `limit`) on any address that responds with JSON.

The values it tries, in order:

1. Yours, from `values`, by the field's name.
2. For a date's format, such as `dateFormat`, `yyyy-MM-dd`: the format of the dates the explorer sends.
3. The page's own, and values from the application's responses and links.
4. Edge cases: empty, zero, negative, long.

An application whose pages are built in the browser may have no page holding its login form. Give the path the form
is posted to and its fields in `login`, with the fields' values in `values`. The explorer posts the login before any
other request:

```json
"explore": {"base": "http://localhost:8080", "login": {"path": "/api/authentication",
  "fields": ["username", "password"]}, "values": {"username": "admin", "password": "admin"}}
```

The explorer sends a cookie named `XSRF-TOKEN` back in the `X-XSRF-TOKEN` header too, as Spring Security, Angular and
Axios expect, so the application's check against forged requests passes.

A create whose body the explorer can't build from the responses, such as one whose rules fire on a combination of
fields and name none, takes its body from `bodies`, by its method and the end of its path as the API document lists
it. The explorer sends the body as given, and fills only the address's values:

```json
"explore": {"base": "http://localhost:8080", "bodies": {"POST /v1/products": {"name": "Standard",
  "currencyCode": "USD", "charts": [{"rate": 5}]}}}
```

A body that already works is usually in code that calls the application, such as its own API tests.

How long it explores grows with the application:

| Setting | Default | What |
|---|---|---|
| `requests_per_route` | 10 | The most requests, for each route it knows |
| `routes` | every route | The routes to explore alone, such as `GET /v1/loans/{loanId}`, after the creates, which run first in the order of the tables to make the rows the routes need. A run of a few routes takes minutes, so a fix can be tried on the routes it is for |
| `foundation` | false | A foundation run: only creates, updates and reads of one row by an id in the path, three tries each at most, to gather the SQL for the [prerequisite map](../../GLOSSARY.md#prerequisite-map) |
| `chosen_bodies` | false | Each create's first request sends a body chosen before it is sent, from the checks its handler's bytecode makes, in place of the API document's example and markers. A create whose handler the routes file doesn't hold keeps the usual body. Still being built: try it on one route with `routes` |
| `patience_per_route` | 3 | How many more requests a route may get, beyond one for each of its fields, that make no progress |

A route is a page, a form, an endpoint or an API operation. The explorer knows more routes as responses name them, so
the most requests grows as it goes, and the explore bar can go back.

A request makes progress when the response corrects what the explorer sends, such as a field it names as missing, or
when a 2xx comes with SQL the application hadn't sent before. New SQL on an error's path isn't progress. The explorer
runs the creates first, top-level ones then those under an id, each in the order of the tables, and then spends its
requests in this order:

1. A route whose optional fields are being sent in groups, by [coverage chop](../../GLOSSARY.md#coverage-chop).
2. A route with no 2xx yet whose last request made progress, such as a create being corrected.
3. Each route not yet tried.
4. Routes with no 2xx yet.
5. Routes with a 2xx, for more SQL.

A route the creates ran is spent, unless its optional fields are being sent in groups.

A route is spent once it has used its patience, or after 20 requests, whatever they found. It is also spent after 3
bounces, to a start page or to an address the application doesn't serve; after one try, if it has no fields; and once
it destroys and has had a 2xx. A spent route with no 2xx gets its patience again when another route writes a table in
which its queries found no row, once for each table and each newer value it offers. The explorer stops when every route is spent, or
at the most requests.

How it behaves:

| Rule | Why |
|---|---|
| A field like `passwordConfirm` gets its pair's value | So the form is accepted |
| A token against forged requests gets the latest value, or its cookie | So the form is accepted |
| A route with no 2xx that made progress is tried again first | It is the closest to a 2xx |
| A route waits until a page has shown values for its fields | An order's page needs an order's id |
| Routes that delete or remove go last, after the other routes on their path. Routes that delete, lock, disable or create don't get your values | So it doesn't delete, lock out or make again its own user |
| It stops when every route has used its patience, or at the most requests | So a run ends |

It doesn't request:

- An address off the application's host and port.
- An address with `logout`, `exit` or a login's picture check (`captcha`, `validatecode`).
- An address or button with a word you list in `avoid`. Name the page (`change-password`), not a field.

The explorer's own words match whole words in a name: `add` doesn't match `address`. Your `avoid` words match
anywhere in an address.

A request that changes the password of the user the explorer logs in as locks it out: every later request gets a
401. For an application that logs in with Spring Security, set `passwords` to `any` rather than avoid the page:

```json
"explore": {
  "base": "http://localhost:8080",
  "passwords": "any"
}
```

| Where | What `any` does |
|---|---|
| The loop's starts | Spring Security accepts any password for a user the application holds |
| `characterizationTest`, which runs the tests written from the explorer's behaviours | The same, so a test after one that changed the password still signs in |
| Unchanged | An unknown user, a locked or disabled account, and each user's roles and permissions |

The agent does this with its `passwords=any` setting, which skips `DaoAuthenticationProvider`'s password check. The
default, `checked`, leaves it on.

As each level of [POST endpoints](../../GLOSSARY.md#post-endpoint) ends, the console shows a line for each, and a bar
with the [pass](../../GLOSSARY.md#pass) and how many have ended each way. A POST endpoint whose 2xx inserted a row is a
[create](../../GLOSSARY.md#create). A line has how the POST endpoint ended (succeeded, failed or not sent), its
requests, and one of these:

- the table it made a row in;
- for one under an id whose parent made no row, the parent's POST endpoint;
- for one that failed, its last failure. Where the response is JSON, the line has the message of the first error it
  lists.

```
  succeeded POST /loans                              10 requests  loans
  failed    POST /charges                             6 requests  The parameter `chargeTimeType` is mandatory.
  not sent  POST /loans/{loanId}/charges              0 requests  POST /loans
creates  [##################............]  61%  pass 1: 89 of 146 POST endpoints ended: 11 succeeded (11 creates), 78 failed
```

The same is in `explore-results.jsonl` ([schema](../../schema/airgap-explore-results.schema.json)), a line for each
create, with the fields a failure said the application doesn't take. A create that is run again later, to make a fresh
row for a route that updates or deletes one, keeps its first line.

Each request is in `explore.jsonl` ([schema](../../schema/airgap-explore.schema.json)), with the names of the fields it
sent and the values it gave them. For a 4xx or 5xx response, the line keeps the start of its body, which usually says
why: the field the application rejected, for example. For a 2xx response whose body is JSON, it keeps the body, which
holds the id of a row made; a page's HTML is left out. For a 5xx response, the line also keeps the exception the
request met, with its deepest cause, such as the database's own error, and the cause the loop gave it. After each
launch, a line names the routes that didn't get a 2xx response, and those that responded with a server error (5xx),
with why:

| Why a page failed | What to do |
|---|---|
| A statement the stand-in rejected, in the same request | Add a dialect rule, or fix the schema |
| One field changed from its best value | The application's own bug, such as a page size of 0 |
| Every field at its best value | A row is missing, or a field needs a value: give it in `values` |

Each server error also shows the first exception the request met, with its deepest cause and the line of code that
cause came from. The explorer sends each request with an id in an `X-Airgap-Request` header. The agent reads the id
where the request enters the servlet container, and keeps each exception the request meets in `calls-requests.jsonl`:
one a JAX-RS `ExceptionMapper` or Spring MVC turns into a response, or one the container sees thrown. An application
served another way shows the first stack trace it logged during the request instead. Each line of `explore.jsonl`
holds its request's id as `request_id`, and the exception a 4xx or 5xx met as `thrown`.

The explorer sorts each exception into a cause by the rules in
[`server-error-causes.json`](../../airgap-test-bench/api-explorer/src/main/resources/io/github/fiftieshousewife/airgap/testbench/explore/servererrors/server-error-causes.json)
([schema](../../schema/airgap-server-error-causes.schema.json)), the first that matches deciding. The application
should have responded with a 400, and the explorer acts as if it had:

| Cause | What the explorer does |
|---|---|
| A field the application needs and doesn't check for, named in the message | Sends the field every time |
| A value the application doesn't check, held in the message | Sends the value no more |
| A missing row the application doesn't check for | Treats each lookup that found no row as the cause, as after a 404 |
| A value the explorer sent reached the SQL's text | Reports it: the application builds SQL from a request's value |
| A calculation on the rows the application reached divides by zero | Reports it: the request was one to take, so its test expects a 2xx |
| A statement H2 rejected, or a constraint the values break | Reports it |
| Anything else | Reports it as the application's own fault |

The same line lists each field that the API document marks optional and the application requires, as
`document_mismatches`, and the console shows each one:

```
[!] POST /offices: the API document marks parentId optional, and the application rejects a request without it
```

Each one is a fault in the document or in the application. A client written from the document leaves the field out,
and the application rejects its request. Fix whichever is wrong. Each one also gets a generated test expected to
fail (see [The behaviours' tests](#the-behaviours-tests)). The explorer leaves out an operation whose body the
settings' `bodies` holds, as that body isn't the document's.

### `signing-keys`

An application that checks the tokens sent to it reads the login server's public keys, its key set (a JWKS, JSON Web
Key Set), from an address in its settings. Spring Security reads
`spring.security.oauth2.resourceserver.jwt.jwk-set-uri`.

```json
{"id": "login-keys", "addresses": ["http://localhost:9090/.well-known/jwks.json"], "approach": "signing-keys",
 "settings": ["spring.security.oauth2.resourceserver.jwt.jwk-set-uri"]}
```

- The test bench makes an RSA key pair and keeps it in its folder, so each launch of one run serves the same key.
- It starts a server on your machine that serves the public key as a [key set](../../GLOSSARY.md#key-set), at the path of the system's address,
  and points the settings at it.
- The explorer sends `Authorization: Bearer <token>` with every request: a token signed with the private key,
  holding the claims in the explore settings' `token_claims`, such as the roles the application checks:

```json
"explore": {"base": "http://localhost:8080", "token_claims": {"authorities": ["ROLE_ORDERS_READ"],
                                                              "scope": ["read", "write"]}}
```

- A token holds the subject `airgap` and lasts a day, unless `token_claims` sets `sub` or `exp`.
- Your own `Authorization` header, in `headers`, replaces the token.

### An API

An application with an OpenAPI 3 or Swagger 2 document in JSON has each operation it describes called.

```json
"explore": {"base": "http://localhost:8080", "start": ["/actuator/health"],
            "headers": {"Authorization": "Basic <the kept user's>", "X-Tenant": "default"}}
```

Where the explorer finds the document, first found wins:

| Where | Example |
|---|---|
| `openapi` in the explore settings: an address on the application, or a file in the project | `"openapi": "/api/openapi.json"` or `"openapi": "docs/api.json"` |
| A JSON file on the class path that is one: in `static/`, `public/` or `META-INF/resources/`, or named for one | `static/api.json`, `openapi.json` |
| An address the application serves one at, below `base` | `/v3/api-docs`, `/openapi.json`, `/swagger.json`, `/v2/api-docs`, `/api-docs` |

How it calls each operation:

| Part | What it sends |
|---|---|
| Address | The document's first server that is a path (`/shop/api`), or its `basePath`. A server on another host isn't used |
| Path's values (`{clientId}`) | Once its marker probe shows the column it is looked up by, the values that column holds (see values in rows). After those, and until then, values the application responded with earlier, by name: `clientId`, or `id`. The operation waits until it has one, so a client is fetched once one is created |
| Query and headers | Those the document requires, each time; any other in its own turn |
| Body | JSON, or a form, built from the schema: each property the schema requires or gives an example for, each time; any other in its own turn. A file's upload is sent with no body |
| Your `headers` | On every request. Like your `values`, they stay out of every log and behaviour |
| Unique value markers | Each parameter's second value is its unique value marker, made for its type: a large prime, a day of its own, an email address or a short distinct text. The try that changes that parameter alone is a marker probe, so the SQL shows which column it reaches. An optional parameter's own turn, and a path part's, sends its unique value marker first |
| Values in rows | The explorer keeps the last 16 values each column of a named table held: each value the application read and each key the stand-in generated. A parameter whose marker probe reached a lookup (`=` or `in`), or a foreign key's column, is sent, after any value in your settings, the values that column holds, or the column the key refers to, newest first, so it names a row that exists. A path part looked up by a column, and not in your settings, waits until a row holds a value |
| Text columns' sizes | Once a parameter's value reaches a text column, every value sent to it is cut to the fewest characters such a column holds, read from the stand-in's schema, so `VARCHAR(4)` gets `PBSV`, not `Passbook`. A value reaches a column when its marker does, or when a value of three characters or more holding a letter, such as the document's example, is bound there unchanged |
| How dates are written | A date goes in the pattern an error quoted for the field, such as `dd MMMM yyyy`; else in the format the application first took with a 2xx; else as the document writes it. Once a 400 rejects a field's date, the next common format is tried. A request holding a date pattern among its values has every date written in it. A date with a time is sent as it is |

- A route with no 2xx whose value reached a query that found no row, in a table no row of which has been seen
  in the run, waits: other routes go first, and its tries are kept for once a create makes the row. With no
  other route left, it goes anyway. A route whose last try made a correction doesn't wait: its next try may leave
  that value out, and the query may be a create checking that its own table holds no row with that value yet, as a
  check that an external id is unused does.
- A DELETE goes last, as other routes that delete do: after every route is tried, and after every other route on its
  path has a 2xx or has used its tries, so a row the explorer made is read and updated before it is deleted.
- A DELETE names only a row the explorer made, newest first. After a 2xx, that row is offered to no route again. After
  a 4xx, as for a row another refers to, the DELETE names the next row made, and other routes still get the row.

What a request's SQL changes, from then on, after the application responds with 404, or with 400 or 403 naming no
field. A lookup that found no row may be the good outcome, as a check that an email isn't taken is, so after a 400
naming another field the explorer leaves it be. The stand-in's driver records the SQL the same way for every
application:

| The SQL shows | The explorer then |
|---|---|
| A lookup by the column a field is mapped to found no row for the value sent | Stops sending that value for that field, and sends the field only in its own turn |
| An insert or update failed because the value sent in a foreign key's column names no row, whatever the response | Stops sending that value for that field, and sends it the values the column the key refers to holds, so it names a row that exists |
| An insert generated a key, and the response holds it | Keeps it as the id the request made, under any key the response holds it in |

The explorer reads the field an error is about in these formats:

| Format | Where the field is |
|---|---|
| Spring's errors, and other bodies with a field's name under a key | `field`, `parameterName`, `property`, `name` and similar keys; a path such as `create.order.title` by its last part |
| Quarkus and RESTEasy's bean validation reports | `field` or `path`, by its last part |
| ASP.NET Core's `ValidationProblemDetails` | The keys of `errors`, in any case |
| Problem details, RFC 7807 and RFC 9457 | `invalid-params[].name`; `errors[].pointer`, such as `#/profile/color` |
| JSON:API | `errors[].source.pointer` or `source.parameter` |
| A message saying a field isn't taken or a value isn't valid, with no key for the field | The field in quotes, as Jackson's `Unrecognized field "legacyFee"` has it |

What a rejection changes, from then on. The explorer reads a response's wording for a missing row only when the SQL
shows no lookup that found no row, such as for a call the application makes to another service.

| The application responds | Example | The explorer then |
|---|---|---|
| 400 naming a field the request left out, or a path to it as bean validation names one (`create.request.name`) | `The parameter name is mandatory` | Sends that field every time |
| 400 or 403 naming a field it doesn't take, or not with the others, by name or in words (`Delivery Date` for `deliveryDate`) | `The parameter fullName cannot also be provided` | Sends that field only in its own turn |
| 400, 403 or 404 naming a value it can't read | `quantity has value: true which is invalid` | Stops sending that value for that field |
| 400, 403 or 404 that lists or bounds the values a field takes | `must be one of [ 1, 2 ]`, `must be greater than 0`, or the accepted values among the error's arguments | Tries those values first: `1` and `2`, or `1` |
| 404 for an id that isn't in the table, when the SQL shows no lookup that found no row | `Store with identifier 1 does not exist` | Stops sending that id for the field named for the row's kind, and sends that field only in its own turn; with no such field, sends each field holding that id only in its own turn |
| 415 to an operation the document lists no body for | `Unsupported Media Type` | Sends it a JSON object holding the values of the fields a 400 named, `{}` at first |
| 400 or 5xx to an operation the document lists a single value as the body of, such as `type: string` | `Expected BEGIN_OBJECT but was STRING`, or an empty 500 | Sends it a JSON object in place of the value, as for a 415 |
| 400 that changes none of the above, to a route with no 2xx | `Validation errors exist`, about a field it wasn't sent | Finds the optional field it needs by [binary chop](../../GLOSSARY.md#binary-chop): sends half the optional fields it left out, keeps the half that changes the response, and halves that again. The field found is sent every time |
| The first 2xx | | Sends every optional field no try sent by [coverage chop](../../GLOSSARY.md#coverage-chop), so each one's column is mapped: a 2xx covers them all, a 400 naming fields drops them, and a 400 naming none halves the group. A field is kept as rejected only once the body with nothing added gets a 2xx again, and not for a 5xx or a broken unique key |
| 404 whose request ran no SQL and met no exception | The framework's own 404: the application has no handler at the address, as for a route the document lists but this configuration doesn't serve. An application's own "not found" throws an exception, which the agent records | Counts it as not reached, as a request sent back to the login is, and stops after three |
| 400 naming an object or array as missing | `The parameter allocation is mandatory`, for an array of objects | Sends every field inside it from then on, so the array holds an item |
| 2xx to a POST under a parent, such as `/loans/11/charges` | The id made belongs to loan 11 | Sends that id with loan 11 in later paths, such as `/loans/11/charges/7`, and stops offering it once loan 11 is deleted. A delete waits until each route on or under its path has a 2xx or has used its tries |
| 400 or 403 to a value the API document allows | The document lists `command=pay` and `command=waive`, and `pay` gets a 403 | Tries the next value the schema's `enum` or the operation's description lists |

- Behaviours keep the operation's address with its braces, `/api/clients/{clientId}`, and the values sent, so a
  replay sends each as the document says.
- A request the same as one already sent, with no request having written since, isn't sent again: the explorer
  counts it as a try with the earlier response. A 408, 429 or 5xx response can change with no write, so that request
  is sent again. A 401 or 403 is sent again until the same request has had the same response twice.
- PATCH isn't sent: the JDK's HTTP client the explorer uses can't send it, so the request gets status 0.

### Behaviours

Each launch's requests are kept as behaviours in `behaviours.json` ([schema](../../schema/airgap-behaviours.schema.json)):
what was sent, the status, where it ended, and the new SQL it made the application send.

- A date within a month of the day is kept relative: `{today+1}`. A replay next week still sends "tomorrow".
- Approve them: copy the file to `testing/airgap-behaviours.json` and commit it.
- From then on, each launch replays them in order instead of exploring. `explore.jsonl` ends with how many responded as
  approved, and how each other differed: status, page, or SQL.
- To explore again, remove the file.

### The component written for testing

When the test bench finishes on a Spring Boot application, it writes the application with its stand-ins, and the explorer's
behaviours as tests of it. With Gradle, they are generated into `build/generated/airgap/characterization-tests/`, which
the airgap plugin compiles and runs as a source set of its own, `characterizationTests`:

| File, under `build/generated/airgap/characterization-tests/` | What |
|---|---|
| `java/<package>/<Application>ForTesting.java` | Starts the application with each stand-in. `running()` starts it once for the whole run; `reset()` puts each H2 database back to the rows it had once started, and returns the address; `main` runs it from an IDE |
| `resources/airgap-for-testing.properties` | A setting for each database it stands in for |
| `resources/airgap/<system id>/stubs.txt` | The database's procedure stubs, from `testing/airgap-procedures/<system id>/`, which airgap's driver reads from the class path |
| `java/<package>/AirgapChangelogs.java` | Runs each database's changelog with Liquibase, before the application starts |
| `resources/airgap/<system id>/changelog.sql` | The database's schema as a Liquibase changelog: the schema you keep, or the one the test bench inferred. A later run appends what it has found since as new changesets, and leaves each one already written unchanged, since Liquibase rejects a changeset that changed once it has run. The rows the test bench made up for the explorer are its seed rows, a changeset for each table in the context `airgap-seed`, so each test meets the rows the explorer met. To seed your own way, run the tests with `-Dairgap.seed-rows=false` |
| `java/<package>/behaviours/<group>/<Operation>Test.java` | The behaviours as RestAssured tests: a class for each operation, named for it, in a package for its group, the API document's tag or the path's first word, such as `behaviours/orders/PlaceAnOrderTest` or `behaviours/owners/GetOwnersTest`; a class that would pass 150 lines goes on in `PlaceAnOrderContinuedTest`. A large group's package may hold more than twenty classes: if your build limits that, leave these tests out of the limit |
| `java/<package>/behaviours/Requests.java`, `Ended.java` | What the tests send with, and how a request ended, which each test checks |
| `java/<package>/AirgapRunning.java`, `AirgapStarted.java` | The started application and its reset; and the initializer that keeps the context the application's own `main` starts |
| `resources/META-INF/spring.factories` | Names `AirgapStarted`, so Spring Boot calls it as the application starts, on the thread that starts it, even when the application delivers its events on threads of its own |
| `java/<package>/behaviours/Given.java` | Reads the explore settings when the tests run, for the headers sent with every request and the values you set. It makes each `{given.<name>}` and `{today+n}` in a request: a value from the system property `airgap.value.<name>`, else the settings; and a date on the day the test runs |
| `java/<package>/behaviours/Setup.java` | Starts the application, checks each table against the explorer's start before the first class, sends a class's sign-in from `setup.json` and checks the application took it; and puts the databases back after the class |
| `java/<package>/behaviours/StartingDataTest.java` | One test run for each table: that it started with the rows it held as the explorer started |
| `resources/<package>/behaviours/setup.json` | The sign-in, as the explorer sent it, with its place in the order the explorer sent its requests; and each table's state at the explorer's start. `Setup` reads both |
| `resources/airgap/data/<database>/<table>.csv` | Every version of a table's rows the explorer met, each once, numbered in the column `AIRGAP_ROW`. A test loads the versions a request the explorer sent met before it sends that request |
| `dependencies.txt` | What the tests need beyond what the plugin adds, such as RestAssured |

```sh
./gradlew characterizationTest               # run them, under the agent
./gradlew airgapAdoptCharacterizationTests   # copy them into src/characterization-tests, to commit
```

- `characterizationTests` builds on your application's classes and their dependencies, not your tests' dependencies,
  so its JUnit can't clash with the one your own tests use.
- `characterizationTest` runs the tests under the agent, which blocks anything they reach that isn't stood in for. The
  tests read the values the explorer was given, such as a login's password, from `testing/airgap-test-bench.json`, so
  the agent lets them read that file even before it is committed.
- The tests start the whole application in their JVM, so `characterizationTest` takes the heap and JVM arguments of your
  `test` task, such as `maxHeapSize = '2g'`, unless you give `characterizationTest` its own.
- What the application writes to the console goes to `build/airgap/application-output.log` (`target/` with Maven),
  so each test's results hold only that test's output: an application that logs a stack trace for each request it
  rejects would otherwise fill every test class's results with it. The console names that file once, before the
  application starts. `-Dairgap.applicationOutput=console` leaves the output on the console, and so does running
  `<Application>ForTesting`'s `main` from an IDE.
- `characterizationTest` always has RestAssured, at a version your build's Groovy and Java can run.
- To adopt the tests is to commit them and stop generating them: `airgapAdoptCharacterizationTests` copies them into
  `src/characterization-tests/`, without writing over a file there, and from then on the source set reads them from
  there and the test bench writes only their fixtures (see
  [Files you keep, once the tests are adopted](#files-you-keep-once-the-tests-are-adopted)).
- With Maven, the test bench writes them into `src/test` instead, with `automatic: apply`, and adds what they need to
  `pom.xml`, each line marked `airgap: added by the test bench`. Without `automatic: apply`, they go in `for-testing/`
  in its folder, with `pom.xml.proposed`. It doesn't write over a file you have: a different one goes beside it, ending
  `.proposed`.
- The stand-ins are passed to Spring as command-line arguments, so they win over every settings file and profile.
- A database H2 stands in for in its dialect gets airgap's driver, `jdbc:airgap:<dialect>:<system>`, with the schema
  in `testing/airgap-schemas/`. A database whose address the application builds in code, from a host setting, gets a
  host that doesn't resolve, `<system>.airgap.invalid`, and the agent sends each connection to it to H2 in the
  database's dialect.
- A database H2 stands in for inside the application keeps the H2 address the test bench gave it.
- The console lists each system the class can't stand in for yet: one kept blocked, one whose address no setting
  holds, and other approaches. Unless each of those is kept blocked, no tests are written, since the application
  under test would reach the system; the console says which systems it would reach.
- Run without the agent, the class prints one line saying the run isn't guarded. From an IDE, add
  `-javaagent:path/to/airgap-agent.jar` to guard it.

#### Files you keep, once the tests are adopted

Once the tests are adopted, the files you keep for each system live with them, as fixtures under `airgap/<system id>/`
in their resources: `src/characterization-tests/resources/` with Gradle, `src/test/resources/` with Maven. The tests
read them from the class path, and the test bench reads them from there too. Before then, keep them under `testing/`.

| Before the tests are adopted | Once they are |
|---|---|
| `testing/airgap-schemas/<system id>.sql` | `airgap/<system id>/changelog.sql`, starting with the changeset `airgap:schema-kept-by-a-person`. To change the schema, append a changeset |
| `testing/airgap-schemas/<system id>.rows.sql` | `airgap/<system id>/rows.sql` |
| `testing/airgap-procedures/<system id>/<procedure>.json` | `airgap/<system id>/procedures/<procedure>.json`, from which the test bench writes `stubs.txt` beside them on each run |
| `testing/airgap-stand-ins/<system id>.json` | `airgap/<system id>/answers.json` |

- On each run once the tests are adopted, the test bench moves each file still under `testing/` into its fixture, with a
  `[~]` row for each. It deletes a file the fixture already holds, and leaves one that differs from it, with a `[!]`
  row: it reads the fixture, so merge what you need into it and delete the old file.
- A file it builds and you accept, such as a stand-in server's responses, goes into its fixture. An inferred schema is
  its changelog already, appended to as the test bench finds more, so it isn't accepted again.
- `testing/` keeps the settings, the baseline, the behaviours and `testing/airgap-dialects/`, for a dialect's rules.

### The behaviours' tests

Each test sends one behaviour's request again with RestAssured, exactly as the explorer sent it, and checks its
status, where it ended, and the rows it wrote. Before it sends the request, it loads the data the explorer's request
met in each table it read. Each class starts from the application's reference data, the rows it has once started,
from its migrations, its own start and the seed rows, and puts the databases back to it after.

Each test ends in one of three ways:

| JUnit shows | It means | What to do |
|---|---|---|
| Passed | The application responded as the explorer recorded, and wrote the same rows | Nothing |
| Aborted, tagged `document-mismatch` | The API document marks a field optional that the application requires, lists a field the application rejects, alone or beside another, or gives a field as mandatory in an operation's description that the application doesn't read. The reason names each field, and quotes the application's message for a rejected one | Fix the document or the application. The test then fails, saying to take `@ExpectedToFail` off |
| Aborted, tagged `server-error` | A request the explorer sent got a server error that the application caused, not a stand-in. The reason holds the exception, where it was thrown, and its cause | Fix the application to respond with a 4xx. The test then fails, saying to take `@ExpectedToFail` off |
| Failed | The application now responds or writes otherwise than the explorer recorded, or a mismatch was fixed | Read the message: it names the request, and how the response or the rows differ |

A test that passes shows the application still behaves as recorded. It doesn't check a response against the API
document's schemas.

```java
@BeforeAll
static void setUp() {
    // Sends POST /api/v1/authentication
    requests = Setup.setUp(3);
}

@AfterAll
static void tearDown() {
    Setup.tearDown();
}

@Test
@Order(2)
@DisplayName("GET /api/v1/clients/12: 200 OK")
void retrievesAClient() {
    assertAll(requests
            .meeting("bank/clients@1-11,14", "bank/offices@1-2")
            .send("GET /api/v1/clients/12")
            .respondedWith(200, "/api/v1/clients/12"));
}
```

- `setUp` signs in: it sends the first POST the application took that sends a value the explore settings give, such
  as a password, and whose response set a cookie, unless each test's own request sends one. A comment names it. An
  application signed in to by a header the explore settings hold, such as `Authorization`, has no sign-in. It must be taken, a 2xx or a redirect
  followed to one, or the class fails saying what the application responded.
- `meeting` loads each table's rows, as the explorer's request met them, in place of the rows the table holds:
  `bank/clients@1-11,14` is the versions numbered 1 to 11 and 14 in `airgap/data/bank/clients.csv`. Each identity
  column then starts after the highest id loaded. A table the request read at its reference data isn't
  named, and a test that met only reference data loads nothing.
- A test sends the ids the explorer sent, such as client 12, since the data it loads holds the rows they name.
- The tests run in the order the explorer sent them.
- `tearDown` puts back only the tables that changed since the application started, and only if a statement may have
  changed one: anything but a plain read, such as an insert, an update, DDL, a procedure's call or a sequence's next
  value. After a class that only read, it does nothing.
- How the data is kept: while the explorer runs, the stand-in keeps a table's state the first time a statement names it
  after a write, before that statement runs, so a request's first state for a table holds the rows it met. Each
  version of a row is kept once, so a table that only grows, such as a log of commands, costs a few bytes a state.
  The versions are in `calls-data/<database>/<table>/`, and each state is a line of `calls-data.jsonl`.
- A table the explorer writes with SQL, to make a row a create needs or set a value a check needs, gets its state
  written out by the explorer itself, as a line of `calls-data.jsonl` marked `"by": "explorer"`. The stand-in writes out only the
  tables the application's statements write, so without it a test of a request that read those rows would start
  without them.

#### Whether the tests start from the explorer's data

A test that met a table no request wrote loads nothing for it: it relies on the application making the same rows
when it starts under test as it did when the explorer ran. `StartingDataTest` checks that, one test run for each
table `setup.json` holds:

```java
@ParameterizedTest(name = "{0} starts as the explorer met it")
@MethodSource("tables")
void startsAsTheExplorerMetIt(final String table) {
    assertEquals("", Setup.startedAs(table));
}
```

A run of it shows as `bank/m_currency starts as the explorer met it`.

- The stand-in keeps every table's rows as the explorer starts, in `calls-data-start.jsonl`, and `setup.json` holds
  them.
- The first class to set up checks every table against them, before any test runs, and `startedAs` says how a table
  differed: `2 rows the explorer didn't meet, 1 row it met missing`, and the one column that makes them differ, if
  one does: `, differing in "updated"`.
- A behaviour's test that fails while a starting-data test fails may be failing from the data, not the application.
- After the explorer, the test bench starts the application once more, alone, with the database settings its tests use, as Spring Boot arguments, and
  compares each table with the explorer's start. A column that differs, such as the time a job last ran, or a database
  host the application stores and the tests point at the stand-in, is set afresh at each start: the check leaves it
  out. A table holding another number of rows isn't checked. Both are in `calls-tables.json`, and the second
  start's files in `second-start/`.

What else a test loads, beyond the tables its statements named:

| The database checked | So the test also |
|---|---|
| A row referring to one a request deleted or changed, through a foreign key | Loads the tables a foreign key ties to each table its request wrote |
| Rows another connection hadn't committed yet | Keeps a table written in a transaction as other connections saw it, until it commits or rolls back |
| A table the application made while the explorer ran | Replays the changes to the schema its request met, `calls-data/<database>/~schema/<number>.sql`, before its rows |

The test bench also classes each table by what the explorer's run did to it, in `calls-tables.json`:

| Class | Rows at the start | Written by a request |
|---|---|---|
| Reference | Yes | No |
| Configuration | Yes | Yes |
| Transactional | No | Yes |
| Empty | No | No |

The rows at the start come from what the loop loads before the application starts, its schema's changelog and seed
rows, and from what the application makes as it starts, its migrations among them. Both happen again under test, so the
changelog leaves them out (see
[Each table is classed by what the explorer's run did to it](../decisions/0094-each-table-is-classed-by-what-the-explorers-run-did-to-it-and-the-generated-tests-check-they-start-from-the-data-the-explorer-started-from.md)).

- The request is the method and address, then for a body its type and the body itself, JSON or a form.
- A header an operation sends, such as `Accept`, comes first, as `.header("Accept", "text/csv")`. The explore
  settings' `headers`, such as a login or a tenant's name, go with every request, read from the settings when the
  tests run, not written in a test.

- The application starts once for the run, the first time a test calls `running()`.
- A test's class names its operation, and its method how it went: `placesTheOrder` for a success,
  `isRejectedWithoutName` for a 400 that named a field, `isNotFound`, `failsWithAServerError`. Two alike are told
  apart by what they send, not by a number.
- A success whose operation has no name is named from its method and path: `GET /owners/1/pets/new` is
  `showsTheFormForANewPet`, a POST to it `addsAPet`, `GET /owners/1/edit` `showsTheFormToEditTheOwner`, and any other
  path its words, such as `getsOwners` or `postsToLogin`.
- A check that fails names the request, and shows the start of what the application responded.
- Its display name says in words what the request does and how it went, such as `creating a client succeeds`; its
  order in the class is the order the explorer sent them.
- Every class holds one lock, `airgap-application`, so JUnit runs one at a time, even when your build runs tests
  in parallel.
- Cookies, such as a login's session, carry from one test to the next in a class.
- A login by a mailed code the explorer made, each test makes again before its first request, through the generated
  `MailedLogin` and the mail stand-in the component written for testing starts. A test's reset ends the login, so
  the next test logs in afresh. A test of the login's own requests sends a new code and its own token, not the ones
  the explorer used, which were spent or ended with its run.
- A behaviour that got a server error gets no test. The explore summary's `server_errors` lists it, with why.
- A test of a request that inserted, updated or deleted rows then checks each table it wrote holds the rows it held
  after the explorer's request, with `assertTablesHold("<database>/<table>@<rows>;~made")`. `~made` leaves out each
  primary key, foreign key, date and time, since a sequence or the clock makes them afresh in each run. A table of
  keys alone is checked by its number of rows. A failure says how many rows differ each way. A table that no later
  request read is left unchecked.
- A field the API document marks optional that the application requires gets a test in a class of its own beside its
  operation's, such as `CreateAnOfficeDocumentMismatchTest`, tagged `document-mismatch`. It sends the operation's
  first success without the field, expects that success, and is marked `@ExpectedToFail` with why. JUnit counts it
  aborted while it fails. Once the application accepts the body, it fails, saying to take the annotation off. To
  make a mismatch fail the build, take the annotation off yourself. An operation the explorer met only with a server
  error has no success to send, so it gets no such test.
- A field an operation's description gives as mandatory, such as "Mandatory fields: entities", that its schema
  doesn't list and the application doesn't read gets a test in the same class. It sends the first success again,
  which lacked the field, expects a 4xx, and is marked `@ExpectedToFail`. The explorer counts a field unread when the
  class the body is read into holds it and no class in the package above that class's reads it or calls its getter.
- A server error the application caused, such as a division by zero or a value it doesn't check, gets a test in a
  class of its own beside its subject's, such as `SearchServerErrorTest`, tagged `server-error`. It sends the
  request again, expects any 4xx, or any 2xx where a calculation on the rows divided by zero, and is marked
  `@ExpectedToFail` with the exception and its cause. Once a create is made, the explorer sends it once more with
  only its required fields, a request the document allows, so a fault behind the optional fields is found too; its
  status is `required_only` in `explore-results.jsonl`. A server error a
  stand-in caused, such as a statement H2 rejected, gets none, and nor does one whose request read a table the
  explorer made rows in with SQL: such a row may be one the application itself couldn't make.
- A value set in the explore settings, such as a password, is written `{given.<field>}`, and comes from
  `-Dairgap.value.<field>`, else from the settings. It isn't written in a test.
- A date kept relative to today is made on the day the test runs.
- A token against forged requests is sent as it was recorded, so a test of a form that checks one may fail.

## Files the test bench writes

All in `build/airgap/test-bench/` (`target/airgap/test-bench/` with Maven). They start afresh each run.

| File | What |
|---|---|
| `application-local.properties` | The stand-in settings |
| `calls.jsonl` | The agent's report of each call ([schema](../../schema/airgap-report.schema.json)) |
| `calls-sql.jsonl` | Each SQL statement's shape, its line of code, and what was rejected ([schema](../../schema/airgap-sql.schema.json)) |
| `start.log` | Each launch's whole output |
| `stand-in-exchanges.jsonl` | Every request a stand-in server got, and its response ([schema](../../schema/airgap-stand-in-exchanges.schema.json)) |
| `stand-in-mail.jsonl` | Every message a mail stand-in took: sender, recipients, subject and the message itself ([schema](../../schema/airgap-stand-in-mail.schema.json)) |
| `files-written.txt` | The files in your project that the loop's starts wrote, such as a cache's lock. The next start reads them as usual, and the loop says how many there are. Delete it and they are blocked again |
| `schemas/`, `h2-compatibility.json` | Inferred schemas, and each statement's verdict |
| `calls-routes.jsonl` | Each route the application registered, as the agent read it ([schema](../../schema/airgap-routes.schema.json)) |
| `calls-requests.jsonl` | Each exception an explorer's request met, by the request's id ([schema](../../schema/airgap-requests.schema.json)) |
| `calls-comparison-places.jsonl` | Each comparison and each method in the application's own classes, for the packages its settings list, written once as each class loads ([schema](../../schema/airgap-comparison-places.schema.json)) |
| `calls-comparisons/<id>.jsonl` | Each comparison the application's own code made in an explorer's request, a file for each request named by its id, which appears once the request ends: the comparison, and the method and call that led to it, by their numbers in the table, and its outcome ([schema](../../schema/airgap-comparisons.schema.json)) |
| `calls-h2-servers.jsonl` | For each database standing in, the URL of the H2 server the explorer reads and makes rows through. The server accepts connections only from this machine, and only with the key made for the run ([schema](../../schema/airgap-h2-servers.schema.json)) |
| `explore.jsonl`, `behaviours.json` | The explorer's requests, and its behaviours |
| `explore-results.jsonl` | How each create the explorer ran first ended |
| `explore-login.json` | A login by a mailed code the explorer made, for the generated tests to replay ([schema](../../schema/airgap-explore-login.schema.json)) |
| `api-document.json` | The API document the explorer read its operations from |
| `endpoint-sql-mapping.json` | For each endpoint, the columns each parameter's value reached, the tables its requests wrote, and the lookups that found no row ([schema](../../schema/airgap-endpoint-sql-mapping.schema.json)) |
| `calls-data/`, `calls-data.jsonl` | Each version of each table's rows the explorer's requests met, as CSV, and a line for each state of a table they met, naming its versions, while the explorer ran, those of a table the explorer wrote with SQL marked `"by": "explorer"`. They hold the stand-in's rows: seed rows and what the explorer made |
| `calls-data-start.jsonl` | Each table's state as the explorer started, its versions in `calls-data/` |
| `calls-tables.json` | Each table's class, the rows it held at the start, how many of the explorer's requests read and wrote it, and the columns a second start set afresh ([schema](../../schema/airgap-tables.schema.json)) |
| `second-start/` | The second start's report, start log and tables, kept to compare with the explorer's start |
| `running.json` | While a start is kept running: where the application serves, the login headers, and its SQL record ([schema](../../schema/airgap-running.schema.json)) |
| `chosen-systems.proposed.json` | What the test bench would choose, with `automatic: propose` |
| `for-testing/` | With Maven, the component written for testing, unless `automatic: apply` wrote it into the project |

`calls-sql.jsonl` holds, from a test bench run only, the values the application bound to its statements and read from
their results on the stand-in, so the explorer can find which parameter reached which column. It holds every value,
passwords and keys too, since a test bench run's stand-ins hold only test data.

> **Warning:** in a test bench run, the SQL record holds the values bound and read. On a copy of real data, it holds real
> data, passwords included. Your tests can write it too, with `sql: record` in
`testing/airgap.yaml`: a test run's record holds only the values your tests used.

## Keeping the application running

To send the application requests yourself, on the same stand-ins the loop uses, keep it running:

```
./gradlew airgapTestBench -Pairgap.keepRunning
mvn io.github.fiftieshousewife:airgap-maven-plugin:test-bench -Dairgap.keepRunning=true
```

- The loop starts the application as it always does: under the agent, with each stand-in, each database redirected
  to H2 in its dialect, and a login server's signing keys stood in for where the settings say so.
- Once the application is ready, the loop writes `running.json` in its folder
  ([schema](../../schema/airgap-running.schema.json)) and waits. Nothing else runs: no exercise, no explorer, no
  second start, and no files accepted or written for testing.

`running.json` holds:

| Field | What |
|---|---|
| `base` | The address the application serves at, from the explore settings |
| `headers` | The headers that log a request in, such as a token signed with the loop's own key |
| `user` | The user that token is for, where the loop signs it. If the application looks the user up in its own tables, the explorer adds a row for them |
| `record` | The SQL record of this start. `calls-h2-servers.jsonl` beside it holds each stand-in database's H2 server, to read its rows |
| `report` | The agent's report of this start |

```
curl -H "Authorization: $(jq -r '.headers.Authorization' build/airgap/test-bench/running.json)" \
    "$(jq -r .base build/airgap/test-bench/running.json)api/clients"
```

Delete `running.json` to stop the application; stopping the build stops it too. Run the loop without the option at
least once first: a start kept running stands in for what earlier runs found, and stops for a person as any start
does if the application reaches something new.

### Measuring the creates

To see how many of the API document's creates make a row, without the rest of the explorer:

```
./gradlew airgapTestBench -Pairgap.createsOnly
mvn io.github.fiftieshousewife:airgap-maven-plugin:test-bench -Dairgap.createsOnly=true
```

- The loop starts the application as for `keepRunning`, then runs only the creates: each in the order of the tables,
  top-level ones first, then those under an id on the rows their parents made.
- Each POST endpoint's line shows in the console as it ends: succeeded, and in which table, or failed, and why.
- `explore-results.jsonl` in the loop's folder ([schema](../../schema/airgap-explore-results.schema.json)) holds a line
  for each POST endpoint, with its requests.
- `explore.jsonl` holds each try: the request, the status, the response and, for a server error, the exception.
- When an earlier run wrote `explore-results.jsonl`, the console then compares the two: how many POST endpoints
  succeeded in each run, from how many requests, and each whose ending changed, such as
  `succeeded -> failed  POST /taxes/component`.
- `value-mismatches.jsonl` ([schema](../../schema/airgap-value-mismatches.schema.json)) lists the rework the explorer's
  value source needs, and the console shows the commonest:

  | Line | What it shows | What to do |
  |---|---|---|
  | `broken` | A value a try sent broke a rule its create's model held | Fix how the value was chosen |
  | `unexplained` | A create ended failed, its last try meeting every rule | Find the rule the model lacks, by replaying the try |
- The application is then kept running, with `running.json` written, so you can send a create's try again by hand.

## When it stops

| It says | What to do |
|---|---|
| This address isn't in the settings | Add a system, or set `automatic` |
| The stand-in for a system isn't chosen | Give it an `approach` |
| The report shows the address without a setting | The address is built in code. Use `h2-in-dialect`, or a stand-in bean |
| A stand-in didn't take | Name the setting the application reads (`spring.datasource.url`), not an environment variable inside it (`${POSTGRES_URL:...}`) |
| It connected to a port on this machine | Close what is listening, or list the port in `local_ports` if the application needs it |
| A program can't be stood in for | Turn off what starts it, such as Spring Boot's Docker Compose support |
| The launch failed with no call blocked | Read Spring Boot's diagnosis in the message, and `start.log` |
| Statements the stand-in rejected | The application may carry on without them. Each is named with its line of code |

## Each launch begins the same

- Each launch begins on a fresh stand-in database.
- The project's settings files (XML, properties, JSON, YAML and the like, up to a megabyte each) are copied before the
  first launch, and any a launch changed is put back before the next. A page the explorer used may have saved a
  setting, such as the application's language. Build output and `testing/` are left alone.

## Safe by default

- Every call stays blocked unless a stand-in takes its place.
- A port on your machine is allowed only if the test bench opened it, for a stand-in server or a database server. Any other
  port may be a tunnel to production.
- A production Spring profile stops the launch before it reaches anything. List the profiles the agent treats as
  production in `testing/airgap.yaml` (`production_profiles: []` for none).
- The settings file stays in the build folder. Copy it into your project to keep it.
