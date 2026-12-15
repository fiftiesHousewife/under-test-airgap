package io.github.fiftieshousewife.airgap.localstart.explore.record;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// A record the application is still writing, read a line at a time from where the last read stopped, a half-written
// last line kept for the next read; or skipped to its end, so only the lines written after are read
class GrowingFileTest {

    @Test
    void handsOverEachWholeLineGainedAndKeepsAHalfWrittenOneForTheNextRead(@TempDir final Path folder)
            throws IOException {
        final Path file = Files.write(folder.resolve("calls-sql.jsonl"),
                "one\ntwo\nthr".getBytes(StandardCharsets.UTF_8));
        final GrowingFile growing = new GrowingFile(file.toFile());
        final List<String> first = new ArrayList<>();
        growing.eachGained(first::add);
        Files.write(file, "ee\nfour\n".getBytes(StandardCharsets.UTF_8), StandardOpenOption.APPEND);
        final List<String> second = new ArrayList<>();
        growing.eachGained(second::add);
        assertAll(() -> assertThat(first).containsExactly("one", "two"),
                () -> assertThat(second).containsExactly("three", "four"));
    }

    @Test
    void readsOnlyTheLinesWrittenAfterItSkippedToTheEnd(@TempDir final Path folder) throws IOException {
        final Path file = Files.write(folder.resolve("calls-sql.jsonl"), "one\ntw".getBytes(StandardCharsets.UTF_8));
        final GrowingFile growing = new GrowingFile(file.toFile());
        growing.skipToEnd();
        Files.write(file, "o\nthree\n".getBytes(StandardCharsets.UTF_8), StandardOpenOption.APPEND);
        assertThat(growing.gained()).isEqualTo("two\nthree\n");
    }
}
