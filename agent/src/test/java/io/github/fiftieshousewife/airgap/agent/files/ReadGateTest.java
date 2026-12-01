package io.github.fiftieshousewife.airgap.agent.files;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.agent.Allowlist;
import io.github.fiftieshousewife.airgap.agent.Call;
import io.github.fiftieshousewife.airgap.agent.CallContext;
import io.github.fiftieshousewife.airgap.agent.Kind;
import io.github.fiftieshousewife.airgap.agent.RecordedCalls;
import io.github.fiftieshousewife.airgap.agent.Refusals;
import io.github.fiftieshousewife.airgap.agent.Settings;
import io.github.fiftieshousewife.airgap.agent.Target;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// A read goes ahead if the file would be there on a fresh checkout on a fresh machine; anything else is refused as a
// missing file in refuse mode, unless a file: entry allows it, and reported.
class ReadGateTest {

    private final RecordedCalls recorded = new RecordedCalls();

    @Test
    void letsReadsAFreshCheckoutOnAFreshMachineWouldHave(@TempDir final Path root) throws IOException {
        ReadGate.open(Settings.parse("root=" + root + ";report=" + root.resolve("build/airgap/calls.jsonl")));
        ReadGate.noteWritten(root.resolve("written-by-this-run.txt").toString());
        final String home = System.getProperty("user.home");

        assertAll(
                () -> assertThat(ReadGate.wouldBeThere(root.resolve("build/resources/test/app.yml").toString()))
                        .isTrue(),
                () -> assertThat(ReadGate.wouldBeThere(root.resolve("written-by-this-run.txt").toString())).isTrue(),
                () -> assertThat(ReadGate.wouldBeThere(System.getProperty("java.home") + "/lib/security/cacerts"))
                        .isTrue(),
                () -> assertThat(ReadGate.wouldBeThere(System.getProperty("java.io.tmpdir") + "/x.pem")).isTrue(),
                () -> assertThat(ReadGate.wouldBeThere("/dev/urandom")).isTrue(),
                () -> assertThat(ReadGate.wouldBeThere("/etc/hosts")).isTrue(),
                () -> assertThat(ReadGate.wouldBeThere("/usr/share/zoneinfo/UTC")).isTrue(),
                () -> assertThat(ReadGate.wouldBeThere(home + "/.m2/repository/x/y.pom")).isTrue(),
                () -> assertThat(ReadGate.wouldBeThere(home + "/.aws/credentials")).isFalse(),
                () -> assertThat(ReadGate.wouldBeThere(home + "/.m2/settings.xml")).isFalse(),
                () -> assertThat(ReadGate.wouldBeThere(home + "/.gradle/gradle.properties")).isFalse(),
                () -> assertThat(ReadGate.wouldBeThere("/etc/myapp/db.properties")).isFalse());
    }

    @Test
    void refusesInRefuseModeAsAMissingFileUnlessAFileEntryAllowsIt() throws IOException {
        final Target credentials = Target.ofFile("/home/me/.aws/credentials");
        final Target config = Target.ofFile("/etc/myapp/db.properties");

        assertAll(
                () -> assertThat(recorded.decider("mode=refuse").decide(Kind.FILE_READ, credentials, CallContext.NONE))
                        .isInstanceOf(FileNotFoundException.class)
                        .hasMessage("/home/me/.aws/credentials (not in source control: " + Refusals.REFUSED + ")"),
                () -> assertThat(recorded.decider("allow=file:/etc/myapp/*")
                        .decide(Kind.FILE_READ, config, CallContext.NONE)).isNull(),
                () -> assertThat(recorded.decider("mode=report").decide(Kind.FILE_READ, credentials, CallContext.NONE))
                        .isNull(),
                () -> assertThat(new Allowlist(List.of("file:credentials")).allows(Kind.FILE_READ, credentials))
                        .as("by file name").isTrue(),
                () -> assertThat(new Allowlist(List.of("/etc/myapp/db.properties")).allows(Kind.FILE_READ, config))
                        .as("a host entry").isFalse(),
                () -> assertThat(recorded.calls()).extracting(Call::getOutcome)
                        .containsExactly("refused", "allowed", "reported"),
                () -> assertThat(recorded.schemaProblems()).isEmpty());
    }
}
