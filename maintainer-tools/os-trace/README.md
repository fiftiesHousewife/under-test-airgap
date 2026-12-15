# os-trace

Checks that the operating system sees nothing the agent didn't report. CI on Linux runs the agent's own tests under
strace, and then compares the record with the agent's reports. A connection, packet, program started or library opened
that the agent didn't report is a way round it.

## What's in it

| File | What |
|---|---|
| `wrap-jdks.sh` | Makes, for each supported JDK, a folder whose `bin/java` starts that JDK's java under strace. It reads each JDK from `$JAVA_HOME_<version>_X64`, as `actions/setup-java` sets it |

The comparison itself is `OsTraceMatchesReportsTest`, in the [airgap-agent](../../airgap-agent/README.md)'s unit tests, run by
`:airgap-agent:checkOsTrace`.

## How to run it

On Linux, with strace installed:

```
maintainer-tools/os-trace/wrap-jdks.sh <folder for the wrappers> <folder for the traces>
./gradlew :airgap-agent:checkOsTrace -Pairgap.osTrace=<folder for the traces> \
    -Pairgap.jdk<version>=<folder for the wrappers>/jdk<version>
```

Pass one `-Pairgap.jdk<version>` for each JDK. `checkOsTrace` runs the agent's tests on each JDK first. With
`airgap.osTrace` set, those tests always run, and are never taken from the build cache. CI runs these steps in
[the build workflow](../../.github/workflows/build.yml).

## In this repo

- Depends on: nothing.
- Used by: the [airgap-agent](../../airgap-agent/README.md)'s `checkOsTrace` task, in CI.

## Read more

- [The design](../../docs/design.md)
- [The security plan](../../docs/security-plan.md)
