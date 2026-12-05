package io.github.fiftieshousewife.airgap.agent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.agent.addresses.OwnPorts;
import io.github.fiftieshousewife.airgap.agent.settings.Mode;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

// In log mode nothing is refused, and every call is recorded in detail, calls inside this JVM included.
class LogModeTest {

    private static final Clock NOON = Clock.fixed(Instant.parse("2026-01-02T12:00:00Z"), ZoneOffset.UTC);

    private final List<Call> recorded = new ArrayList<>();
    private ReportSchema reportSchema;

    @BeforeEach
    void readTheReportsSchema() throws IOException {
        reportSchema = new ReportSchema("airgap.schema");
    }

    private Decider decider(final String mode) {
        return new Decider(Settings.parse("mode=" + mode), recorded::add, NOON);
    }

    // A port one of this JVM's sockets has been bound to.
    @SuppressFBWarnings(value = "UNENCRYPTED_SERVER_SOCKET", justification = "Bound to loopback, and nothing connects")
    private static int ownPort() throws IOException {
        try (ServerSocket own = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            OwnPorts.noteBound(own);
            return own.getLocalPort();
        }
    }

    private static Target loopback(final int port) {
        return Target.ofAddress(new InetSocketAddress(InetAddress.getLoopbackAddress(), port));
    }

    @Test
    void recordsCallsInsideThisJvmAsAlwaysAllowed() throws IOException {
        final Throwable refusal = decider("log").decide(Kind.TCP, loopback(ownPort()), CallContext.NONE);

        assertAll(
                () -> assertThat(refusal).isNull(),
                () -> assertThat(recorded).extracting(Call::getOutcome).containsExactly("allowed"),
                () -> assertThat(recorded).extracting(Call::getAllowedBy).containsExactly("always"),
                () -> assertThat(reportSchema.problems(recorded.get(0).toJson())).isEmpty());
    }

    @Test
    void refusesNothingAndRecordsTheTimeTheThreadTheWholeCommandAndTheWholeStack() {
        final Throwable refusal = decider("log").decide(Kind.PROCESS,
                Target.ofCommand(Arrays.asList("psql", "-h", "db.example.invalid")), CallContext.NONE);
        final Call call = recorded.get(0);

        assertAll(
                () -> assertThat(refusal).isNull(),
                () -> assertThat(call.getOutcome()).isEqualTo("reported"),
                () -> assertThat(call.getTime()).isEqualTo("2026-01-02T12:00:00Z"),
                () -> assertThat(call.getThread()).isEqualTo(Thread.currentThread().getName()),
                () -> assertThat(call.getDetail()).isEqualTo("psql -h db.example.invalid"),
                () -> assertThat(call.getStack()).hasSizeGreaterThan(12)
                        .noneMatch(frame -> frame.startsWith("io.github.fiftieshousewife.airgap.agent.")),
                () -> assertThat(call.toJson()).contains("\"time\":\"2026-01-02T12:00:00Z\"", "\"detail\":"),
                () -> assertThat(reportSchema.problems(call.toJson())).isEmpty());
    }

    @Test
    void leavesThisJvmItselfAndTheDetailOutInOtherModes() throws IOException {
        final Decider reporting = decider("report");
        reporting.decide(Kind.TCP, loopback(ownPort()), CallContext.NONE);
        reporting.decide(Kind.PROCESS, Target.ofCommand(Arrays.asList("psql", "-h", "x")), CallContext.NONE);

        assertAll(
                () -> assertThat(recorded).hasSize(1),
                () -> assertThat(recorded.get(0).getDetail()).isNull(),
                () -> assertThat(recorded.get(0).getTime()).isNull(),
                () -> assertThat(recorded.get(0).getStack()).hasSizeLessThanOrEqualTo(12));
    }

    @Test
    void isNamedLogInTheSettings() {
        assertThat(Settings.parse("mode=log").getMode()).isEqualTo(Mode.LOG);
    }
}
