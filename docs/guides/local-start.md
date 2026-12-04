# Making the application start on its own

For people using the agent who want an old application running on their own machine, with nothing it reaches being
real.

A start under the agent stops at the first call to another machine, so one start shows one system the application
needs.

![Start 1: the application, started under the agent, reaches the orders database and the rates service; both are refused, and named in the report](../diagrams/local-start-the-first-start.svg)
 `./gradlew airgapLocalStart`, or with Maven
`mvn compile io.github.fiftieshousewife.airgap:airgap-maven-plugin:local-start`, does the rest for you, the same way
every time:

1. It starts the application, as `bootRun` would, or with Maven its main class (the one annotated
   `@SpringBootApplication`, or name it with `-Dairgap.mainClass=...`; `-Dairgap.java=...` names the `java` to run
   it with), with the agent refusing, and the `local` profile active. In a build of several modules, run it for the
   application's: `./gradlew :app:airgapLocalStart`, or `mvn -pl app ...`. It needs the agent on the start task, so
   it fails if `guardJavaExec = false`.
2. For each system the start reached, it writes a stand-in setting into that profile, in
   `build/airgap/local-start/application-local.properties` (`target/` with Maven), and starts again.
3. It finishes when a start becomes ready, and stays so for a while, with nothing refused. Otherwise it stops and
   says why, naming the call and your line of code that made it: a system with no stand-in chosen yet, one the settings don't
   list, an address built in code, a stand-in that didn't take, or a start that failed for another reason. Either
   way it names each statement a stand-in database refused when it was sent, and each it failed to run, with the
   database's error and your line of code that sent it: an application that catches the error and carries on can be
   ready and still answer wrongly. Some may be the application's own checks, such as for a table an older version
   had, which the real database refuses too. If it explored the application, it also names each page that answered
   with a server error (5xx), and why: a statement the stand-in refused or failed in the same request; only one field
   changed from its best value, which the application doesn't handle (its own bug, such as a page size of 0 it divides
   by); or every field at its best, so a row the page needs is missing, or a field needs a value you can give in
   `values`. A page that fails never sends its SQL, so each is worth a look.

   As it goes, the build's console draws each start in a box, in plain ASCII so a CI log keeps it as it is: what was
   refused and how it was stood in for, whether the start was ready, what a round built, and how far the explorer has
   got; then a box for how the loop ended:

   ```
   airgap: +- start 1 ----------------------------------------------------------------+
   airgap: | [x] db.example.invalid:1521 -> stood in: spring.datasource.url           |
   airgap: +--------------------------------------------------------------------------+
   airgap: +- start 2 ----------------------------------------------------------------+
   airgap: | [ok] ready, 0 new refused                                                |
   airgap: | explore  [########.......]  150 requests, 42 new statements              |
   airgap: +--------------------------------------------------------------------------+
   airgap: +- finished ---------------------------------------------------------------+
   airgap: | finished: ready, and stayed so, with nothing refused                     |
   airgap: +--------------------------------------------------------------------------+
   ```

   `"console": "lines"` in the settings prints each start's line and how the loop ended, without boxes, when it ends.

## The loop, step by step

![The local-start loop: read the settings and any systems the loop chose before; stand in for each chosen system; start the application under the agent. A refused call to a system the settings name gets that system's stand-in, and the loop starts again. An address the settings don't list stops for you, or, with automatic set to apply, the loop chooses a stand-in by protocol, adds it to the chosen systems and sets everything up afresh. A start that isn't ready stops. A ready one is explored, its rounds infer schemas and build answers, and it starts again until nothing new is built: then it is finished.](../diagrams/local-start-loop.svg)

## Letting the loop choose a database's stand-in

By default a start that reaches a system the settings don't list stops, for you to add it. With `"automatic": "apply"` in the
settings, the loop chooses for a database itself: a connection to a database's usual port (Postgres, MySQL, Oracle,
SQL Server), or a host lookup that database's driver made, gets `h2-in-dialect`, with its schema inferred from the
SQL the application sends unless you keep one for the chosen system's id. It adds the system to
`testing/airgap-chosen-systems.json` ([schema](../../schema/airgap-chosen-systems.schema.json)), with `chosen_by`
saying why, and starts again. Keep the file, edit a system in it, or move one into your settings to own it: a system
your settings list, by id or address, always wins, and the loop never overwrites one already in the file.

`"automatic": "propose"` writes what it would choose to `chosen-systems.proposed.json` in the loop's folder and stops,
for you to read first. Anything but a database still stops for you: a host's name doesn't say what it serves.

