package io.github.fiftieshousewife.airgap.testbench.explore.lendingapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

@Timeout(300)
class LendingApiTargetedTest {

    private static final String TARGET = "GET /api/loans/{loanId}";

    @Test
    void sendsOnlyTheTargetAfterTheCreates(@TempDir final Path folder) throws IOException, InterruptedException {
        final ExploredTries tries = ExploredTries.of(
                new LendingApi(folder, List.of("GET /loans/{loanId}"), false), folder);
        assertAll(
                () -> assertThat(tries.routes()).filteredOn(route -> !route.startsWith("POST "))
                        .containsExactly(TARGET),
                () -> assertThat(tries.of(TARGET)).anyMatch(ExploredTries::isSuccess));
    }
}
