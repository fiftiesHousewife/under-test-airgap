package io.github.fiftieshousewife.airgap.testbench.explore.mismatches;

import static io.github.fiftieshousewife.airgap.testbench.explore.mismatches.MismatchLogs.broken;
import static io.github.fiftieshousewife.airgap.testbench.explore.mismatches.MismatchLogs.rule;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.rules.RuleSource;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

@DisplayName("The console sums up the value source's mismatches, the commonest first")
class MismatchSummaryTest {

    @Test
    @DisplayName("Shows how many of each kind, then each rule broken with how many tries broke it")
    void countsEachKindAndGroupsTheRulesBroken(@TempDir final Path folder) throws IOException {
        final Map<String, List<Map<String, Object>>> broke = Map.of("kind", List.of(
                broken(rule("POST /loans", RuleSource.BYTECODE, "A"))));

        assertThat(new MismatchLogs().tried("1", 400, broke).tried("2", 400, broke)
                        .tried("3", 500, Map.of())
                        .ended("failed")
                        .written(folder))
                .containsExactly(
                        "value source: 3 tries read; 2 values broke a rule the model decided, 1 failed creates' last"
                                + " tries met every rule (see value-mismatches.jsonl)",
                        "  broken: POST /loans kind enum [A] from BYTECODE (2 tries)",
                        "  unexplained: POST /loans 500 (1 tries)");
    }
}
