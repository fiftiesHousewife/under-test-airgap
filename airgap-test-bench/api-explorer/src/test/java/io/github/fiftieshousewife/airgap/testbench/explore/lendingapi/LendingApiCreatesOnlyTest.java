package io.github.fiftieshousewife.airgap.testbench.explore.lendingapi;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.agentapi.json.JsonText;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.CreateResults;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

@Timeout(300)
class LendingApiCreatesOnlyTest {

    @TempDir
    static Path folder;

    private static ExploredTries tries;

    @BeforeAll
    static void explore() throws IOException, InterruptedException {
        tries = ExploredTries.of(new LendingApi(folder, List.of(), true), folder);
    }

    @Test
    void sendsOnlyTheCreatesTries() {
        assertThat(tries.routes()).isNotEmpty().allMatch(route -> route.startsWith("POST "));
    }

    @Test
    void writesHowEachCreateEnded() throws IOException {
        assertThat(Files.readAllLines(folder.resolve(CreateResults.FILE), StandardCharsets.UTF_8).stream()
                .map(line -> (Map<?, ?>) JsonText.parse(line))
                .map(line -> String.format(Locale.ROOT, "%s %s", line.get("create"), line.get("ended"))))
                .contains("POST /api/loans succeeded", "POST /api/loans/{loanId}/charges succeeded");
    }

    @Test
    void sendsEachRequestWithAnIdOfItsOwn() {
        assertThat(tries.ids()).isNotEmpty().doesNotHaveDuplicates();
    }
}
