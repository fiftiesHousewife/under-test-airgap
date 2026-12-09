# Running the agent yourself

For people using the agent without the Gradle plugin or the Maven extension, or running the build itself under it,
and for the agent's settings.

## Trying it without changing the build

Two scripts run a project's tests under the agent for one run, and change nothing in the project.

| Build | Command |
|---|---|
| Gradle | `./gradlew test --init-script /path/to/airgap.init.gradle -Dairgap.project=com.example.` ([the script](../../tools/try-it/airgap.init.gradle)) |
| Maven | `/path/to/airgap-mvn.sh test`, from the project's folder ([the script](../../tools/try-it/airgap-mvn.sh)) |

Where each script fetches the agent and the JUnit listener from:

| Script | By default | To change it |
|---|---|---|
| Gradle | The build's own repositories, so a company's repository is used where the build uses one | `-Dairgap.repository=<repository URL>`, or `-Dairgap.repository=central` for Maven Central. `-Dairgap.agent=<path>` and `-Dairgap.junit=<path>` use jars you already have |
| Maven | Maven's own repositories, as your `settings.xml` sets them | `AIRGAP_REPOSITORY=<repository URL>` adds one. `AIRGAP_JARS=<folder>` uses jars you already have |

The Maven script runs only the jars it checked:

- It fetches into a folder made for the run, which only you can read, and removes it after.
- It names each jar exactly, by artifact and version, and prints each one's SHA-256 sum.
- With `AIRGAP_SHA256=<file>`, it runs no jar whose sum isn't in the file. Each line of the file is
  `<sum>  <jar's file name>`, as `shasum -a 256` writes it.

The Gradle script's options:

| Option | What it does |
|---|---|
| `-Dairgap.project=com.example.` | Your code's packages, comma-separated, so the report names your line rather than a library's |
| `-Dairgap.mode=report` | The mode, as the agent's `mode` setting; otherwise the project's `testing/airgap.yaml`, or `refuse` |
| `-Dairgap.ignoreFailures=true` | Every test runs, and failing ones don't fail the build, so one run shows every call |
| `-Dairgap.enableDisabled=true` | Tests marked `@Disabled` run too (JUnit 5 and later), so their calls are seen |
| `-Dairgap.javaagents=<jars>` | Other agents to load at start, comma-separated: Mockito's, on a machine that blocks the socket it attaches through |
| `-Dairgap.headless=true` | Runs the tests headless, for code that draws images, which can stall on macOS |

## Without the plugin

A Java agent can't be an ordinary dependency. On the class path it does nothing, because the JVM starts an agent only
when the agent's jar is named on its command line with `-javaagent:`, before any other code runs. The plugin does that
for every task, and names the jar with `-Xbootclasspath/a:` too: without it, HotSpot 17 and later print a warning about
class-data sharing in every JVM. For tests it also lets the JVM attach agents to itself, so Mockito's inline mock maker
doesn't start a second `java` program, which the agent would block. Doing the same by hand, for the `test` task:

```kotlin
val airgapAgent = configurations.create("airgapAgent")

dependencies {
    airgapAgent("io.github.fiftieshousewife.airgap:airgap-agent:...")
    testImplementation("io.github.fiftieshousewife.airgap:airgap-junit:...") // for @AllowCalls and test names
}

tasks.test {
    val agent = files(airgapAgent)
    val report = layout.buildDirectory.file("airgap/test/calls.jsonl")
    inputs.files(agent) // a new agent runs the tests again
    jvmArgumentProviders.add(CommandLineArgumentProvider {
        listOf(
            "-Xbootclasspath/a:${agent.singleFile}",
            "-javaagent:${agent.singleFile}=report=${report.get().asFile};project=com.example.",
            "-Djdk.attach.allowAttachSelf=true", // so Mockito's inline mock maker attaches without starting java
        )
    })
}
```

Outside a build, name the agent on the `java` command:

```bash
java -Xbootclasspath/a:airgap-agent.jar -javaagent:airgap-agent.jar="report=build/airgap/calls.jsonl;project=com.example." -jar old-service.jar
```

## Running the build itself with the agent

An old project's build scripts are code too, and they run before its tests. To run Gradle itself with the agent, add
it to `org.gradle.jvmargs` in your own `gradle.properties`, in the Gradle user home (`~/.gradle/gradle.properties`, or
`%USERPROFILE%\.gradle\gradle.properties` on Windows). That file takes precedence over the project's own. Allow your
package repository, so dependencies can download, and `java`, so Gradle can start its test workers:

```properties
org.gradle.jvmargs=-Xmx2g -Xbootclasspath/a:/path/to/airgap-agent.jar -javaagent:/path/to/airgap-agent.jar=run=build;report=/path/to/build-calls.jsonl;allow=repo.example.com:443,process:java
```

`org.gradle.jvmargs` replaces Gradle's default memory setting, so keep an `-Xmx`. Gradle reuses running daemons, so
stop them with `./gradlew --stop` after changing the file.

For Maven, put the same arguments in `MAVEN_OPTS`, or in the project's `.mvn/jvm.config` for every run, with
`process:java` allowed so Surefire can start its test JVMs.

## Settings

Settings follow `=` after the agent's jar on the command line, separated by `;`:

| Setting | What it does |
|---|---|
| `settings=testing/airgap.yaml` | The project's settings file (the default shown, read if it's there, or else the nearest one in a folder above, up to `root`): its `mode`, `allow` list and other settings. Settings on the command line win over the file's, and `allow` adds to it |
| `mode=refuse` | Block and report every risky call that isn't allowed (the default). `report` lets calls go ahead and reports them. `log` lets calls go ahead and reports every one in detail, calls to `localhost` included: only for runs against stand-ins on your own machine, not production. `off` does nothing |
| `report=build/airgap/calls.jsonl` | Where the report is written (the default shown) |
| `allow=wiremock.test:8089,process:git` | What to allow for the whole run: `host`, `host:port`, `process:name`, `native:name`, `tibrv:service` (a TIBCO Rendezvous service, `tibrv:7500` say) or `unix:path` (a Unix socket, by its file name or path: `unix:docker.sock`) or `file:path` (a file to read that isn't in source control, by its name or path). `localhost` is always allowed |
| `run=test` | The kind of JVM, for the report: `test`, `application`, `build`, or `local-start` for the local-start loop's starts, for which the baseline doesn't count |
| `never=mail.example.com,localhost:3025` | What to block in every mode, even on this machine, in the forms `allow` takes. It adds to the settings file's `never` list. Local start adds to it the addresses of each system its settings keep blocked (`keep-refused`) |
| `passwords=any` | Spring Security takes any password for a user the application holds, so tests that change a password don't lock each other out. Only with `run=test` or `run=local-start` named, and not in an application's own run |
| `project=com.example.` | Package prefixes of your own code, so the report names the line of your code that made each call |
| `root=/path/to/build` | The build's root folder, where writes go ahead unreported (the folder the JVM starts in, by default; the plugin sets it) |

A mistyped setting stops the JVM at start.
