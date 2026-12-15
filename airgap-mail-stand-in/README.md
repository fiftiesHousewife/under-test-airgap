# airgap-mail-stand-in

A mail server for tests, on this machine, published as `io.github.fiftieshousewife.airgap:airgap-mail-stand-in`. It
takes the mail an application sends, over SMTP with TLS, and keeps it for the tests to read, such as the code a login
mailed. The local-start loop starts it for an application it runs, and the tests the loop writes read from it. It
compiles to Java 8 and has no dependencies.

## What's in it

Package `io.github.fiftieshousewife.airgap.standins.mail`:

| Class | What |
|---|---|
| `MailServer` | The SMTP server with TLS |
| `KeptMail` | The mail it took |
| `MailedCodes` | The codes a login mailed |

Its test fixtures hold `SmtpClient`, which the other modules' tests send mail with.

## Build and test

```
./gradlew :airgap-mail-stand-in:check
```

## In this repo

- Used by: [stand-in-servers](../airgap-test-bench/stand-in-servers/README.md), [explorer](../airgap-test-bench/api-explorer/README.md),
  [generated-tests](../airgap-test-bench/generated-tests/README.md) and [local-start](../airgap-test-bench/loop/README.md), and built into the
  jars of the [airgap-gradle-plugin](../airgap-gradle-plugin/README.md) and the [airgap-maven-plugin](../airgap-maven-plugin/README.md).
