# Research: prior art for the explorer's five sources of evidence

A top-up to the research already in the repo. It covers what those documents leave out, for each of the five sources
of evidence in [Five ways to find what the code does](paper/chipping-away.md#five-ways-to-find-what-the-code-does):
the schema, each request's SQL, the error messages, the exception's frame in the bytecode, and the project's own tests
and example data. It doesn't repeat [the prior-art research](prior-art-research.md),
[the research on exploring an application](exploring-an-application-research.md),
[the research on the explorer's data from SQL](explorer-data-from-sql-research.md) or
[the research on a test's data](test-data-state-research.md).

Each claim links to what was read. "Abstract only" marks a source of which only the abstract or a summary page was
read. Counts from Fineract's source were taken from a checkout at commit `aae4feb292`.

## In short

| Source | Prior art found | What it changes |
|---|---|---|
| 1. The schema | Nothing new beyond EvoMaster's SQL handling. One tool seeds from database states developers wrote | Little: the outside-in order stays as planned |
| 2. Each request's SQL | One tool maps database calls to create, read, update and delete statically. No black-box tool links requests to tables | The finer grain, field to bound column, still has no prior art |
| 3. The error messages | Four black-box tools read 4xx responses, three of them with a language model | Reading messages is established. Handling a message with the wrong cause is not |
| 4. The exception's frame and the validators | Static and symbolic reading of validation code (Respector), a language model over the code (SAINT, MioHint), stack-trace-guided search (EvoCrash) | Close prior art exists. The recall it reached is low, so expect validator reading to find under half the rules |
| 5. The project's tests and data | Seeding EvoMaster from hand-written tests, test amplification, seeding from developer database states | Seeding from tests is known. Running a project's tests under recording to harvest SQL and bodies has no direct precedent found |

## 1. The database schema

[The SQL research](explorer-data-from-sql-research.md) already covers EvoMaster's SQL handling, DOMINO, subsetting
tools and the order of inserts. New here:

- **Linear constraints only.** EvoMaster "make[s] sure that all (linear) constraints are satisfied" when it inserts
  rows ([Arcuri, Zhang and Galeotti 2023](https://ar5iv.labs.arxiv.org/html/2309.08360)). A schema's checks are the
  part it handles; rules the schema leaves out are not.
- **Rules outside the schema cost coverage.** In the 19-API comparison, a 36-character token in one service failed
  because EvoMaster's random strings stop at 16 characters, and a regular expression the schema left out held back
  another ([Zhang and Arcuri 2023](https://ar5iv.labs.arxiv.org/html/2205.05325),
  [doi:10.48550/arXiv.2205.05325](https://doi.org/10.48550/arXiv.2205.05325)).
- **Developer database states as seeds.** DBGriller mutates the database states developers wrote for existing tests,
  and turns part of the application into a validity checker. In its study, existing tests with their developers'
  databases covered only 55% of the branches that depend on the database. It was tried on 9 Rails applications
  ([Yan, Nath and Lu, ICSE 2023](https://www.microsoft.com/en-us/research/publication/generating-test-databases-for-database-backed-applications/);
  [PDF](https://par.nsf.gov/servlets/purl/10447174)).
- **Non-relational stores.** EvoMaster added heuristics for MongoDB in 2025
  ([arXiv 2507.20848](https://arxiv.org/abs/2507.20848v1), abstract only). No newer paper on foreign-key ordering in
  REST testing was found.

## 2. Mapping each request to its SQL

- **Static mapping of database calls.** SAINT maps known database APIs to create, read, update and delete operations
  through CLDK, built on WALA, and adds these to its graph of operation dependencies. It is API-based, not
  schema-based ([Pan et al., ICSE 2026, arXiv 2511.13305](https://arxiv.org/html/2511.13305v1)).
- **Recording tests' calls.** AppMap records each test as a map and builds an OpenAPI document from the recordings,
  with "the schema of each request and response"
  ([AppMap](https://dev.to/appmap/automatically-generate-and-update-openapi-documentation-25p1)). Whether a recording
  holds the SQL, and its bound values, was not confirmed.
- **No black-box linking found.** A search for a method that links REST requests to tables without instrumenting the
  application found none; EvoMaster's SQL handling and its MongoDB work both need white-box access.

The unique value marker, bound in the driver Airgap owns, still has no prior art found.

## 3. Reading the error messages

[The paper](paper/chipping-away.md#how-this-compares-with-earlier-tools) compares Airgap only with RESTler,
Schemathesis and EvoMaster. Several black-box tools read the text of a failed response:

| Tool | What it reads | How it acts | Reported result |
|---|---|---|---|
| ARAT-RL ([Kim, Sinha and Orso, ASE 2023](https://arxiv.org/abs/2309.04583)) | Response bodies, as key and value pairs | Raises the weight of operations and parameters that fail, and reuses values from responses | 9.3, 2.5 and 2.4 times the bugs of RESTler, black-box EvoMaster and Morest on ten services ([full text](https://ar5iv.labs.arxiv.org/html/2309.04583)) |
| LlamaRestTest ([Kim et al., arXiv 2501.08598](https://arxiv.org/html/2501.08598v1)) | Parameter descriptions and server messages after repeated 4xx | Two fine-tuned 8B models: one gives values, one gives rules between parameters | Leaving out server responses cut branch coverage by 15.5%. 55.3% line coverage against EvoMaster's 45.3%, on 12 services |
| ASTRA ([Sondhi, Sharma and Saha, arXiv 2501.18145](https://arxiv.org/html/2501.18145v1)) | Each unique 4xx response | A language model sorts it into 14 kinds of constraint and adds the constraint to the specification; a 404 on an id means a producer must run first | 925 requests in all, against 343 for EvoMaster and over 188,000 for Morest; best line coverage on 3 of 11 APIs. About 22% of requests had empty responses |
| SAINT ([Pan et al., ICSE 2026](https://arxiv.org/html/2511.13305v1)) | A language model's summary of each 4xx | Plans up to two changes, compares the responses, and repeats until a 200 or a limit | Request fixing added 2.2 points of line and 8.4 of branch coverage in its ablation |
| AutoRestTest ([Stennett et al., arXiv 2411.07098](https://arxiv.org/abs/2411.07098)) | Responses, through agents for operations, dependencies, parameters and values | Reinforcement learning with a language model for values | First in all three categories of the SBFT 2026 REST league ([arXiv 2607.01063](https://arxiv.org/abs/2607.01063), abstract only) |

Two tools read the description's prose rather than responses:
[NLPtoREST](https://profs.scienze.univr.it/ceccato/papers/2023/issta2023.html)
([doi:10.1145/3597926.3598131](https://doi.org/10.1145/3597926.3598131)) and
[RESTGPT](https://ar5iv.labs.arxiv.org/html/2312.00894). On nine services RESTGPT reached 97% precision in rule
extraction, against 50% for NLPtoREST without its validation step and 79% with it, and valid values for 73% of
parameters.

What none of them handles: a message with the wrong cause. Each trusts the text. ASTRA's empty responses and
[dcFix](https://arxiv.org/abs/2510.25148v1)'s remark that error messages "typically lack the detail necessary" (abstract
only) are the nearest to the paper's last two rows.

## 4. Following the exception into the code, and reading validators

| Work | What it reads | What it finds | How well |
|---|---|---|---|
| Respector ([Huang, Motwani, Martinez and Orso, ICSE 2024](https://par.nsf.gov/servlets/purl/10537946), [doi:10.1145/3597503.3639137](https://doi.org/10.1145/3597503.3639137)) | Bytecode, through Soot: an interprocedural control-flow graph and symbolic path conditions to success and to error responses | Parameter constraints as OpenAPI keywords (`minimum`, `required`, `maxLength` and five more), others as SMT-LIB in an extension | 95.59% precision and 50% recall, averaged per API; 31 of the 111 constraints in all. Enumerations are not derived, as they need analysis of external libraries, which it skips |
| Adyen's case study ([Grent, Akimov and Aniche, ICSE-SEIP 2021](https://arxiv.org/abs/2102.00871)) | Documentation, and control flow in the code | Conditional requirements and allowed values | Documentation found 23% of constraints, code 53%, both 68%. Asks for a data-flow analysis that follows libraries and frameworks (abstract only) |
| SAINT ([Pan et al.](https://arxiv.org/html/2511.13305v1)) | An endpoint parameter's annotations, type and method body, by static analysis | Value constraints and rules between parameters, by a language model, using Martín-López's catalogue | No separate measure of constraint accuracy |
| MioHint ([Li et al., arXiv 2504.05738](https://arxiv.org/html/2504.05738v2)) | For a branch EvoMaster fails to cover: the method, its callers up to the request, and the def-use chain from the request | A language model's hint for the request, inside EvoMaster's search | Line coverage 48.51% to 53.46% on 8 services. Not tried on industrial services |
| EvoCrash ([Soltani, Panichella and van Deursen, TSE](https://doi.org/10.1109/TSE.2018.2877664)) | A crash's stack trace | Unit tests that reproduce it, by a search the trace guides | Reproduced more crashes than STAR, MuCrash and JCHARMING (search summary only) |
| Seeding in EvoSuite ([Rojas, Fraser and Arcuri, STVR 2016](https://eprints.whiterose.ac.uk/101955/), [doi:10.1002/stvr.1601](https://doi.org/10.1002/stvr.1601)) | Constants in the bytecode, values seen at run time, earlier tests | Inputs that pass comparisons with those constants | Seeding raised coverage on SF110 and Apache Commons |

Evidence that validators matter:

- **Rules between fields are common.** Of 40 APIs, 34 had rules between parameters; 633 rules in 248 of 2,557
  operations. "Requires" was 35% of them, "ZeroOrOne" 18%, "OnlyOne" and arithmetic or relational rules 17% each
  ([Martín-López et al., arXiv 2005.03320](https://ar5iv.labs.arxiv.org/html/2005.03320)). RESTest and IDLReasoner
  generate requests from such rules once a person has written them
  ([RESTest](https://idus.us.es/bitstream/handle/11441/133642/RESTest%20Black-Box%20Constraint-Based%20Testing%20of%20RESTful%20Web%20APIs.pdf?sequence=1)).
- **Validation in a library defeats white-box search.** In one service, constraints enforced by a third-party library
  and absent from the schema gave EvoMaster's fitness little to follow
  ([Zhang and Arcuri 2023](https://ar5iv.labs.arxiv.org/html/2205.05325)).
- **Fineract's validators are in its own code.** 183 of its main source files use `DataValidatorBuilder`, and 28 files
  call `isOneOfTheseValues` or `isOneOfTheseStringValues` 152 times. 100 main files carry Bean Validation annotations.
  [springdoc](https://springdoc.org/faq.html) puts some Bean Validation annotations into a generated document, so
  annotations may already be in Fineract's description where springdoc made it.

## 5. The project's own tests and example data

- **Hand-written tests as seeds for EvoMaster.** A TU Delft thesis extracted request sequences from hand-written tests
  and sampled new tests from them, which raised EvoMaster's coverage on two APIs
  ([de Vries 2020](https://repository.tudelft.nl/record/uuid:650d166c-9396-4d9f-94f7-50c10410d40c)). EvoMaster now
  has `seedTestCases`, experimental, taking a Postman collection; it also uses OpenAPI `example` values with
  probability 0.2 ([options](https://raw.githubusercontent.com/WebFuzzing/EvoMaster/master/docs/options.md)).
- **Amplifying existing tests.** Language models given one happy-path PetStore test, and later the OpenAPI document,
  raised path coverage from 7% to between 43% and 93%
  ([Bardakci, Demeyer and Beyazıt, arXiv 2503.10306](https://arxiv.org/html/2503.10306v2)). An industrial replication
  measures the effort to merge the amplified tests ([arXiv 2601.17903](https://arxiv.org/html/2601.17903v1), abstract
  only).
- **Developer database states.** DBGriller, in section 1, seeds from the databases existing tests set up.
- **Recording tests is fragile.** When Respector's authors ran AppMap on 15 APIs, it failed on 7: recording failed,
  the tests sent no requests, or the tests failed ([Huang et al.](https://par.nsf.gov/servlets/purl/10537946)).
- **Mining inserts from migrations.** No paper on harvesting `INSERT`s from migrations, fixtures or demo dumps as seed
  data was found. Practitioner guidance only covers adding test data in migrations
  ([Redgate](https://www.red-gate.com/hub/product-learning/flyway/adding-test-data-to-databases-during-flyway-migrations/)).
- **What Fineract holds.** 558 Java files under `integration-tests`, 322 Cucumber feature files in its end-to-end
  tests, 103 bulk-import classes, 2,857 Liquibase `<insert>` elements, and demo SQL dumps under `fineract-db/`.

## Benchmarks, and whether Fineract is in one

- **Fineract is in neither EMB nor its successor.** The Web Fuzzing Dataset lists 56 REST applications
  ([WFD](https://github.com/WebFuzzing/Dataset); [Sahin, Zhang and Arcuri, arXiv 2509.01612](https://arxiv.org/html/2509.01612v1)).
  The nearest in size with a relational database are familie-ba-sak (143,556 lines, 183 endpoints, PostgreSQL) and
  traccar (141,962 lines, 117 endpoints, H2); ocvn has 258 endpoints in 45,521 lines
  ([table](https://raw.githubusercontent.com/WebFuzzing/Dataset/master/statistics/table_wfd.md)). "Digital Banking" is
  2,835 lines.
- **White-box against black-box.** Over 19 APIs, white-box EvoMaster raised average line coverage from 45.4% to 52.9%;
  the best black-box figures were EvoMaster's 56.8% and Schemathesis's 54.5%, measured differently, so not directly
  comparable ([Zhang and Arcuri 2023](https://ar5iv.labs.arxiv.org/html/2205.05325)).
- **Large applications stay low.** With its advanced heuristics, white-box EvoMaster reached 23.1% on an industrial
  API of 17,039 lines, 37.1% on ocvn and 36.5% on genome-nexus, in an hour
  ([Arcuri, Zhang and Galeotti 2023](https://ar5iv.labs.arxiv.org/html/2309.08360)).
- **Static analysis with a language model against white-box search.** SAINT matched or beat white-box EvoMaster on
  the four applications with an OpenAPI document: line coverage +50.5% on features-service and +22.0% on
  genome-nexus, but application coverage 19.3% lower on LanguageTool ([Pan et al.](https://arxiv.org/html/2511.13305v1)).

No published figures for any tool on Fineract were found.

## What looks new

- **The field-to-column map from markers bound in an owned driver.** No tool found links a request's fields to the
  columns their values reached.
- **Reading code only at the frame where a request failed, deterministically, from outside the JVM.** Respector reads
  every endpoint statically and ahead of time; MioHint and SAINT pass code to a language model; EvoCrash searches.
  None found starts from the frame the running application recorded for a failed request and reads the keys that line
  used.
- **Treating a message as possibly wrong.** Every message-reading tool found trusts the message. Checking the message
  against the SQL record and the exception's frame, and recording a document mismatch when they disagree, was not
  found.
- **Running a project's own tests under the agent to harvest valid SQL and request bodies.** Seeding from tests exists
  (de Vries, EvoMaster's Postman seeds, DBGriller), but each takes requests or database states, not the SQL the tests
  caused.

## What to borrow

| From | Borrow | For |
|---|---|---|
| Respector | Its split of constraints into OpenAPI keywords and the rest; its list of which keywords code can show | Way 4's output, written as document mismatches |
| Martín-López's catalogue | Its seven kinds of rule between parameters | Naming the rules between fields the explorer finds |
| ASTRA | Its kinds of constraint in 4xx messages, and "a 404 on an id means make the parent first" | Way 3's message rules |
| MioHint | Its def-use chain from the failing line back to the request variable | Following a value further than the frame's own method |
| EvoSuite's seeding | Constants compared in the bytecode as candidate values | Codes with no allowed values, such as `chargeTimeType` |
| DBGriller | Small mutations of states developers wrote, checked by the application's own code | Making several rows from one row a test made |
| EvoMaster's `seedTestCases` | Taking seeds as a collection of requests | Way 5's harvested requests, if they are kept in a common form |

## Not confirmed

- Whether AppMap's Java recordings hold SQL with bound values.
- The ICST 2026 industrial report on RestTestGen and DeepREST by Corradini, Shin and Bianculli: the PDF failed to load.
- Whether LlamaRestTest ran EvoMaster black-box, as ARAT-RL's paper did.
- EvoCrash's figures come from a search summary; the TSE paper's text did not extract.
