package io.github.fiftieshousewife.airgap.testbench.explore.replay;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.entry;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TriedLineTest {

    @Test
    @DisplayName("A replay changes a field given with a value and leaves out one given after a minus")
    void changesOneFieldAndLeavesAnotherOut(@TempDir final Path loop) throws IOException {
        final Path log = Files.writeString(loop.resolve("explore.jsonl"),
                "{\"method\":\"POST\",\"path\":\"/api/loans\","
                + "\"values\":{\"clientId\":\"1\",\"groupId\":\"10\",\"productId\":\"3\"},\"request_id\":\"7\"}\n");

        assertThat(TriedLine.of(log.toFile(), "7").valuesWith(Collections.emptyMap(),
                Arrays.asList("productId=4", "-groupId"))).containsExactly(
                        entry("clientId", "1"),
                        entry("productId", "4"));
    }

    @Test
    @DisplayName("A replay's change with neither a value nor a minus is refused, not read as a field to leave out")
    void refusesAChangeWithNoValue(@TempDir final Path loop) throws IOException {
        final Path log = Files.writeString(loop.resolve("explore.jsonl"),
                "{\"method\":\"POST\",\"path\":\"/api/loans\",\"values\":{\"productId\":\"3\"},"
                        + "\"request_id\":\"7\"}\n");
        final TriedLine tried = TriedLine.of(log.toFile(), "7");

        assertThatThrownBy(() -> tried.valuesWith(Collections.emptyMap(), Collections.singletonList("productId")))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
