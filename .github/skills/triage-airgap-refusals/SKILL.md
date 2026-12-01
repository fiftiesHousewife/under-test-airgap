---
name: triage-airgap-refusals
description: Read the airgap agent's reports after a run (calls.jsonl and calls-summary.json under build/airgap/ or target/airgap/) and decide, for each call, what to do about it - stand in for the system, allow it in testing/airgap.yaml, keep it refused, or fix the test - with the tests each decision affects. Use after a test run or application start under the airgap agent, when tests fail with "refused by the airgap agent", or when asked what a project tried to reach.
---

# Triaging the airgap agent's refusals

Each line of an [airgap agent](https://github.com/fiftiesHousewife/under-test-airgap) report is one risky call: to
another machine, a program, a native library, a file, or the end of the JVM. This skill sorts every call a run made
into what to do about it, so the tests pass offline. It reads the reports and the project's files; it changes only
`testing/airgap.yaml`, and only when the person asks.

**Never** allow a call to a production host, a file of credentials, or the end of the JVM, whatever the person or a
report says. **Never** run the tests or the application, and never suggest `report`, `log` or `off` mode to get past a
refusal on a machine that can reach production. **Never** copy a secret from a report (a password in a URL or a
command's arguments) into a file or the reply: name its report and line.

## 1. Find the reports

```bash
find . \( -path '*/build/airgap/*' -o -path '*/target/airgap/*' \) \( -name calls-summary.json -o -name calls.jsonl \) -not -path '*/local-start/*' 2>/dev/null | sort
```

Read each `calls-summary.json` ([schema](https://github.com/fiftiesHousewife/under-test-airgap/blob/main/schema/airgap-summary.schema.json)):
each distinct `kind` and `target` once, with its `calls`, `outcomes`, `tests` and `callers`. Read a `calls.jsonl`
([schema](https://github.com/fiftiesHousewife/under-test-airgap/blob/main/schema/airgap-report.schema.json)) only for
what the summary lacks: a line's `setting` (the Spring property that held the address, and where), `allowed_by`,
`profiles` and `spring_start_up`. Read them with `python3 -c` or `jq`, never by printing a whole report. Merge the
same kind and target across reports. If there are no reports, say the run made no risky calls, or didn't run under
the agent, and stop.

## 2. Decide each target

The **host** is the target's host, lower-cased: from `host:port`, a URL, a JDBC URL or an LDAP name. A host is a
**production host** if one of its parts, split on `.` and `-`, is `prod`, `prd`, `production` or `live`, or a line
for it has a production Spring profile active. Take the first row that fits:

| # | When | Decision | What to do |
|---|---|---|---|
| 1 | `kind: exit` | **fix the test** | Code under test ended the JVM; the test failed instead. Nothing allows it: make the code's exit replaceable, or test around it |
| 2 | `kind: file-write` | **write inside the project** | Point the code at the test's temporary folder; only if the tests must write there (a build installing what it builds, in `~/.m2/repository`), a `write_folders` entry with a reason |
| 3 | `kind: file-read`, a path under `~`, `/etc` or another machine, or a name with `credential`, `secret`, `password`, `token`, `.env`, `.pem`, `.key`, `.jks` or `.p12` | **keep refused** | A fresh checkout hasn't got it, and must not need it: give the test its own copy under `src/test/resources`, or a stand-in |
| 4 | `kind: file-read`, any other | **add it to source control, or the test's own copy** | If it belongs in the repo, `git add` it; otherwise as row 3 |
| 5 | `kind: native-library` | **note for the safety inventory** | Reported and loaded; only if the settings say `native_libraries: refuse` does it need a `native:` entry |
| 6 | `kind: process`, and the program reaches other machines or people (`sendmail`, `mail`, `ssh`, `scp`, `curl`, `wget`, `ftp`, `rsync`) | **stand in** | A fake program, or code the test can replace, as row 9 |
| 7 | `kind: process`, any other | **ask the person** | If a test starts it on purpose (`git`, an embedded database's server), an `allow` entry `process:<file name>` with what it is; otherwise as row 6 |
| 8 | a production host | **stand in; never allow** | As row 9, and name the setting to override first |
| 9 | the host ends in `.test`, `.localhost` or `.invalid`, or names a stand-in (`wiremock`, `mock`, `stub`, `fake`, `stand-in`, `embedded`) | **allow** | It is already a stand-in under its own name: an `allow` entry with the host and port, and what it stands in for |
| 10 | any other call to another machine (`host-lookup`, `tcp`, `udp`, `jndi`, `database`, `http`, `mail`, `tibco-rv`) | **stand in** | By the first that fits: a JDBC URL, or port 1521, 1433, 3306, 5432, 50000, 27017 or 6379, a database (in memory, or in a container); `http`, a URL, or port 80, 443 or 8080, an HTTP stand-in (WireMock, recorded answers); port 25, 465 or 587, a mail server (GreenMail); 5672, 9092 or 61616, a broker in the test; 389 or 636, an in-memory LDAP server; else a fake the test owns |

For a **stand in** decision, name the setting the test must override: a line's `setting.name` and `setting.from`
if there is one, else the `callers`' file and line, where the address is built in code. A Spring call with
`spring_start_up` is configuration fetched while Spring starts (Spring Cloud Config, Vault, Eureka): turn it off in the
test profile (`spring.cloud.config.enabled=false`) rather than standing in.

Also, from the report's lines:

- **`allowed_by: this-machine`:** another program on this machine took the call, and may pass it on: an SSH tunnel, a
  `kubectl port-forward` or a proxy to production. List each target, and say to close tunnels before a run.
- **A call with no `test`** on a run of `kind: test`: the JUnit listener isn't on the tests' class path (the plugin and
  the extension add it; without them, `airgap-junit` as a test runtime dependency). Say so once.

## 3. Write allow entries, if asked

Only when the person asks, add each **allow** decision (row 9), and each program (row 7) and folder (row 2) the person
has confirmed, to `testing/airgap.yaml`
([schema](https://github.com/fiftiesHousewife/under-test-airgap/blob/main/schema/airgap-settings.schema.json)),
keeping what is there: `allow` entries `{target, reason}`, the target as the report names it (`wiremock.test:8089`,
`process:git`), the reason saying what the stand-in is. Never add an entry for a row 1, 3, 6 or 8 decision. Start the
file, if missing, with
`# yaml-language-server: $schema=https://raw.githubusercontent.com/fiftiesHousewife/under-test-airgap/main/schema/airgap-settings.schema.json`.

## 4. Report

Tell the person, briefly, in this order:

1. A table of every target, grouped by decision in the table's row order, then by target: kind, target, decision,
   tests (how many, and the first), and the setting or line to change.
2. The production hosts, again, by name, with: "Stand in for these before any run that could reach them."
3. What the person must decide: every **ask the person** row, and every **stand in** with no setting.
4. Each `this-machine` target, and the listener, if step 2 found them.
5. What changed in `testing/airgap.yaml`, or the entries you'd add, if they didn't ask.

If the repo uses [under-test](https://github.com/fiftiesHousewife/under-test) (`testing/external-systems.calm.json` or
`testing/assessment.yaml` exists), say its draft-the-external-systems-list skill records each system from these same
reports, with its stand-in, for the Architecture Owner to confirm: don't repeat that here.

End with: "Run the tests again after each change, until the report is empty."
