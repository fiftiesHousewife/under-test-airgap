# stand-ins

What a project's tests stand in with, published as `io.github.fiftieshousewife.airgap:airgap-stand-ins`: a JDBC
driver that opens H2 in a database's dialect, and a mail server. The tests the local-start loop writes depend on it,
and the loop starts the same mail server for an application it runs. The dialect rules are inside the jar and H2 is
its one dependency, so a project needs only this artifact. It compiles to Java 8.

Not the same as [stand-in-servers](../stand-in-servers/README.md), the loop's module that chooses a stand-in for each
system and starts it.

## What's in it

Packages under `io.github.fiftieshousewife.airgap.standins`:

| Package | What |
|---|---|
| the main package | `AirgapDriver`, the driver for URLs such as `jdbc:airgap:oracle:orders`, and `StandInUrl`, which reads them |
| `mail` | `MailServer`, an SMTP server with TLS on this machine; `KeptMail`, the mail it took; `MailedCodes`, the codes a login mailed |

## Build and test

```
./gradlew :stand-ins:check
```

Its test fixtures hold `SmtpClient`, which the other modules' tests send mail with.

## In this repo

- Depends on: [dialects](../dialects/README.md), built into its jar.
- Used by: [stand-in-servers](../stand-in-servers/README.md), [explorer](../explorer/README.md),
  [generated-tests](../generated-tests/README.md) and [local-start](../local-start/README.md), and built into the
  jars of the [airgap-gradle-plugin](../airgap-gradle-plugin/README.md) and the [airgap-maven-plugin](../airgap-maven-plugin/README.md).
