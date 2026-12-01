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
   says why, naming the call and your line of code that made it: a system with no stand-in chosen yet, one it doesn't
   know, an address built in code, a stand-in that didn't take, or a start that failed for another reason.

Name the systems and their stand-ins in `testing/airgap-local-start.json`
([schema](../../schema/airgap-local-start.schema.json)), or point it at an external systems list:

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

Two approaches need nothing more than the system's addresses and settings:

- **`in-process-server`, for a database:** an in-memory H2 database, in the mode of the one it stands in for
  (`MODE=PostgreSQL` for `jdbc:postgresql:`), with H2's driver, and, for Spring's data source, the schema Hibernate
  makes from your entities (`spring.jpa.hibernate.ddl-auto=update`). Name a `value`, or settings in `also`, to choose
  otherwise.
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

Name the setting the application reads (`spring.datasource.url`), not an environment variable inside its value
(`${POSTGRES_URL:...}`): a settings file can't override an environment variable. A stand-in needs its library on the
application's class path: H2 for `jdbc:h2:`. The arguments default to the `local` profile and a free port, so a copy
already running doesn't stop the start. When a start fails with nothing refused, the loop shows Spring Boot's own
diagnosis, or the exceptions, and each start's whole output is in `start.log` beside the profile. The profile stays in
the build folder; copy it into your project when you want to keep it.
