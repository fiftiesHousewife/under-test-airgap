package io.github.fiftieshousewife.airgap.testbench.explore.mismatches;

import static io.github.fiftieshousewife.airgap.testbench.explore.mismatches.MismatchLogs.broken;
import static io.github.fiftieshousewife.airgap.testbench.explore.mismatches.MismatchLogs.mismatches;
import static io.github.fiftieshousewife.airgap.testbench.explore.mismatches.MismatchLogs.notTaken;
import static io.github.fiftieshousewife.airgap.testbench.explore.mismatches.MismatchLogs.object;
import static io.github.fiftieshousewife.airgap.testbench.explore.mismatches.MismatchLogs.rule;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.rules.RuleSource;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

@DisplayName("The value source's mismatches are read from a drive's logs, a line for each")
class ValueMismatchesTest {

    @Test
    @DisplayName("A value that broke a rule the model decided is listed with the rule; a field not taken isn't")
    void listsAValueThatBrokeARule(@TempDir final Path folder) throws IOException {
        new MismatchLogs().tried("1", 400, Map.of(
                        "kind", List.of(broken(rule("POST /loans", RuleSource.COMPARISON, "A", "B"))),
                        "id", List.of(notTaken())))
                .ended("succeeded")
                .written(folder);

        final List<Map<String, Object>> mismatches = mismatches(folder);
        assertAll(
                () -> assertThat(mismatches).hasSize(1),
                () -> assertThat(mismatches.get(0)).containsEntry("kind", "broken").containsEntry("field", "kind")
                        .containsEntry("value", "C"),
                () -> assertThat(object(mismatches.get(0).get("rule"))).containsEntry("evidence", "COMPARISON"));
    }

    @Test
    @DisplayName("The last try of a create that ended failed, meeting every rule, is unexplained; earlier tries aren't")
    void listsAFailedCreatesLastTryThatMetEveryRule(@TempDir final Path folder) throws IOException {
        new MismatchLogs().tried("2", 400, Map.of("kind", List.of(rule("POST /loans", RuleSource.API_DOCUMENT))))
                .tried("3", 400, Map.of("kind", List.of(rule("2", RuleSource.MESSAGE, "C"))))
                .ended("failed")
                .written(folder);

        assertThat(mismatches(folder)).singleElement()
                .satisfies(line -> assertThat(line).containsEntry("kind", "unexplained")
                        .containsEntry("request_id", "3")
                        .containsEntry("status", 400.0)
                        .containsEntry("response", "{\"error\":\"400\"}"));
    }

    @Test
    @DisplayName("A create that succeeded, or ended for want of a row, has no unexplained try")
    void listsNothingForACreateThatDidntFail(@TempDir final Path folder) throws IOException {
        new MismatchLogs().tried("4", 400, Map.of()).ended("needs row").written(folder);

        assertThat(mismatches(folder)).isEmpty();
    }

    @Test
    @DisplayName("A line of a log that isn't JSON is left out, so the drive still ends")
    void leavesOutALineThatIsntJson(@TempDir final Path folder) throws IOException {
        final MismatchLogs logs = new MismatchLogs().tried("5", 400, Map.of()).ended("failed");
        logs.written(folder);
        Files.write(folder.resolve("explore-sources.jsonl"), List.of("{not json"), StandardCharsets.UTF_8,
                StandardOpenOption.APPEND);

        ValueMismatches.main(folder.toString());

        assertThat(mismatches(folder)).singleElement()
                .satisfies(line -> assertThat(line).containsEntry("request_id", "5"));
    }
}
