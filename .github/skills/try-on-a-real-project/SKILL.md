---
name: try-on-a-real-project
description: Run a real open-source project's tests under the airgap agent and compare them with a run without it, to find calls the agent should refuse and bugs in the agent. Use once a feature passes this repo's own tests, before a release, or when asked to "try it on a real project".
---

# Trying the agent on a real project

This repo's own tests prove each hook on every JDK, but only real builds turn up the interactions samples miss.
Every trial compares two runs of the same tests, one without the agent and one with it, and records what it found.

## 1. Choose the project
- One that exercises what changed: Cucumber for scenario naming, a Spring application for settings, tests that
  reach other machines for refusals and the baseline. Prefer an old project, on the JDK it was written for.
- Clone it into a scratch folder you own. Never edit someone else's working copy; if a trial needs a file in the
  project (a baseline, say), add it, and remove it afterwards.

## 2. Build what you'll attach
- The agent: `./gradlew :airgap-agent:shadowJar`. The attachable jar is `airgap-agent/build/libs/airgap-agent-<version>.jar`;
  `:airgap-agent:jar` builds only the `-plain` jar, without Byte Buddy, so a fix built that way never reaches the trial.
- The JUnit Platform listener, for tests on the JUnit Platform: `./gradlew :airgap-junit:jar`, put on the tests' class path.

## 3. Get the project's test class path
Build its tests with its own build, and write `sourceSets.test.runtimeClasspath` (Gradle) or
`dependency:build-classpath` (Maven) to a file. If its build can't run where you are, build the same dependencies
with a small Gradle build of your own, and say so in the findings.

## 4. Run twice
Run the tests directly (`org.junit.platform.console.ConsoleLauncher`, `org.junit.runner.JUnitCore`, or
`io.cucumber.core.cli.Main`), first without the agent, then with:

```
java -Xbootclasspath/a:<agent jar> \
  "-javaagent:<agent jar>=report=<scratch>/calls.jsonl;root=<project root>;project=<its packages>" \
  -Djdk.attach.allowAttachSelf=true -cp <class path> <runner> <selection>
```

`-Djdk.attach.allowAttachSelf=true` is what the Gradle plugin gives test JVMs, so Mockito's inline mock maker can
attach without starting `java`. Point any setting that names a server at a name under `.invalid`, which never
resolves: then a call the agent lets through, by the baseline for example, reaches nothing. Never let a trial's
calls reach a real host.

To try the local-start loop on a Gradle project that applies the plugin, run
`maintainer-tools/trials/local-start-trial.sh [-x <task>]... <project folder> <module> [results folder]`, with
`JAVA_HOME` and the application's settings in the environment. It builds the module first, then runs the loop, and
keeps each run's console and build log, numbered.

## 5. Compare and read the report
- The results must match, apart from calls the agent should refuse. Any other difference is a bug in the agent.
- Read every line of the report: kind, target, outcome, `allowed_by`, test, caller, thread. A line naming the wrong
  test, an unexpected refused read or a noisy repeated line is a finding, even when the results match.
- `mode=log` shows calls inside the JVM too, when a run reports nothing and you need to know why.

## 6. Record it
- Fix what you found, with a test that fails without the fix, in this repo's own tests.
- Add what was tried, the results and the fixes to the `notes:` of the backlog item the trial was for, and name the
  project, its version and the JDK in the commit message, so a reviewer can repeat it.