Name the systems and their stand-ins in `testing/airgap-local-start.json`
([schema](../../schema/airgap-local-start.schema.json)), or point it at an external systems list. Arguments you give
replace the defaults, so keep `local` among the profiles: the loop's settings are in the `local` profile, and before
the first start it stops a Spring application whose arguments, environment or own settings leave it out, while a
stand-in is given as a setting:

```json
{
  "arguments": ["--spring.profiles.active=postgres,local", "--server.port=0"],
  "systems": [{
    "id": "orders-db",
    "addresses": ["jdbc:postgresql://db.orders.example.com:5432/orders"],
    "approach": "in-process-server",
    "settings": ["spring.datasource.url"],
    "value": "jdbc:h2:mem:orders"
  }]
}
```

![Start 2: the loop has written a stand-in setting for each: an in-memory H2 database inside the application, and a stand-in server on your machine answering what you recorded](../diagrams/local-start-with-stand-ins.svg)

Four approaches need nothing more than the system's addresses and settings:

- **`in-process-server`, for a database:** an in-memory H2 database, in the mode of the one it stands in for
  (`MODE=PostgreSQL` for `jdbc:postgresql:`), with H2's driver, and, for Spring's data source, the schema Hibernate
  makes from your entities (`spring.jpa.hibernate.ddl-auto=update`). Name a `value`, or settings in `also`, to choose
  otherwise.
