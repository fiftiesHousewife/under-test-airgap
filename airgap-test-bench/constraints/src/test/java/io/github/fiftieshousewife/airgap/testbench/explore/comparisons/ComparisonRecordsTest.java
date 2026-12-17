package io.github.fiftieshousewife.airgap.testbench.explore.comparisons;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ComparisonRecordsTest {

    @TempDir
    Path folder;

    @Test
    @DisplayName("A comparison is read with where it was, the relation its jump tests and its outcome")
    void readsWhereAComparisonWasAndHowItCameOut() throws IOException {
        final ComparisonRecords records = new ComparisonRecords(folder.toFile());
        Files.write(folder.resolve(ComparisonRecords.FILE), Arrays.asList(
                "{\"id\":\"run1-1\",\"at\":\"a.B.c:12\",\"kind\":\"intOrder\",\"values\":[\"6\",\"1\"],"
                        + "\"relation\":\"le\",\"outcome\":\"false\"}"), StandardCharsets.UTF_8);
        assertThat(records.of("run1-1")).containsExactly(new Comparison("intOrder", null, Arrays.asList("6", "1"),
                Arrays.asList(), new Outcome("a.B.c:12", "le", "false")));
    }

    @Test
    @DisplayName("A comparison the record kept no outcome for has none")
    void readsNoOutcomeWhereNoneWasKept() throws IOException {
        final ComparisonRecords records = new ComparisonRecords(folder.toFile());
        Files.write(folder.resolve(ComparisonRecords.FILE), Arrays.asList(
                "{\"id\":\"run1-2\",\"kind\":\"equals\",\"values\":[\"a\",\"b\"]}"), StandardCharsets.UTF_8);
        assertThat(records.of("run1-2").get(0).getOutcome()).isEqualTo(Outcome.NONE);
    }
}
