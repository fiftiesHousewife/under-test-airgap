# Research: the explorer's data from the SQL its requests cause

Research behind [the plan for the explorer's data from SQL](explorer-data-from-sql-plan.md): the prior art, step by step against the plan as first proposed, the failure modes, the measures for a fast harness, the decisions and the open questions. Every source the four lines of research consulted is in the numbered list at the end, with how it was read.


The plan is sound at its core, and the core is new. Recording the SQL each request causes, through airgap's own JDBC driver, and taking each table's producer from the endpoint whose request inserts into it, replaces the weakest step in today's API test generators: guessing which request makes which resource from field names. The largest comparison of REST test tools names that guessing as one of three main reasons tools miss code ([Kim et al. 2022](https://ar5iv.labs.arxiv.org/html/2204.08348)). No tool found does it from bound values, and no UI explorer looks at the database at all. Three parts of the plan do not hold as written, though. First, "outermost tables are the reference tables" confuses an ordering property (no outgoing foreign keys) with a kind of data; code tables often have foreign keys, and log and audit tables often have none. Second, linking a field to a column by its bound value breaks wherever the application changes the value, wherever Hibernate delays, batches or skips the SQL, and wherever a bound value came from the session, a sequence or another table rather than the request. Third, "no inference from names" still needs some name-free source for references the schema never declared, or the plan stalls on old schemas. Each has a concrete fix: unique value markers of each type, matched by explicit rules, a request window that includes commit and view rendering, reference tables chosen by what the run reads but never writes, ids taken from the driver's generated keys, and undeclared references taken from the joins and read-then-bound value flows in the SQL record. The evidence base is thin in places: the key EvoMaster SQL paper was not read in full, and no study measures how often each failure mode occurs.

## How the four steps fare against the evidence

| Step | What the evidence supports | What it challenges | The main improvement |
|---|---|---|---|
| 1. Map each endpoint to its SQL, and each field to a column by bound values | EvoMaster watches every SQL command a request causes and links resources by the tables they share | Changed values, Hibernate timing and caches, values from the session or a sequence, background threads | Unique value markers of each type, typed recording at bind time, a rule ladder for changes, and a window from request start to commit |
| 2. Outermost tables are reference tables, filled in the baseline, ids in a registry | Parents-first ordering is universal; a registry of ids matches DOMINO's "lead-up INSERTs" | "No outgoing foreign keys" is not a definition of reference data; migrations leave code tables empty | Classify by write behaviour in the run and by in-degree; take values from literals in the SQL |
| 3. Inner tables made through the endpoint that inserts into them, keys from the registry, direct inserts as fallback | Creating rows through the application avoids the validation that direct inserts skip; NULL-then-UPDATE breaks cycles | Cycles with no nullable key, composite and polymorphic keys, soft deletes, tenants, sequences, business rules | Ids from generated keys; direct inserts copied from rows the application wrote; deferred constraints; constant predicates copied into inserts |
| 4. No inference from names | Name matching is a named weakness of black-box tools | Every subsetting tool needs a way to declare references the schema lacks | Define "names" precisely; rank name-free sources of references; let a person declare the rest |

## Step 1: the SQL record maps parameters to columns, but only with unique value markers and rules

### What the evidence supports

EvoMaster, the closest prior art, already watches the SQL each request causes. Its driver instruments bytecode, and branch distance "is not only retrieved for predicates in the control flow of the SUT, but also for all SQL commands executed over a database" ([Arcuri, Zhang and Galeotti 2023](https://ar5iv.labs.arxiv.org/html/2309.08360)). Since version 1.3.0 it needs no P6Spy: the driver hands EvoMaster a database connection to watch ([EvoMaster driver docs](https://raw.githubusercontent.com/WebFuzzing/EvoMaster/master/docs/write_driver.md)). Zhang, Marculescu and Arcuri link REST resources when the same table is touched by operations on both, and report **up to 130.7% relative gain in line coverage** ([Zhang et al. 2021](https://link.springer.com/content/pdf/10.1007/s10664-020-09937-1.pdf); [Zhang and Arcuri 2021](https://conf.researchr.org/details/ssbse-2021/ssbse-2021-papers/7/Enhancing-Resource-based-Test-Case-Generation-For-RESTful-APIs-with-SQL-Handling)). Both of those are from search summaries; the full texts were behind a login.

What no source shows is the plan's finer grain: a map, built ahead of time, from each request field to the column its value was bound to. EvoMaster's taint analysis tracks input values into comparisons inside the code (`String.equals`, `Integer.parseInt`, `Map.get`, JSON parsing), not into SQL bind parameters, as far as the sources read go ([Arcuri, Zhang and Galeotti 2023](https://ar5iv.labs.arxiv.org/html/2309.08360); [Arcuri and Galeotti 2022](https://dx.doi.org/10.1145/3477271)). So step 1 is an extension of prior art, not a copy.

Owning the driver is a real advantage over the usual tools:

- **P6Spy** writes the SQL "with all bind variables replaced with actual values", so typed values are lost as text ([P6Spy docs](https://p6spy.readthedocs.io/en/latest/configandusage.html)).
- **datasource-proxy** has its result-set proxy off by default, and describes no row counting ([datasource-proxy guide](https://jdbc-observations.github.io/datasource-proxy/docs/current/user-guide/index.html)).
- **H2's trace** writes each parameter as SQL literal text, and writes the `#:<count>` only when the count is above zero ([H2 Trace.java](https://raw.githubusercontent.com/h2database/h2database/master/h2/src/main/org/h2/message/Trace.java)).

Airgap's own driver can record each value as the typed Java value given to `setXxx`, count rows as the application reads them, and keep the keys the database generated.

### What the evidence challenges

**Changed values break matching.** EvoMaster's own paper says its taint-value approach "does not work in all cases (e.g., when strings are modified)" ([Arcuri, Zhang and Galeotti 2023](https://ar5iv.labs.arxiv.org/html/2309.08360)). The changes fall into three groups:

| Group | Examples | Can a rule match it? |
|---|---|---|
| Predictable | Type conversion (`"042"` to `42L`), case, trimming, `LIKE '%v%'`, IN-list expansion, date formats and time zones, booleans as `Y`/`N` or `1`/`0`, enums as ordinal or name | Yes, by an explicit rule |
| A known function | MD5, SHA-1, SHA-256 in hex or Base64 | Yes, by computing the function; salted hashes such as bcrypt, no |
| Hidden | Encryption with a key, a code looked up through another table, a value packed into a JSON column | Only by full taint tracking, or by a read-then-bound chain for lookups |

The rules in the first two rows are inferences from practice; no source measured how often each occurs.

**Plain value matching makes false links.** Two fields that share a value (ids 1 and 2, booleans, status codes) or a value equal to a constant in the SQL produce links that are wrong. Unique value markers are value matching with the collisions designed out. But a string taint value like EvoMaster's `_EM_<n>_XYZ_` only works for free text. A number, date, enum or checked format is blocked at binding or validation, before any SQL runs.

**Full taint tracking is too heavy as the default.** Phosphor tracks taint on every JVM variable, with overhead reported "as low as 3% and 53% on average" on DaCapo ([Bell and Kaiser 2014](https://par.nsf.gov/servlets/purl/10112170)). It must instrument the JDK itself, breaks signed Oracle crypto jars, and is retired ([Phosphor README](https://github.com/gmu-swe/phosphor)). Its successor Galette reports perfect tag propagation on 3,451 synthetic programs across the four active LTS Javas ([Hough and Bell 2025](https://conf.researchr.org/details/fse-2025/fse-2025-research-papers/13/Dynamic-Taint-Tracking-for-Modern-Java-Virtual-Machines)). An instrumented JDK conflicts with an agent that must run on JDK 8 to 25 at low risk.

**Hibernate decides when SQL runs, not the controller.**

- Flush order is fixed: inserts, then updates, then collection changes, then deletes, "regardless of the order in which the entity operations were called" ([Hibernate 5.2 guide, Flushing](https://docs.hibernate.org/orm/5.2/userguide/html_single/chapters/flushing/Flushing.html)).
- Flushes happen before commit and before an overlapping query, so an insert can run after the controller returns.
- Hibernate cannot batch inserts for IDENTITY ids ([Hibernate 6.6 guide](https://docs.hibernate.org/orm/6.6/userguide/html_single/Hibernate_User_Guide.html)); with SEQUENCE ids, the insert waits for the flush and binds an id that no request field matches.
- Spring Boot leaves open-in-view on by default and logs that queries may run during view rendering ([spring-boot issue 47547](https://github.com/spring-projects/spring-boot/issues/47547)).
- The persistence context and the second-level and query caches can skip a lookup entirely. A field linked in one request can show no SQL in the next.

**Many bound values come from elsewhere.** The logged-in user's id, a tenant id, `now()`, a sequence value, and the constant in a soft-delete predicate are all bound with no request field behind them. Old JDBC code also sends plain `Statement` SQL with literals in the text and no bound parameters at all.

**Work on other threads escapes a thread-bound window.** `@Async`, `@Scheduled`, message listeners and after-commit hooks run elsewhere. An `InheritableThreadLocal` does not survive a thread pool.

**Server-rendered pages add their own traps.** Spring Web Flow carries its state in `execution`, `_eventId` and `_eventId_<name>`, and in JSF as `jakarta.faces.ViewState` ([Spring Web Flow reference](https://docs.spring.io/spring-webflow/docs/current/reference/); [FlowResponseStateManager](https://docs.spring.io/spring-webflow/docs/4.0.1/api/org/springframework/faces/webflow/FlowResponseStateManager.html)). The key points at a snapshot kept in the session; a stale key fails. A wizard may send no INSERT until its last step.

### Concrete improvements

1. **Send unique value markers of each type.** Distinct, unusual but valid values per field: large primes for numbers, dates with rare day and month pairs, strings with a distinct pattern within any length limit. EvoMaster's TAOS variant uses its taint values on about 90% of sampled tests, not only mutated ones, which suggests unique value markers can be the default ([Arcuri, Zhang and Galeotti 2023](https://ar5iv.labs.arxiv.org/html/2309.08360)).
2. **Record typed values at bind time**, plus generated keys, row counts per result set, update counts, and the values in result sets read during the request. Parse literals out of plain `Statement` SQL.
3. **Match by a ladder of named rules**, cheapest first, and store the rule with each link: exact, case-folded, trimmed, numeric across types, date across formats and zones, LIKE-wrapped, IN-list, boolean and enum codes, common hashes.
4. **Follow read-then-bound chains.** A field matches a SELECT's parameter; a value from that SELECT's result is bound later. That links the field to the later column through the lookup, and also exposes a reference done in Java with no join.
5. **Mark bound values with no request field by where they came from**: the generated key of an earlier insert, a result-set value, a sequence call, or "unexplained". Unexplained values are the session and tenant values; they need no link and must not create one.
6. **Make the window the whole request**: from the first byte in to the last byte out, including view rendering and the commit. Send requests one at a time with a quiet gap, record the thread, and carry a request id through the application's executors where the agent can hook them.
7. **Turn the second-level and query caches off in local-start runs**, and treat "no SQL" as unknown, never as "field unused".
8. **Tell framework state from data by whether it reaches SQL.** A hidden value that never appears in any SQL is framework state: copy it from the last page, never generate it. Treat a whole flow as one endpoint when its INSERTs come only at the end.
9. **Keep Galette as a spike for one hard case**, not the default path.

## Step 2: the outermost tables are an ordering, not a kind of data

### What the evidence supports

Ordering parents before children by a topological sort of declared foreign keys is what every tool does. Jailer emits "topologically sorted SQL-DML" ([Jailer README](https://raw.githubusercontent.com/Wisser/Jailer/master/README.md)). DbUnit's `DatabaseSequenceFilter` orders tables by JDBC's `getExportedKeys` ([DbUnit API](https://www.dbunit.org/apidocs/org/dbunit/database/DatabaseSequenceFilter.html)). DOMINO builds "lead-up INSERTs" for parent rows and copies key values from earlier inserts ("COPY MATCHES"), which is the registry of ids under another name ([Alsharif, Kapfhammer and McMinn 2018](https://aalshrif90.github.io/publications/files/domino.pdf)).

Seeding some data by hand is accepted practice. EvoMaster asks for an init SQL script for data it can't make, such as hashed passwords or an admin user, and runs it again when fuzzing changes a table the script filled ([EvoMaster driver docs](https://raw.githubusercontent.com/WebFuzzing/EvoMaster/master/docs/write_driver.md)). Schemathesis users seed through a `setup` method that runs per scenario ([Schemathesis stateful testing](https://schemathesis.readthedocs.io/en/stable/guides/stateful-testing/)).

The registry itself looks new. No source found splits tables into seeded outer ones and created inner ones, or keeps stable seeded ids for later requests.

### What the evidence challenges

"No foreign keys of its own" identifies the sources of the foreign-key graph. That is level zero of the topological order. It does not identify reference data. No source found defines reference data that way. A patent on table classification describes reference tables as narrow (about 6 columns), small, and used "to categorize other data", and transactional tables by their mixed read and write load ([US patent 9996558](https://image-ppubs.uspto.gov/dirsearch-public/print/downloadPdf/9996558), search snippet). The data-profiling survey warns that a schema may specify "only the primary keys but no foreign keys" ([Abedjan, Golab and Naumann 2015](https://hpi.de/oldsite/fileadmin/user_upload/fachgebiete/naumann/publications/2015/dataprofiling_main.pdf), search snippet).

Common counterexamples in old schemas:

| Table | What the rule says | What it is |
|---|---|---|
| State, pointing at country | Not outermost | Reference data |
| Category or office, pointing at its parent | Not outermost (self-loop) | Reference or master data |
| Customer with an optional referrer | Not outermost | Ordinary data |
| Audit, log, session or event table with no declared keys | Outermost | Transactional |
| Single-row settings table | Outermost but pointed at by nothing | Configuration |
| A table pointed at by a UNIQUE column, not its key | Missed by "only primary keys" | Either |

**Migrations often leave code tables empty.** The status and type codes the application compares against then live only in its code or in production. Fresh generated values satisfy the schema and match none of the application's literals. No source gives a minimum number of reference rows.

### Concrete improvements

1. **Condense strongly connected components and ignore self-loops** before finding the sources of the graph.
2. **Classify reference tables by what the run does**, not by shape alone. A table the explored behaviours only read, and never insert into, update or delete from, is reference data in practice; a table they write is not, whatever its keys. Use high in-degree as a second signal. All of this comes from the SQL record, with no names.
3. **Take reference values from the SQL itself.** Literals in the application's predicates (`WHERE status = 'X'`) are candidate code values, in the spirit of EvoSQL's query-driven row generation, which covered 98.6% of 2,135 queries ([Castelein et al. 2018](https://repository.tudelft.nl/record/uuid:90a6431f-f78f-4ac3-bf87-c052cd9cd5d4), search snippet). Seed one row per literal seen, and at least one row per referenced table.
4. **Keep rows the application writes at start** as part of the baseline, as EvoMaster advises moving them into its init script.
5. **Key the registry by table and by the full key**, composite keys included, and also by each UNIQUE column other tables point at.
6. **Store the baseline as a snapshot, with sequences**, and restore it before each exploration and each generated test.

## Step 3: endpoints make better rows than inserts, with five exceptions

### What the evidence supports

Creating rows through the application's own endpoints avoids rows the application can't handle. Direct inserts skip validation and callbacks; Rails fixtures are the standard example, and they "skip callbacks and validations check" ([BigBinary](https://bigbinary.com/blog/tricks-and-tips-for-using-fixtures-in-rails), search snippet). EvoMaster's own history shows the cost: random direct inserts crashed entity loading where a column was really an enum or a primitive. Reading the JPA constraints raised line coverage **from 42.5% to 45.1%** on one API and **from 47.4% to 57.0%** on another ([Arcuri, Zhang and Galeotti 2023](https://ar5iv.labs.arxiv.org/html/2309.08360)). The plan reverses EvoMaster's order, endpoint first and direct insert second, and that reversal is supported.

Taking the producer of a table from the INSERT observed is stronger than any black-box method. RESTler finds producers from the OpenAPI document and asks for hand annotations where it can't ([RESTler Compiling guide](https://raw.githubusercontent.com/microsoft/restler-fuzzer/main/docs/user-guide/Compiling.md)). Schemathesis uses OpenAPI links and `Location` headers ([Schemathesis](https://schemathesis.readthedocs.io/en/stable/guides/stateful-testing/)). Kim et al. found tools "either do not consider these dependencies or use weak heuristics to infer them" ([Kim et al. 2022](https://ar5iv.labs.arxiv.org/html/2204.08348)). For server-rendered applications with no API document, none of these tools apply. FormNexus, the best form filler found, leaves out dropdowns and checkboxes and models no backend state ([Alian et al. 2024](https://arxiv.org/html/2402.00950v2)). Filling a foreign-key field from the registry is exactly the gap it leaves.

Breaking cycles at nullable keys is the consensus. Neosync inserts with the circular key NULL, carries on downstream, then UPDATEs it ([Neosync docs](https://docs.neosync.dev/table-constraints/circular-dependencies), search snippet). Jailer defers "the insertion of nullable foreign keys" ([Jailer README](https://raw.githubusercontent.com/Wisser/Jailer/master/README.md)).

### What the evidence challenges

**A cycle with no nullable key stops every tool.** Tonic: "the circular dependency cannot be broken, and the subset generation fails" ([Tonic docs](https://docs.tonic.ai/app/generation/subsetting/subsetting-foreign-keys)). DbUnit throws `CyclicTablesDependencyException`, and the feature request to avoid it is still open ([DbUnit FR 169](https://sourceforge.net/p/dbunit/feature-requests/169/), search snippet). Tonic also leaves the key NULL rather than filling it later, which flattens a hierarchy into a shape the application may never make.

**Explicit ids collide with sequences.** In Postgres, an explicit value in an identity column does not move its sequence, so the next insert by the application hits a duplicate key; the fix is `setval` past the highest id ([pgsql-bugs 18886](https://www.postgresql.org/message-id/18886-7a7ebc1b03f6ad9c%40postgresql.org), search snippet). H2's behaviour in each compatibility mode was not checked.

**Composite and polymorphic keys need more than a registry.** DOMINO found that keeping a key distinct "may destroy its foreign key reference", so its two operators loop until they agree ([Alsharif et al. 2018](https://aalshrif90.github.io/publications/files/domino.pdf)). Polymorphic `(type, id)` references are invisible to the schema: Tonic says they "must" be added by hand, and a Greenmask issue reports several polymorphic references on one table silently dropping most rows ([Tonic docs](https://docs.tonic.ai/app/generation/subsetting/subsetting-foreign-keys); [Greenmask issue 396](https://github-users.yhajoa.workers.dev/GreenmaskIO/greenmask/issues/396), search snippet).

**The endpoint itself has preconditions.** It may need its own parents, a state-machine column in the right state, a logged-in role, or a value only the application can hash. Several endpoints may insert into one table, each leaving different columns filled.

**Rows made directly can be invisible.** `@SoftDelete` and `@SQLRestriction` add a constant predicate to every query on an entity; a partitioned tenant setup adds `tenant_id = ?` from the session ([Hibernate 6.6 guide](https://docs.hibernate.org/orm/6.6/userguide/html_single/Hibernate_User_Guide.html)). A row inserted without the right flag or tenant exists and is never found.

**Fresh unique values can collide** with values the application generates itself.

### Concrete improvements

1. **Take each new id from the generated keys the driver recorded** for the INSERT the endpoint caused. This needs no parsing of the response, works for forms that redirect, and gives composite keys whole.
2. **Choose among producers by evidence**: prefer the endpoint whose INSERT filled the most columns with no constraint error, and record the others.
3. **Check every creation.** The expected INSERT appears, no SQLState in class 23 (integrity) follows, and a later read of the row returns it.
4. **Copy direct inserts from a template row**: a row of that table the application itself wrote in an explored run, with the registry's keys and fresh unique values swapped in. Generate only what no template covers, and flag such rows in the report.
5. **Copy constant predicates into direct inserts.** If every query on a table carries `deleted = 0` or `tenant_id = ?`, the inserted row gets that value.
6. **Let the stand-in generate ids**, and reset every sequence after any load with explicit ids.
7. **Break cycles with NULL then UPDATE.** With no nullable key, use deferred constraints in one transaction if H2 supports them in the dialect, and otherwise stop and ask a person.
8. **Draw unique values from the unique value markers' space**, so they can't collide with the application's own values and are still traceable in the SQL.

## Step 4: "no names" needs a precise definition and a ranked list of other sources

### What the evidence supports

Name matching is the weak point the field itself names. Kim et al. recommend inferring producer-consumer links "rather than name-matching heuristics", though their alternative (text similarity, NLP, machine learning) still reads names ([Kim et al. 2022](https://ar5iv.labs.arxiv.org/html/2204.08348)). Observed SQL is a different kind of evidence, and no tool in that study uses it to choose producers.

Name-free discovery of references has a long history. Premerlani and Blaha (1993) found references "by an analysis of join conditions in queries and view definitions", and Petit et al. extracted inclusion dependencies "by analyzing the equi-join queries embedded in application programs" ([Petit et al. 1996](https://perso.liris.cnrs.fr/jean-francois.boulicaut/icde96.pdf), search snippet; [survey of reverse-engineering methods](https://informatica.vu.lt/journal/INFORMATICA/article/363/file/pdf), search snippet). Patents describe treating a single join in logged SQL as a candidate key pair, raising confidence as it recurs ([US 10,592,482](https://image-ppubs.uspto.gov/dirsearch-public/print/downloadPdf/10592482)). Hibernate joins on its mapped association columns, so recorded joins stand in well for the ORM's mapping even where the DDL declares nothing.

### What the evidence challenges

**Every tool needs a source of references the schema lacks.** Tonic: "Without foreign keys, Tonic Structural does not know how to navigate the relationships in your data" ([Tonic docs](https://docs.tonic.ai/app/generation/subsetting/subsetting-foreign-keys)). Jailer lets users define associations not in the database ([Jailer FAQ](https://wisser.github.io/Jailer/faq.html)). Greenmask uses virtual references.

**Data-based discovery yields many false candidates.** Inclusion dependencies "usually contain many false positives due to spurious set inclusions" ([Rostin et al. 2009](https://hpi.de/oldsite/fileadmin/user_upload/fachgebiete/naumann/publications/2009/WebDB09_crc.pdf), search snippet), and a value-overlap patent warns of "many false foreign keys" from shared numeric values ([US 8,082,243](https://image-ppubs.uspto.gov/dirsearch-public/print/downloadPdf/8082243)). "There is no formal way to show that all and only the true undeclared foreign keys were found" ([Hainaut et al. 2002](https://staff.info.unamur.be/dbm/Documents/Publications-LIBD/Ouvrages-Web/Database-Reverse-Engineering/DBRE-2002.pdf), search snippet).

**A join has no direction.** It says two columns match, not which is the parent.

**The line is blurry.** EvoMaster maps entities to tables by Hibernate's naming rules ([Arcuri, Zhang and Galeotti 2023](https://ar5iv.labs.arxiv.org/html/2309.08360)). That is declared mapping, not a guess, but it uses names.

### Concrete improvements

1. **Define what is banned**: guessing a link from the similarity of two identifiers. Declared metadata (schema keys, ORM mappings, OpenAPI links, `Location` headers) and observed data flow are allowed.
2. **Rank the sources, and record each edge's source**: declared foreign key; ORM mapping; join in the recorded SQL; read-then-bound value flow; inclusion dependency on the stand-in's own data, as a candidate only; a person's declaration in a file.
3. **Take direction from the schema**: the side that is a primary key or UNIQUE is the parent.
4. **Recognise polymorphic references by shape**: the same column pair bound with a constant type and ids that match different tables' keys under different constants.
5. **Match UI options to rows.** A `<select>`'s option values that equal the values a column returned in the same GET request's SELECT link that field to that table. The submit's INSERT, binding the chosen value into a foreign-key column, confirms it. No published source does this, so it needs trying; options cached from an earlier request or filled by script will defeat it.

## Failure modes, how each shows, and what to do

| Failure mode | How it shows in the SQL record | What to do |
|---|---|---|
| Transformed values | A bound value close to, but not equal to, a unique value marker | Rule ladder; hash rules; read-then-bound chains; leave the rest unlinked |
| Hibernate flush order and batching | INSERTs at commit, out of call order; one statement, many parameter sets | Window to commit; read each parameter set of a batch |
| Caches | Expected SELECT missing | Caches off in local start; "no SQL" means unknown |
| Sequences | A bound id no field matches, after a sequence call | Mark as generated; take ids from generated keys; reset after loads |
| Composite keys | Several key columns bound together | Registry keyed by the whole key; DOMINO-style repair loop |
| Polymorphic keys | Constant type beside a key bound with ids from several tables | Detect by shape; registry by (type, table) |
| Soft deletes | Same constant predicate on every query of a table; updates instead of deletes | Copy the constant into direct inserts |
| Multi-tenancy | `tenant_id = ?` bound from no request field | Mark as session value; copy into direct inserts |
| Undeclared references | Joins and value flows between columns with no declared key | Ranked sources; a person's declaration |
| Business rules | 4xx or a rolled-back insert with valid keys | Templates from rows the application wrote; endpoint first |
| Background jobs | SQL on another thread, or after the response | Record threads; quiet gap; request id through executors |
| Zero rows | `next()` false at once; `COUNT(*)` of 0; update count 0 | Count in the driver's ResultSet; read count values; treat update count 0 as "not found" |
| Constraint failures | `SQLException` with SQLState in class 23 and a constraint name | Record at the statement; with batches, the batch only |

**Zero rows are visible only at the result set.** EvoMaster "analyzes all executed SELECT commands, to see which ones return no data" and inserts rows to satisfy their WHERE clauses ([Arcuri, Zhang and Galeotti 2023](https://ar5iv.labs.arxiv.org/html/2309.08360)). An empty lookup before a 404 is only a probable cause, since applications also look up optional data. The causal test is better: insert a row that matches the empty lookup's WHERE, rerun the request, and see whether the response changes. Use the time-order guess only to choose which lookup to try first. A swallowed exception that responds 200 with an error page, or a 500 from a later null, defeats status-code attribution.

**Recording bound values is a privacy question.** Neither P6Spy nor datasource-proxy masks values in general ([P6Spy docs](https://p6spy.readthedocs.io/en/latest/configandusage.html); [datasource-proxy guide](https://jdbc-observations.github.io/datasource-proxy/docs/current/user-guide/index.html)). H2 keeps only the password out of its trace ([H2 Features](https://www.h2database.com/html/features.html)). Record values only in local-start runs against stand-in data, as the plan says, and commit only links, rules and value shapes.

## A fast regression harness counts reach, not only coverage

The literature measures line, branch and method coverage with JaCoCo, unique 500 errors grouped by stack trace, and, for forms, state coverage and pass rate ([Kim et al. 2022](https://ar5iv.labs.arxiv.org/html/2204.08348); [Alian et al. 2024](https://arxiv.org/html/2402.00950v2)). In Kim et al.'s ten-tool study, the best tool, white-box EvoMaster with its SQL handling, reached **52.76% line coverage**, 7 to 20 points ahead of every black-box tool; the study does not separate the SQL part's effect. FormNexus with GPT-4 submitted **83% of forms** successfully, against 3% for Crawljax. Black-box criteria add operation, parameter and status-code coverage ([Martín-López et al. 2019](https://idus.us.es/handle/11441/133650); [Restats](https://arxiv.org/pdf/2108.08209), both search summaries). None measure database reach, and EMB, the standard corpus, has no server-rendered applications ([EMB](https://github.com/WebFuzzing/EMB)).

A harness for this explorer should run each application in a small fixed set from the same baseline snapshot, and approve these counts, failing on a drop:

| Measure | Why |
|---|---|
| Endpoints reached with a 2xx, or a redirect after a POST, by kind (API operation, form submit, link) | The plan's goal |
| Share of requests that succeed | Kim et al.'s first cause of missed code is invalid values |
| Inner tables inserted into, out of all inner tables, and in foreign-key order | Shows step 3 working |
| Foreign-key fields filled from the registry, and inserts with a constraint error | Shows the registry working |
| Fields linked to a column, and by which rule | Shows step 1's reach and where changes defeat it |
| Rows made by direct insert, out of all rows made | Each one is a gap in the endpoint-to-SQL mapping |
| Distinct normalised statements, and tables read or written | Database coverage with no JaCoCo run |
| Unique 500 errors by stack trace | The literature's fault measure |
| The same endpoints and tables across two or three runs | Exposes state leaks and flaky ordering |
| Time taken | It has to stay fast |
| Line and branch coverage, less often | The measure others report |

## The starting point, and what a real schema showed

### What the research led us to expect

The plan started from what the tools and the literature do: order the rows by the schema's declared foreign keys,
parents first, as Jailer, DbUnit and DOMINO do; read the API document for each request's required fields; and link a
field to a column by the value it carries. The same literature warns that a schema and a document describe less than
the code does:

* Database reverse engineering has assumed for thirty years that declared keys are incomplete. Premerlani and Blaha
  (1993) recovered references from the joins in queries, and Hainaut et al. (2002) and Cleve et al. (2011) from the SQL
  that programs send, because the schema leaves them out (see [Discovering undeclared references](#discovering-undeclared-references)).
* A survey of the schemas of 512 open-source projects on MySQL and Postgres found referential integrity rarely used
  ([Coelho et al.](https://hal.archives-ouvertes.fr/hal-00742605), search snippet).
* API documents diverge from their code as well. A study of OpenAPI documents' quality reports earlier work by Hosono
  et al. finding that about half of published documents disagree with their implementation; the paper gives the
  figure both as "more than half" and as "nearly half" ([OASQuali, ICWE 2026](https://pure.unamur.be/ws/portalfiles/portal/117930359/icwe26-oasquali-accepted.pdf),
  search snippet). A paper on faults in OpenAPI documents reports a 40% error rate when a correct client called the
  real APIs of 91 documents ([Fault injection in OpenAPI specifications](https://arxiv.org/pdf/2607.12101), search
  snippet).

So the plan expected gaps. A real application showed which gaps stop the explorer, and how often.

### What one real application showed

Fineract is a lending platform of 224 tables, with a generated OpenAPI document of 948 operations.

| What the plan relied on | What the application has | What stopped, and what the explorer does now |
|---|---|---|
| Declared foreign keys give the order of creates | 583 foreign keys, 232 of them nullable. A loan's product is nullable, and the code rejects a loan without one | Creates are ordered by the lookups the SQL shows a request needed: the prerequisite map |
| The SQL a request causes shows every table it depends on | A center's delete was blocked by a foreign key from a table that no statement in the run named, so the explorer never knew the table | Listed in the report with the blocked request; not yet ordered for |
| The document lists each request's required fields | 59 of 1,559 schemas mark any field required. The loan create lists 66 properties and no `required` list | A 400 naming a field as missing makes it required. Each such field gets a test expected to fail |
| The document lists the fields a request takes | It lists fields the code rejects: "The parameter buyDownFeeCalculationType is not supported." | The field is dropped from the route's tries, and gets a test expected to fail |
| Rules between fields are in the document | The document uses none of `oneOf`, `anyOf`, `not`, `dependentRequired` or `discriminator`. Rules between fields are in the code only | Found by halving the fields sent; a test expected to fail for each pair confirmed |
| A row in the table is enough | A read by external id needs a loan whose external id is set. The column is filled only by an optional field no try had sent | A [coverage chop](../GLOSSARY.md#coverage-chop) sends every optional field after a create's first 2xx, so each field's column is mapped |
| Rows made stay made | Deletes the explorer sent again for more SQL removed the rows other routes waited on | A route that deletes stops after its first 2xx |

On a whole run of the API document, 462 of 956 routes reached a 2xx and 494 never did. Most of the 494 got a 404:
the row they named was never made. Reading their requests against the application kept running, and recreating each
failure in a small application of three tables in the explorer's own tests, found the faults in the explorer that the
last three rows of the table describe.

### What follows for the technique

* The schema and the document are where the explorer starts, and the SQL each request causes is what it trusts. Where
  the two disagree, the SQL decides the order, and the disagreement is reported.
* Each disagreement is a finding for the team, kept in the build as a test expected to fail, and not a reason to stop.
* An explorer that only follows the declared schema would have stopped on most of the 494 routes. The measure of the
  technique on a real application is how many of those it reaches once the SQL leads.

## Revised plan

1. **Record.** In local-start runs only, airgap's driver records per request: each statement, its typed bound values, generated keys, update counts, row counts per result set, result-set values read, SQLState and constraint name on failure, and the thread. The window runs from request start to response end, including view rendering and commit. Requests go one at a time with a quiet gap. Second-level and query caches are off.
2. **Send unique value markers.** The explorer sends a unique value marker of its type in every data field, and copies framework state (flow keys, view state, `_eventId*`, CSRF tokens) from the last page.
3. **Map.** For each endpoint (API operation, form submit, link, or a whole flow whose INSERTs come at its end): tables inserted, updated, deleted and read; for each field, the column it reached and the rule that matched; for each other bound value, where it came from (generated key, result-set value, sequence, or unexplained).
4. **Find references.** Declared keys, then ORM mappings, then joins in the SQL record, then read-then-bound value flows, then a person's declarations. Each edge records its source. Polymorphic pairs are found by shape. Direction comes from keys and UNIQUE columns.
5. **Classify.** Condense cycles and ignore self-loops. Reference tables are those the explored behaviours read but never write, with in-degree as a second signal. A person can override in the project's settings.
6. **Build the baseline.** Fill reference tables with the rows the application writes at start, plus one row per literal its SQL compares against, plus at least one row each. Keep their keys in the registry, by table and full key. Snapshot the baseline with its sequences.
7. **Create inner rows.** In foreign-key order, call the endpoint the endpoint-to-SQL mapping names as producer, keys filled from the registry, unique values from the unique value markers' space. Take the new key from the generated keys. Check: the INSERT ran, no class 23 error, a later read finds the row.
8. **Fall back.** Where no endpoint inserts, insert directly from a template row the application wrote, with constant predicates (soft-delete flags, tenant) copied in, and flag the row. Let the stand-in generate ids; reset sequences after any explicit id.
9. **Break cycles.** NULL then UPDATE; deferred constraints where H2 in the dialect supports them; otherwise stop and ask.
10. **Attribute failures.** An empty lookup or update count of 0 before an error is a candidate cause; confirm it by inserting a matching row and rerunning.
11. **Restore.** Restore the baseline snapshot before each exploration and each generated test.
12. **Measure.** Run the harness on the fixed set and approve its counts.

## Decisions that each warrant a decision record

| Decision | Options considered | Recommendation |
|---|---|---|
| How parameters are mapped to columns | Full taint tracking (Galette); plain value matching; unique value markers of each type with a rule ladder | Unique value markers with a rule ladder; Galette only as a spike for one hard case |
| Where the SQL is recorded, and what | P6Spy or datasource-proxy; H2's trace; airgap's own driver | Own driver: typed values, generated keys, row and update counts, result values, SQLState |
| The request window | A time window; the request thread; a request id carried through executors | Thread plus request id, one request at a time with a quiet gap, through commit and view rendering |
| Caches during exploration | Leave on; turn off; record cache hits | Off in local-start runs; "no SQL" means unknown |
| What a reference table is | Outermost by foreign keys; read-only in the run plus in-degree; a person declares | Read-only in the run plus in-degree, after condensing cycles; a person can override |
| Where reference values come from | Generated from the schema; literals in the SQL; rows written at start; a person's script | Rows written at start, then literals, then generated, with a person's script for what none covers |
| How inner rows are made | Direct insert first (as EvoMaster); endpoint first; endpoint only | Endpoint first, direct insert from template rows as a flagged fallback |
| Where ids come from | Chosen ids with sequences reset; generated by the stand-in and recorded | Generated and recorded from generated keys; reset sequences only for fixed baselines |
| Breaking cycles | Leave NULL (Tonic); NULL then UPDATE (Neosync, Jailer); deferred constraints; constraints off; stop and ask | NULL then UPDATE; deferred constraints next; then stop and ask; never turn constraints off |
| Undeclared references | Name matching; inclusion dependencies; joins and value flow; a person's declarations | Declared, ORM, joins, value flow, a person's declarations, in that order; inclusion dependencies as candidates only |
| What "no inference from names" bans | All use of names; only similarity guesses | Ban similarity guesses; allow declared metadata and observed flow |
| Recording bound values | Every run; local-start runs only; committed as values | Local-start runs only; commit links, rules and shapes, never values |
| Resetting state | Fresh machine per run; delete from touched tables; restore a snapshot | Restore the baseline snapshot, sequences included, before each exploration and test |
| Framework state in requests | Treat as data; copy from the last page | Copy; classify by whether the value reaches SQL, not by name |
| Multi-step flows | Each submit is an endpoint; the flow is one endpoint | The flow is the producer when its INSERTs come at the end |
| Attributing errors to SQL | Last empty lookup before the error; insert a matching row and rerun | Time order to pick a candidate; rerun to confirm |
| The harness | Code coverage only; database reach plus coverage | Database reach every run, coverage less often, approved per application |

## Open questions

1. How often does each transformation occur in old Java applications? No source measures it, so the rule ladder's order is a guess until a trial counts it.
2. Does H2 support deferrable foreign keys in each dialect, and how do its identity columns behave after explicit inserts in Postgres, Oracle and SQL Server modes?
3. How does EvoMaster order inserts for foreign keys, and does it reuse rows already present? The TOSEM 2020 paper was not read, and the note on its `SqlInsertBuilder` is from memory.
4. Can the agent carry a request id through an application's own thread pools on JDK 8 to 25 without new risk?
5. How many read-only tables in a run are really reference data, and how many are just tables the explored behaviours never reached?
6. How well does matching `<select>` options against a page's SELECT results work on real server-rendered applications, given cached lists and script-filled options?
7. How many undeclared references do joins and value flow recover in practice? No measurement was found.
8. What share of 4xx and 5xx failures in explored runs comes from missing parent rows or reference data, against bad values? No study splits them.
9. Is a unique value marker acceptable to every validation the application runs, or will some fields need values from a template row?
10. How should the plan handle stored procedures, where only IN parameters are visible?

## Conclusion

The plan's real novelty is using the database as the source of truth for dependencies between requests. Black-box tools read names; EvoMaster reads the SQL but then writes rows itself. Combining the observed producer with a registry of keys is a third path, and it is the only one that applies to server-rendered pages with no API document. The weakest assumption is not the SQL linking, which has clear fixes, but the idea that the schema's shape alone says which tables are reference data. What the application reads and never writes is a better guide, and it comes from the same SQL record at no extra cost. The next step is a measured trial: count, on an application tried, how many fields link by exact match, by a rule, or not at all, and how many rows needed a direct insert. Those two numbers will settle most of the open questions.

## References

Each entry gives title, authors, year, URL, and how it was consulted. "Read" means the primary page or text was read. "Read in part" means some sections were read. "Abstract or record only" means only the abstract page or a bibliographic record was read. "Search snippet" means only a search engine's summary was seen. "Search result only" means the source was listed in search results and not used for any claim.

### Search-based and REST API test generation

1. Andrea Arcuri, Man Zhang, Juan Pablo Galeotti. "Advanced White-Box Heuristics for Search-Based Fuzzing of REST APIs." arXiv 2309.08360, 2023. https://ar5iv.labs.arxiv.org/html/2309.08360 ; https://arxiv.org/abs/2309.08360v1 — Read in full.
2. Andrea Arcuri, Juan P. Galeotti. "Handling SQL Databases in Automated System Test Generation." ACM TOSEM 29(4), article 22, 2020. https://dx.doi.org/10.1145/3391533 ; https://www.researchgate.net/publication/342726276_Handling_SQL_Databases_in_Automated_System_Test_Generation — Not read (ACM 403; other copies 403 or 404); search snippets only.
3. Andrea Arcuri, Juan P. Galeotti. "SQL data generation to enhance search-based system testing." GECCO 2019, pp. 1390-1398. https://api.openalex.org/works/doi:10.1145%2F3321707.3321732 ; https://sig.sigevo.org/TOC-GECCO-2019-SBSE ; https://doi.org/10.1145/3321707.3321815 — Bibliographic record only. The notes give two different DOIs (10.1145/3321707.3321732 and 10.1145/3321707.3321815); not reconciled.
4. Man Zhang, Bogdan Marculescu, Andrea Arcuri. "Resource and dependency based test case generation for RESTful Web services." Empirical Software Engineering 26, article 76, 2021. DOI 10.1007/s10664-020-09937-1. https://link.springer.com/content/pdf/10.1007/s10664-020-09937-1.pdf — Login wall; search snippet only.
5. Man Zhang, Andrea Arcuri. "Enhancing Resource-based Test Case Generation for RESTful APIs with SQL Handling." SSBSE 2021, LNCS 12914. https://conf.researchr.org/details/ssbse-2021/ssbse-2021-papers/7/Enhancing-Resource-based-Test-Case-Generation-For-RESTful-APIs-with-SQL-Handling ; https://core.ac.uk/download/492702026.pdf — Event page and search snippets; PDF 403.
6. Andrea Arcuri, Juan P. Galeotti. "Enhancing Search-based Testing with Testability Transformations for Existing APIs." ACM TOSEM 31, 2022 (accepted 2021). https://dx.doi.org/10.1145/3477271 ; https://ri.conicet.gov.ar/handle/11336/204622 — Abstract or record only.
7. Andrea Arcuri et al. "EvoMaster: A Search-Based System Test Generation Tool." Journal of Open Source Software, 2021. https://www.theoj.org/joss-papers/joss.02153/10.21105.joss.02153.pdf — Read for one statement; depth not recorded.
8. Andrea Arcuri. "EvoMaster: Evolutionary Multi-context Automated System Test Generation." ICST 2018 tool paper; arXiv 1901.04472, 2019. https://arxiv.org/pdf/1901.04472 — Search result only.
9. EvoMaster project. "Write an EvoMaster driver" (docs/write_driver.md). GitHub, current. https://raw.githubusercontent.com/WebFuzzing/EvoMaster/master/docs/write_driver.md — Read.
10. EvoMaster project. EvoMaster repository. GitHub, current. https://github.com/WebFuzzing/EvoMaster — Search result only.
11. Man Zhang, Andrea Arcuri et al. "White-box Fuzzing RPC-based APIs with EvoMaster: An Industrial Case Study." arXiv 2208.12743, 2022. https://arxiv.org/pdf/2208.12743 — Search snippet only.
12. Andrea Arcuri, Man Zhang et al. arXiv 2208.03988, 2022, recorded under two titles: "Fuzzing Microservices: A Series of User Studies in Industry on Industrial Systems with EvoMaster" and "Fuzzing Microservices In Industry: Experience of Applying EvoMaster at Meituan". https://arxiv.org/pdf/2208.03988 ; https://arxiv.org/html/2208.03988v2 — Search result only; not read.
13. Andrea Arcuri, Man Zhang, Amid Golmohammadi, Asma Belhadi, Juan P. Galeotti, Bogdan Marculescu, Susruthan Seran. "EMB: A Curated Corpus of Web/Enterprise Applications and Library Support for Software Testing Research." ICST 2023. https://github.com/WebFuzzing/EMB — Search snippet and repository.
14. Myeongsoo Kim, Qi Xin, Saurabh Sinha, Alessandro Orso. "Automated Test Generation for REST APIs: No Time to Rest Yet." ISSTA 2022, pp. 289-301. https://ar5iv.labs.arxiv.org/html/2204.08348 ; https://arxiv.org/abs/2204.08348v2 ; https://conf.researchr.org/details/issta-2022/issta-2022-technical-papers/45/Automated-Test-Generation-for-REST-APIs-No-Time-to-Rest-Yet ; https://par.nsf.gov/biblio/10389431 — Read in full.
15. Myeongsoo Kim et al. ISSTA 2022 slides for the paper above. 2022. https://codingsoo.github.io/files/ISSTA%20Slides%202022.pdf — Consulted for the recommendations; depth not recorded.
16. Vaggelis Atlidakis, Patrice Godefroid, Marina Polishchuk. "RESTler: Stateful REST API Fuzzing." ICSE 2019; arXiv 1806.09739. https://arxiv.org/pdf/1806.09739 — Fetched; text not readable.
17. Microsoft. RESTler user guide, "Compiling". GitHub, current. https://raw.githubusercontent.com/microsoft/restler-fuzzer/main/docs/user-guide/Compiling.md — Read.
18. Schemathesis project. "Stateful testing" guide. Current. https://schemathesis.readthedocs.io/en/stable/guides/stateful-testing/ — Read.
19. S M Sadrul Islam Asif, James Chen, Kennett Puerto Diaz, Earl T. Barr, Mark Marron. "Independent Test Generation for RESTful APIs" (TECTON; earlier "BOSQTGEN"). arXiv 2510.19777, 2025, revised 2026. https://arxiv.org/abs/2510.19777 — Abstract only.
20. "SAINT" (LLM tests over an operation dependency graph). Authors not recorded. arXiv 2511.13305, 2025. https://arxiv.org/html/2511.13305v2 — Search snippet only.
21. "RESTifAI" (LLM happy-path generator). Authors not recorded. arXiv 2512.08706, 2025. https://arxiv.org/pdf/2512.08706v1 — Search snippet only.
22. Myeongsoo Kim et al. "LlamaRestTest: Effective REST API Testing with Small Language Models." arXiv 2501.08598, 2025. https://arxiv.org/html/2501.08598v1 — Search snippet only.
23. Alberto Martín-López, Sergio Segura, Antonio Ruiz-Cortés. "Test Coverage Criteria for RESTful Web APIs." A-TEST 2019. https://api.crossref.org/works/10.1145%2F3340433.3342822 ; https://idus.us.es/handle/11441/133650 — Search snippet only.
24. Davide Corradini, Amedeo Zampieri, Michele Pasqua, Mariano Ceccato. "Restats: A Test Coverage Tool for RESTful APIs." ICSME 2021 tool track. https://arxiv.org/pdf/2108.08209 — Search snippet only.
25. Amid Golmohammadi, Man Zhang, Andrea Arcuri. "Testing RESTful APIs: A Survey." ACM TOSEM, 2023; arXiv 2212.14604. https://arxiv.org/pdf/2212.14604 — Search snippet only.
26. IBM. "Inserting data into tables with referential constraints." IBM i 7.1 documentation, undated. https://www.ibm.com/docs/ssw_ibm_i_71/sqlp/rbafyrfinserting.htm — Lightly used; depth not recorded.

### Web UI exploration and form filling

27. Ali Mesbah, Arie van Deursen, Stefan Lenselink. "Crawling AJAX-based Web Applications through Dynamic Analysis of User Interface State Changes." ACM Transactions on the Web, 2012. https://people.ece.ubc.ca/amesbah/resources/papers/tweb-final.pdf ; https://repository.tudelft.nl/record/uuid:f7a5f58d-5d36-4105-8ac2-385c0f18cf1a — Abstract only; PDF not readable.
28. Ali Mesbah, Arie van Deursen. "Invariant-Based Automatic Testing of AJAX User Interfaces." ICSE 2009. https://people.ece.ubc.ca/amesbah/resources/papers/icse09.pdf — Search snippet only.
29. Ali Mesbah, Arie van Deursen, Danny Roest. "Invariant-Based Automatic Testing of Modern Web Applications." IEEE TSE, 2012. https://people.ece.ubc.ca/amesbah/resources/papers/tse11.pdf ; https://repository.tudelft.nl/file/File_8802233e-439d-4371-b50c-ffb8e943a16a?preview=1 — Search snippet only.
30. Danny Roest. MSc thesis on automated regression testing of AJAX web applications. TU Delft, around 2010. https://repository.tudelft.nl/file/File_fe720aff-bd45-4047-8199-b03b915d3baf — Search snippet only.
31. Arie van Deursen, Ali Mesbah, Alex Nederlof. Survey of crawl-based analysis of web applications. TU Delft report, around 2014. https://repository.tudelft.nl/file/File_faf7dcbf-8f88-4b62-b759-4025d76d5fcc?preview=1 — Search snippet only.
32. Yan Zheng, Yi Liu, Xiaofei Xie, Yepang Liu, Lei Ma, Jianye Hao, Yang Liu. "Automatic Web Testing Using Curiosity-Driven Reinforcement Learning" (WebExplor). ICSE 2021. https://arxiv.org/abs/2103.06018v1 — Abstract only.
33. "Leveraging Large Vision-Language Model for Better Automatic Web GUI Testing." Authors not recorded. arXiv 2410.12157, 2024. https://arxiv.org/html/2410.12157v1 — Search snippet only (source of the QExplore mention).
34. Parsa Alian, Noor Nashid, Mobina Shahbandeh, Ali Mesbah. "Semantic Constraint Inference for Web Form Test Generation" (FormNexus). ISSTA 2024; arXiv 2402.00950. https://arxiv.org/html/2402.00950v2 — Read in full.
35. Tao Li et al. "Leveraging Large Language Models for Automated Web-Form-Test Generation: An Empirical Study." arXiv 2405.09965, 2024. https://arxiv.org/abs/2405.09965v1 — Search snippet only.
36. LLM form filling with screen-transition and state graphs, generating Selenium scripts. Authors not recorded. arXiv 2506.02529, 2025. https://arxiv.org/abs/2506.02529v1 — Search snippet only.
37. "Finetuning LLMs for Automatic Form Interaction on Web-Browser in Selenium Testing Framework." Authors not recorded. arXiv 2511.15168, 2025. https://arxiv.org/html/2511.15168v1 — Search snippet only.
38. Local, privacy-preserving LLM web form filling. Authors not recorded. arXiv 2509.01527, 2025. https://arxiv.org/pdf/2509.01527v2 — Search snippet only.
39. William G. J. Halfond, Alessandro Orso. "Improving Test Case Generation for Web Applications Using Automated Interface Discovery." ESEC/FSE 2007. https://sites.cc.gatech.edu/home/orso/papers/halfond.orso.ESEC-FSE07.pdf — Search snippet only.
40. William G. J. Halfond, Saswat Anand, Alessandro Orso. "Precise Interface Identification to Improve Testing and Analysis of Web Applications." ISSTA 2009 (title and venue from general knowledge; search confirmed only the DOI prefix). https://unpaywall.org/10.1145%2F1572272.1572305 — Search snippet only.
41. "An Approach to Perform Automated Functional Testing in Database-Driven Applications." Authors not confirmed. Around 2015. https://www.researchgate.net/publication/280041622_An_Approach_to_Perform_Automated_Functional_Testing_in_Database-Driven_Applications — Search snippet only.
42. Spring. Spring Web Flow Reference Guide, sections 10, 13.14, 18.4.2, 19.5. Current. https://docs.spring.io/spring-webflow/docs/current/reference/ — Read.
43. Spring. Spring Web Flow API: `FlowExecutionKeyFactory` (3.0.x) and `FlowExecutionKey` (4.0.0). https://docs.spring.io/spring-webflow/docs/3.0.x/api/org/springframework/webflow/execution/FlowExecutionKeyFactory.html ; https://docs.spring.io/spring-webflow/docs/4.0.0/api/org/springframework/webflow/execution/FlowExecutionKey.html — Read.
44. Spring. Spring Web Flow API: `FlowResponseStateManager` (4.0.1). https://docs.spring.io/spring-webflow/docs/4.0.1/api/org/springframework/faces/webflow/FlowResponseStateManager.html — Read.
45. Matt Raible. "TSE: Designing Stateful Web Application." Blog, undated (older Web Flow version). https://raibledesigns.com/rd/entry/tse_designing_stateful_web_application — Read (informal source).
46. Alan Romano, Zihe Song, Sampath Grandhi, Wei Yang, Weihang Wang. "An Empirical Analysis of UI-based Flaky Tests." ICSE 2021. https://arxiv.org/pdf/2103.02669.pdf — Search snippet only.
47. Jesús Morán, Cristian Augusto, Antonia Bertolino, Claudio de la Riva, Javier Tuya. "FlakyLoc: Flakiness Localization for Reliable Test Suites in Web Applications." Journal of Web Engineering, 2020. https://journals.riverpublishers.com/index.php/JWE/article/download/3361/2219?inline=1 — Search snippet only.
48. "A Survey on Web Testing: On the Rise of AI and Applications in Industry." Authors not recorded. arXiv 2503.05378, 2025. https://arxiv.org/html/2503.05378v1 — Search result only.

### Test data generation and database subsetting

49. Ralf Wisser. Jailer README. GitHub, current (news item dated 2021). https://raw.githubusercontent.com/Wisser/Jailer/master/README.md — Read.
50. Ralf Wisser. Jailer FAQ. Undated. https://wisser.github.io/Jailer/faq.html — Read.
51. Ralf Wisser. Jailer: Exporting data. Undated. https://wisser.github.io/Jailer/exporting-data.htm — Search snippet only.
52. DbUnit project. API: `DatabaseSequenceFilter`. Undated. https://www.dbunit.org/apidocs/org/dbunit/database/DatabaseSequenceFilter.html — Read.
53. Manuel Laflamme / DbUnit project. API: `CyclicTablesDependencyException`. Undated. https://dbunit.org/apidocs/org/dbunit/database/CyclicTablesDependencyException.html — Search snippet only.
54. DbUnit project. Feature request 169, "Avoid CyclicTablesDependencyException". SourceForge, undated. https://sourceforge.net/p/dbunit/feature-requests/169/ — Search snippet only.
55. DbUnit mailing list thread on cyclic datasets. SourceForge, undated. https://sourceforge.net/p/dbunit/mailman/message/29577690 — Search snippet only.
56. openutils project. Commit message on excluding cyclic tables. SourceForge, 2007. https://sourceforge.net/p/openutils/mailman/message/2297266 — Search snippet only.
57. Database Rider project. Database Rider. GitHub, current. https://github.com/database-rider/database-rider — Search snippet only.
58. Tonic.ai. Tonic Structural docs: "Subsetting and foreign keys". Current. https://docs.tonic.ai/app/generation/subsetting/subsetting-foreign-keys — Read.
59. Neosync (Nucleus Cloud). Neosync docs: "Circular dependencies". Current. https://docs.neosync.dev/table-constraints/circular-dependencies — Search snippet only.
60. Neosync (Nucleus Cloud). Neosync docs: "Subsetting". Current. https://docs.neosync.dev/table-constraints/subsetting — Search snippet only.
61. Microsoft. "Finding circular foreign key references." Azure blog, undated. https://azure.microsoft.com/en-us/blog/finding-circular-foreign-key-references/ — Search snippet only.
62. Greenmask project. Greenmask docs: "Database subset". Current. https://greenmaskio.github.io/docs/database_subset — Search snippet only (404 when fetched).
63. Greenmask project. Greenmask blog: synthetic data and privacy. Undated. https://greenmaskio.github.io/blog/greenmask-synthetic-data-privacy — Search snippet only.
64. Greenmask project. GitHub issue 396 (multiple polymorphic virtual references), via a mirror. Undated. https://github-users.yhajoa.workers.dev/GreenmaskIO/greenmask/issues/396 — Search snippet only.
65. PostgreSQL.org news. Greenmask 0.2.9 to 0.2.17 release news. Undated. https://www.postgresql.org/about/news/pg_ivm-114-3259/ — Search snippet only.
66. Abdullah Alsharif, Gregory M. Kapfhammer, Phil McMinn. "DOMINO: Fast and Effective Test Data Generation for Relational Database Schemas." ICST 2018. https://aalshrif90.github.io/publications/files/domino.pdf (read, text extracted from the PDF) ; https://ieeexplore.ieee.org/document/8367032 (search snippet) ; https://eprints.whiterose.ac.uk/127821/ (search snippet) — Read in full.
67. Abdullah Alsharif et al. DOMINO presentation slides. 2018. https://aalshrif90.github.io/publications/files/Alsharif2018-presentation.pdf ; https://speakerdeck.com/gkapfham/domino-fast-and-effective-test-data-generation-for-relational-database-schemas — Search snippet only.
68. Abdullah Alsharif, Gregory M. Kapfhammer, Phil McMinn. STICCER (test suite reduction for schema tests). 2020. https://eprints.whiterose.ac.uk/id/eprint/230096/1/alsharif2020.pdf — Search snippet only.
69. Abdullah Alsharif. PhD thesis, University of Sheffield. Year not recorded. https://etheses.whiterose.ac.uk/id/eprint/27094/1/FinalThesisSubmission.pdf — Search result only.
70. Jeroen Castelein, Maurício Aniche, Mozhan Soltani, Annibale Panichella, Arie van Deursen. "Search-Based Test Data Generation for SQL Queries" (EvoSQL). ICSE 2018. https://repository.tudelft.nl/record/uuid:90a6431f-f78f-4ac3-bf87-c052cd9cd5d4 (search snippet) ; https://api.crossref.org/works/10.1145%2F3180155.3180202 (search result) ; https://www.academia.edu/82575619/Search_based_test_data_generation_for_SQL_queries (search result) — Search snippet only.
71. SERG-Delft. EvoSQL repository. GitHub, current. https://github.com/SERG-Delft/evosql — Read.
72. Jeroen Castelein. Master's thesis (EvoSQL). TU Delft, 2017. https://repository.tudelft.nl/record/uuid:3b7e2cc6-4810-44a9-a19a-3cc8a260d495 — Search result only.
73. EvoSQL appendix. Zenodo, 2018. https://zenodo.org/records/1166023 — Search result only.
74. rapiddweller. Benerator CE: "Using relational databases". Undated. https://www.github.com/rapiddweller/rapiddweller-benerator-ce/blob/development/doc/using_relational_databases.md — Search snippet only.
75. Devart. "Foreign Key (auto assigned) generator", Data Generator for MySQL. Undated. https://docs.devart.com/data-generator-for-mysql/basic-generators/fk-auto-assigned-generator.html — Search snippet only.
76. DATPROF. "Create a dependency". Undated. https://docs.datprof.com/privacy-training/create-a-dependency — Search snippet only.
77. Devart. "Populating tables with a circular reference", Data Generator for SQL Server. Undated. https://docs.devart.com/data-generator-for-sql-server/working-with-particular-cases/populating-tables-with-a-circular-reference.html — Search result only.
78. US patent 9996558. "Method and system for accessing a set of data tables in a source database." Inventors and year not recorded. https://image-ppubs.uspto.gov/dirsearch-public/print/downloadPdf/9996558 — Search snippet only.
79. Informatica. Test Data Management 10.5: "Classifying a data set table". Undated. https://docs.informatica.com/data-security-group/test-data-management/10-5/user-guide/working-with-test-data-warehouse/reset-a-data-set/classifying-a-data-set-table.html — Search result only.
80. Ralf Wisser / DZone. "Database subsetting with Jailer: a tutorial." Undated. https://dzone.com/articles/database-subsetting-with-jailer-a-tutorial — Search result only.
81. DEV Community. "PostgreSQL foreign key cycles in multi-tenant hierarchies: breaking circular dependencies." Author and year not recorded. https://dev.to/uaslimcreate/postgresql-foreign-key-cycles-in-multi-tenant-hierarchies-breaking-circular-dependencies-without-1624 — Search snippet only.
82. Tonic.ai. US patents 11636086 and 12182094, "Multi-database subsetting." Year not recorded. https://patents.google.com/patent/US11636086 — Search result only.

### Discovering undeclared references

83. Ziawasch Abedjan, Lukasz Golab, Felix Naumann. "Profiling relational data: a survey." VLDB Journal, 2015. https://hpi.de/oldsite/fileadmin/user_upload/fachgebiete/naumann/publications/2015/dataprofiling_main.pdf — Search snippet only.
84. J-M. Petit, F. Toumani, J-F. Boulicaut, J. Kouloumdjian. "Towards the Reverse Engineering of Denormalized Relational Databases." ICDE 1996. https://perso.liris.cnrs.fr/jean-francois.boulicaut/icde96.pdf — Search snippet only.
85. Survey of database reverse-engineering methods (citing Premerlani and Blaha 1993, Anderson 1994, Petit 1995). Authors and year not recorded. https://www.academia.edu/55862713/Selection_of_reverse_engineering_methods_for_relational_databases ; https://informatica.vu.lt/journal/INFORMATICA/article/363/file/pdf — Search snippet only.
86. Jean-Luc Hainaut et al. "Database Reverse Engineering." University of Namur, 2002. https://staff.info.unamur.be/dbm/Documents/Publications-LIBD/Ouvrages-Web/Database-Reverse-Engineering/DBRE-2002.pdf — Search snippet only.
87. Loup Meurice et al. Database access in Java. ICSME 2014. https://loupmeurice.github.io/publications/ICSME2014.pdf — Search result only.
88. Thorsten Papenbrock, Sebastian Kruse, Jorge-Arnulfo Quiané-Ruiz, Felix Naumann. "Divide & Conquer-based Inclusion Dependency Discovery" (BINDER). PVLDB 8(7), 2015. https://hpi.de/oldsite/fileadmin/user_upload/fachgebiete/naumann/publications/PDFs/2015_papenbrock_divide.pdf — Search snippet only.
89. Thorsten Papenbrock. PhD thesis, University of Potsdam. Year not recorded. https://publishup.uni-potsdam.de/files/40670/papenbrock_diss.pdf — Search result only.
90. HPI. Metanome IND algorithms (BINDER, SPIDER and others). Undated. https://hpi.de/en/database-group/projects/data-integration-projects/repeatability/data-profiling/metanome-ind-algorithms/ — Search snippet only. (SPIDER's own paper, by Bauckmann et al., was not retrieved.)
91. Falco Dürsch et al. "Inclusion Dependency Discovery: An Experimental Evaluation of Thirteen Algorithms." CIKM 2019. https://hpi.de/oldsite/fileadmin/user_upload/fachgebiete/naumann/publications/PDFs/2019_duersch_inclusion.pdf — Search snippet only.
92. Alexandra Rostin, Oliver Albrecht, Jana Bauckmann, Felix Naumann, Ulf Leser. "A Machine Learning Approach to Foreign Key Discovery." WebDB 2009. https://hpi.de/oldsite/fileadmin/user_upload/fachgebiete/naumann/publications/2009/WebDB09_crc.pdf — Search snippet only.
93. Meihui Zhang, Marios Hadjieleftheriou, Beng Chin Ooi, Cecilia M. Procopiuc, Divesh Srivastava. "On Multi-Column Foreign Key Discovery." PVLDB 2010. https://www.comp.nus.edu.sg/~ooibc/vldb10-pkfk.pdf — Search snippet only.
94. Lan Jiang, Felix Naumann. "Holistic Primary Key and Foreign Key Detection" (HoPF). 2020. https://hpi.de/oldsite/fileadmin/user_upload/fachgebiete/naumann/publications/PDFs/2020_jiang_holistic.pdf — Search snippet only.
95. Felix Naumann. HPI data profiling lecture slides: inclusion dependencies; semantics. 2017. https://hpi.de/oldsite/fileadmin/user_upload/fachgebiete/naumann/folien/SS17/DP_07_INDs.pdf ; https://hpi.de/oldsite/fileadmin/user_upload/fachgebiete/naumann/folien/SS17/DP_08_Semantics.pdf — Search snippet only.
96. US patent 10,592,482. "Method and system for identifying and analyzing hidden data relationships in databases." Inventors and year not recorded. https://image-ppubs.uspto.gov/dirsearch-public/print/downloadPdf/10592482 — Read.
97. US patent 10,685,042. "Identifying join relationships based on transactional access patterns." Inventors and year not recorded. https://image-ppubs.uspto.gov/dirsearch-public/print/downloadPdf/10685042 — Read.
98. US patent 8,082,243. "Semantic discovery and mapping between data sources." Inventors and year not recorded. https://image-ppubs.uspto.gov/dirsearch-public/print/downloadPdf/8082243 — Read.
99. US patents 11,275,767 and 10,706,075. "Analyzing application behavior to determine relationships between data." Inventors and year not recorded. https://image-ppubs.uspto.gov/dirsearch-public/print/downloadPdf/11275767 ; https://image-ppubs.uspto.gov/dirsearch-public/print/downloadPdf/10706075 — Consulted; depth not recorded.

### Direct inserts, fixtures and sequences

100. BigBinary. "Tricks and tips for using fixtures in Rails." Blog, undated. https://bigbinary.com/blog/tricks-and-tips-for-using-fixtures-in-rails — Search snippet only.
101. Myron Marston. factory_data_preloader README. GitHub, undated. https://github.com/myronmarston/factory_data_preloader — Search snippet only.
102. fixture_bot documentation. RubyDoc, undated. https://www.rubydoc.info/gems/fixture_bot — Search snippet only.
103. Rails discussion forum. "Databases allow bad foreign keys from Rails fixtures." Undated. https://discuss.rubyonrails.org/t/databases-allow-bad-foreign-keys-from-rails-fixtures/53603 — Search snippet only.
104. pgsql-bugs. "BUG #18886: identity duplicate key." 2025. https://www.postgresql.org/message-id/18886-7a7ebc1b03f6ad9c%40postgresql.org — Search snippet only.
105. pgsql-bugs. "BUG #14756: Inserting row with PK IDENTITY column fails 1st time." 2017. https://www.postgresql.org/message-id/20170724012517.1455.83097%40wrigleys.postgresql.org — Search snippet only.
106. PostgreSQL Global Development Group. PostgreSQL documentation: "Identity Columns". Current. https://www.postgresql.org/docs/19/ddl-identity-columns.html — Search snippet only.

### Taint tracking

107. Jonathan Bell, Gail Kaiser. "Phosphor: Illuminating Dynamic Data Flow in Commodity JVMs." OOPSLA 2014. https://par.nsf.gov/servlets/purl/10112170 — Read.
108. Jonathan Bell, Gail Kaiser. "Phosphor: Illuminating Dynamic Data Flow in the JVM" (artifact). SPLASH 2014. https://2014.splashcon.org/details/splash2014-artifacts/4/Phosphor-Illuminating-Dynamic-Data-Flow-in-the-JVM — Read.
109. Programming-Systems-Lab / gmu-swe. Phosphor README (retired). GitHub, current. https://github.com/gmu-swe/phosphor ; https://github.com/Programming-Systems-Lab/phosphor — Read.
110. Katherine Hough, Jonathan Bell. "Dynamic Taint Tracking for Modern Java Virtual Machines" (Galette). FSE 2025. https://conf.researchr.org/details/fse-2025/fse-2025-research-papers/13/Dynamic-Taint-Tracking-for-Modern-Java-Virtual-Machines ; https://jonbell-net.pages.dev/bibliography/galette.html — Abstract or record only.

### JDBC recording, H2 and Hibernate

111. H2 Database. "Features" (trace options). Current. https://www.h2database.com/html/features.html — Read.
112. H2 Database. `org/h2/message/Trace.java`, master branch. Current. https://raw.githubusercontent.com/h2database/h2database/master/h2/src/main/org/h2/message/Trace.java — Read.
113. jdbc-observations. datasource-proxy User Guide, version 1.11.1. Current. https://jdbc-observations.github.io/datasource-proxy/docs/current/user-guide/index.html — Read.
114. P6Spy. "Configuration and Usage." Current. https://p6spy.readthedocs.io/en/latest/configandusage.html — Read.
115. gavlyukovskiy. Spring Boot DataSource Decorator (P6Spy and datasource-proxy integration). GitHub, undated. https://github.com/gavlyukovskiy/spring-boot-data-source-decorator — Search result only.
116. Hibernate. Hibernate ORM 6.6 User Guide. Current. https://docs.hibernate.org/orm/6.6/userguide/html_single/Hibernate_User_Guide.html — Read in part (contents and some sections; flushing, caching, multitenancy and locking chapters not read in full).
117. Hibernate. Hibernate ORM 5.2 User Guide, "Flushing". https://docs.hibernate.org/orm/5.2/userguide/html_single/chapters/flushing/Flushing.html — Read.
118. hibernate-dev mailing list. "Question about current flush ordering." March 2017. https://lists.jboss.org/pipermail/hibernate-dev/2017-March/016041.html — Read.
119. Vlad Mihalcea. "A beginner's guide to Hibernate flush operation order." Blog, undated. https://vladmihalcea.com/hibernate-facts-knowing-flush-operations-order-matters/ — Consulted as a secondary source; depth not recorded.
120. Spring Boot project. Issue 47547, reconsider the open-in-view default. GitHub, undated. https://github.com/spring-projects/spring-boot/issues/47547 — Read.
121. Baeldung. "A Guide to Spring's Open Session in View." Undated. https://www.baeldung.com/spring-open-session-in-view — Consulted as a secondary source; depth not recorded.
