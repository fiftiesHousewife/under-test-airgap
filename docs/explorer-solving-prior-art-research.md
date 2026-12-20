# Research: prior art for choosing a body inside the running application

For the maintainers. What exists before and beside the explorer's new core, which finds each path to an error site
from the bytecode and then chooses a body by checking those paths inside the running application. It also compares
the static-analysis frameworks that could replace the core's own walk over the bytecode. Gathered by an agent from
public sources; where a claim couldn't be confirmed, it says so. It doesn't repeat what is in
[the prior-art research](prior-art-research.md), [the evidence sources research](explorer-evidence-sources-research.md)
and [the exploring research](exploring-an-application-research.md): Respector, EvoMaster's white-box search, SAINT,
MioHint, EvoCrash, EvoSuite's seeding and Adyen's case study are covered there.

## The question

The core works in two halves.

| Half | Where it runs | What it does |
|---|---|---|
| Finding the paths | Outside the application, on its classes, with ASM | Walks from the handler into every method it calls, with method summaries, a symbolic value for each expression, a merged value where branches join, lambdas and interface calls followed to their implementations. Keeps each path to an error site as the branch conditions on it, over the body's fields, constants, fields of objects and calls |
| Choosing the body | Inside the running application, through the agent | A request with a marker runs a solver on the request's own thread. It evaluates each path's conditions against a candidate body with the application's real objects: its Spring beans, its rows through its own repositories, its settings, calling its methods by reflection. A repair loop changes the body (leaves a field out, sets it to a constant it is compared with, a value next to one, an enum's name, a date near one compared with) until no path to an error site holds. The chosen body is sent once |

Two questions follow:

1. **Is this new?** What work runs analysis inside a live application, finds paths to errors statically, or chooses
   inputs against a database's state without a request for each try?
2. **Should the walk use Soot, SootUp, WALA or another framework** in place of the hand-written ASM walk?

## In-vivo and live-state work

