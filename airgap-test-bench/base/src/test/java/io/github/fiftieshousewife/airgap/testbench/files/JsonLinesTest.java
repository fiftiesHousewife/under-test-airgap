package io.github.fiftieshousewife.airgap.testbench.files;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class JsonLinesTest {

    @Test
    void readsEachLineThatIsAnObjectAndLeavesOutTheRest(@TempDir final Path folder) throws IOException {
        final Path log = folder.resolve("explore.jsonl");
        Files.write(log, List.of("{\"line\":\"rules\"}", "not json", "[1]", "{\"line\":\"tried\"}"),
                StandardCharsets.UTF_8);
        assertAll(
                () -> assertThat(JsonLines.objects(log.toFile()))
                        .containsExactly(Map.of("line", "rules"), Map.of("line", "tried")),
                () -> assertThat(JsonLines.objects(folder.resolve("none.jsonl").toFile())).isEmpty());
    }

    @Test
    void readsTheTextEachLineHoldsUnderAName(@TempDir final Path folder) throws IOException {
        final Path log = folder.resolve("data.jsonl");
        Files.write(log, List.of("{\"data\":\"a\"}", "", "{\"other\":1}"), StandardCharsets.UTF_8);
        assertAll(
                () -> assertThat(JsonLines.texts(log.toFile(), "data")).containsExactly("a", ""),
                () -> assertThat(JsonLines.texts(null, "data")).isEmpty());
    }
}
