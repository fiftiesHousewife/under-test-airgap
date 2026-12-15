# airgap-test-bench

Run an old Java application on your own machine, with every system it reaches replaced by a stand-in, and come away
with tests that hold what its API does.

## Why

An old application is hard to change safely: it reaches databases and services you can't touch from a laptop, and it
often has no tests. The test bench gets it running cut off from all of them, then records what it does, so a change
that alters its behaviour fails a test.

## Quick start

```sh
./gradlew airgapTestBench                                                           # Gradle
mvn compile io.github.fiftieshousewife.airgap:airgap-maven-plugin:test-bench        # Maven
```

A run stops at the first system the application reaches that the settings don't list, and shows its address. List
it in `testing/airgap-test-bench.json` ([schema](../schema/airgap-test-bench.schema.json)), or set `automatic` to let
the bench choose its stand-in. The [run-the-test-bench](../.github/skills/run-the-test-bench/SKILL.md) skill writes the
settings from a run's report.

## What you get

| Where | What |
|---|---|
| `testing/` | The stand-ins' settings, each database's schema, the responses for each service, and the behaviours approved |
| `src/characterization-tests/` | A test for each behaviour, which starts the application on the stand-ins and checks its responses. They are written to `build/generated/airgap/characterization-tests/` until you adopt them |
| `build/airgap/test-bench/` | What the last run did: each start's log, the calls blocked, the SQL sent, the explorer's requests |

## How it works

![The test bench starts the application under the agent, gives each blocked system a stand-in and starts it again; once it starts, it explores the API and writes the tests](../docs/diagrams/test-bench-loop.svg)

1. **Start** the application under the [airgap agent](../airgap-agent/README.md), which blocks every call to
   another machine.
2. **Stand in** for each system a start reached: H2 in the database's dialect, a server that sends recorded
   responses, a mail server. Start again, until nothing is blocked.
3. **Explore** the running application's API until each endpoint succeeds, inferring the schema and the values each
   request needs from the SQL it sends and the application's own code.
4. **Write tests** for what it found, for you to keep.

[The guide](../docs/guides/test-bench.md) covers each step, the settings and every stand-in.

## Building it

The bench isn't published on its own: the [Gradle plugin](../airgap-gradle-plugin/README.md) and the
[Maven plugin](../airgap-maven-plugin/README.md) build it into their jars. It compiles to Java 8.

```sh
./gradlew :airgap-test-bench:loop:check        # one module
./gradlew check -Pquick                        # everything but the slow tests
```

It is split into modules. Each uses only those above it, and Gradle fails a build that breaks the order:

| Module | What |
|---|---|
| [base](base/README.md) | Files, the console, the class path, types, words, the settings, and how a start runs |
| [api-document](api-document/README.md) | Reads the application's API document |
| [schema-inference](schema-inference/README.md) | Infers a database's schema from the SQL the application sends |
| [stand-in-servers](stand-in-servers/README.md) | Chooses and starts a stand-in for each system |
| [constraints](constraints/README.md) | What the application's code and data say a value must be |
| [api-explorer](api-explorer/README.md) | Explores the running application's API and keeps the behaviours it finds |
| [generated-tests](generated-tests/README.md) | Writes those behaviours as tests |
| [loop](loop/README.md) | Start, stand in, start again |
