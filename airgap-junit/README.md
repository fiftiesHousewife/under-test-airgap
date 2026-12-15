# airgap-junit

The JUnit parts, published as `airgap-junit`. A project puts this jar on its test class path beside the agent. The
listener tells the agent which test is running, so the report names the test behind each call. `@AllowCalls` lets a
test allow a stand-in.

It is built against the JUnit 5 API for Java 8, so it runs on JUnit 5 and JUnit 6. It reaches the agent by
reflection. Without the agent attached, it does nothing.

## What's in it

Classes in `io.github.fiftieshousewife.airgap.junit`:

| Class | What |
|---|---|
| `AirgapListener` | The JUnit Platform listener, found through `META-INF/services`. Names each test, or a Cucumber scenario by its file and line, with its tags |
| `AirgapRunListener` | The same for JUnit 3 and 4 tests run by JUnit 4 itself, as Surefire's JUnit 4 provider runs them |
| `AllowCalls` | The annotation: `@AllowCalls("localhost:8089")`, in the forms of the agent's `allow` setting |
| `AllowCallsExtension` | Gives a test method what its own `@AllowCalls` allows |
| `Allowances` | What `@AllowCalls` allows a class: its own, its base classes' and the classes it is nested in |
| `GateBridge` | Finds the agent's gate on the bootstrap class path, by name |

## Build and test

```
./gradlew :airgap-junit:test
./gradlew :airgap-junit:check
```

The tests run with the agent this build makes attached, as a project using this jar would.

## In this repo

- Depends on: [airgap-agent](../airgap-agent/README.md), for its tests only.
- Used by: [airgap-maven-extension](../airgap-maven-extension/README.md), which adds it to each module's tests, and the
  [airgap-gradle-plugin](../airgap-gradle-plugin/README.md), which fetches the published jar for a project's tests.

## Read more

- [Allowing calls](../docs/guides/allowing-calls.md)
- [The design](../docs/design.md)
