# Research: prior art for the airgap approach

For the maintainers. What exists before and beside this project's approach: discovering a database through
instrumentation, making one database accept another's SQL, standing in for a database, refusing outbound calls in
tests, and modernising old systems. Gathered by an agent from public sources; where a claim couldn't be confirmed, it
says so. Tools that drive an application from outside are in [their own research](exploring-an-application-research.md).

## What looks new

As far as the research could find:

1. **Building a missing schema from nothing out of the SQL an application sends, so it can start,** with no access to
   the real database and no data collected. Earlier work recovers implicit structure from a database that exists;
   commercial stub builders read the live database.
2. **Flipping an embedded engine by making the JDBC connection claim to be the target database,** so ORMs and
   migration tools write the target's SQL, repaired statement by statement by rules held to real migration corpora.
3. **Conformance levels for a stand-in,** held by approved difference files: migrations run, statements compile,
   schemas match, behaviours match.
4. **All of it under an agent that refuses every outbound call,** in Java only, on locked-down machines.

## Discovering a schema from SQL

| Work | What it does |
|---|---|
| Petit, Kouloumdjian, Boulicaut, Toumani, ER 1994; IJCIS 1995 ([1](https://dblp.uni-trier.de/rec/conf/er/PetitKBT94.html), [2](https://dblp.uni-trier.de/rec/journals/ijcis/PetitTK95.html)) | Mines the joins in an application's queries for dependencies and keys, of a database that exists |
| Cleve and Hainaut, WCRE 2008 ([link](https://researchportal.unamur.be/en/publications/dynamic-analysis-of-sql-statements-in-data-intensive-programs/)) | Captures SQL as a program runs, for reverse engineering its database |
| Cleve, Meurisse, Hainaut, J. Data Semantics XV, 2011 ([link](https://api.crossref.org/works/10.1007/978-3-642-22630-4_5)) | Recovers implicit foreign keys from dynamic SQL |
| Cleve, Noughi and others, *Program Analysis for Database Reverse Engineering* ([link](https://api.crossref.org/works/10.1007%2F978-3-642-35992-7_8)) | Heuristics recovering implicit schema constructs from SQL execution traces: the nearest prior art |
| Meurice, Bermúdez Ruiz, Weber, ICSME 2014 ([PDF](https://loupmeurice.github.io/publications/ICSME2014.pdf)) | Finds no trace technique alone recovers all implicit referential constraints |
| Meurice, Nagy, Cleve, CAiSE 2016; Nagy and Cleve, SQLInspect, ICSE 2018 ([PDF](https://csnagy.github.io/research/pdfs/2018/Nagy-ICSE2018.pdf)) | Static analysis tying JDBC, Hibernate and JPA code to the tables and columns it uses |
| *Automatically Inferring Database Schemas*, IJCAI 1985 ([link](https://ijcai.org/proceedings/1985/126)) | Builds a schema one query at a time, merging each into a partial schema: rounds, forty years earlier |

Recording SQL with its values removed is common in monitoring: OpenTelemetry's Java agent sanitises JDBC statements
with a JFlex grammar ([source](https://github.com/open-telemetry/opentelemetry-java-instrumentation/tree/main/instrumentation-api-incubator/src/main/jflex)),
and missed double-quoted passwords in `CONNECT` until 2.28.0 ([CVE-2026-54704](https://nvd.nist.gov/vuln/detail/cve-2026-54704));
Datadog's [go-sqllexer](https://github.com/DataDog/go-sqllexer) is a lexer, not a parser, as ours is;
[pg_stat_statements and libpg_query](https://github.com/pganalyze/libpg_query/wiki/Fingerprinting) and
[pt-fingerprint](https://docs.percona.com/percona-toolkit/pt-fingerprint.html) fingerprint queries. IBM's Rational Test
Virtualization Server builds database stubs from SQL observed against the live database
([docs](https://www.ibm.com/docs/en/SSBLQQ_9.2.1/com.ibm.rational.rtvs.ref.doc/topics/c_rtvs_db_stubs_jdbc_proxy.html)).
No tool was found that turns recorded SQL into `CREATE TABLE`; that none exists isn't proven.

## Making one database accept another's SQL

| Option | Licence, Java | For this project |
|---|---|---|
| H2's modes; a maintainer calls them "very limited… not an emulator" ([thread](https://groups.google.com/g/h2-database/c/W0Gr8n3Toj0)) | MPL or EPL, Java 8 | Today's engine. H2's PG server ships a basic `pg_catalog.sql` worth reading for the pack |
| HSQLDB's syntax modes ([guide](https://hsqldb.org/doc/guide/compatibility-chapt.html)) | BSD-style, Java 8 | Rung 3; to measure (decision 0036) |
| jOOQ's parsing connection ([manual](https://www.jooq.org/doc/dev/manual/sql-execution/parsing-connection)) | Apache 2.0 for open-source databases; Java 17 and later since 3.17 | Rung 2, on the stand-in's side only, never on Java 8 |
| JSqlParser | Apache 2.0 or LGPL; 4.9 the last for Java 8 (from forks' READMEs; to check) | The schema inference's parser |
| Apache Calcite, Babel parser ([docs](https://calcite.apache.org/docs/howto.html)) | Apache 2.0, Java 8 | A heavier parser and renderer for Java 8 |
| SQLGlot ([PyPI](https://pypi.org/project/sqlglot)) | MIT, Python | A second opinion in tests, not in the JVM |
| Babelfish for PostgreSQL, and its Compass report ([wiki](https://github.com/babelfish-for-postgresql/babelfish-for-postgresql/wiki/)) | Apache 2.0 | Compass's percentage report is a model for a conformance report |
| Datometry Hyper-Q ([overview](https://docs.snowflake.com/en/migrations/virtualization/datometry-overview)) | Commercial | Translates a database's SQL and protocol on the wire |
| Spanner's PGAdapter ([repo](https://github.com/GoogleCloudPlatform/pgadapter)) | Apache 2.0 | An in-process proxy that claims to be Postgres |
| **pglite4j** ([repo](https://github.com/roastedroot/pglite4j)) | Apache 2.0; experimental | **PostgreSQL 17 compiled to WebAssembly, run in the JVM by a pure-Java runtime, with a `jdbc:pglite:memory://` URL.** Single-user, a heap of 1 GB or more, about 10 MB; opens a loopback socket. Postgres's own behaviour without native code: a candidate rung (decision 0036) |

Conformance, as others measure it: ODBC's interface levels, each including the one below
([docs](https://learn.microsoft.com/en-us/sql/odbc/reference/develop-app/interface-conformance-levels)); Yugabyte's four
levels of Postgres compatibility, a vendor's ([page](https://www.yugabyte.com/tech/postgres-compatibility/)), with no
official definition of "Postgres-compatible" yet
([PGConf.EU 2025](https://wiki.postgresql.org/wiki/PGConf.EU_2025_Establishing_the_PostgreSQL_standard_What_is_Postgres_compatible));
sqllogictest ([about](https://www.sqlite.org/sqllogictest/doc/trunk/about.wiki)); SQLancer's oracles that need no
second database ([repo](https://github.com/sqlancer/sqlancer)); and SchemaAnalyst, showing integrity constraints behave
differently across databases ([paper](https://www.cs.allegheny.edu/sites/gkapfham/research/papers/McMinn2015)).

## Standing in for a database

Commercial service virtualisation stands in for a database by replaying recorded answers: Broadcom DevTest
([article](https://knowledge.broadcom.com/external/article?articleId=10285)), "not meant to be a database replacement";
Parasoft Virtualize ([docs](https://docs.parasoft.com/x/3VZdB)), SELECT only; SmartBear ReadyAPI
([docs](https://support.smartbear.com/readyapi/docs/virtualization/virts/jdbc.html)); IBM's RTVS. All need the real
database to record, and break once the application writes. This project runs a working engine on an inferred schema
instead. Parasoft's hybrid mode, where an unmatched request falls through to the next stand-in, mirrors the ladder.

## Refusing outbound calls in tests

| Prior art | How |
|---|---|
| Java Security Manager sandboxes | Permission checks, disabled for good in JDK 24 ([JEP 486](https://openjdk.org/jeps/486)) |
| [junit-airgap](https://github.com/garry-jeromson/junit-airgap) | A native JVMTI agent rebinding the JDK's native socket methods; macOS ARM and Linux x86-64 |
| [Sniffy](https://javadoc.io/static/io.sniffy/sniffy/3.1.0-RC2/io/sniffy/Sniffer.html) | `@DisableSockets`; counts SQL statements |
| [BlockHound](https://github.com/reactor/BlockHound) | A Java agent rewriting JDK methods to detect blocking calls: the nearest in technique |
| Bazel ([sandboxing](https://bazel.build/docs/sandboxing)) | Network-blocked sandboxes, a network namespace with only loopback |
| Google's hermetic servers ([post](https://testing.googleblog.com/2012/10/hermetic-servers.html)) | A server in a box with no network |
| [pytest-socket](https://pypi.org/project/pytest-socket) | Fails any socket in Python tests |

None found does all this project does together: hooks inside the JDK with no native code on Java 8 to 25, checks its
own hooks at start and every JDK route to a risky call, is cross-checked against an operating-system trace, reports
each call with the test that made it, and covers files, programs, JNDI and JDBC as well as sockets.

## Modernising old systems

Characterisation tests ([Feathers](https://en.wikipedia.org/wiki/Characterization_test)) and approval testing
([ApprovalTests.Java](https://github.com/approvals/ApprovalTests.Java)), which this repo's approved files already
follow; Liquibase's `generate-changelog` from a live database
([docs](https://docs.liquibase.com/commands/snapshot/generate-changelog.html)); assessment reports with levels from AWS
SCT ([docs](https://docs.aws.amazon.com/SchemaConversionTool/latest/userguide/CHAP_AssessmentReport.ActionItems.html))
and Ora2Pg ([docs](https://ora2pg.darold.net/docs/configuration/migration-cost-assessment)); and the industry's advice
to replace H2 with a real database in tests ([Testcontainers](https://testcontainers.com/guides/replace-h2-with-real-database-for-testing)),
which levels 3 and 4 answer directly. No published precision or recall for schema recovery from traces was found to
read.

## Research questions it raises

* How much of a schema does a start reveal, then its tests, then generated behaviours, measured on applications whose
  migrations are known and hidden?
* Precision and recall of types, keys and foreign keys inferred from SQL alone, from mappings alone, and from both;
  how many rounds until the schema stops changing?
* Do the conformance levels predict differences in the behaviour suite on the real database?
* Which engine scores best on the same corpora: H2 in a dialect, HSQLDB, pglite4j, native Postgres?
* Do rules learned on one corpus carry to another; how many does a new application need?

## Not confirmed

The full texts of the Namur chapter and the ICSME 2014 paper; what the JDBC compatibility kit makes public;
SchemaCrawler's licence and Java version; the pure-Java WebAssembly runtime's minimum Java; JSqlParser's cut-off for
Java 8.
