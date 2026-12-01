package io.github.fiftieshousewife.airgap.localstart;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// A start may connect to a port on this machine only if the loop opened it, or the settings list it: any other may be
// a tunnel to production.
class LocalPortsTest {

    static String toThisMachine(final String target) {
        return "{\"kind\": \"tcp\", \"target\": \"" + target + "\", \"outcome\": \"allowed\", \"allowed_by\": "
                + "\"this-machine\", \"caller\": \"Orders.main(Orders.java:3)\"}";
    }

    private static String stopFor(final Path folder, final LocalPorts ports, final String... lines)
            throws IOException {
        final Path report = folder.resolve("calls.jsonl");
        Files.write(report, String.join("\n", lines).getBytes(StandardCharsets.UTF_8));
        return ports.stopFor(report.toFile());
    }

    @Test
    void stopsOnAPortTheLoopDidntOpenOrTheSettingsDontList(@TempDir final Path folder) throws IOException {
        final LocalPorts ports = new LocalPorts(Arrays.asList(5433, 41000), Collections.singletonList(6379));
        final String refused = "{\"kind\": \"tcp\", \"target\": \"localhost:5432\", \"outcome\": \"refused\"}";
        final String listed = "{\"kind\": \"tcp\", \"target\": \"localhost:5432\", \"outcome\": \"allowed\","
                + " \"allowed_by\": \"testing/airgap.yaml\"}";

        assertAll(
                () -> assertThat(stopFor(folder, ports, toThisMachine("localhost:5433"),
                        toThisMachine("127.0.0.1:41000"), toThisMachine("localhost:6379"), refused, listed)).isNull(),
                () -> assertThat(stopFor(folder, ports, toThisMachine("localhost:5433"),
                        toThisMachine("localhost:5432"))).startsWith("stopped: the start connected to localhost:5432"
                        + " on this machine, a port the loop didn't open").contains("list the port in local_ports"),
                () -> assertThat(stopFor(folder, LocalPorts.none(), toThisMachine("[::1]:8080")))
                        .contains("[::1]:8080"),
                () -> assertThat(stopFor(folder, LocalPorts.none())).isNull(),
                () -> assertThat(LocalPorts.portOf("localhost")).isEqualTo(-1),
                () -> assertThat(LocalPorts.portOf("localhost:99999999")).isEqualTo(-1));
    }

    @Test
    void theLoopStopsWhenAStartConnectsToOne(@TempDir final Path folder) throws IOException, InterruptedException {
        final Path report = folder.resolve("calls.jsonl");
        final Starter tunnel = () -> {
            try {
                Files.write(report, toThisMachine("localhost:15432").getBytes(StandardCharsets.UTF_8));
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
            return new StartResult(true, null, Collections.<String>emptyList());
        };

        final Outcome outcome = LocalStart.builder().standIns(new StandIns(LocalStartSettings.parse("{}",
                folder.toFile()))).starter(tunnel).report(report.toFile())
                .profile(folder.resolve("local/application-local.properties").toFile()).maxStarts(3).build().run();

        assertAll(
                () -> assertThat(outcome.isFinished()).isFalse(),
                () -> assertThat(outcome.getMessage()).contains("connected to localhost:15432 on this machine"),
                () -> assertThat(outcome.getStarts()).hasSize(1));
    }
}
