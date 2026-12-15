# airgap-test-bench

The test bench: it runs an old application on this machine with a stand-in for every system it reaches, explores its
API until each endpoint succeeds, and writes what it found as tests the project keeps. The Gradle plugin and the Maven
plugin each build these modules into their jar, so none is published on its own. Each compiles to Java 8.

Each module uses only those listed before it:

| Module | What |
|---|---|
| [base](base/README.md) | Files, the console, the class path, types, words, the settings, and how a start runs |
| [api-document](api-document/README.md) | Reads the application's API document |
| [schema-inference](schema-inference/README.md) | Infers a database's schema from the SQL the application sends |
| [stand-in-servers](stand-in-servers/README.md) | Chooses and starts a stand-in for each system: databases, HTTP and mail servers, procedure stubs |
| [constraints](constraints/README.md) | What the application's code and data say a value must be |
| [api-explorer](api-explorer/README.md) | Explores the running application's API and keeps the behaviours it finds |
| [generated-tests](generated-tests/README.md) | Writes those behaviours as tests the project keeps |
| [loop](loop/README.md) | The loop: start, stand in for what the start reached, start again |

Gradle checks the order: a module that uses one listed after it doesn't compile.
