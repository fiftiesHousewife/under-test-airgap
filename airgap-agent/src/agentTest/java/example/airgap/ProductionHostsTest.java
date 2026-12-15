package example.airgap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// The agent doesn't start on a machine whose host name matches production_hosts: the JVM stops, saying why
class ProductionHostsTest {

    @Test
    void stopsTheJvmOnAProductionHost(@TempDir final Path folder) throws IOException, InterruptedException {
        final Path settings = Files.write(folder.resolve("airgap.yaml"),
                "production_hosts: \".*\"\n".getBytes(StandardCharsets.UTF_8));
        final JavaRuns.Result stopped = JavaRuns.runJava("settings=" + settings + ";report="
                + folder.resolve("calls.jsonl"));
        assertAll(
                () -> assertThat(stopped.exitCode).isNotZero(),
                () -> assertThat(stopped.output).contains("matches production_hosts, .*, so it may be a production"
                        + " server"));
    }
}
