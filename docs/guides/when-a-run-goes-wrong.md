# When a run goes wrong

What you might see when tests or an application run under the agent, and what to do.

| What you see | Why | What to do |
|---|---|---|
| A test fails with `UnknownHostException`, `ConnectException` or a missing file that worked before | The agent blocked a call the test makes to another machine, or a file a fresh checkout wouldn't have | Find the call in the report, then stand in for the system or [allow the call](allowing-calls.md) |
| Calls in the report name no test | The JUnit listener isn't on the tests' class path | The Gradle plugin and the Maven extension add it; without them, add `airgap-junit` as a test dependency |
| "Failed to load JUnit Platform" after adding `airgap-junit` by hand | The test task's class path was replaced, dropping JUnit's launcher | Add `airgap-junit` as a `testRuntimeOnly` dependency rather than replacing the class path |
| Mockito fails with `AttachNotSupportedException` | The machine blocks the socket Mockito attaches itself through | Load Mockito as an agent at start: `-javaagent:<mockito-core jar>` on the test JVM, or `-Dairgap.javaagents=<mockito-core jar>` with [the try-it script](running-it-yourself.md#trying-it-without-changing-the-build) |
| A run stops making progress on macOS, with window-server messages | Code that draws images starts AWT | Run the tests with `-Djava.awt.headless=true`, or `-Dairgap.headless=true` with the try-it script |
| Tests can't find their settings files when run outside the build | They find files through `ClassLoader.getSystemResource`, and the classes are on a launcher's class path, not the JVM's | Put everything on the JVM's own `-cp` |
| The test bench stops with "all 32 shared memory segments this machine allows are held" | Postgres needs one segment. macOS allows 32, and Postgres servers killed outright leave theirs behind | List them with `ipcs -m -a`; remove each one nothing is attached to with `ipcrm -m <id>`. The test bench removes a segment a killed stand-in left in its own folder, and a stand-in stops when the run that started it ends or is killed |
| A test bench Postgres stand-in doesn't start, and its log says a program can't be run or was killed | Endpoint protection blocks the Postgres binaries unpacked in `postgres-<system>/bin` under the build folder | Ask for that folder to be allowed, or stand in with `h2-in-dialect` |
| A test bench Postgres stand-in doesn't start for another reason | `initdb` or the server failed | The message ends with the last lines of `postgres-<system>.log` in the loop's folder, which holds what `initdb` and Postgres printed |
| The JVM won't start, naming hooks it couldn't put in place | The JDK has changed where the agent hooks in | See [the check at start](#the-check-at-start) |

## The check at start

The agent changes a few classes inside the JDK, and a JDK update could change one so the agent's change no longer
fits, letting calls through unseen. So each JVM started with the agent first makes one harmless test call of each
kind (a lookup of `airgap-self-check.invalid`, a start of a program that doesn't exist, and so on), none of which can
reach another machine, and confirms each was caught. If one isn't, the JVM stops before the program starts:

```text
The airgap agent couldn't put its hooks in place for [tcp-socket] on Java 26-ea, so it won't start: this JDK isn't
supported yet. Nothing was run unguarded.
```
