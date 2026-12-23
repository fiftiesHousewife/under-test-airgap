package io.github.fiftieshousewife.airgap.testbench.files;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// An earlier start's report, parsed requests, H2 servers, request exceptions, comparison places and each request's
// comparisons are gone before the next start; its other files stay
class EarlierStartFilesTest {

    @Test
    void deletesTheReportAndTheLogsTheAgentAppendsToButNoOther(@TempDir final Path folder) throws IOException {
        Files.createDirectories(folder.resolve("calls-comparisons"));
        for (final String name : Arrays.asList("calls.jsonl", "calls-parsed.jsonl", "calls-h2-servers.jsonl",
                "calls-requests.jsonl", "calls-comparison-places.jsonl", "calls-comparisons/r1.jsonl",
                "calls-sql.jsonl")) {
            Files.write(folder.resolve(name), "{}\n".getBytes(StandardCharsets.UTF_8));
        }
        EarlierStartFiles.delete(folder.resolve("calls.jsonl").toFile());

        assertThat(folder.toFile().list()).containsExactly("calls-sql.jsonl");
    }

    @Test
    void namesEachLogAfterTheReport() {
        assertThat(EarlierStartFiles.besideOf(new File("run/calls.jsonl"))).extracting(File::getName)
                .containsExactly("calls-parsed.jsonl", "calls-h2-servers.jsonl", "calls-requests.jsonl",
                        "calls-comparison-places.jsonl");
    }
}
