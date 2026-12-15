package example.airgap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

// In log mode, a JVM's calls to the machine itself are reported too, in detail, and nothing is refused.
@Timeout(value = 60, unit = TimeUnit.SECONDS)
class LogModeTest {

    @Test
    void reportsCallsToTheMachineItselfInDetail(@TempDir final Path folder)
            throws IOException, InterruptedException {
        final Path report = folder.resolve("calls.jsonl");
        final String agent = System.getProperty("airgap.test.agent");
        final JavaRuns.Result run = JavaRuns.run(JavaRuns.java(), "-Xbootclasspath/a:" + agent,
                "-javaagent:" + agent + "=mode=log;report=" + report + ";project=example.airgap.",
                "-cp", System.getProperty("java.class.path"), LoopbackCall.class.getName());
        final List<String> tcp = Files.readAllLines(report, StandardCharsets.UTF_8).stream()
                .filter(line -> line.contains("\"kind\":\"tcp\"")).collect(Collectors.toList());

        assertAll(
                () -> assertThat(run.exitCode).as(run.output).isZero(),
                () -> assertThat(tcp).isNotEmpty().allMatch(line -> line.contains("\"allowed_by\":\"always\"")
                        && line.contains("\"time\":\"") && line.contains("\"thread\":\"main\"")
                        && line.contains("LoopbackCall.main(")));
    }
}
