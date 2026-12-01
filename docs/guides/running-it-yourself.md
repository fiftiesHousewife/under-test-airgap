# Running the agent yourself

For people using the agent without the Gradle plugin or the Maven extension, or running the build itself under it,
and for the agent's settings.

## Without the plugin

A Java agent can't be an ordinary dependency. On the class path it does nothing, because the JVM starts an agent only
when the agent's jar is named on its command line with `-javaagent:`, before any other code runs. The plugin does that
for every task, and names the jar with `-Xbootclasspath/a:` too: without it, HotSpot 17 and later print a warning about
class-data sharing in every JVM. For tests it also lets the JVM attach agents to itself, so Mockito's inline mock maker
doesn't start a second `java` program, which the agent would refuse. Doing the same by hand, for the `test` task:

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
| `mode=refuse` | Refuse and report every risky call that isn't allowed (the default). `report` lets calls go ahead and reports them. `log` lets calls go ahead and reports every one in detail, calls to `localhost` included: only for runs against stand-ins on your own machine, never production. `off` does nothing |
| `report=build/airgap/calls.jsonl` | Where the report is written (the default shown) |
| `allow=wiremock.test:8089,process:git` | What to allow for the whole run: `host`, `host:port`, `process:name`, `native:name`, `tibrv:service` (a TIBCO Rendezvous service, `tibrv:7500` say) or `unix:path` (a Unix socket, by its file name or path: `unix:docker.sock`) or `file:path` (a file to read that isn't in source control, by its name or path). `localhost` is always allowed |
| `run=test` | The kind of JVM, for the report: `test`, `application`, `build`, or `local-start` for the local-start loop's starts, for which the baseline doesn't count |
| `project=com.example.` | Package prefixes of your own code, so the report names the line of your code that made each call |
| `root=/path/to/build` | The build's root folder, where writes go ahead unreported (the folder the JVM starts in, by default; the plugin sets it) |

A mistyped setting stops the JVM at start.
