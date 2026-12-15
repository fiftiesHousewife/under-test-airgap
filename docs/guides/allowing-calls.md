# Allowing calls, and files outside source control

For people using the agent. The [README](../../README.md) shows how to get the first report; this guide says how to
let a call go ahead once you've decided it should, and what the agent does with native libraries, files and Spring
settings.

## Spring applications

In a Spring application, each line also names the property that held the address and where it was read
(`"setting":{"name":"spring.datasource.url","from":"class path resource [application.properties] - 3:21"}`), and the
active `profiles`, so a test profile needs one override per line. Calls made while Spring starts, such as fetching
configuration from Spring Cloud Config or Vault, are marked `spring_start_up`. A Spring context started with a
`prod`, `production` or `live` profile active fails to start; name your own production profiles in
`testing/airgap.yaml` (`production_profiles: [prd]`).

The agent doesn't start on a production machine. If this machine's short host name matches `production_hosts`, the
JVM stops at start with why. The check runs in every mode, `off` included. The host name is `HOSTNAME`'s, else
`COMPUTERNAME`'s, else the system's; an empty variable counts as unset.

| Host name | With the default, `.*p` |
|---|---|
| `ledger01p.corp.example` | Stops: the short name ends in p |
| `ledger01d.corp.example` | Starts |
| `laptop` | Stops: set `production_hosts: "(?!laptop).*p"` |

Name your own pattern in `testing/airgap.yaml`, such as `production_hosts: "prd-.*"`.

## What goes ahead, and allowing more

Calls to `localhost` are always allowed. Those to the JVM's own servers aren't reported; those to any other program
on your machine are, since it may pass them on, and a Docker or Podman socket is blocked unless a `unix:` entry
(`unix:docker.sock`) allows it. To allow anything else, such as a stand-in under its own host name or a
program a test starts on purpose:

- **for one test class or method**, use `@AllowCalls` from `airgap-junit` (JUnit 5 and later), on the class or the
  method:

  ```java
  import io.github.fiftieshousewife.airgap.junit.AllowCalls;

  @AllowCalls("wiremock.test:8089")
  class PaymentClientTest { ... }
  ```

  On a class, it covers the class's set-up and tear-down too (`@BeforeAll`, the constructor, Spring's start-up), and
  applies to subclasses and to `@Nested` classes inside it. On a method, it adds to what the class allows.

- **for the whole project**, list it in `testing/airgap.yaml`, with what it is, so whoever reviews the file knows why
  it's allowed ([the file's schema](../../schema/airgap-settings.schema.json)):

  ```yaml
  allow:
    - target: wiremock.test:8089
      reason: WireMock standing in for the payment service
    - target: process:git
      reason: The release notes test reads the project's history
  ```

  The plugin hands the file to the agent, and the agent also finds it on its own in the folder a JVM starts in. A
  file that's wrong stops the run at start, saying what's wrong and on which line.

- **for one run**, use the agent's `allow` setting (see [the settings](running-it-yourself.md#settings)), for example
  `allow=wiremock.test:8089,process:git`. It adds to the file's entries.

Each entry is a host (`wiremock.test`), a host and port (`wiremock.test:8089`), a program by its file name or path
(`process:git`), or a native library (`native:sqlitejdbc`, which matches `libsqlitejdbc.so` and `sqlitejdbc.dll`
too). Programs and libraries may use `*` for any run of characters: `process:redis-server-*` allows the Redis server
embedded-redis unpacks. A host may begin with `*.`, before at least two names: `*.stand-ins.example.com` allows every
name below that domain. Nothing allows a test to end the JVM.

## Keeping calls away from production

List what must stay blocked in `never`, in the same forms. A call to one is blocked in every mode, `report` and
`log` included, whatever `allow`, `@AllowCalls` or the baseline say, so production stays out of reach even in a run
that lets everything else through:

```yaml
never: ["*.prod.example.com", "ledger.example.com:5432", "process:kubectl"]
```

## Native libraries

Native libraries are reported but load, since blocking one can stop a whole test suite, unless the file says
`native_libraries: refuse`. Then some libraries that unpack native code of their own to a temporary file, with a
version or random id in its name, need an entry:

| Library | Blocked, the tests show | Entry |
|---|---|---|
| SQLite's JDBC driver | tests that use the database fail | `native:*sqlitejdbc` |
| Conscrypt, used by WireMock's web server for TLS | `No Server ALPNProcessors` | `native:*conscrypt*` |
| Netty's native transports and DNS resolver | nothing: Netty carries on without them | `native:netty_*` if you want them |

## Writing outside the project

Writes outside the project are reported but go ahead, unless the file says `file_writes: refuse`. Inside the project
means the build's root folder, the temporary folder, the report's folder and any folders the file lists:

```yaml
file_writes: refuse
write_folders:
  - folder: ~/.m2/repository
    reason: The tests install the library they build
```


## Files that aren't in source control

A run should behave as it would on a fresh checkout on a fresh machine, so reading a file that wouldn't be there is
blocked as a missing file and reported: a `.env` or `application-local.yml` git doesn't track, `~/.aws/credentials`,
`/etc/myapp/db.properties`. Files git tracks, what the build makes (`build/`, `target/`), the temporary folder, files
the run made or wrote over itself, the JDK, your dependencies and the operating system's own files are read as usual.
Under [the test bench](test-bench.md), a file an earlier start of the loop wrote in your project is read as usual too.
Copying, moving or linking a file counts as reading it, and so does opening it to read and write. A new file
you haven't added to git yet is blocked until you `git add` it. To allow a file anyway, add a `file:` entry:

| Entry | Allows |
|---|---|
| `file:local.env` | Any file of that name |
| `file:config/application-local.properties` | That one file, by its path from the build's root |
| `file:/etc/myapp/*.properties` | Files by their full path, with `*` wildcards |

## TIBCO Rendezvous

Rendezvous sends through a daemon on your machine, so the agent can't see its traffic on the network. It hooks
Rendezvous itself: the agent blocks making a transport, which fails as it would on a machine with no daemon,
unless a `tibrv:` entry allows its service, and each message sent and each listener is reported with its subject.

## Seeing everything, `localhost` included

When you run a service against stand-ins on your own machine, `mode=log` (in the plugin's `airgap { mode = "log" }`,
`-Dairgap.mode=log` for Maven or the try-it init script) blocks nothing and reports every call, calls to the machine
itself included. Each line adds the time, the thread, the whole stack and, for a program, its whole command with its
arguments, so treat the report as you would a log that may hold a password. Don't use it against production: it lets
everything through.
