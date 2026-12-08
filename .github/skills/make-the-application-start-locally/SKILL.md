---
name: make-the-application-start-locally
description: Get an old Java application (Spring Boot or a plain main class) starting on a developer's machine with nothing it reaches being real, through the airgap agent's local-start loop - write testing/airgap-local-start.json with a stand-in for each system, run airgapLocalStart or the Maven plugin's local-start goal, and act on why it stopped. Use when asked to run, start or boot an application locally, offline, or without its databases and services.
---

# Making the application start on its own

The [airgap agent](https://github.com/fiftiesHousewife/under-test-airgap)'s local-start loop starts the application
with every call to another machine refused, writes a stand-in setting for each system a start reaches into a `local`
profile, and starts it again, until it starts on its own
([the guide](https://github.com/fiftiesHousewife/under-test-airgap/blob/main/docs/guides/local-start.md)). This skill
writes the loop's settings from what the agent has seen, runs the loop when the person asks, and turns each reason it
stops into the next change. It changes only `testing/airgap-local-start.json` and the stand-in answers it keeps (step
4 says where).

**Never** point a stand-in at a real host, or at another machine: stand-ins are in-memory databases and the loop's own
servers. **Never** choose a stand-in for a production host's system without saying so in the reply. **Never** copy a
secret (a password in a JDBC URL, a key in a setting) into a file or the reply: write the URL without it.

## 1. Check the loop can run

```bash
ls settings.gradle* build.gradle* pom.xml .mvn/extensions.xml testing/airgap-local-start.json testing/external-systems.calm.json 2>/dev/null
grep -lE 'io\.github\.fiftieshousewife\.airgap' build.gradle* settings.gradle* .mvn/extensions.xml 2>/dev/null
grep -rlE '@SpringBootApplication|public static void main' --include='*.java' $(find . -path '*/src/main/java' -type d -not -path '*/build/*') 2>/dev/null | head -5
```

- **Gradle:** the airgap plugin must be applied (else use the adopt-airgap skill first), and not with
  `guardJavaExec = false`. The loop is `./gradlew airgapLocalStart`, starting the application as `bootRun` would, or as
  the JavaExec task the settings' `task` names (`run` for a plain application); in a build of several projects, the
  application's own: `./gradlew :app:airgapLocalStart`.
- **Maven:** `./mvnw compile io.github.fiftieshousewife.airgap:airgap-maven-plugin:<version>:local-start` (`mvn`
  with no wrapper; `-pl <module>` in a build of several), running the class annotated `@SpringBootApplication`, or
  the one `-Dairgap.mainClass=...` names. Use the version the person or their organisation approved; ask if unknown.

## 2. Write testing/airgap-local-start.json

If `testing/external-systems.calm.json` exists (under-test's external systems list), name it as
`"external_systems_list": "testing/external-systems.calm.json"` and add only systems it lacks. Otherwise one system
per host the agent saw: read the reports of an earlier start or of the tests (`build/airgap/*/calls.jsonl`,
`target/airgap/*/calls.jsonl`, with `python3 -c` or `jq`), every line whose `kind` is `host-lookup`, `tcp`, `udp`,
`jndi`, `database`, `http` or `mail`. A refused host lookup names only the host, so read each setting's value where
its `setting.from` says (the file and line).
Keys in this order ([schema](https://github.com/fiftiesHousewife/under-test-airgap/blob/main/schema/airgap-local-start.schema.json)):

| Key | Value |
|---|---|
| `id` | the host lower-cased, each character but `a-z` and `0-9` turned into `-`, runs collapsed, ends trimmed |
| `addresses` | each distinct target for the host, as the report writes it, sorted |
| `approach` | `in-process-server` for a database: a JDBC URL, port 1521, 1433, 3306, 5432 or 50000, or a setting under `spring.datasource.` or `spring.r2dbc.` or naming `jdbc`; `recorded-responses` for an HTTP service: an `http` or `https` URL, port 80, 443 or 8080, or a setting whose value is such a URL; else `not-chosen`, for the person to decide |
| `settings` | each distinct `setting.name` of the host's lines, sorted; left out if none |

Start the file with `"$schema": "https://raw.githubusercontent.com/fiftiesHousewife/under-test-airgap/main/schema/airgap-local-start.schema.json"`
and a `systems` list sorted by `id`. A setting is the property the application reads (`spring.datasource.url`), never
an environment variable inside its value (`${POSTGRES_URL:...}`): a settings file can't override one. A system whose
lines name no setting has its address built in code; leave `settings` out and say it needs a stand-in bean.

For `in-process-server`, H2 must be on the application's runtime class path (`com.h2database:h2`); if the build
doesn't have it, say so rather than adding it. Keep any `arguments` the file has; they must keep the `local` profile
active (`--spring.profiles.active=<others>,local`).

## 3. Run the loop, if the person asks

Run it (step 1's command) and read the line it ends with:

| It says | Do |
|---|---|
| `finished: ready, and stayed so, with nothing refused` | Step 4 |
| `no system in the list has this address` | Add the system, as step 2 says, and run again |
| `the stand-in for system '<id>' is not chosen` | Ask the person to choose its approach; never choose one for a production host alone |
| `no system in the list has this address`, for a library's own call (an update check, usage statistics: the stack shows no application code) | Prefer the library's own switch to turn the call off; else ask the person whether to give it a system with `"approach": "keep-refused"`, which leaves it refused and goes on |
| `the report names no setting: the address is built in code` | The code needs a stand-in bean or a setting to read the address from; say where (the call's caller) |
| `no value for approach ...` | Give the system a `value`, or the approach a value in `approach_values` |
| `still refused after its stand-in was written` | The setting didn't take: another profile, an environment variable, or a second setting names the address; check the setting's `from` |
| `the start failed with no refused call` | Read what it shows (Spring Boot's diagnosis, or the root cause) and `start.log` beside the profile: a missing table, a missing answer, a missing bean |
| `inferred a database's schema ...` (between starts) | Nothing yet; the loop starts again. At the end, step 4's schema review |
| `still refusing calls after <n> starts` | Raise `max_starts` only if each start found a new system |

The loop's files are in `build/airgap/local-start/` (`target/airgap/local-start/` with Maven): the profile
`application-local.properties`, `start.log`, the answers it built in `stand-ins/<id>.json`, and every request its
stand-in servers were sent, in `stand-in-exchanges.jsonl`.

## 4. Review the stand-in answers

First find where the project keeps what it keeps for each system. Once the component written for testing is adopted,
it is that component's fixtures, `airgap/<id>/` in its resources: `src/characterization-tests/resources/` with Gradle, once
`src/characterization-tests/` exists, or `src/test/resources/` with Maven, once `src/test/resources/airgap/` exists. Then keep
everything below there, never under `testing/`:

| What | Before the component is adopted | Once it is |
|---|---|---|
| A stand-in server's answers | `testing/airgap-stand-ins/<id>.json` | `airgap/<id>/answers.json` |
| A database's schema | `testing/airgap-schemas/<id>.sql` | `airgap/<id>/changelog.sql`: append a changeset; never change one written |
| Rows for its login | `testing/airgap-schemas/<id>.rows.sql` | `airgap/<id>/rows.sql` |
| A stored procedure's stub | `testing/airgap-procedures/<id>/<procedure>.json` | `airgap/<id>/procedures/<procedure>.json` |

The loop moves what is left under `testing/` into the fixtures on its next run; one that differs from its fixture
stays, with a `[!]` row, for the person to merge.

Read `stand-in-exchanges.jsonl` ([schema](https://github.com/fiftiesHousewife/under-test-airgap/blob/main/schema/airgap-stand-in-exchanges.schema.json)):
each request with `answered_by: default` got an empty JSON object, which the application may have accepted without
working. For each, and each built answer in `stand-ins/<id>.json`, propose what to keep in the answers file the
table names ([schema](https://github.com/fiftiesHousewife/under-test-airgap/blob/main/schema/airgap-stand-in-responses.schema.json)),
by method and path: copy a built answer as it is, add to what the file already has, and write the person's own data
only where they give it. Copy nothing into the project unless the person agrees.

For a system with `"schema": "infer"` (an `h2-in-dialect` system whose project keeps no schema: ask the person
before adding it), read `schemas/<id>.sql` in the loop's folder: list each line marked `airgap:` (a type to choose, a
key taken from a name, a column order a positional INSERT depends on, a column that may be in another table) for the
person to decide, and each statement `h2-compatibility.json` beside it says didn't compile in H2 ([schema](https://github.com/fiftiesHousewife/under-test-airgap/blob/main/schema/airgap-h2-compatibility.schema.json)):
a missing table or column is the schema's to fix, a function or syntax H2 lacks is a dialect rule (the
add-a-dialect-rule skill). Before the component is adopted, propose copying the reviewed file to the schema's place in the table, made-up rows
and all or without them, only if they agree; once it is, the loop appends what it finds to the changelog itself. If
the application needs rows to get past its login, suggest keeping them where the table says, with the person's own test values, never production's. If the application
sends its SQL only when used, suggest an `exercise` that calls its
pages ([the guide](https://github.com/fiftiesHousewife/under-test-airgap/blob/main/docs/guides/local-start.md)).

## 5. Report

Tell the person, briefly: each system, its approach and setting, production hosts first; what the loop ended with,
and what it needs next; each request answered by default; and what to copy into the project to keep (the profile, the
stand-in answers). End with: "Nothing the application reached was real."