- **`h2-in-dialect`, for a database whose URL your code builds, or whose SQL is its own:** H2 in memory, flipped to
  the database's dialect (Postgres, MySQL, Oracle, SQL Server or Sybase). No setting is written: the agent sends each JDBC connection to one of
  the system's host and port addresses to H2, however your code built the URL, and through Oracle's, Microsoft's and
  jTDS's data sources set up by setters, as an application server or a pool does; and the connection says it is that
  database, so Liquibase and the like write that database's SQL. The dialect's built-in rules (functions and views
  H2 lacks, rewrites of what H2 writes otherwise) let it run, and a statement that can change nothing in a new
  database, such as a backfill of a table with no rows, is skipped. When H2 still refuses a statement, add a rule of
  your own in `testing/airgap-dialects/<dialect>/`, with a case that proves it: the add-a-dialect-rule skill says
  how. [What H2 does in each database's dialect](../database-dialects.md) lists every built-in rule, and what no
  dialect does yet. The loop puts H2 on your application's class path when it has none.

  H2 has none of your database's stored procedures, and couldn't run their code. For each one your application calls,
  keep a stub in `testing/airgap-procedures/<system id>/<procedure>.json`
  ([schema](../../schema/airgap-procedure-stub.schema.json)): the procedure's name as your code calls it, its
  parameters in order, and cases, each the in parameters' values it answers, the answers in the order your code
  reads them (rows, each column's name and H2 type and the values, or an error with the database's own code; rows
  `into` an out parameter are its value, a cursor read as a result set), each out parameter's value, and for a
  function its `status`, the value it returns. A call in JDBC's escape form, `{call billing.invoice_lines(?, 'open')}`
  or `{? = call billing.balance(?)}`, or in an Oracle anonymous block of one call, `BEGIN billing.post(?); END;`, is
  answered by the first case its values match, set by position, by name or written in the call, and its out
  parameters are read after it by index or by name; a call no case answers fails, naming the procedure:

  ```json
  {"procedure": "billing.invoice_lines",
   "parameters": [{"name": "customer_id", "direction": "in"}],
   "cases": [{"when": {"customer_id": 1},
              "answers": [{"rows": {"columns": [["line_no", "integer"], ["amount", "numeric(10, 2)"]],
                                    "values": [[1, 12.50]]}}]},
             {"answers": [{"error": {"code": 20001, "message": "ORA-20001: no such customer"}}]}]}
  ```

  A stub is data: it names no class, script or statement to run. Update counts and `EXEC` aren't answered by stubs,
  and a call in that form goes to H2.

  When your project keeps no schema for the database (no Liquibase, Flyway or `schema.sql`; the tables exist only in
  production), add `"schema": "infer"` to the system. After each start the loop infers the tables, columns, types and
  keys from the SQL your application sent, writes them to `schemas/<system id>.sql` in its folder, with a made-up row
  in each table so that what lists a table reads its columns, and starts again, until a start adds nothing. Every
  guess in the file says what it came from, and the ones you should check are marked `airgap:`: a column whose type
  couldn't be told, a key taken from its name, a column order an INSERT by position depends on. Review it, then copy it
  to `testing/airgap-schemas/<system id>.sql` and commit it: a schema kept there is always the one H2 makes, and the
  loop infers none. A table no code names is never found, and a column read only from rows is found only once the
  table has one.

  Beside it the loop writes the same schema as a Liquibase changelog in formatted SQL, `schemas/<system id>.changelog.sql`:
  a changeset for each schema and table, each with the statement that undoes it, and the made-up rows in a changeset
  of their own, with the context `airgap-made-up-rows`. Review it as you would the schema, remove the rows' changeset
  (or leave that context out of every other run), and commit it as the first of your database's migrations. Its text
  is plain SQL too, so you can keep it as `testing/airgap-schemas/<system id>.sql`, and a local Postgres stand-in
  makes the database from it before each start, as Liquibase would.

  Before the first start, the loop says whether your application makes its own schema: Liquibase's changelogs
  (`db/changelog`), Flyway's migrations (`db/migration`), `spring.sql.init.mode=always`, or Hibernate making tables
  (`ddl-auto` or `hibernate.hbm2ddl.auto` of `create`, `create-drop` or `update`). It reads your class path, any jar or
  war the start is given, with the jars inside it, and `src/main/resources`. When it says the application makes none,
  give the database `"schema": "infer"` or keep a schema. Hibernate's mapping files (`*.hbm.xml`) found there are read
  first, without running Hibernate: every class's table, its id, properties, many-to-one columns and join tables, typed
  by the mapping, which is stronger evidence than any SQL, so even a table no start reaches is found.

  Where the application needs particular rows to get anywhere, such as a user its login looks up, keep them in
  `testing/airgap-schemas/<system id>.rows.sql`: INSERTs that list their columns, each ending in `;`. The loop goes on
  inferring, and writes each row in place of that table's made-up one once the table and every column it names have
  been inferred; until then the row is a comment in the file saying what is missing, so it never stops a start.

  Each time, the loop checks every statement your application sent against the schema, on a new H2 in the database's
  dialect, with its rules: statements that make tables are run, every other is only prepared, so nothing is read or
  written. A column H2 says is missing is added, marked as named only by H2, and the check runs again. The loop's
  message gives how many statements compile and names the first few that don't, with the code that sent each and
  H2's reason; every statement's verdict is in `h2-compatibility.json` in the loop's folder
  ([schema](../../schema/airgap-h2-compatibility.schema.json)). A statement the dialect's rules skip rather than give to
  H2 (a skip of yours, or an update of a table with no rows that H2 refuses) is counted as skipped, with why, never as
  compiling. A statement that fails for a function or syntax H2
  lacks needs a rule of your own, as above.

  Much of an application's SQL is sent only when it is used, not when it starts. Give the loop a program to run once
  each start is ready, such as a script that calls your pages, in `exercise`:
  `"exercise": ["sh", "testing/call-pages.sh"]`. Its output is in `exercise.log` in the loop's folder.

  Or let the loop explore the application itself with `explore`, as well as or in place of a script; with both, the
  script runs first in each start, then the explorer, so what the script makes (a user, an order through another way in
  than its pages) is there for the pages that show it. Besides the pages you name, it requests each of the application's
  own pages at its own address, and each address its web app's descriptor (`WEB-INF/web.xml`, in a war or in a web app
  kept in the project, such as `src/main/webapp`) maps exactly, so a page nothing links to is reached too; an address
  linked both with a query and without is sent bare first. From each page, the explorer reads every form, sent once for
  each of its named buttons as a browser sends the button pressed (but not a cancel or back), link (written inside a
  string too, its quotes escaped) and address in a page's scripts, with the fields a script names (a data grid's
  columns, sent each alone, and a list's paging: `page` and `rows`, `page` and `size`, `offset` and `limit` and the
  like, given to any address that answers with JSON), and tries each with values chosen to differ: yours, by the field's
  name, first (a login's user and password, for a user your kept rows hold), then the page's own, values the application
  answered with or its links and forms gave a field of that name (an id a list returned, a user's name in a link), then
  edge cases such as empty, zero, negative and long. A field confirming another (`passwordConfirm`, `password2`) gets
  the other's value, but for its own turn; a token guarding against forged requests (a hidden field given a new long
  value each time a page is shown) gets the latest value a page gave it, or the cookie of its name if the application
  keeps it in one too, and any other hidden field its form's own. The explorer's own words, here and below, are matched
  whole in names (`add` is not found in `address`); your words to avoid are matched anywhere in an address. A request
  that deletes, removes, locks, creates, adds or the like, by its path or its button, never gets your values, so the
  explorer never deletes or locks out the user it logs in as, nor tries to make it again. A route that has just made the
  application send a statement it hadn't sent before is tried again first; a link whose fields no page has shown a value
  for yet (an order's page before the order list) waits until those that have them have been tried; a request that
  deletes, removes or the like waits until every other has been tried, so it doesn't destroy what their pages show; a
  route that gains a field starts its tries again, with every field at its best; and once every route has been tried it
  stops after a run of requests that find nothing new. It sends nothing off the application's host and port, and never
  requests an address holding a word to avoid, in its path or its query, fields' names included: always `logout`, `exit`
  and a login's picture check (`captcha`, `validatecode` and the like), which it never fetches, and any you add, such as
  the page that changes its own password. Name the page (`change-password`), not a field: `password` would also keep it
  from a form that creates a user, sent as a GET. Nor does it press a button a word to avoid names, such as `test` for a
  page whose test button sends an email or a text message. Each request is in `explore.jsonl` in the loop's folder
  ([schema](../../schema/airgap-explore.schema.json)), with the names of the fields it gave, never their values, and the
  button it pressed; after each start's requests a line names the routes never answered, and those answered with a
  server error, with why:

  ```json
  "explore": {"base": "http://localhost:8080", "start": ["/login.jsp"],
              "values": {"username": "admin", "password": "the kept user's"}, "avoid": ["editpassword"]}
  ```

  Each start's requests are also kept as behaviours, in `behaviours.json` in the loop's folder
  ([schema](../../schema/airgap-behaviours.schema.json)), one a line: what was sent, with its values (but for those
  `values` gives, which are only named), the status, where it ended, and the SQL it made the application send for the
  first time. A date within a month of the day it was sent is kept relative to that day (`{today+1}`), and sent again
  as the date as far from the day of the replay, so a form's "tomorrow" is still tomorrow when replayed next week. Read them, and approve them by copying the file to `testing/airgap-behaviours.json` and committing it.
  From then on, each start sends those requests again, in order, instead of exploring, writes what they answered to
  `behaviours.json` in the same form, and ends `explore.jsonl` with a line saying how many answered as approved and
  how each other differed: another status, another page, or other SQL. Answers' text is not compared yet, and a form's
  hidden value, such as a token against forged requests, is sent as approved. To explore again, remove the file.
- **`local-postgres-server`, for a Postgres database that H2 can't stand in for:** a real Postgres, which the loop
  starts on your machine for its starts and stops after, from Zonky's embedded Postgres
  (`io.zonky.test:embedded-postgres`). Your build fetches it, with the Postgres binaries for your machine, through its
  own repositories, the first time a system needs it. It has the database the system's JDBC address names, and each
  you list in `databases`. A setting holding only a host or a port (`orders.db.host`, `orders.db.port`) gets just that
  part of its address; any other gets its JDBC URL. List a host setting and a port setting together, never one
  alone, so no host moved to your machine keeps production's port: the loop won't start otherwise. Postgres runs as a
  program of its own, not under the agent, so the application never gets its superuser: the server has a user of its
  own, with a random password, which owns its databases and nothing more, and it takes connections only from your
  machine, with that password. The loop writes the user and password beside each address setting with a `.` in its
  name: `spring.datasource.url` gets `spring.datasource.username` and `spring.datasource.password`, and
  `ledger.tenant.host` gets `ledger.tenant.username` and `ledger.tenant.password`. Name others in `also`, which wins.
  The build's log shows each password as `(hidden)`. Before each start its database is made fresh: what the last
  start wrote is dropped, and the system's schema, kept in `testing/airgap-schemas/<system id>.sql` or inferred, is
  made, its rows with it, so every start begins on the same data, as with H2. A schema statement Postgres refuses
  stops the loop with Postgres's reason. So the same approved behaviours can be replayed on H2 and on a real Postgres,
  and each that answers otherwise on one is an edge case to name:

```json
{
  "id": "ledger-db",
  "addresses": ["jdbc:postgresql://db.prd.example.com:5432/ledger"],
  "approach": "local-postgres-server",
  "settings": ["spring.datasource.url", "ledger.tenant.host", "ledger.tenant.port"],
  "databases": ["ledger_default"]
}
```

- **`recorded-responses`, for an HTTP service:** the loop starts a server on your machine for its starts, and points
  the system's settings at it, keeping the path of its address. It answers what you record in
  `testing/airgap-stand-ins/<system id>.json` ([schema](../../schema/airgap-stand-in-responses.schema.json)), and an
  empty JSON object to anything else. When a start fails, the loop names each request it had no answer for, so you know
  what to record:

```json
{"responses": [
  {"path": "/api/rates", "body": {"GBP": 1.25, "EUR": 1.17}},
  {"method": "POST", "path": "/api/quotes", "status": 201, "body": "accepted"}
]}
```

When a call is fine refused, because the application works without it, as with a library checking for its own
updates, give its system the approach `keep-refused`: its calls stay refused, the loop goes on past them, and its
message names each when it ends. Where the library has its own switch, such as Ehcache's
`-Dnet.sf.ehcache.skipUpdateCheck=true`, use that instead, so the call isn't made at all:

```json
{"id": "ehcache-update-check", "addresses": ["www.terracotta.org"], "approach": "keep-refused"}
```

A start may connect to a port on your machine only if the loop opened it, for a stand-in server or a database
server. A start that connects to any other stops the loop, naming it: it may be another program, or a tunnel or
port-forward that leads anywhere, production included. Close it, or, if it is a local service the application needs,
list its port in `local_ports`: `"local_ports": [6379]`.

The servers run only while the loop does. Every request they are sent, and what each answered, is logged in
`build/airgap/local-start/stand-in-exchanges.jsonl` (`target/` with Maven), one JSON line each
([schema](../../schema/airgap-stand-in-exchanges.schema.json)): the method, path, query and body the application
sent, the answer, and whether it was recorded, built, or the default empty object. It starts afresh each time you run
the loop, so it shows exactly what the application asked for and got.

![Start 3: where nothing was recorded, the stand-in server gives an answer built from the class the application reads it into, written for you to review; the start is ready](../diagrams/local-start-with-a-built-answer.svg)

You often don't need to record anything. When a start fails after a stand-in server answered with an empty object, the
loop builds an answer from the class the application reads it into, if it read it with Spring's `RestTemplate`,
`RestClient` or `WebClient`, or a Feign client. It builds the answer the way the JSON library that reads it does: with
Jackson 2 or Jackson 3, every property Jackson would set, by its JSON name; with Gson, every field Gson would set, by
its `@SerializedName`. Each is filled with plausible values (text named after its property, `1`, `1.5`, `true`, an
enum's first constant, a date, one item in each list, one entry in each map), and kept only if that library reads it
back. An answer read as a `ResponseEntity`, `Optional`, `Mono` or `CompletableFuture` is built for the class inside; a
`Flux` gets a list. The agent tells which library reads each answer from the client's converters or decoder (Spring
7's `JacksonJsonHttpMessageConverter` and Feign's `Jackson3Decoder` read with Jackson 3), and where it can't tell, as
with `WebClient`, Jackson 2 builds it if it is there, then Jackson 3, then Gson. Jackson 3 needs Java 17. It builds it
in a JVM of its own, on your application's class path, under the agent, then starts again. What it built is in
`build/airgap/local-start/stand-ins/<system id>.json` (`target/` with Maven): check it, and copy what you want to keep
into `testing/airgap-stand-ins/`. Code that fetches the text itself and then calls Jackson or Gson isn't read, since
nothing links the text to its request.

Each start records the SQL the application sends, in `calls-sql.jsonl` beside the report
([schema](../../schema/airgap-sql.schema.json)): each distinct statement once, with every value in it removed, the
library it went through and your line of code that sent it, and each column read by its name from its results.
Statements a stand-in rejected are marked with the error. Your tests can record it too, with `sql: record` in `testing/airgap.yaml`; in `log` mode that includes what they
send to real databases. Nothing in the file holds a value from your data, and it stays in the build folder.

A start with a production Spring profile active stops before it reaches anything, as every run under the agent does.
To start the application as production configures it, with its databases pointed at stand-ins, list the profiles the
agent treats as production in `testing/airgap.yaml` (`production_profiles: []` for none), knowing every call is still
refused. A program the start runs, such as `docker` for Spring Boot's Docker Compose support, can't be stood in for:
turn off what starts it.

Name the setting the application reads (`spring.datasource.url`), not an environment variable inside its value
(`${POSTGRES_URL:...}`): a settings file can't override an environment variable. A stand-in needs its library on the
application's class path: H2 for `jdbc:h2:`. The arguments default to the `local` profile and a free port, so a copy
already running doesn't stop the start. When a start fails with nothing refused, the loop shows Spring Boot's own
diagnosis, or the exceptions, and each start's whole output is in `start.log` beside the profile. The profile stays in
the build folder; copy it into your project when you want to keep it.
