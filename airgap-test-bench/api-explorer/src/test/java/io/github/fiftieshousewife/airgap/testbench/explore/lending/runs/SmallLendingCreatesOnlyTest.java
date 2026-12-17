package io.github.fiftieshousewife.airgap.testbench.explore.lending.runs;

import static org.assertj.core.api.Assertions.assertThat;

import com.sun.net.httpserver.HttpExchange;
import io.github.fiftieshousewife.airgap.testbench.explore.TestApplications;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.CreateResults;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.SmallLending;
import io.github.fiftieshousewife.airgap.agentapi.json.JsonText;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

// The explorer on a small lending API, running only the API document's creates, as a person measuring them does: it
// sends nothing but the creates' tries, and writes how each create ended
@Tag("no-sandbox")
@Timeout(300)
class SmallLendingCreatesOnlyTest {

    @TempDir
    static Path folder;

    private static List<Map<?, ?>> tries;

    @BeforeAll
    static void explore() throws IOException, InterruptedException {
        final SmallLending lending = new SmallLending();
        final LendingDatabase database = LendingDatabase.served(lending, folder);
        try {
            TestApplications.explore(folder, null, new CreatesOnly(lending));
        } finally {
            database.stop();
        }
        tries = TestApplications.tries(folder);
    }

    @Test
    void sendsOnlyTheCreatesTries() {
        assertThat(tries.stream().map(line -> String.valueOf(line.get("method"))).distinct()
                .collect(Collectors.toList())).containsExactly("POST");
    }

    @Test
    void writesHowEachCreateEnded() throws IOException {
        assertThat(Files.readAllLines(folder.resolve(CreateResults.FILE), StandardCharsets.UTF_8).stream()
                .map(line -> String.valueOf(((Map<?, ?>) JsonText.parse(line)).get("create")))
                .collect(Collectors.toList()))
                .contains("POST /api/loans", "POST /api/loans/{loanId}/charges");
    }

    @Test
    @DisplayName("A create that succeeded in the first pass, in order, isn't run again in isolation from a stage")
    void runsInIsolationOnlyTheCreatesThatFailed() {
        assertThat(folder.resolve("endpoints/post-api-loans")).doesNotExist();
    }

    @Test
    @DisplayName("Each request of a drive, in the first pass and in every isolated run, has an id of its own")
    void sendsEachRequestWithAnIdOfItsOwn() {
        final List<String> ids = tries.stream().map(line -> String.valueOf(line.get("request_id")))
                .collect(Collectors.toList());
        assertThat(ids).doesNotHaveDuplicates();
    }

    // The small lending API, explored for its creates only
    private static final class CreatesOnly implements TestApplications.Application {

        private final SmallLending lending;

        CreatesOnly(final SmallLending lending) {
            this.lending = lending;
        }

        @Override
        public void answer(final HttpExchange exchange, final Path record) throws IOException {
            lending.answer(exchange, record);
        }

        @Override
        public String settings(final int port) {
            return lending.settings(port);
        }

        @Override
        public List<String> start() throws IOException {
            return lending.start();
        }

        @Override
        public boolean createsOnly() {
            return true;
        }
    }
}
