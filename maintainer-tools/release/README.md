# release

Starts a release. The script tags the pushed `main` branch with `v<version>` and pushes the tag. Then
[the release workflow](../../.github/workflows/release.yml) runs the whole build and publishes only if every check
passes.

## What's in it

| File | What |
|---|---|
| `release.sh` | Checks the version is ready, then tags `main` and pushes the tag |

Before it tags, the script checks that:

- the version has the form `1.2.3`;
- `gradle.properties` says `version=<version>`;
- [`tools/try-it/airgap.init.gradle`](../../tools/try-it/airgap.init.gradle) and
  [`tools/try-it/airgap-mvn.sh`](../../tools/try-it/airgap-mvn.sh) default to that version;
- `docs/releases/<version>.md` exists and isn't empty;
- the branch is `main`, with no local changes, and the same as `origin/main`;
- the tag doesn't exist yet.

## How to run it

Set the version and write the release notes first, and push them. Then:

```
maintainer-tools/release/release.sh <version>
```

## In this repo

- Depends on: nothing.
- Used by: maintainers, at each release.

## Read more

- [Releasing, in the agent guide](../../AGENTS.md#releasing)
- [The release notes](../../docs/releases/)
- [build-logic](../../build-logic/README.md), which says how each part is published
