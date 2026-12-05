# skill-evals

Runs the eval cases of the skills this repo ships, with `claude plugin eval`. Each case runs several times with this
repo's skills and as many times without, in fresh sessions, and each run is checked against the case's known answers.
A change to a shipped skill is tried on its case.

## What's in it

| File | What |
|---|---|
| `run.sh` | Copies the repo (its tracked and new files), moves the cases from `.github/evals/` to `evals/`, skips any case with a `DISABLED.md`, and runs the eval |

## How to run it

Run it in your own terminal, outside an AI assistant's sandbox, since the eval starts its own sessions:

```
maintainer-tools/skill-evals/run.sh                       # every case, five runs each way
maintainer-tools/skill-evals/run.sh sorts-every-call      # one case
RUNS=1 WITHOUT=no maintainer-tools/skill-evals/run.sh sorts-every-call   # one run, with the skills only
```

| Variable | What |
|---|---|
| `RUNS` | Runs of each case, each way |
| `WITHOUT=no` | Runs with the skills only |
| `MODEL` | The model; Sonnet by default, `default` for Claude Code's own |
| `MAX_COST_USD` | A hard ceiling on the cost the eval estimates at API prices; 20 by default |

It spends tokens on your account. Results go to `.github/evals/results/`, which isn't committed.

## In this repo

- Depends on: the cases in [`.github/evals/`](../../.github/evals/README.md) and the plugin in `.claude-plugin/plugin.json`.
- Used by: nothing. It isn't part of `./gradlew check`.

## Read more

- [The eval cases](../../.github/evals/README.md)
- The shipped skills: [adopt-airgap](../../.github/skills/adopt-airgap/SKILL.md),
  [triage-airgap-refusals](../../.github/skills/triage-airgap-refusals/SKILL.md) and
  [make-the-application-start-locally](../../.github/skills/make-the-application-start-locally/SKILL.md)
