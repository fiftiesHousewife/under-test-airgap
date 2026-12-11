---
name: test-the-explorer-interactively
description: Find why the local-start explorer gets no 2xx from a route, by replaying its requests against the application kept running on its stand-ins and recreating the failure on the small lending API in local-start's tests, then fixing it there before a full run. Use when a trial run leaves routes with no 2xx, or the explorer seems to ignore what the prerequisite map found.
---

# Testing the explorer interactively

A full local-start run on a large application takes about 15 minutes. Most of what it gets wrong can be found in
minutes instead, against the application kept running, and fixed against a small application in the tests.

## The loop

1. **List the routes that never got a 2xx** from the last run's `explore.jsonl`, with the status and error each try
   got. Leave out routes that got a 2xx at any try. Group them by reason: a plain 404 with no SQL (the route isn't
   served), an id that names no row, a value the application rejects, a state rule (403), a server error.
2. **Read the prerequisite map** (`prerequisite-map.json`) for each of those routes: the table it waits on, the
   create that makes its rows, and whether that create got a 2xx in the run. A route whose maker got a 2xx and that
   still failed points at the explorer, not the application.
3. **Read the explorer's tries in order.** `path` holds the address sent, `ended_at` where it ended after redirects,
   and `values` the values by field. A value from your settings shows as `~withheld`. Look for a route tried only
   before its rows existed, a value taken from the wrong column, and a delete that removed rows other routes needed.
4. **Replay the tries against the application**, kept running on its stand-ins (below), with curl. A replay that
   gets the same response shows the application behaves as the run showed, and the cause is in what the explorer
   chose to send.
5. **Recreate the failure on the small lending API** (`local-start/src/test/java/.../explore/lending/`):
   `SmallLending` serves the routes, `Lending` holds the rules and tables, `LendingRecord` writes the agent's SQL
   record, and `SmallLendingExploredTest` runs the real explorer on it. Add the route and the rule the application
   applies, and a test that fails as the run did.
6. **Fix the explorer**, in its general code, until the small API's tests pass, then run the trial again.

## Keeping the application running

The generated component for testing has a `main` that starts the application on its stand-ins, as the generated
tests do. Run it from an init script kept outside the project, which borrows the `characterizationTest` task's class
path and JVM arguments, the agent's included:

```groovy
allprojects {
    afterEvaluate { project ->
        def tests = project.tasks.findByName('characterizationTest')
        if (tests == null) return
        project.tasks.register('runForTesting', JavaExec) {
            dependsOn tests.taskDependencies
            classpath = tests.classpath
            mainClass = '<the application main class>ForTesting'
            javaLauncher = tests.javaLauncher
            doFirst {
                jvmArgs tests.allJvmArgs.findAll { !it.startsWith('-Xm') }
                systemProperties tests.systemProperties
                environment tests.environment
                workingDir tests.workingDir
            }
        }
    }
}
```

```
./gradlew --init-script <that file> :<module>:runForTesting
```

Run it in the background, and wait until the application's health address responds. Its database starts empty
of what the explorer made, so create what a replay needs first. Stop it before a local-start run, which needs the
same port.

## What the small API's record must hold

The explorer reads the agent's SQL record. `LendingRecord` writes the same lines, and a line left out silently maps
nothing:

| Line | Holds |
|---|---|
| `statement` | The SQL once, with `placeholders`: `"param"` for each `?`. Without it no bound value is read |
| `ran` | `request: true`, for a statement run while a request was served |
| `values` | The values bound, by position, with `thread`; `updated` for an insert, update or delete |
| `rows` | The rows a query read, each column named `table.column`, with `thread`; `getGeneratedKeys` for an insert's key |

## Pitfalls

- A run in test mode, such as the kept-running application's, withholds bound values from its record. Only a
  local-start run's record maps a field to a column.
- JSON numbers reach the small API as decimals (`1.0`): read them as the application's JSON reader would.
- A laptop that sleeps pauses the run. Keep it awake (`caffeinate -i`) during a long run.
