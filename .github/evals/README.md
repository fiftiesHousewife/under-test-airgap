# Skill evaluations

Repeatable tests of the skills this repo ships to the airgap agent's users (linked from `.apm/skills/`), run with
`claude plugin eval`, as [under-test](https://github.com/fiftiesHousewife/under-test) tests its own. Each case runs
several times with the skills and several times without them, in fresh sessions; its graders check the files the run
wrote, and its reply, against known results. So the result says how often a skill gets it right, and how much better
than no skill, not just whether one run worked.

| Folder | What it holds |
|---|---|
| `<skill>/<case>/prompt.md` | The task, as a user would put it, and how many runs, turns and tools the case gets |
| `<skill>/<case>/case.yaml` | The script that sets up the case's workspace |
| `<skill>/<case>/scaffold.sh`, `fixture/` | That script, and the files it copies in |
| `<skill>/<case>/graders/` | One check per file: a pattern that must or must not appear in a file or the reply |

| Skill | Case | What it checks |
|---|---|---|
| adopt-airgap | `adds-it-to-a-gradle-build` | The plugin at the version named, the code's one package prefix, `testing/airgap.yaml` in refuse mode with the production profile and nothing allowed, Mockito named |
| triage-airgap-refusals | `sorts-every-call` | A report with one call of each sort: the stand-in under its own name allowed; the production database, `sendmail` and a credentials file never; `git` asked about; the setting to override, configuration fetched at start, a tunnel and a missing listener named |
| make-the-application-start-locally | `writes-every-system` | From a refused start's report: the database in process, the HTTP service by recorded responses (its setting holds an https URL), the broker and a production secrets store left for the person |
| make-the-application-start-locally | `keeps-answers-in-the-adopted-fixtures` | With the component written for testing adopted: a stand-in's built response added to its fixture, `airgap/<id>/answers.json`, keeping the response already there; the request that got the default response named |
| write-plain-english | `rewrites-a-machine-made-draft` | A draft full of machine-made habits, rewritten in place: no em dash, no nobody or no one, none of the words to replace, no signposts, no "not just", at most one comparison, the dangling modifier gone; the port, H2 and the allowlist kept |

The plugin is this repo: [its manifest](../../.claude-plugin/plugin.json) names the skills in `.github/skills/` and
the cases here. Run them in your own terminal, not inside an AI assistant's sandbox, since the eval starts its own
sessions and spends tokens on your account:

```bash
maintainer-tools/skill-evals/run.sh                               # every case, five runs each way
RUNS=1 WITHOUT=no maintainer-tools/skill-evals/run.sh sorts-every-call   # one run, with the skills only
```

A case's set-up script runs in the eval's workspace, which can read nothing outside it: it writes every file its runs
read, from `fixture/` or inline, and its fixture files must be seen by git (not under a folder `.gitignore` names, such
as `build/` or `reports/`), or they are missing from the copy the eval runs on. To leave a case out while it isn't
ready, put a `DISABLED.md` in its folder whose first line says why.
