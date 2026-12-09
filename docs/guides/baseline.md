# Blocking only new calls: the baseline

For people using the agent on a project that already makes calls it can't yet stand in for.

## Why

An old project's first run under the agent usually names dozens of calls: databases, message brokers,
other services, files in someone's home folder. Each needs a stand-in before its tests pass with those calls blocked,
and that takes weeks. Until then you'd have two bad choices: `refuse` mode, where most tests fail and people turn the
agent off; or `report` mode, where nothing stops a change that adds a *new* call to production. A baseline is the
list of calls the project already makes, looked at once and committed. Calls it lists go ahead, as they did before
the agent, and are still reported, with `allowed_by: baseline`. Any call not in it is blocked. So the project can't
get worse, and each stand-in you add lets you remove an entry, so it gets better. A baseline doesn't make the old
calls safe; it stops new ones while you work through the old.

## Why it takes several runs

In `refuse` mode a blocked call fails as it would on a machine with no network: an
exception, and usually the code stops there. A test fails, a Spring context doesn't start, a set-up hook ends the
suite. Whatever would have run after that point doesn't, so its calls aren't seen. The first run can only list the
calls made before the first blocked call on each path; on one real project that was a single lookup, in a hook that ran
before 3,753 tests. Once those calls are in the baseline, the next run gets past them and meets the next ones. A
baseline is complete, for what the tests exercise, when a run adds nothing.

Why not one run in `report` mode, which lets everything through? On your machine that run would reach whatever the
old code names, production included: the very thing the agent is for. Building the baseline round by round in
`refuse` mode lets through, in each round, only the calls the round before named for a person to look through: look
before running again, since the next round lets them reach their targets. Where the network is already closed, as on
a CI runner that can't reach production, one `report` run does build the whole baseline.

## How

Every guarded run writes `calls-baseline.json` beside its report: each kind and target once, with your home
folder as `~` and the project's root as `$ROOT`, so it reads the same on every machine.

- **Gradle:** `./gradlew test -Pairgap.baseline=update` runs the tests, then adds every new call to
  `testing/airgap-baseline.json` at the build's root, starting it if there is none, and names each call it added.
  Look through them; run again until it says the baseline lists every call; then commit the file. Calls the
  settings or a test's own allowance let through aren't added, and ending the JVM and writing outside the project
  aren't either.
  `./gradlew airgapBaseline` does the adding on its own, from the last runs.
- **Maven:** `mvn verify -Dairgap.baseline=update` does the same as the build ends.
- **Every run**, with a baseline, ends by naming the calls it doesn't list, so a new call is plain in the build's
  output before anyone opens a report.

One baseline at the build's root serves every module; a module can have its own, which the agent reads in place of the
root's, while the update adds only to the root's. The local-start loop ignores the baseline: it stands in for every
system a start reaches.
