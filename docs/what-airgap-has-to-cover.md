# What airgap has to cover

An old Java application can be put together in a great many ways, and airgap has to work for each. Each dimension
below multiplies the others: a Spring Boot 2 war, built with Maven on JDK 8, calling Oracle through MyBatis and a SOAP
service through Axis, is one cell of the grid; Fineract, a Spring Boot 4 war built with Gradle on JDK 21, calling
Postgres through JPA and JdbcTemplate, is another. A fix for one cell can break another, which is why each fix comes
with a test, and why real projects are tried before each release.

## The dimensions

| Dimension | What varies | Where airgap meets it |
|---|---|---|
| Java version | JDK 8, 11, 17, 21 and 25: the JDK's own classes the hooks rewrite, and the language the tests are written in | Every hook is proved on every JDK; the agent compiles to Java 8 |
| Build tool | Gradle 5 to 9, Maven 3.6 to 4, Ant, a script | The Gradle plugin, the Maven extension and plugin; the try-it scripts |
| Packaging | A jar, Spring Boot's executable jar or war, a deployable war, an ear, a folder of classes | Where the loop finds the main class, the class path and the pages served |
| How it starts | A main class, Spring Boot, a servlet container, an application server, a batch job | What the loop starts, and when it counts the application as ready |
| Web framework | Spring MVC, JAX-RS (Jersey, RESTEasy), Struts 1 and 2, plain servlets, JSF, none | How routes are found: from each framework's registry, or an OpenAPI document |
| Endpoints | An API described by OpenAPI, an API with no document, server-rendered pages, forms, SOAP | How the explorer finds requests, the values it sends, and the tests it writes |
| Login | Spring Security, container security, a custom filter, OAuth2, none | Whether the explorer can sign in and stay signed in |
| Database | Postgres, Oracle, SQL Server, Sybase, MySQL, DB2, and their versions | The dialect rules H2 runs each database's SQL with |
| Data access | JDBC, JdbcTemplate, JPA and Hibernate, MyBatis and iBatis, jOOQ, JDBI, stored procedures | Where the schema comes from, and which SQL the stand-in must accept |
| Schema | Liquibase, Flyway, Hibernate's ddl-auto, schema.sql, a dump, nothing kept | Whether the loop runs the application's own migrations or infers a schema |
| Other systems | HTTP and SOAP services, message queues (JMS, Kafka, TIBCO), mail, LDAP, file shares, caches | Which stand-in answers each call, and what the agent blocks |
| Configuration | Properties, YAML, profiles, environment variables, JNDI, a config server | How the loop points each setting at its stand-in |
| The machine | A developer's laptop, a CI runner, a locked-down company machine with no Docker, a production server | What the loop may download and run, and where the agent mustn't start |

## What this means for the work

* **No case is special for long.** Fineract needed its war's server on the tests' class path, a task that writes
  into the main resources, a password check in a subclass, and a library's pages left out. Each is a cell another
  application will hit too, so each fix is general, with a test, and is listed in
  [the backlog item for Spring and war set-ups](../plan/airgap-backlog.yaml).
* **Each dimension has a seam.** A dialect is a folder of rules and cases; a framework's routes are one reader each; a
  stand-in is one kind of server; a data-access library's mappings are one reader each. A new cell is added at its
  seam, not by a change through the whole loop.
* **Coverage is measured, not assumed.** The dialects' function census, the examples run end to end, the plugins'
  integration tests on each Gradle and Maven, and the trials on real projects each check one slice of the grid. What
  no test covers is a gap, recorded in the backlog.
