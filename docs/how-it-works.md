# How the airgap agent works

For people using the agent: what a Java agent is, how this one changes the JVM it runs in, and what happens to each
call. [The design](design.md) has the details: every hook, on every JDK, and why each is where it is.

## A test run, with and without the agent

Old code reaches whatever its settings name. In a test, that can be a production database, a real payment service, or
a credentials file only your machine has.

![A test calls your code, which calls a JDBC driver, an HTTP client and a file; each reaches the real system: a production database, a payments service on another machine, and a credentials file](diagrams/a-test-run-without-the-agent.svg)

Under the agent, each of those calls is blocked before it starts, with the exception a machine without a network, or
without that file, would throw. The test fails the way it would offline, and the report names the test, the line of
your code and the system it tried to reach.

![The same test run, with each call to the database, the payments service and the credentials file blocked: as a network that's down, a host that won't resolve and a missing file](diagrams/a-test-run-under-the-agent.svg)

You decide what each system is replaced with in tests, and allow that. The agent doesn't choose a stand-in itself:

![The same test run with an in-memory H2 database and WireMock standing in for the database and the payments service, inside the frame of what the test runs](diagrams/a-test-run-with-stand-ins.svg)

## What a Java agent is

A Java agent is a jar the JVM loads before your application's `main`, or before the test runner, because the command
line names it:

```
java -javaagent:airgap-agent.jar=mode=refuse -jar your-app.jar
```

The JVM hands an agent its instrumentation API, which lets the agent change the bytecode of classes: those about to
load, and those already loaded. Nothing in your code or your build's dependencies changes, and nothing outside the JVM
is touched. The Gradle plugin and the Maven extension write that command-line option into each test JVM, and into
applications they start, so you don't.

## How it changes the JVM

At start, before any of your code runs, the agent:

1. **Rewrites a few dozen JDK methods,** the lowest points every route to a risky call passes through:
   `Socket.connect`, the NIO channels' connect and send, `InetAddress`'s lookup, `ProcessBuilder.start`,
   `FileInputStream`'s open, `System.loadLibrary`, `Runtime.exit` and the like. It uses
   [Byte Buddy](https://bytebuddy.net) to copy a few lines into the start of each, so the method asks the agent
   before it does anything. Because every library, from an old JDBC driver to Netty, ends up in one of these methods,
   every library's calls are seen, without the agent knowing about any library.
2. **Puts its own classes where the JDK can see them** (the bootstrap class path), since the lines it copied into the
   JDK's own classes call it.
3. **Checks itself.** It makes each kind of call once, harmlessly (to a name that can't resolve, a folder that doesn't
   exist), and confirms each rewritten method stopped it. If any didn't, because a JDK changed in a way the agent
   doesn't know, the agent stops the JVM rather than guard it partly.

It doesn't change your classes. It decides mostly by where the call goes: a host and port, a file's path, a program's
name. Who is asking counts only to let the JDK's own, the build tool's own and the running test's allowed calls go
ahead.

## What happens to one call

![Your code calls Socket.connect, a JDK method rewritten at start. Its first lines are the hook, which asks the decider; the decider writes a line to calls.jsonl. Blocked, the method throws, and the call doesn't connect to the other machine](diagrams/one-call-refused.svg)

The decider looks, in order, at whether the call stays inside the JVM (always allowed, and reported only in `log`
mode), whether it goes to another program on your machine (allowed, and reported), and whether the settings file, the
running test's own allowance or the project's baseline allows it. Anything else is blocked, in the default `refuse`
mode, except writes outside the project and native libraries, which are only reported unless the settings file says
to block them; in `report` mode everything goes ahead and is only reported.

![Allowed, the same method carries on as usual after the hook, and the call is still written to calls.jsonl](diagrams/one-call-allowed.svg)

Every call the agent sees, blocked or allowed, is a line in the report, with the test that was running, the line of
your code that made it, and where its address came from, for Spring applications. [The README](../README.md#2-read-the-report)
shows how to read one.

## What it doesn't do

* **It doesn't put mocks, fakes or stubs in place.** A blocked call fails; it doesn't get a made-up response (see
  [Refused calls fail as an unplugged machine would, never with made-up success](decisions/0003-refused-calls-fail-as-an-unplugged-machine-would-never-with-made-up-success.md)).
  You choose stand-ins and allow them: an in-memory database, WireMock, a container on your machine. For a Spring
  application, `airgapLocalStart` (or the Maven plugin's `local-start` goal) writes stand-in settings for each system a
  start reaches into a `local` profile, so the application starts on your machine.
* **It doesn't guard against hostile code.** Code that sets out to get round it can (see
  [The airgap agent guards against accidental calls from old code, not against hostile code](decisions/0002-the-airgap-agent-guards-against-accidental-calls-from-old-code-not-against-hostile-code.md)).
* **It doesn't see native code's own calls.** A library that talks to the network from C is seen only when it is
  loaded; [the README](../README.md#what-it-doesnt-catch) lists what that leaves.

## The diagrams

The diagrams are drawn from the text files beside them in [diagrams](diagrams), `a-test-run.map`, `one-call.map` and
`local-start.map`, in the same hand as the [under-test lessons](https://github.com/fiftiesHousewife/under-test-lessons)' test maps.
