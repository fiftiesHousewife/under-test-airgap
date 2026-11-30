# Backlog

Open work for this repository, generated from the issue tracker by [under-test's backlog importer](https://github.com/fiftiesHousewife/under-test/blob/main/tools/backlog-import/README.md) after each import. Do not edit by hand.

Ordered by horizon (now, next, later), then items that are ready before items waiting on others.

## [The airgap agent refuses and reports every ordinary risky call, on every supported JDK](https://github.com/fiftiesHousewife/under-test-airgap/issues/1)

| | Item | Type | Owner | Done by | Waiting on |
|---|---|---|---|---|---|
| #92 | [A UDP connect through DatagramChannel.socket() is decided on JDK 15 and later](https://github.com/fiftiesHousewife/under-test-airgap/issues/92) | deliverable | Technical Architect | ai | – |
| #93 | [The JDK's HttpClient built without a proxy is judged by destination when the system's default proxy carries it](https://github.com/fiftiesHousewife/under-test-airgap/issues/93) | deliverable | Technical Architect | ai | – |
| #94 | [A socket through a SOCKS proxy is decided by the proxy's address as well as the destination](https://github.com/fiftiesHousewife/under-test-airgap/issues/94) | deliverable | Technical Architect | ai | – |
| #95 | [Reading a file a fresh checkout wouldn't have is decided however it's read: a read-write open, a copy, a move, a link](https://github.com/fiftiesHousewife/under-test-airgap/issues/95) | deliverable | Technical Architect | ai | – |
| #61 | [Opening a browser, mail program or other application through java.awt.Desktop is refused and reported](https://github.com/fiftiesHousewife/under-test-airgap/issues/61) | deliverable | Technical Architect | ai | – |
| #62 | [Printing through the JDK's print services is refused and reported, since a printer may be on another machine](https://github.com/fiftiesHousewife/under-test-airgap/issues/62) | deliverable | Technical Architect | ai | – |
| #31 | [Opening files on shared drives is refused and reported: \\server\share paths and mapped network drives](https://github.com/fiftiesHousewife/under-test-airgap/issues/31) | deliverable | Technical Architect | ai | – |
| #87 | [A file: entry with a relative path matches it under the build's root, as file:config/application-local.properties](https://github.com/fiftiesHousewife/under-test-airgap/issues/87) | deliverable | Technical Architect | ai | – |
| #75 | [A test's allowances never reach another test, in parallel runs or when allowed outside any test](https://github.com/fiftiesHousewife/under-test-airgap/issues/75) | deliverable | Technical Architect | ai | – |
| #76 | [The agent won't start if Byte Buddy reports any error rewriting a hook, probed or not](https://github.com/fiftiesHousewife/under-test-airgap/issues/76) | deliverable | Technical Architect | ai | – |
| #96 | [Nothing the application supplies runs while the agent decides a call, so nothing it does then goes unchecked](https://github.com/fiftiesHousewife/under-test-airgap/issues/96) | deliverable | Technical Architect | ai | – |
| #97 | [A container engine's socket is refused by whatever name it has, and its TCP port too](https://github.com/fiftiesHousewife/under-test-airgap/issues/97) | deliverable | Technical Architect | ai | – |
| #98 | [Folders a run may write in, and the build's output folders, don't make files already there readable](https://github.com/fiftiesHousewife/under-test-airgap/issues/98) | deliverable | Technical Architect | ai | – |
| #104 | [The local-start loop works with the configuration cache, from a build's root, and with old WAR-style applications](https://github.com/fiftiesHousewife/under-test-airgap/issues/104) | deliverable | Technical Architect | ai | – |
| #88 | [A call's line names the chain of Spring settings that gave its address, as spring.datasource.url <- POSTGRES_URL](https://github.com/fiftiesHousewife/under-test-airgap/issues/88) | deliverable | Technical Architect | ai | – |
| #91 | [The local-start loop starts in-process and recorded-responses servers, and knows readiness from Spring's own ready event](https://github.com/fiftiesHousewife/under-test-airgap/issues/91) | deliverable | Technical Architect | ai | – |
| #79 | [A setting refuses connections to other programs on the machine unless allowed, for projects that want tunnels and local proxies stopped, not only reported](https://github.com/fiftiesHousewife/under-test-airgap/issues/79) | deliverable | Technical Architect | ai | – |
| #99 | [Names under .localhost, ports owned by UDP, and the build tool's packages are judged as precisely as the docs say](https://github.com/fiftiesHousewife/under-test-airgap/issues/99) | deliverable | Technical Architect | ai | – |
| #100 | [The summary and the run's baseline include calls made while the JVM shuts down](https://github.com/fiftiesHousewife/under-test-airgap/issues/100) | deliverable | Technical Architect | ai | – |

## [This repo keeps itself in order: its checks, CI, decisions and releases](https://github.com/fiftiesHousewife/under-test-airgap/issues/2)

| | Item | Type | Owner | Done by | Waiting on |
|---|---|---|---|---|---|
| #78 | [The Maven try-it script keeps the jars it fetches in a folder only the engineer can write, and checks their checksums](https://github.com/fiftiesHousewife/under-test-airgap/issues/78) | task | Toolkit Owner | ai | – |

## [The airgap agent is ready for a company to approve and use, with Gradle or Maven](https://github.com/fiftiesHousewife/under-test-airgap/issues/3)

| | Item | Type | Owner | Done by | Waiting on |
|---|---|---|---|---|---|
| #73 | [Decide whether a project's settings file may loosen the mode (report, log, off) on every engineer's machine](https://github.com/fiftiesHousewife/under-test-airgap/issues/73) | decision | Technical Architect | person | – |
| #102 | [Decide whether each round's new baseline entries wait for a person's approval before the next run lets them through](https://github.com/fiftiesHousewife/under-test-airgap/issues/102) | decision | Technical Architect | person | – |
| #103 | [Decide whether native libraries known to reach the network or a container engine (Netty's native transports, JNA, junixsocket) are refused by default](https://github.com/fiftiesHousewife/under-test-airgap/issues/103) | decision | Technical Architect | person | – |
| #74 | [Tests or applications that Maven runs in its own JVM are noticed however that's asked for](https://github.com/fiftiesHousewife/under-test-airgap/issues/74) | deliverable | Technical Architect | ai | – |
| #101 | [Every guarded run leaves a record that the agent started, and the build tools and the loop fail without one](https://github.com/fiftiesHousewife/under-test-airgap/issues/101) | deliverable | Technical Architect | ai | – |
| #105 | [A path or list with ; in it can't add settings to the agent's command line](https://github.com/fiftiesHousewife/under-test-airgap/issues/105) | deliverable | Technical Architect | ai | – |
