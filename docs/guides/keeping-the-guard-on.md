# Keeping the guard on

For a team's lead or a company's security reviewer: how to see, in review and in every build, a change that weakens
what the agent blocks.

## What weakens the guard

Each of these is a line someone can commit, or a setting someone can pass, and none fails a build by itself:

| Change | Where | What it does |
|---|---|---|
| `mode: report`, `log` or `off` | `testing/airgap.yaml`, or `-Dairgap.mode=` in a CI job | Calls are reported and not blocked; with `off` the agent does nothing |
| A wide `allow` entry | `testing/airgap.yaml`, or `@AllowCalls` on a test | The calls it matches go ahead |
| An empty `production_profiles` | `testing/airgap.yaml` | A Spring context starts with the production profile active |
| A `production_hosts` that matches nothing | `testing/airgap.yaml` | The agent starts on a production machine |
| A settings file in a subfolder | `<module>/testing/airgap.yaml` | It is nearer than the root's, so it is the one read for that module |
| A new line in the baseline | `testing/airgap-baseline.json` | The call it names goes ahead |
| The plugin or the extension removed | The build file, `.mvn/extensions.xml` | The run isn't guarded at all |

## What every run prints

After each guarded run, the plugin prints the mode in force, the settings file read and everything the settings allow:

```text
airgap: test ran in mode refuse; settings file: /work/orders/testing/airgap.yaml; allowed: localhost:8089, process:git
```

- The agent writes the same to `calls-run.json` beside the run's report
  ([its schema](../../schema/airgap-run.schema.json)), in every mode, `off` too.
- The settings file named is the one read: a nearer file in a subfolder shows here.
- What a test allows for itself with `@AllowCalls` isn't listed: it is in the test's own source, and each call it
  lets through is in the report with `allowed_by`.

## Make CI fail on any mode but `refuse`

Run this after the tests. It fails if a run was in another mode, and if no run was guarded:

```sh
runs=$(find . -name calls-run.json -path '*/airgap/*')
[ -n "$runs" ] || { echo "no run was guarded by the airgap agent" >&2; exit 1; }
if grep -L '"mode":"refuse"' $runs | grep .; then
    echo "these runs were not in mode refuse" >&2
    exit 1
fi
```

## Files to protect in review

Give these files an owner who must approve each change. A sample `CODEOWNERS`, with your own team's name:

```text
# The agent's settings, its baseline and the local-start loop's settings, in every module
testing/                    @example-org/build-owners
**/testing/                 @example-org/build-owners
# What puts the agent on the build
.mvn/extensions.xml         @example-org/build-owners
build.gradle                @example-org/build-owners
build.gradle.kts            @example-org/build-owners
settings.gradle             @example-org/build-owners
settings.gradle.kts         @example-org/build-owners
pom.xml                     @example-org/build-owners
**/pom.xml                  @example-org/build-owners
# The CI jobs, where -Dairgap.mode can be passed
.github/workflows/          @example-org/build-owners
```

`CODEOWNERS` can't name the plugin's block alone, so the whole build file gets the owner.
