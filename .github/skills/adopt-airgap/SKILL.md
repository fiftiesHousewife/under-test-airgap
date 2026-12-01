---
name: adopt-airgap
description: Add the airgap agent to a Java project's Gradle or Maven build, so its tests (and, with Gradle, its application) run with every call to another machine refused and reported, and write its testing/airgap.yaml. Use when asked to adopt, add, set up or try the airgap agent in a repo, or to run an old project's tests safely on a machine that could reach production.
---

# Adopting the airgap agent

The [airgap agent](https://github.com/fiftiesHousewife/under-test-airgap) is a Java agent that refuses, and reports,
every call the code makes to another machine, every program it starts and every file outside source control it
reads. This skill adds it to the project's build, so every test run is guarded, and leaves the project ready for its
first run. It changes only the build files and `testing/airgap.yaml`.

**Never** run the project's tests, application or build in any other way than step 5 says, and never in `report`,
`log` or `off` mode: until the agent is in place, a run may reach whatever the old code names, production included.
**Never** guess a version: use the one the person names, or their organisation's approved one; if neither is known,
ask, and write `...` where the version goes until they answer.

## 1. Find the build and the code's packages

```bash
ls settings.gradle* build.gradle* pom.xml .mvn/extensions.xml gradle/wrapper/gradle-wrapper.properties testing/airgap.yaml 2>/dev/null
grep -o 'gradle-[0-9.]*' gradle/wrapper/gradle-wrapper.properties 2>/dev/null
grep -rhoE '^package [a-z][a-z0-9_]*(\.[a-z0-9_]+){0,2}' --include='*.java' $(find . -path '*/src/main/java' -type d -not -path '*/build/*' -not -path '*/target/*') 2>/dev/null | sort | uniq -c | sort -rn | head -5
```

- A `settings.gradle` or `build.gradle` (`.kts` or not) means Gradle, which must be 5.6 or later; a `pom.xml` and no
  Gradle file means Maven, 3.6 or later. With both, ask which the project builds with. An older build tool: stop, and
  say the agent can still be run by hand, as
  [Running the agent yourself](https://github.com/fiftiesHousewife/under-test-airgap/blob/main/docs/guides/running-it-yourself.md)
  says.
- **The packages** are the project's own code: the shortest package prefixes that cover most of `src/main/java`, as
  the count above shows, each ending in `.` (`com.example.orders.`). Usually one or two. They let the report name the
  project's line of code that made each call, not a library's.

## 2. Add it to the build

**Gradle:** in the root project's build file, add the plugin to its `plugins { }` block (create one at the top if
there is none; keep any `buildscript { }` block above it), and an `airgap { }` block after it, with each package:

```kotlin
plugins {
    id("io.github.fiftieshousewife.airgap") version "<version>"
}

airgap {
    packages.add("com.example.orders.")
}
```

In a Groovy build file, `id 'io.github.fiftieshousewife.airgap' version '<version>'` and
`packages.add('com.example.orders.')`. Applied to the root project, it guards every project of the build. If the
build applies plugins only through `buildscript { }` and `apply plugin:`, add
`classpath "io.github.fiftieshousewife.airgap:airgap-gradle-plugin:<version>"` to its dependencies and
`apply plugin: 'io.github.fiftieshousewife.airgap'`. If the person says builds can reach only Maven Central or a
company repository, also name that repository in `settings.gradle(.kts)`'s `pluginManagement { repositories { } }`, and
check the project's own `repositories` name it, since the plugin fetches the agent through them.

**Maven:** add the extension to `.mvn/extensions.xml` (create it if missing; keep any extensions already there):

```xml
<extensions>
  <extension>
    <groupId>io.github.fiftieshousewife.airgap</groupId>
    <artifactId>airgap-maven-extension</artifactId>
    <version><version></version>
  </extension>
</extensions>
```

Change no `pom.xml`: the extension adds the agent to every module's Surefire and Failsafe runs, keeping any `argLine`
they set. Look for `<forkCount>0</forkCount>` and `exec:java`: tests or programs run inside Maven's own JVM can't get
the agent this way; name each in the reply.

## 3. Write testing/airgap.yaml

At the build's root, unless it exists (then add only what's missing). Keys in this order; `packages` always, so a
plain `java -javaagent:` run and Maven get them too:

```yaml
# yaml-language-server: $schema=https://raw.githubusercontent.com/fiftiesHousewife/under-test-airgap/main/schema/airgap-settings.schema.json
mode: refuse
packages: [com.example.orders.]
```

Add `production_profiles` if the project names production Spring profiles other than `prod`, `production` and `live`
(look for `application-<profile>.properties` or `.yml` files whose profile names production, such as `prd`): a Spring
context started with one fails to start. Allow nothing yet: what to allow is decided from the first report, with the
triage-airgap-refusals skill.

## 4. Check what may get in the way

```bash
grep -rlE 'mockito-inline|mockito-core:[5-9]|<artifactId>mockito-core</artifactId>' build.gradle* */build.gradle* pom.xml */pom.xml gradle/*.toml 2>/dev/null | head -3
grep -rlE 'java\.awt|ImageIO|BufferedImage' --include='*.java' . 2>/dev/null | head -3
```

Mockito's inline mock maker attaches through a socket some machines refuse, and code drawing images can stall on
macOS: mention each found, with the fix from the README's
[When a run goes wrong](https://github.com/fiftiesHousewife/under-test-airgap#when-a-run-goes-wrong). Change nothing for them yet.

## 5. The first run, only if the person asks

Run the tests in `refuse` mode, the default: `./gradlew test` (or `./gradlew test --continue` in a build of several
projects), or `./mvnw test` (`mvn test` with no wrapper). Then read each `calls-summary.json` beside a report
(`build/airgap/<task>/` with Gradle, `target/airgap/<plugin>-<execution>/` with Maven): no report means no risky
calls. Hand the reports to the triage-airgap-refusals skill. If the run names so many refusals that the tests can't
be fixed soon, suggest the baseline
([Refusing only new calls](https://github.com/fiftiesHousewife/under-test-airgap/blob/main/docs/guides/baseline.md)),
built round by round in `refuse` mode, with a person looking through each round's new calls before the next.

## 6. Report

Tell the person briefly: the build tool and version; each file changed; the packages, and why; the version used, or
that it still needs one; anything step 2 or 4 found that the agent can't reach or may trip on; and the command for
the first run. End with: "Every test run is now guarded: calls to other machines are refused and reported."
