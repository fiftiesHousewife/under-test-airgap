package io.github.fiftieshousewife.airgap.localstart.files;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.console.Progress;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// Before its starts, the loop says how many files earlier starts wrote in the project are read as usual, and where
// they are listed. It counts each file once, and only those still there; with none, it says nothing.
class WrittenBeforeTest {

    private static List<String> told(final Path report) throws IOException {
        final List<String> rows = new ArrayList<>();
        WrittenBefore.tell(report.toFile(), new Progress() {
            @Override
            public void row(final String text) {
                rows.add(text);
            }
        });
        return rows;
    }

    @Test
    void saysHowManyFilesEarlierStartsLeftAndWhereTheyAreListed(@TempDir final Path root) throws IOException {
        final Path folder = Files.createDirectories(root.resolve("build/airgap-local-start"));
        final Path lock = Files.write(root.resolve("cache.lock"), new byte[0]);
        final List<String> before = told(folder.resolve("calls.jsonl"));
        final Path list = Files.write(folder.resolve(WrittenBefore.FILE), Arrays.asList(lock.toString(),
                lock.toString(), root.resolve("gone.tmp").toString()), StandardCharsets.UTF_8);

        assertAll(
                () -> assertThat(before).as("no list yet").isEmpty(),
                () -> assertThat(told(folder.resolve("calls.jsonl"))).containsExactly("[=] reading as usual 1 files"
                        + " earlier starts wrote in the project, listed in " + list));
    }
}
