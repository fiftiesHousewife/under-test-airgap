# airgap-test-bench/api-document

Reads an application's API document, OpenAPI 3 or Swagger 2: its operations, the body each takes, and the errors it says
each can return. A module of the local-start loop: the Gradle plugin and the Maven plugin each build it into their jar,
so it
isn't published on its own. It compiles to Java 8.

## What's in it

Packages under `io.github.fiftieshousewife.airgap.localstart`:

| Package | What |
|---|---|
| `openapi` | `ApiDocuments` finds and reads the document; `Operation`, `BodyShapes` and `FilledBody` describe what each operation takes |

## Build and test

```
./gradlew :airgap-test-bench:api-document:check
```

## In this repo

- Depends on: [local-start-base](../base/README.md).
- Used by: the modules above it in [local-start](../loop/README.md)'s list, and built into the jars of the
  [airgap-gradle-plugin](../../airgap-gradle-plugin/README.md) and the [airgap-maven-plugin](../../airgap-maven-plugin/README.md).
