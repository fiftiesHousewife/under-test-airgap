package io.github.fiftieshousewife.airgap.agent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.IOException;
import java.net.ConnectException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// A target the settings file's never list names is refused in every mode, report and log included, whatever the
// settings, the running test or the baseline allow; and recorded as refused. Others are decided as ever.
// A never list on the command line blocks a port on this machine, which is otherwise allowed, and adds to the
// settings file's list, as the test bench's kept-refused systems need
class DeciderNeverTest {

    private final List<Call> recorded = new ArrayList<>();
    private final RecordedCalls blockedCalls = new RecordedCalls();

    private Decider decider(final Path folder, final String arguments) throws IOException {
        final Path file = folder.resolve("airgap.yaml");
        Files.write(file, ("never: [\"*.prod.example.invalid\", ledger.example.invalid:5432]\n"
                + "allow:\n  - target: db.prod.example.invalid\n    reason: the never list must win\n")
                .getBytes(StandardCharsets.UTF_8));
        return new Decider(Settings.parse("settings=" + file + ";root=" + folder + ";" + arguments), recorded::add);
    }

    private static Target remote(final String host, final int port) {
        return Target.ofAddress(InetSocketAddress.createUnresolved(host, port));
    }

    @Test
    void refusesWhatTheNeverListNamesInEveryMode(@TempDir final Path folder) throws IOException {
        final Decider reporting = decider(folder, "mode=report");
        final Decider logging = decider(folder, "mode=log");
        final CallContext test = new CallContext("LedgerTest.posts",
                new Allowlist(List.of("ledger.example.invalid")));
        assertAll(
                () -> assertThat(reporting.decide(Kind.TCP, remote("db.prod.example.invalid", 5432), CallContext.NONE))
                        .isInstanceOf(IOException.class),
                () -> assertThat(logging.decide(Kind.TCP, remote("a.b.prod.example.invalid", 443), CallContext.NONE))
                        .isInstanceOf(IOException.class),
                () -> assertThat(reporting.decide(Kind.TCP, remote("ledger.example.invalid", 5432), test))
                        .isInstanceOf(IOException.class),
                () -> assertThat(reporting.decide(Kind.TCP, remote("ledger.example.invalid", 8080), test)).isNull(),
                () -> assertThat(reporting.decide(Kind.TCP, remote("prod.example.invalid", 443), CallContext.NONE))
                        .isNull(),
                () -> assertThat(reporting.allows(Kind.TCP, remote("db.prod.example.invalid", 5432), test)).isFalse(),
                () -> assertThat(recorded).extracting(Call::getOutcome)
                        .containsExactly("refused", "refused", "refused", "allowed", "reported"));
    }

    @Test
    void blocksAPortOnThisMachineAndAddsToTheFilesList(@TempDir final Path folder) throws IOException {
        final Target mail = Target.ofAddress(new InetSocketAddress(InetAddress.getLoopbackAddress(), 3025));
        final Target other = Target.ofAddress(new InetSocketAddress(InetAddress.getLoopbackAddress(), 3026));
        final Decider blocking = blockedCalls.decider("never=localhost:3025");
        final Path file = Files.writeString(folder.resolve("airgap.yaml"), "never:\n  - process:git\n");
        assertAll(
                () -> assertThat(blocking.decide(Kind.TCP, mail, CallContext.NONE))
                        .isInstanceOf(ConnectException.class),
                () -> assertThat(blocking.decide(Kind.TCP, other, CallContext.NONE)).isNull(),
                () -> assertThat(blockedCalls.calls()).extracting(Call::getAllowedBy)
                        .containsExactly(null, "this-machine"),
                () -> assertThat(Settings.parse("settings=" + file + ";never=localhost:3025").getNever().getEntries())
                        .containsExactly("process:git", "localhost:3025"));
    }
}
