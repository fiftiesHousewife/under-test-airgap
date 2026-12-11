package example.airgap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import example.airgap.jdbc.StandInServing;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

// In a local start, each database standing in is served by an H2 TCP server, which accepts only the key made for the
// run as the database's name, so the explorer can read and make rows from its own JVM. A test run starts no server.
// Measured in a JVM of its own under the agent, which serves on this machine's own addresses.
@Tag("no-sandbox")
@Timeout(value = 120, unit = TimeUnit.SECONDS)
class StandInServersTest {

    private static String run(final Path folder, final String run) throws IOException, InterruptedException {
        Files.write(folder.resolve("jdbc-redirects.txt"), Collections.singletonList("192.0.2.1 5432 postgresql"),
                StandardCharsets.UTF_8);
        final String agent = System.getProperty("airgap.test.agent");
        return JavaRuns.run(JavaRuns.java(), "-Xbootclasspath/a:" + agent, "-javaagent:" + agent + "=report="
                + folder.resolve("calls.jsonl") + ";run=" + run + ";root=" + folder + ";project=example.airgap.",
                "-cp", System.getProperty("java.class.path"), StandInServing.class.getName(),
                folder.resolve("calls-h2-servers.jsonl").toString()).output;
    }

    @Test
    void aLocalStartServesEachStandInDatabaseUnderItsKeyAlone(@TempDir final Path folder)
            throws IOException, InterruptedException {
        final String output = run(folder, "local-start");
        assertAll(
                () -> assertThat(output).contains("by key\trows 0", "by name\terror 28000"),
                () -> assertThat(new String(Files.readAllBytes(folder.resolve("calls-h2-servers.jsonl")),
                        StandardCharsets.UTF_8)).containsPattern("\"h2_jar\":\"[^\"]*h2-[^\"]*\\.jar\""));
    }

    @Test
    void aTestRunStartsNoServer(@TempDir final Path folder) throws IOException, InterruptedException {
        final String output = run(folder, "test");
        assertAll(
                () -> assertThat(folder.resolve("calls-h2-servers.jsonl")).doesNotExist(),
                () -> assertThat(output).doesNotContain("rows"));
    }
}