| Work | What it does | How it differs |
|---|---|---|
| In vivo testing: Invite (Murphy, Kaiser and others, Columbia) ([paper](https://core.ac.uk/download/161437446.pdf)) | Runs tests continuously inside the deployed application, from its live state, without changing that state. A Java framework, reported to run millions of tests a day on one instance | Runs tests a person wrote. Chooses no inputs |
| Groucho, and "In vivo test and rollback of Java applications as they are" (Bertolino, De Angelis, Miranda and Tonella, STVR 33(7), 2023) ([record](https://www.infona.pl/resource/bwmeta1.element.wiley-stvr-v-33-i-7-stvr1857), [tool paper](https://conf.researchr.org/details/icst-2020/icst-2020-Testing-Tool-Track/1/Run-Java-Applications-and-Test-Them-In-Vivo-Meantime)) | Starts a test session inside a running Java application, with no change to its code. Keeps the application's state apart by checkpoint and rollback | The same: a person writes the tests. Its rollback is the part that matters here |
| Field-based testing survey (Bertolino, Braione, De Angelis, Gazzola and others, ACM Computing Surveys) ([preprint](https://openportal.isti.cnr.it/data/2021/453662/2021_453662.preprint.pdf)) | 79 papers, sorted into online field testing, offline field testing and ex-vivo testing | None of the work it lists, as far as the abstract shows, solves for an input |
| S2E (Chipounov, Kuznetsov and Candea, ASPLOS 2011) ([paper](https://infoscience.epfl.ch/record/163071/), [journal](https://dslab.epfl.ch/pubs/s2e-tocs.pdf)) | "In-vivo multi-path analysis": symbolic execution inside the real software stack, binaries in a virtual machine, with only the code of interest run symbolically | Works on x86 and ARM binaries, not on a JVM's objects. Its idea of running only part of the system symbolically and the rest for real is the same idea as the core's |
| Combining unit-level symbolic execution and system-level concrete execution (Păsăreanu and others, ISSTA 2008) ([PDF](https://personal.utdallas.edu/~lxz144130/cs6301-readings/pasareanu-issta08.pdf)) | Concrete runs of the whole system gather a unit's real inputs, which make Symbolic PathFinder's unit-level tests more precise | The concrete state is recorded and fed to a separate symbolic run. The core evaluates in the live JVM itself |
| Carving differential unit tests from system tests (Elbaum and others, FSE 2006, TSE 2009) ([PDF](https://apps.dtic.mil/sti/pdfs/ADA459093.pdf)) | Serialises the state a unit sees during a system test, then replays the unit from that state | Captures state to replay it. Notes that carving the raw state of real programs is impractical, which is a reason to evaluate in place instead |
| Pex (Tillmann and de Halleux, TAP 2008) ([paper](https://www.microsoft.com/en-us/research/publication/pex-white-box-test-generation-for-net)) | Concolic execution of .NET code in its own process, on real objects, with a constraint solver choosing new inputs | Runs one test method many times, and stands in for the environment with mocks. Not a deployed application |

## Symbolic and concolic execution for web handlers

| Work | What it does | How it differs |
|---|---|---|
| SWAT (University of Lübeck; [repo](https://github.com/SWAT-project/SWAT), BSD-2-Clause; [docs](https://swat-project.github.io/docs); [SV-COMP 2024 paper](https://link.springer.com/chapter/10.1007/978-3-031-57256-2_28); [thesis](https://its.uni-luebeck.de/fileadmin/files/theses/MA_NilsLoose_VulnerablePathExplorationThroughDynamicSymbolicExecution.pdf)) | A Java agent instruments the application at load time and keeps a symbolic shadow of each run. Its example `spring-1` makes a Spring Boot controller's parameters symbolic in the running application. A separate explorer in Python keeps a tree of runs and asks Z3 for inputs that take new branches | **The closest tool found.** It too runs inside the live application through an agent. But it learns paths one run at a time, so each new input is a new request; it needs Z3 and its native libraries; and it explores branches for coverage and vulnerabilities rather than avoiding error sites |
| Jaint (Mues, Schallau and Howar, IFM 2020) ([PDF](https://aqua.cs.tu-dortmund.de/storages/aqua-cs/r/Publications/Mues2020JaintFrameworkUser_-_Jaint__a_Framework_for_User_Defined_Dynamic_Taint_Analyses_Based_on_Dynamic_Symbolic_Execution_of_Java_Programs.pdf), [dissertation](https://eldorado.tu-dortmund.de/handle/2003/41851)) | Concolic execution and taint analysis of Java web applications, on JDart, measured on the OWASP benchmark | Runs inside Java PathFinder, its own JVM, which can't host a Spring application with its database. [JDart](https://github.com/psycopaths/jdart) was last changed in 2019 |
| Symbolic PathFinder ([repo](https://github.com/SymbolicPathFinder/jpf-symbc)) | Symbolic execution by a separate bytecode interpreter on Java PathFinder | The same limit as JDart |
| Check 'n' Crash and DSD-Crasher (Csallner and Smaragdakis, ICSE 2005, ISSTA 2006) ([CnC](https://ranger.uta.edu/~csallner/cnc/), [DSD-Crasher](https://ranger.uta.edu/~csallner/dsd-crasher/)) | Static checking (ESC/Java) finds conditions that lead to an exception; a solver turns them into inputs; a generated test runs to confirm the exception happens. DSD-Crasher first infers from existing tests which inputs are meant, to drop warnings about the rest | **The nearest in structure:** static paths to exceptions, then a concrete check. The goal is the reverse (reach the exception, not avoid it), and the check is a unit test, not the live application |
| Snugglebug (Chandra, Fink and Sridharan, PLDI 2009) ([record](https://researchr.org/publication/ChandraFS09)) | Interprocedural weakest preconditions, computed backwards and on demand, with a call graph built as the analysis needs it, reusable summaries and its own simplifier. Used to check whether a bug report could happen | Computes "what must hold on entry for this statement to run" statically, which is what the core's paths hold. Whether it was built on WALA wasn't confirmed |
| STAR (Chen and Kim, TSE 2015) ([PDF](https://people.csail.mit.edu/hunkim/papers/chen-tse2015.pdf)) | Backward symbolic execution from a crash's frame to the conditions for the crash, then a sequence of calls that meets them | Starts from one crash site; the core starts from every error site under a handler |
| Chopped symbolic execution, Chopper (Trabish, Mattavelli, Rinetzky and Cadar, ICSE 2018) ([paper](https://core.ac.uk/download/152438786.pdf)) | Lets a person mark code to skip; skipped code runs only when its effect could be seen, found by static analysis while running | On C, through KLEE. Its idea, to leave code out until its effect matters, applies to the core's walk into libraries |
| Concolic testing of PHP web applications (Wassermann and others, ISSTA 2008; Apollo, Artzi and others, ISSTA 2008) ([Wassermann](https://researchr.org/publication/WassermannYCDIS08), [Apollo](https://people.csail.mit.edu/akiezun/ISSTA08-apollo.pdf)) | Concolic execution of a web application's request handling, with string constraints | PHP; a request, or an interpreter run, for each input |
| Hybrid fuzzing of web APIs (ICST 2024 NEXTA workshop) ([record](https://conf.researchr.org/details/icst-2024/nexta-2024-papers/6/Automated-Hybrid-Fuzzing-of-Web-APIs)) | Specification-based fuzzing combined with concolic fuzzing, for tight constraints | Abstract only was read; a request per try is assumed, not confirmed |

## Inputs chosen against a database's state

| Work | What it does | How it differs |
|---|---|---|
| Dynamic test input generation for database applications (Emmi, Majumdar and Sen, ISSTA 2007) ([record](https://dblp.org/rec/bibtex/conf/issta/EmmiMS07)) | Concolic execution that generates both a program's inputs and the database rows it needs | Makes rows; the core reads the rows that exist |
| Generating program inputs for database application testing (Pan, Wu and Xie, ASE 2011; journal version in Automated Software Engineering, 2015) ([record](https://bibtex.github.io/ASE-2011-PanWX.html), [journal](https://doi.org/10.1007/S10515-014-0158-Y)) | **Chooses program inputs for an existing database state**, with Pex: tracks how inputs reach the SQL sent, and how conditions on query results steer the program | The closest on the database side: inputs fitted to the live rows. Runs the program under a concolic engine, not inside a deployed application |
| Relational symbolic execution of SQL code (Marcozzi, Vanhoof and Hainaut, Science of Computer Programming 105, 2015) ([preprint](https://arxiv.org/pdf/1501.05265)) | Tables as relational symbols, SQL as constraints over them, solved with Alloy, for Java methods using JDBC | Small static methods; makes the database's rows |
| Reverse query processing (Binnig, Kossmann and Lo, ICDE 2007), QAGen (SIGMOD 2007) ([record](https://dfki.de/web/forschung/projekte-publikationen/publikation/14484), [PDF](https://dsl.cds.iisc.ac.in/~course/TIDS/papers/rqp.pdf)) | From a query and a wanted result, a database that would return it | Makes a database; no program |
| EvoSQL (Castelein and others, ICSE 2018) ([repo](https://github.com/SERG-Delft/evosql), Apache-2.0) | A genetic algorithm makes test rows that cover a query's conditions; 98.6% of 2,135 queries fully covered | Per query, not per request |
| EvoMaster's SQL handling (Arcuri and Galeotti, TOSEM 2020; Zhang and Arcuri) ([TOSEM](https://dx.doi.org/10.1145/3391533), [advanced heuristics](https://ar5iv.labs.arxiv.org/html/2309.08360)) | Traces every SQL statement, adds a goal for each query that returned no rows, and can insert rows directly with SQL | A request per try, guided by distances |
| Pointer analysis for database-backed applications (PLDI 2025, on Tai-e) ([Tai-e README](https://github.com/pascal-lab/Tai-e)) | Follows objects through the database in a static pointer analysis | Static only. Read from the project's news; the paper itself wasn't read |

## What looks new

As far as this research found, no published work does all of these together:

1. **Paths to every error site found statically, then evaluated inside the live, deployed application,** on the
   request's own thread, against its real beans, rows and settings, by calling its own methods.
2. **No request for each try.** SWAT, EvoMaster, Apollo and the concolic web tools each learn from a request or a
   run per input. The core sends one request, after choosing.
3. **A repair loop on the body in place of a constraint solver.** SWAT, Respector, Pex and Check 'n' Crash all use a
   solver (Z3, Pex's own, Simplify). The core needs no native library.

What is close:

| Close to | In what |
|---|---|
| SWAT | An agent in the running Spring application, with symbolic controller parameters |
| Pan, Wu and Xie | Inputs chosen for the database's existing state |
| Check 'n' Crash | Static conditions for an exception, checked by a concrete run |
| Snugglebug, STAR, Respector | Conditions computed back from a statement, interprocedurally |
| S2E, Păsăreanu and others | Symbolic work on part of the system, with the rest real |
| Invite, Groucho | Testing inside a deployed application's live state |

What to borrow:

| From | Borrow | For |
|---|---|---|
| Groucho | Checkpoint and rollback of the state a test session changes | A solve calls the application's own methods by reflection. Each solve's work should run in a transaction rolled back at its end, or be limited to methods shown to write nothing |
| Check 'n' Crash | Treat each static path as a warning until a concrete run confirms it | The one request sent is that confirmation; a path that held in the solver but not in the request is a defect in the walk |
| DSD-Crasher | Use existing tests to separate intended inputs from the rest | The project's own tests, run under the agent, as seeds for the repair loop |
| Snugglebug | A call graph built on demand, as far as the paths need, and summaries made general so they can be reused | Keeping the walk from reading every class the handler could reach |
| Chopper | Skip a callee until its effect could change a condition on the path | Library code the walk enters today |
| Pan, Wu and Xie | Track how a body's field reaches the SQL, and how a query's result steers the next branch | Paths whose conditions depend on rows |
| SWAT | Its way of making a Spring controller's parameters symbolic | A check of the walk's paths: run SWAT on a fixture and compare the branches it sees with the paths the walk found |

## Soot, SootUp, WALA and the others

Facts from each project's repository, read through GitHub's API and the projects' READMEs and documentation. Jar sizes
are the main jar on Maven Central, without its dependencies.

| | ASM's `Analyzer` (today) | Soot | SootUp | WALA | Tai-e | OPAL | Doop |
|---|---|---|---|---|---|---|---|
| Licence | BSD-3-Clause | LGPL-2.1 | LGPL-2.1 | EPL-2.0 | LGPL-3.0 | BSD-2-Clause (Maven Central's record) | UPL-1.0 |
| Latest release | 9.9 in use | 4.7.1, February 2026 | 4.0.0, December 2026 | 1.9.0, October 2026 | 0.5.4, June 2026 | 7.0.0, December 2025 | Changed December 2026; no release checked |
| Runs on | Java 8 | Compiled for Java 11 | Compiled for Java 17 | Java 17 or newer | Java 17 or newer | Scala 3 | Java, plus the Soufflé Datalog engine, a native program |
| Reads bytecode of | Every Java release ASM supports | Through ASM 9.11; how far newer features are modelled not confirmed | "Full Java 21 support for bytecode" | JDK 21 from 1.6.3, JVM 25 from 1.6.12 ("not tested thoroughly") | Up to Java 17 through Soot's front end; a new front end of its own (OOPSLA 2025) | Java 25, by the project's site | Through Soot's front end |
| Form of a method | Frames of values per instruction; no SSA | Jimple; Shimple is its SSA form | Jimple; SSA not confirmed | SSA register-transfer IR | Typed three-address IR; SSA not mentioned | TACAI, three-address code "SSA-like" | Datalog facts |
| Call graph | None: the walk resolves calls itself | CHA, Spark points-to | CHA, RTA, VTA | CHA, points-to (0-CFA and others) | Points-to with the call graph built on the fly | Several; not checked | Points-to in Datalog, many context choices |
| Lambdas and `invokedynamic` | Read as instructions; the walk resolves them | Not confirmed | Not confirmed | Initial lambda support in the source front end; bytecode not confirmed | Lambda, method-reference and `invokedynamic` analyses listed | Not checked | Lambdas handled with Soufflé; not with the old LogicBlox engine |
| Frameworks | None | FlowDroid models Android; nothing for Spring found | Nothing for Spring found | Nothing for Spring found | A Spring plugin: dependency injection and web handlers as entry points | Not checked | JackEE: entry points for Spring, Struts 2, JAX-RS, servlets and EJB |
| Path conditions or symbolic execution on top | The core's own walk | Respector ([repo](https://github.com/nntzuekai/Respector), MIT, last changed 2023, uses Z3) | None found | Joana (information flow, archived 2021); Snugglebug's base not confirmed | None found | None found | None: points-to only |
| Main jar | About 0.1 MB for `asm`, `asm-tree` and `asm-analysis` | 4.7 MB, plus Guava, javassist, dexlib2 and others | About 0.8 MB for core, Java and call graph modules | About 2.8 MB for core, Shrike and util | 1.7 MB | Not checked; brings the Scala runtime | Not on Maven Central as a library |

On a large application:

- **No published figure was found for any of these on an application of about 11,000 classes like the trial
  application.** All of them are routinely run on benchmarks of programs of that order, but that is not a measure of
  this use.
- **Frameworks hide most of an enterprise application from a whole-program analysis.** JackEE's authors found Soot,
  WALA and Doop, run as they come, reach little of an enterprise application's code, because nothing calls its
  handlers and its beans are wired by reflection ([JackEE, PLDI 2020](https://janvitek.org/events/NEU/7575/pubs/elephant.pdf);
  [summary](https://blog.acolyer.org/2020/09/25/jackee)). The core starts from the handler, its entry
  point, so it avoids the first problem; the second it meets on every interface call.

On the licence, for an Apache-2.0 project whose plugins build the test bench into their own jars:

- BSD, MIT and UPL put no conditions on shipping inside the plugin's jar beyond the notice.
- EPL-2.0 is copyleft per file: changes to WALA's own files must be published, and a jar that ships it should say so.
- LGPL-2.1 and LGPL-3.0 ask that a user can replace the library in what is shipped. A jar that bundles Soot, SootUp or
  Tai-e inside it makes that harder to meet than a separate dependency would. The Apache Software Foundation's own
  policy puts the LGPL in its "Category X", not to be included, and the EPL in "Category B", included in binary form
  only ([ASF third-party licence policy](https://www.apache.org/legal/resolved.html)). That binds the foundation's own
  projects, not this one, but it is the usual reading.

## What a move to SSA would mean

What a framework would provide:

- **Def-use and merged values for free.** SSA's phi functions are what the walk builds by hand at each join today.
  Shimple, WALA's IR and OPAL's TACAI hand them over.
- **A call graph made by tested code.** CHA, RTA and points-to analyses that resolve an interface call to its
  implementations, which the walk does itself today, closest to CHA.
- **Spring entry points and beans,** only from Tai-e's plugin and Doop's JackEE.

What it would not provide:

- **Path conditions.** SSA shows which definition reaches each use, not the branches on the way to a statement. The
  conditions to each error site would still be computed by a walk over the control flow graph, written by this
  project, on the framework's IR in place of ASM's frames. Only Respector does this on Soot, and it is research code,
  last changed in 2023, built around Z3.
- **A cure for the number of paths.** None of the frameworks limits paths for a symbolic walk. Summaries, merging
  paths, and building the call graph on demand (as Snugglebug does) are the walk's own work either way.
- **Exact dispatch where it matters.** The chosen implementation of an interface depends on the beans the
  application wired. The core already evaluates inside the running application, where the real bean is at hand. The
  static half only needs to over-approximate the implementations; precise points-to analysis adds little there.

What a move would cost:

- **The walk's code would be rewritten.** About 14,000 lines in 153 files sit under `explore/paths` today. Their
  tests on fixture classes would carry over; the code would not.
- **The static half would need its own JVM.** The `constraints` module compiles with `--release 8`. Every framework
  above needs Java 11 or 17 to run. The walk would move into a separate process started on a newer JDK.
- **A large dependency, under a copyleft licence,** inside jars that are published to Maven Central and the Gradle
  Plugin Portal.
- **The paths' serialised form would stay.** The half inside the application reads the paths, not the IR, so it
  would not change.

## Recommendation

**Keep the ASM walk. Don't move to a framework now.**

- The part a framework would replace (def-use, merged values, a CHA call graph) is the smaller part of the walk. The
  hard part, the conditions on each path and keeping their number down, would be rewritten anyway.
- Evaluating inside the live application removes the main reason for precise points-to analysis: the real bean is
  there to call.
- Every framework found would add a JVM of Java 11 or 17, a dependency of megabytes, and, for Soot, SootUp, WALA and
  Tai-e, a copyleft licence inside the published jars. ASM has none of these costs and is already used.
- No framework produces path conditions to error sites, except a research prototype tied to a native solver.

**Borrow instead:**

| What | How |
|---|---|
| A second opinion on the call graph | Use SootUp or WALA as a test-only dependency, not shipped, to compare the call sites and error sites the walk reaches on the fixtures, and once on the trial application. A difference is a finding against the walk |
| Spring's entry points and beans | Read Tai-e's Spring plugin and JackEE's rules as lists of the annotations and wiring to cover, so the walk's own entry-point reading misses none |
| Building the call graph on demand | From Snugglebug: follow only the callees that can change a condition on a path to an error site |
| Rolling back a solve's effects | From Groucho: run each solve's reflective calls in a transaction rolled back at the end, or allow only methods shown to write nothing |
| A check against a dynamic engine | Run SWAT's Spring example style on a fixture and compare its branches with the walk's paths |

**Look again if** the walk's own merged values or dispatch keep causing defects that fixtures trace to them, or if a
later step needs data flow across the bean graph that evaluating in the live application can't provide. SootUp would then
be the first to try: the most active, Java 21 bytecode, its API built as a library. Tai-e would come next, for its
Spring plugin, if its newer front end reads the trial application's bytecode.

## Sources

In-vivo and live state:

- [Murphy, Kaiser and others, in vivo testing](https://core.ac.uk/download/161437446.pdf);
  [Academia copy](https://www.academia.edu/404557/Quality_Assurance_of_Software_Applications_Using_the_In_Vivo_Testing_Approach)
- [Bertolino and others, STVR 2023](https://www.infona.pl/resource/bwmeta1.element.wiley-stvr-v-33-i-7-stvr1857);
  [Groucho at ICST 2020](https://conf.researchr.org/details/icst-2020/icst-2020-Testing-Tool-Track/1/Run-Java-Applications-and-Test-Them-In-Vivo-Meantime);
  [field-based testing survey](https://openportal.isti.cnr.it/data/2021/453662/2021_453662.preprint.pdf)
- [S2E](https://infoscience.epfl.ch/record/163071/); [S2E in TOCS](https://dslab.epfl.ch/pubs/s2e-tocs.pdf)
- [Păsăreanu and others, ISSTA 2008](https://personal.utdallas.edu/~lxz144130/cs6301-readings/pasareanu-issta08.pdf)
- [Elbaum and others, carving](https://apps.dtic.mil/sti/pdfs/ADA459093.pdf)
- [Pex](https://www.microsoft.com/en-us/research/publication/pex-white-box-test-generation-for-net)

Symbolic and concolic:

- [SWAT repository](https://github.com/SWAT-project/SWAT); [SWAT documentation](https://swat-project.github.io/docs);
  [SWAT at SV-COMP 2024](https://link.springer.com/chapter/10.1007/978-3-031-57256-2_28);
  [Loose, master's thesis](https://its.uni-luebeck.de/fileadmin/files/theses/MA_NilsLoose_VulnerablePathExplorationThroughDynamicSymbolicExecution.pdf)
- [Jaint](https://aqua.cs.tu-dortmund.de/storages/aqua-cs/r/Publications/Mues2020JaintFrameworkUser_-_Jaint__a_Framework_for_User_Defined_Dynamic_Taint_Analyses_Based_on_Dynamic_Symbolic_Execution_of_Java_Programs.pdf);
  [Mues, dissertation](https://eldorado.tu-dortmund.de/handle/2003/41851); [JDart](https://github.com/psycopaths/jdart);
  [Symbolic PathFinder](https://github.com/SymbolicPathFinder/jpf-symbc)
- [Check 'n' Crash](https://ranger.uta.edu/~csallner/cnc/); [DSD-Crasher](https://ranger.uta.edu/~csallner/dsd-crasher/)
- [Snugglebug](https://researchr.org/publication/ChandraFS09); [STAR](https://people.csail.mit.edu/hunkim/papers/chen-tse2015.pdf);
  [Chopper](https://core.ac.uk/download/152438786.pdf)
- [Wassermann and others, ISSTA 2008](https://researchr.org/publication/WassermannYCDIS08);
  [Apollo](https://people.csail.mit.edu/akiezun/ISSTA08-apollo.pdf);
  [hybrid fuzzing of web APIs](https://conf.researchr.org/details/icst-2024/nexta-2024-papers/6/Automated-Hybrid-Fuzzing-of-Web-APIs)
- [Respector's replication package](https://github.com/nntzuekai/Respector)

Databases:

- [Emmi, Majumdar and Sen](https://dblp.org/rec/bibtex/conf/issta/EmmiMS07)
- [Pan, Wu and Xie, ASE 2011](https://bibtex.github.io/ASE-2011-PanWX.html); [journal version](https://doi.org/10.1007/S10515-014-0158-Y)
- [Marcozzi, Vanhoof and Hainaut](https://arxiv.org/pdf/1501.05265)
- [Reverse query processing](https://dfki.de/web/forschung/projekte-publikationen/publikation/14484); [PDF](https://dsl.cds.iisc.ac.in/~course/TIDS/papers/rqp.pdf)
- [EvoSQL](https://github.com/SERG-Delft/evosql)
- [EvoMaster, handling SQL databases](https://dx.doi.org/10.1145/3391533); [advanced white-box heuristics](https://ar5iv.labs.arxiv.org/html/2309.08360)

Frameworks:

- [Soot](https://github.com/soot-oss/soot); [SootUp](https://github.com/soot-oss/SootUp);
  [SootUp paper, TACAS 2024](https://doi.org/10.1007/978-3-031-57246-3_13);
  [SootUp call graphs](https://soot-oss.github.io/SootUp/latest/call-graph-construction/)
- [WALA](https://github.com/wala/WALA); [WALA releases](https://github.com/wala/WALA/releases); [Joana](https://github.com/joana-team/joana)
- [Tai-e](https://github.com/pascal-lab/Tai-e); [Tai-e reference](https://tai-e.pascal-lab.net/docs/current/reference/en/index-single.html);
  [Tai-e paper](https://arxiv.org/abs/2208.00337)
- [OPAL](https://github.com/opalj/opal); [OPAL site](https://opal-project.de/); [TACAI](https://sse.cs.tu-dortmund.de/storages/sse-cs/r/Publications/Preprints/rkhh_20-tacai.pdf)
- [Doop](https://github.com/plast-lab/doop); [JackEE paper](https://janvitek.org/events/NEU/7575/pubs/elephant.pdf)
- [FlowDroid](https://github.com/secure-software-engineering/FlowDroid); [SPDS (Boomerang, IDEal)](https://github.com/CodeShield-Security/SPDS)
- [ASF third-party licence policy](https://www.apache.org/legal/resolved.html)

## Not confirmed

- Whether Snugglebug was built on WALA.
- Whether Soot, SootUp and WALA's bytecode front end turn `invokedynamic` lambdas into calls a call graph follows.
- Whether SootUp has an SSA form of Jimple, as Soot's Shimple does.
- OPAL's call graph algorithms and jar size.
- Whether the ICST 2024 hybrid fuzzing paper sends a request for each try.
- Any framework's running time or memory on an application the size of the trial application.
