package io.github.fiftieshousewife.airgap.testbench.explore.comparisons;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.record.AgentComparisons;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ComparisonRecordsTest {

    @TempDir
    Path folder;

    @Test
    @DisplayName("A comparison is read with where it was, the relation its jump tests and its outcome")
    void readsWhereAComparisonWasAndHowItCameOut() throws IOException {
        new AgentComparisons(folder).kept("run1-1", compared("a.B.c:12", "intOrder", "le"));
        assertThat(new ComparisonRecords(folder.toFile()).of("run1-1")).containsExactly(new Comparison("intOrder",
                null, Arrays.asList("6", "1"), Collections.emptyList(), new Outcome("a.B.c:12", "le", "false")
                        .withPlace("a.B.c:12#0")));
    }

    @Test
    @DisplayName("A comparison's place is its line and which comparison of its method it is")
    void readsTheComparisonsPlaceWithItsComparison() throws IOException {
        final Map<String, Object> compared = compared("a.B.c:12", "branch", "ne");
        compared.put("comparison", 1);
        new AgentComparisons(folder).kept("run1-3", compared);
        assertThat(new ComparisonRecords(folder.toFile()).of("run1-3").get(0).getOutcome())
                .extracting(Outcome::getAt, Outcome::getPlace)
                .containsExactly("a.B.c:12", "a.B.c:12#1");
    }

    @Test
    @DisplayName("A comparison is read with the call that led to its method")
    void readsTheCallThatLedToTheComparison() throws IOException {
        final Map<String, Object> compared = compared("a.B.c:12", "ints", "eq");
        compared.put("site", "a.B.d(Ljava/lang/String;)V#2");
        new AgentComparisons(folder).kept("run1-4", compared);
        assertThat(new ComparisonRecords(folder.toFile()).of("run1-4").get(0).getOutcome().getSite())
                .isEqualTo("a.B.d(Ljava/lang/String;)V#2");
    }

    @Test
    @DisplayName("A comparison whose values the agent didn't keep is read with none")
    void readsNoValuesWhereNoneWereKept() throws IOException {
        final Map<String, Object> compared = compared("a.B.c:12", "ints", "eq");
        compared.remove("values");
        new AgentComparisons(folder).kept("run1-5", compared);
        assertThat(new ComparisonRecords(folder.toFile()).of("run1-5").get(0).getValues()).isEmpty();
    }

    @Test
    @DisplayName("A request the agent kept nothing for, or whose id names no file of its folder, has no comparisons")
    void readsNothingForARequestWithNoFile() throws IOException {
        Files.write(folder.resolve("secret.jsonl"), Collections.singletonList("[0,-1,\"true\"]"),
                StandardCharsets.UTF_8);
        assertThat(new ComparisonRecords(folder.toFile()).of("../secret")).isEmpty();
    }

    private static Map<String, Object> compared(final String at, final String kind, final String relation) {
        final Map<String, Object> compared = new HashMap<>();
        compared.put("at", at);
        compared.put("kind", kind);
        compared.put("relation", relation);
        compared.put("values", Arrays.asList("6", "1"));
        compared.put("outcome", "false");
        return compared;
    }
}
