---
status: proposed
decision-makers: Airgap maintainers
group: How it works
---

# A read of a file a fresh checkout wouldn't have is refused as missing, and reported

**Decided by:** Airgap maintainers · **Status:** proposed

## Context and Problem Statement

Old code finds production through files that live only on someone's machine: credentials in the home folder
(`~/.aws/credentials`, `~/.pgpass`, `~/.kube/config`), a `.env` or `application-local.yml` that git ignores, a
properties file under `/etc` naming a production database. The agent saw none of these: it watched writes, never
reads. The agent runs on engineers' own machines, against a local checkout, never in production. On a fresh checkout
on a fresh machine such a file is missing, and the code fails without it; failing the same way under the agent costs
nothing and stops the run reaching whatever the file names.

## Considered Options

* **Refuse a read of any file a fresh checkout on a fresh machine wouldn't have**  
  Allowed: files git tracks, read from `.git/index` without starting git; the build's output (`build`, `target`,
  `out`, `bin`, `.gradle`, `node_modules`) and git's own folder; the temporary and report folders and
  `write_folders`; files this JVM wrote; the JDK; the build tool's downloads; the class path; code by its extension;
  the operating system's own files; and the build tool's and agent's own reads. Anything else is refused as a missing
  file in `refuse` mode, unless a `file:` entry allows it, and reported in every mode.
* **Refuse only files that look like secrets**  
  A list of credential locations and names (`.pem`, `.env`, `~/.aws`). Misses the commonest case in old code, a
  properties file with a password at a fixed path, and needs the list kept up to date.
* **Report reads, refuse none**  
  Safe for every project, but the run still reads the production credentials, which is what turns an accidental call
  into a successful one.

## Decision Outcome

Proposed: refuse a read of any file a fresh checkout on a fresh machine wouldn't have. The test is one an engineer can
reason about without a list: would it be there if I cloned the project on a new machine?

### Consequences

* A new hook, `file-read-stream`, on `FileInputStream`'s private `open`; `RandomAccessFile` and channels opened to
  read go through the existing file hooks. `Kind.FILE_READ` reports as `file-read`, and `file:` allowlist entries are
  new.
* A file not yet added to git is refused until it is, since nothing tells it from a stray local file. The refusal says
  "not in source control".
* `File.exists` and the like still answer truthfully, so code that checks before reading sees a refused read rather
  than a missing file.
* Without git, or with an index the agent can't read, everything inside the build's root counts as in source control.
* Reads are among the JVM's busiest calls: code (classes, jars, native libraries) is let through on its name alone,
  before any other work, and the index is read once.

## More Information

* Builds on: [Writes outside the project are reported, and refused only when the settings say so](0019-writes-outside-the-project-are-reported-and-refused-only-when-the-settings-say-so.md)
* Later decisions that build on this: none yet
* Background: [the design: what counts as a risky call](../design.md#what-counts-as-a-risky-call-and-wheres-its-caught) and [its limits](../design.md#its-limits)
