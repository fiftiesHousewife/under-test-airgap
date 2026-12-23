package io.github.fiftieshousewife.airgap.testbench.explore.comparisons;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WantedValuesTest {

    @TempDir
    Path folder;

    @Test
    void writesEachPlaceOnALineOfTheRequestsFile() throws IOException {
        WantedValues.write(new ComparisonRecords(folder.toFile()), "run1-1", Arrays.asList("a.B.c:9#1", "a.B.c:3#0"));
        assertThat(Files.readAllLines(folder.resolve("calls-comparisons").resolve("run1-1.wanted"),
                StandardCharsets.UTF_8)).containsExactly("a.B.c:3#0", "a.B.c:9#1");
    }
}
